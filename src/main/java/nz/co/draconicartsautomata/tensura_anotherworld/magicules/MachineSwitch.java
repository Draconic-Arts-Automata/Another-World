package nz.co.draconicartsautomata.tensura_anotherworld.magicules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * Which machines a pack has ({@code config/magicules-startup.toml}, read before recipes load): the Magicule Infuser is
 * off unless switched on (magic ore forms in the world - the infuser is kept for development), the Alloy Kiln is on
 * (a pack with Tool Forge's foundry may switch it off). A machine that's off has no recipe, no creative-tab entry and
 * no JEI page; it still exists for commands.
 */
public final class MachineSwitch {
    /** Lang key prefix of every option (MezzConfig GUI, Configured and NeoForge's own screen read it). */
    private static final String K = "tensura_anotherworld.configuration.";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue INFUSER;
    public static final ModConfigSpec.BooleanValue ALLOY_KILN;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Machines: which of the magicule machines exist in this pack.").translation(K + "machines").push("machines");
        INFUSER = b.comment("The Magicule Infuser (development only: magic ore forms in the world on its own).").translation(K + "machines.infuser").define("infuser", false);
        ALLOY_KILN = b.comment("The Alloy Kiln (a pack with Tool Forge's foundry may switch it off).").translation(K + "machines.alloy_kiln").define("alloy_kiln", true);
        b.pop();
        SPEC = b.build();
    }

    private MachineSwitch() {
    }

    public static boolean on(String machine) {
        return switch (machine) {
            case "infuser" -> INFUSER.get();
            case "alloy_kiln" -> ALLOY_KILN.get();
            default -> false;
        };
    }

    /** Recipe condition {@code {"type": "tensura_anotherworld:machine_enabled", "machine": "infuser"}}. */
    public record Enabled(String machine) implements ICondition {
        public static final MapCodec<Enabled> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("machine").forGetter(Enabled::machine)).apply(i, Enabled::new));

        @Override
        public boolean test(IContext context) {
            return on(machine);
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }
}
