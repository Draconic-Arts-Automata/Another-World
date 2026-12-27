package nz.co.draconicartsautomata.tensura_anotherworld.forms.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import nz.co.draconicartsautomata.tensura_anotherworld.races.client.JsonModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The awakened forms' looks run through the game's own code - JsonModel's bones, FormLookLayer.pose, ModelPart's
 * transforms - with the vertices caught and written to {@code build/look-quads/<look>_<state>.json}, which
 * {@code scripts/forms/looks.py} draws as the previews (so the previews can't drift from what the game draws). Also
 * checks the two wings come out mirror images, one either side of the spine.
 */
class FormLookDumpTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/tensura_anotherworld");
    /** (spread, age) per state: at rest, then two moments of a wingbeat. */
    static final float[][] STATES = {{0.0F, 10.0F}, {1.0F, 3.0F}, {1.0F, 7.0F}};

    @Test
    void dumpLooks() throws IOException {
        ResourceManager resources = (ResourceManager) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ResourceManager.class},
                (proxy, method, args) -> {
                    if (!method.getName().equals("openAsReader")) throw new UnsupportedOperationException(method.getName());
                    return Files.newBufferedReader(ASSETS.resolve(((ResourceLocation) args[0]).getPath()), StandardCharsets.UTF_8);
                });
        Path out = Path.of("build/look-quads");
        Files.createDirectories(out);
        List<String> looks;
        try (Stream<Path> files = Files.list(ASSETS.resolve("geometry/look"))) {
            looks = files.map(f -> f.getFileName().toString().replace(".json", "")).sorted().toList();
        }
        for (String look : looks) {
            for (int s = 0; s < STATES.length; s++) {
                ModelPart root = JsonModel.load(resources, "look/" + look).root();
                FormLookLayer.pose(root, STATES[s][0], STATES[s][1]);
                List<float[]> verts = new ArrayList<>();
                root.render(new PoseStack(), capture(verts), 0xF000F0, OverlayTexture.NO_OVERLAY);
                JsonArray quads = new JsonArray();
                for (float[] v : verts) {
                    JsonArray a = new JsonArray();
                    for (float f : v) a.add(f);
                    quads.add(a);
                }
                JsonObject json = new JsonObject();
                json.add("vertices", quads);
                Files.writeString(out.resolve(look + "_" + s + ".json"), json.toString());
                assertMirrored(look, verts);
            }
        }
    }

    /** Model x < 0 is the creature's right: something either side of the spine, reaching as far out (wings, shoulder plates). */
    private static void assertMirrored(String look, List<float[]> verts) {
        float right = 0, left = 0;
        int nRight = 0, nLeft = 0;
        for (float[] v : verts) {
            if (v[0] < -0.01F) { right = Math.min(right, v[0]); nRight++; }
            if (v[0] > 0.01F) { left = Math.max(left, v[0]); nLeft++; }
        }
        assertTrue(nRight > 0 && nLeft > 0 && Math.abs(-right - left) < 0.02F,
                look + " not mirrored: right " + nRight + " to " + right + ", left " + nLeft + " to " + left);
    }

    /** Catches each vertex as x, y, z (blocks, model space), u, v. */
    private static VertexConsumer capture(List<float[]> into) {
        return new VertexConsumer() {
            private float[] last;

            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                last = new float[]{x, y, z, 0, 0};
                into.add(last);
                return this;
            }

            @Override
            public VertexConsumer setColor(int r, int g, int b, int a) {
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                last[3] = u;
                last[4] = v;
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                return this;
            }
        };
    }
}
