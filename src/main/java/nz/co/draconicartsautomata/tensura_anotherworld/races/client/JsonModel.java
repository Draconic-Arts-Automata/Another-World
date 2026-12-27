package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A sculpted model from {@code assets/tensura_anotherworld/geometry/<name>.json}, written with its texture by
 * {@code scripts/races/bodykit.py} (voxels as boxes, one texel a voxel, each face its own rect of the texture):
 * <pre>{@code { "texture": [128, 112], "translucent": false, "bones": [ { "name": "head", "pivot": [0, 10, 0],
 *   "boxes": [ { "box": [x0, y0, z0, x1, y1, z1], "faces": { "z-": [u, v, w, h], ... } } ], "children": [ ... ] } ] }}</pre>
 * A pivot is its bone's offset from its parent's, a box is relative to its bone's pivot (model pixels, y down, the front
 * toward -z). An optional {@code "armor"} gives the boxes worn armour fits ({@link FittedArmor}). Face keys name the box side by axis; a face's rect runs along {@link #AXES} - the same table as bodykit's
 * {@code FACE_AXES}, so the texture lands as it was painted. Faces nothing can see are left out of the file.
 */
public final class JsonModel {
    /** Face -> normal axis, its side (-1 low / +1 high), u axis and sign, v axis and sign (as bodykit's FACE_AXES). */
    private static final Map<String, int[]> AXES = Map.of(
            "z-", new int[]{2, -1, 0, 1, 1, 1},
            "z+", new int[]{2, 1, 0, -1, 1, 1},
            "x-", new int[]{0, -1, 2, -1, 1, 1},
            "x+", new int[]{0, 1, 2, 1, 1, 1},
            "y-", new int[]{1, -1, 0, 1, 2, -1},
            "y+", new int[]{1, 1, 0, 1, 2, -1});
    /** Each face's corners as (x, y, z) picks of low (0) / high (1) - vanilla's winding for that side. */
    private static final Map<String, int[][]> CORNERS = Map.of(
            "y-", new int[][]{{1, 0, 1}, {0, 0, 1}, {0, 0, 0}, {1, 0, 0}},
            "y+", new int[][]{{1, 1, 0}, {0, 1, 0}, {0, 1, 1}, {1, 1, 1}},
            "x-", new int[][]{{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
            "z-", new int[][]{{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}},
            "x+", new int[][]{{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}},
            "z+", new int[][]{{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}});

    /**
     * A model read: its root part, whether its texture has see-through texels, and where a human's armour sits on it (part ->
     * its box from the bone's pivot; empty for a creature that wears none).
     */
    public record Baked(ModelPart root, boolean translucent, Map<String, float[]> armor) {
    }

    private JsonModel() {
    }

    public static Baked load(ResourceManager resources, String name) {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath("tensura_anotherworld", "geometry/" + name + ".json");
        try (Reader reader = resources.openAsReader(path)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray tex = json.getAsJsonArray("texture");
            float texW = tex.get(0).getAsFloat(), texH = tex.get(1).getAsFloat();
            Map<String, ModelPart> children = new HashMap<>();
            for (JsonElement bone : json.getAsJsonArray("bones")) bone(bone.getAsJsonObject(), texW, texH, children);
            ModelPart root = new ModelPart(List.of(), children);
            Map<String, float[]> armor = new HashMap<>();
            if (json.has("armor")) json.getAsJsonObject("armor").entrySet().forEach(e -> armor.put(e.getKey(), floats(e.getValue().getAsJsonArray())));
            return new Baked(root, json.has("translucent") && json.get("translucent").getAsBoolean(), armor);
        } catch (IOException e) {
            throw new IllegalStateException("can't read model geometry " + path, e);
        }
    }

    private static void bone(JsonObject json, float texW, float texH, Map<String, ModelPart> into) {
        List<ModelPart.Cube> cubes = new ArrayList<>();
        if (json.has("boxes")) {
            for (JsonElement b : json.getAsJsonArray("boxes")) cubes.add(new VoxelBox(b.getAsJsonObject(), texW, texH));
        }
        Map<String, ModelPart> children = new HashMap<>();
        if (json.has("children")) for (JsonElement child : json.getAsJsonArray("children")) bone(child.getAsJsonObject(), texW, texH, children);
        float[] p = floats(json.getAsJsonArray("pivot"));
        ModelPart part = new ModelPart(cubes, children);
        PartPose pose = PartPose.offset(p[0], p[1], p[2]);
        part.setInitialPose(pose);
        part.loadPose(pose);
        into.put(json.get("name").getAsString(), part);
    }

    private static float[] floats(JsonArray a) {
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }

    /**
     * One box with a texel rect per face: a vanilla cube with no polygons of its own (so nothing else trips over it)
     * that draws its own quads.
     */
    static final class VoxelBox extends ModelPart.Cube {
        /** Per quad: 4 corners of x, y, z, u, v (model pixels, texture fractions). */
        private final float[][] quads;
        private final Vector3f[] normals;

        VoxelBox(JsonObject json, float texW, float texH) {
            this(floats(json.getAsJsonArray("box")), json.getAsJsonObject("faces"), texW, texH);
        }

        private VoxelBox(float[] b, JsonObject faces, float texW, float texH) {
            super(0, 0, b[0], b[1], b[2], b[3] - b[0], b[4] - b[1], b[5] - b[2], 0, 0, 0, false, texW, texH, Set.of());
            float[] lo = {b[0], b[1], b[2]}, hi = {b[3], b[4], b[5]};
            quads = new float[faces.size()][];
            normals = new Vector3f[faces.size()];
            int q = 0;
            for (Map.Entry<String, JsonElement> face : faces.entrySet()) {
                int[] ax = AXES.get(face.getKey());
                float[] r = floats(face.getValue().getAsJsonArray());
                float[] quad = new float[20];
                int[][] corners = CORNERS.get(face.getKey());
                for (int c = 0; c < 4; c++) {
                    float[] pos = new float[3];
                    for (int k = 0; k < 3; k++) pos[k] = corners[c][k] == 0 ? lo[k] : hi[k];
                    float fu = (pos[ax[2]] - lo[ax[2]]) / (hi[ax[2]] - lo[ax[2]]), fv = (pos[ax[4]] - lo[ax[4]]) / (hi[ax[4]] - lo[ax[4]]);
                    if (ax[3] < 0) fu = 1 - fu;
                    if (ax[5] < 0) fv = 1 - fv;
                    quad[c * 5] = pos[0];
                    quad[c * 5 + 1] = pos[1];
                    quad[c * 5 + 2] = pos[2];
                    quad[c * 5 + 3] = (r[0] + fu * r[2]) / texW;
                    quad[c * 5 + 4] = (r[1] + fv * r[3]) / texH;
                }
                Vector3f n = new Vector3f();
                n.setComponent(ax[0], ax[1]);
                quads[q] = quad;
                normals[q++] = n;
            }
        }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
            Matrix4f matrix = pose.pose();
            Vector3f n = new Vector3f(), v = new Vector3f();
            for (int q = 0; q < quads.length; q++) {
                pose.transformNormal(normals[q], n);
                float[] quad = quads[q];
                for (int c = 0; c < 20; c += 5) {
                    matrix.transformPosition(quad[c] / 16.0F, quad[c + 1] / 16.0F, quad[c + 2] / 16.0F, v);
                    buffer.addVertex(v.x(), v.y(), v.z(), color, quad[c + 3], quad[c + 4], overlay, light, n.x(), n.y(), n.z());
                }
            }
        }
    }
}
