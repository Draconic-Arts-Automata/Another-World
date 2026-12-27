package nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate;

import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Ability;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ability.Passive;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * What an ultimate is made of (story sub-skills, `docs/design/10-skills.md`): Tensura skills it carries as
 * components (granted while held - Tensura's own implementations of Thought Acceleration, Predation...), its own
 * active modes and its own passives (on while the ultimate is toggled).
 */
public final class UltimateDef {
    final String id;
    final List<ResourceLocation> components = new ArrayList<>();
    final List<Ability> modes = new ArrayList<>();
    final List<Passive> passives = new ArrayList<>();

    private UltimateDef(String id) {
        this.id = id;
    }

    public static UltimateDef of(String id) {
        return new UltimateDef(id);
    }

    /** Tensura skills (ids without namespace = {@code tensura:}). */
    public UltimateDef carries(String... skills) {
        for (String s : skills) components.add(ResourceLocation.parse(s.contains(":") ? s : "tensura:" + s));
        return this;
    }

    public UltimateDef modes(Ability... abilities) {
        modes.addAll(List.of(abilities));
        return this;
    }

    public UltimateDef passives(Passive... list) {
        passives.addAll(List.of(list));
        return this;
    }

    public String id() {
        return id;
    }

    public List<ResourceLocation> components() {
        return components;
    }

    public List<Ability> modes() {
        return modes;
    }

    public List<Passive> passives() {
        return passives;
    }
}
