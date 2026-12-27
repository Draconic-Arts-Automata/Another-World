package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.aspectual.AspectualMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import nz.co.draconicartsautomata.tensura_anotherworld.skills.ultimate.Holders;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Grimoire casts magic twice: a magic let go at the end of its chant is cast again a moment later, the way the owner looks then, for half its
 * magicules. Elemental and healing magic; not barriers, blessings, summoning or travel, which twice over do nothing or undo themselves,
 * and not magic that streams while it is held.
 */
public final class Echo {
    private static final int AFTER = 8;

    private Echo() {
    }

    /** Marks an owner whose magic is cast twice. */
    public static final class Twice implements Passive {
    }

    private static final class Cast {
        final LivingEntity owner;
        final ManasSkillInstance magic;
        final int key, mode, held;
        final double before;
        long at;
        boolean spent;

        Cast(LivingEntity owner, ManasSkillInstance magic, int key, int mode, int held, double before, long at) {
            this.owner = owner;
            this.magic = magic;
            this.key = key;
            this.mode = mode;
            this.held = held;
            this.before = before;
            this.at = at;
        }
    }

    private static final List<Cast> CASTS = new ArrayList<>();

    public static void register() {
        SkillEvents.RELEASE_SKILL.register((magic, owner, key, mode, held) -> {
            ManasSkillInstance m = magic.get();
            if (m == null || held.get() == null || owner.level().isClientSide || !(m.getSkill() instanceof Magic spell) || !doubled(spell) || m.onCoolDown(mode)) return EventResult.pass();
            if (held.get() < spell.getCastingTime(m, owner) || Holders.active(Twice.class).stream().noneMatch(a -> a.owner() == owner)) return EventResult.pass();
            CASTS.add(new Cast(owner, m, key, mode, held.get(), magicules(owner), owner.level().getGameTime()));
            return EventResult.pass();
        });
    }

    static boolean doubled(Magic magic) {
        if (magic instanceof SpiritualMagic s) return s.getElemental() != Element.SPACE;
        return magic instanceof AspectualMagic a && switch (a.getAspectualType()) {
            case EARTH, EXPLOSION, FIRE, ICE, LIGHTNING, RECOVERY, WATER, WIND -> true;
            default -> false;
        };
    }

    private static double magicules(LivingEntity e) {
        IExistence existence = TensuraStorages.getExistenceFrom(e);
        return existence == null ? 0 : existence.getMagicule();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Cast c : List.copyOf(CASTS)) {
            if (c.owner.isRemoved() || !c.owner.isAlive()) {
                CASTS.remove(c);
                continue;
            }
            if (!c.spent) {                                          // it was only let go; was it cast?
                c.spent = true;
                if (c.owner.hasInfiniteMaterials() || magicules(c.owner) < c.before - 1) continue;
                CASTS.remove(c);
                continue;
            }
            if (c.owner.level().getGameTime() - c.at < AFTER) continue;
            CASTS.remove(c);
            again(c);
        }
    }

    private static void again(Cast c) {
        int rest = c.magic.getCoolDown(c.mode);
        double before = magicules(c.owner);
        c.magic.setCoolDown(0, c.mode);
        c.magic.onRelease(c.owner, c.held, c.key, c.mode);
        if (c.magic.getCoolDown(c.mode) < rest) c.magic.setCoolDown(rest, c.mode);
        c.magic.markDirty();
        IExistence existence = TensuraStorages.getExistenceFrom(c.owner);
        if (existence == null || existence.getMagicule() >= before) return;
        existence.setMagicule(existence.getMagicule() + (before - existence.getMagicule()) / 2);
        existence.markDirty();
        if (c.owner.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.ENCHANT, c.owner.getX(), c.owner.getY() + 1.5, c.owner.getZ(), 30, 0.5, 0.5, 0.5, 0.5);
    }

    public static void onStopped(ServerStoppedEvent event) {
        CASTS.clear();
    }
}
