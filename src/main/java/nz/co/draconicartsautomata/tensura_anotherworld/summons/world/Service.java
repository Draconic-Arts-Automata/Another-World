package nz.co.draconicartsautomata.tensura_anotherworld.summons.world;

import io.github.manasmods.tensura.ability.magic.summon.SummonDaemonMagic;
import io.github.manasmods.tensura.registry.magic.SummoningMagics;
import io.github.manasmods.tensura.registry.sound.TensuraSoundEvents;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.SummonsConfig;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Strength;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.core.Wish;
import nz.co.draconicartsautomata.tensura_anotherworld.summons.network.CallPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** One player in the service of one caller, from the moment they rise out of the circle until they are home or free. */
public final class Service {
    /** Seconds a caller waits for a word. */
    private static final int WAITS = 90;
    private static final double STRAYS = 64;
    private static final double LOST = 112;

    private static final int WAY_OUT = 150;

    /** Following is for spirits only: they have agreed, and the way out of the labyrinth is being opened. */
    public enum Stage { ASKED, WORKING, PAID, FOLLOWING }

    /** What can be answered: at first agree, refuse, or, when the caller can't hold them, break free; then still refuse; at the end go home or stay. */
    public enum Answer { AGREE, REFUSE, BREAK_FREE, GO_HOME, STAY }

    private final ServerPlayer player;
    private ServerLevel level;
    private Mob caller;
    private final Kin kin;
    private final Wish wish;
    private final boolean held;
    private final ServerBossEvent bar;
    private Stage stage = Stage.ASKED;
    private int left = WAITS;
    @Nullable
    private Task task;
    /** The land before a tree of the labyrinth, for a spirit. */
    @Nullable
    private Landing out;

    private Service(ServerPlayer player, Mob caller, Kin kin, Wish wish, boolean held) {
        this.player = player;
        this.level = player.serverLevel();
        this.caller = caller;
        this.kin = kin;
        this.wish = wish;
        this.held = held;
        this.bar = new ServerBossEvent(Component.empty(), kin.demon() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.PROGRESS);
        this.bar.addPlayer(player);
    }

    /**
     * Takes {@code player} out of their world and before a caller at {@code pos}: a demon to the village that needs it, a spirit
     * into the labyrinth, where it chooses. Null if nobody could be put there.
     *
     * @param out the way out of the labyrinth, for a spirit; it is this service's from here on
     */
    @Nullable
    static Service arrive(ServerPlayer player, Kin kin, ServerLevel to, BlockPos pos, Places.Place place, @Nullable Landing out, @Nullable Wish wished) {
        BlockPos stands = kin.demon() ? Ground.open(to, Vec3.atBottomCenterOf(pos), 3, 5) : Ground.near(to, Vec3.atBottomCenterOf(pos), 3, 6);
        Mob caller = stands == null ? null : kin.demon() ? Callers.of(to, place, stands) : Callers.person(to, race(player, kin), stands, true);
        if (caller == null) {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.call.lost"), true);
            return null;
        }
        IExistence existence = Passing.existence(player);
        player.setData(Calls.HOME, Optional.of(new Home(player.level().dimension(), player.position(), existence.isSpiritualForm(), kin.demon())));
        player.teleportTo(to, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0F);
        player.lookAt(Anchor.EYES, caller.getEyePosition());
        caller.lookAt(Anchor.EYES, player.getEyePosition());
        caller.setNoAi(true);
        double ep = EnergyHelper.getMaxEP(player);
        Callers.health(caller, 120 + 140 * Strength.tier(ep));
        double times = SummonDaemonMagic.CONFIG.obeyMultiplier;
        EnergyHelper.setMaxMagicule(caller, Strength.caller(ep, times, player.getRandom().nextDouble() >= SummonsConfig.FREE.get()));
        // A spirit isn't bound: it chooses to follow, and the way back stays open for it
        boolean held = !kin.demon() || Strength.obeys(EnergyHelper.getMaxEP(caller), ep, times);

        existence.setSpiritualForm(false);
        // Longer than we count ourselves, so that Tensura's own end never comes first
        existence.setSummonedSecond(WAITS * 2 + SummonsConfig.SERVICE.get() + 60);
        if (kin.demon()) {
            existence.setSummonedAbility(SummoningMagics.SUMMON_DAEMON.get(), Strength.tier(ep));
        }
        if (held && kin.demon()) {
            existence.setSummoner(caller.getUUID());
        }
        existence.markDirty();

        to.sendParticles(ParticleTypes.FLASH, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 2, 0.2, 0.4, 0.2, 0);
        to.playSound(null, pos, kin.demon() ? TensuraSoundEvents.CAST_DARK.get() : TensuraSoundEvents.CAST_LIGHT.get(), SoundSource.PLAYERS, 3F, 1F);
        List<Wish> wishes = Arrays.stream(Wish.values()).filter(w -> w.askedOf(kin.demon())).toList();
        Service service = new Service(player, caller, kin, wished != null ? wished : wishes.get(player.getRandom().nextInt(wishes.size())), held);
        service.out = out;
        Milestones.award(player, "summons/answered");
        service.ask();
        return service;
    }

    private static String race(ServerPlayer player, Kin kin) {
        String people = player.getRandom().nextBoolean() ? "human" : kin.element() == Affinity.EARTH ? "dwarf" : "elf";
        return "tensura_anotherworld:" + people;
    }

    /** A blow against the player, their caller or the people around them. */
    float softened(Entity by, LivingEntity victim, float amount) {
        return task != null && (victim == player || victim instanceof PersonEntity) ? task.softened(by, victim, amount) : amount;
    }

    boolean isCaller(Entity e) {
        return e == caller;
    }

    /** Shows the caller's words again. */
    void ask() {
        PacketDistributor.sendToPlayer(player, new CallPayloads.Ask(kin.id(), caller.getDisplayName().getString(), wish.ordinal(), stage.ordinal(), held,
            stage == Stage.WORKING ? left : SummonsConfig.SERVICE.get(), (int) payment(), left));
    }

    private double payment() {
        return Strength.payment(EnergyHelper.getBaseMaxEP(player), SummonsConfig.PAYMENT.get());
    }

    void second() {
        if (player.level() != level) {
            // Gone by their own means: a bound one is pulled back, a free one is free
            if (held) {
                home(player, "message.tensura_anotherworld.call.pulled_back");
            } else {
                free("message.tensura_anotherworld.call.free");
            }
            return;
        }
        left--;
        double away = Math.sqrt(player.distanceToSqr(caller));
        boolean callerLives = caller.isAlive() && !caller.isRemoved();
        if (stage != Stage.PAID && (away > LOST || !callerLives)) {
            if (held || callerLives && stage == Stage.WORKING) {
                home(player, callerLives ? "message.tensura_anotherworld.call.strayed" : "message.tensura_anotherworld.call.caller_dead");
            } else {
                free("message.tensura_anotherworld.call.free");
            }
            return;
        }
        if (stage != Stage.PAID && away > STRAYS) {
            player.displayClientMessage(Component.translatable("message.tensura_anotherworld.call.straying"), true);
        }
        switch (stage) {
            case ASKED -> {
                bar.setName(Component.translatable("summons.tensura_anotherworld.waits", caller.getDisplayName()));
                bar.setProgress(Math.max(0F, left / (float) WAITS));
                if (left <= 0) {
                    home(player, "message.tensura_anotherworld.call.refused");
                }
            }
            case WORKING -> {
                Task.State state = task.second();
                bar.setName(task.line());
                bar.setProgress(Math.max(0F, Math.min(1F, left / (float) SummonsConfig.SERVICE.get())));
                if (state == Task.State.DONE) {
                    fulfilled();
                } else if (state == Task.State.FAILED) {
                    home(player, "message.tensura_anotherworld.call.caller_dead");
                } else if (left <= 0) {
                    home(player, "message.tensura_anotherworld.call.time_out");
                }
            }
            case FOLLOWING -> {
                bar.setName(Component.translatable("summons.tensura_anotherworld.way_out"));
                bar.setProgress(1F);
                if (left <= 0 || out == null || out.failed()) {
                    home(player, "message.tensura_anotherworld.call.no_way_out");
                }
            }
            case PAID -> {
                bar.setName(Component.translatable("summons.tensura_anotherworld.paid", caller.getDisplayName()));
                bar.setProgress(Math.max(0F, left / (float) WAITS));
                if (left <= 0) {
                    home(player, "message.tensura_anotherworld.call.done");
                }
            }
        }
    }

    private void work() {
        stage = Stage.WORKING;
        left = SummonsConfig.SERVICE.get();
        task = new Task(wish, player, caller, kin);
    }

    /** Each tick: the spirit and who called it step out before a tree of the labyrinth once the land there is loaded. */
    void tick() {
        BlockPos at = out == null ? null : out.look();
        if (at == null || stage != Stage.FOLLOWING || player.level() != level) {
            return;
        }
        ServerLevel to = player.server.overworld();
        BlockPos beside = Ground.near(to, Vec3.atBottomCenterOf(at), 1.5, 4);
        Entity moved = caller.changeDimension(new DimensionTransition(to, Vec3.atBottomCenterOf(beside == null ? at : beside), Vec3.ZERO, 0F, 0F,
            DimensionTransition.DO_NOTHING));
        if (!(moved instanceof Mob there)) {
            home(player, "message.tensura_anotherworld.call.no_way_out");
            return;
        }
        caller = there;
        level = to;
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), 0F);
        player.lookAt(Anchor.EYES, caller.getEyePosition());
        caller.lookAt(Anchor.EYES, player.getEyePosition());
        to.playSound(null, at, TensuraSoundEvents.CAST_LIGHT.get(), SoundSource.PLAYERS, 2F, 1F);
        player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.call.followed", caller.getDisplayName())
            .withStyle(ChatFormatting.AQUA));
        out.release();
        out = null;
        work();
    }

    private void fulfilled() {
        task.end();
        task = null;
        stage = Stage.PAID;
        left = WAITS;
        int amount = (int) payment();
        EnergyHelper.gainMagicule(player, amount * 0.75, EnergyHelper.GainType.MAX);
        EnergyHelper.gainAura(player, amount * 0.25, EnergyHelper.GainType.MAX);
        ResourceKey<LootTable> table = ResourceKey.create(Registries.LOOT_TABLE,
            Races.id("summons/payment_" + (kin.demon() ? "demon_" : "spirit_") + (Strength.tier(EnergyHelper.getMaxEP(player)) + 1)));
        LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
        level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(params).forEach(stack -> {
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        });
        player.sendSystemMessage(Component.translatable("message.tensura_anotherworld.call.fulfilled", caller.getDisplayName(), amount)
            .withStyle(ChatFormatting.GOLD));
        Milestones.award(player, "summons/fulfilled");
        ask();
    }

    void answer(Answer answer) {
        if (stage == Stage.ASKED) {
            switch (answer) {
                case AGREE -> {
                    if (kin.demon()) {
                        work();
                    } else {
                        stage = Stage.FOLLOWING;
                        left = WAY_OUT;
                    }
                }
                case REFUSE -> home(player, "message.tensura_anotherworld.call.refused");
                case BREAK_FREE -> {
                    if (!held) {
                        free("message.tensura_anotherworld.call.free");
                    }
                }
                default -> { }
            }
        } else if (stage == Stage.WORKING || stage == Stage.FOLLOWING) {
            if (answer == Answer.REFUSE) {
                home(player, "message.tensura_anotherworld.call.refused");
            }
        } else if (stage == Stage.PAID) {
            if (answer == Answer.STAY) {
                free(kin.demon() ? "message.tensura_anotherworld.call.body" : "message.tensura_anotherworld.call.stays");
            } else if (answer == Answer.GO_HOME) {
                home(player, "message.tensura_anotherworld.call.done");
            }
        }
    }

    /** The player keeps the body and stays in this world. */
    private void free(String why) {
        release(player);
        IExistence existence = Passing.existence(player);
        existence.setSpiritualForm(false);
        existence.markDirty();
        Calls.SERVICES.remove(player.getUUID());
        end();
        player.sendSystemMessage(Component.translatable(why).withStyle(ChatFormatting.GOLD));
        Milestones.award(player, "summons/stayed");
    }

    /** Sends a called player back to where they were called from, whatever is left of the call. */
    static void home(ServerPlayer player, String why) {
        Optional<Home> from = player.getData(Calls.HOME);
        Service service = Calls.SERVICES.remove(player.getUUID());
        if (from.isPresent()) {
            release(player);
            IExistence existence = Passing.existence(player);
            // The poison and fire of that world stay with the body that was left there
            List.copyOf(player.getActiveEffects()).stream().map(MobEffectInstance::getEffect)
                .filter(e -> e.value().getCategory() == MobEffectCategory.HARMFUL).forEach(player::removeEffect);
            player.clearFire();
            existence.setSpiritualForm(from.get().spiritual());
            existence.markDirty();
            ServerLevel to = player.server.getLevel(from.get().dimension());
            if (to != null) {
                Vec3 at = from.get().pos();
                player.teleportTo(to, at.x, at.y, at.z, player.getYRot(), player.getXRot());
            }
            player.sendSystemMessage(Component.translatable(why).withStyle(ChatFormatting.GRAY));
        }
        if (service != null) {
            service.end();
        }
    }

    /** Nothing of the call is left on the player. */
    private static void release(ServerPlayer player) {
        player.setData(Calls.HOME, Optional.empty());
        IExistence existence = Passing.existence(player);
        existence.setSummonedAbility(null, 0);
        existence.setSummonedSecond(0);
        existence.setSummoner(null);
        existence.markDirty();
    }

    void end() {
        bar.removeAllPlayers();
        if (out != null) {
            out.release();
            out = null;
        }
        if (task != null) {
            task.end();
            task = null;
        }
        Passing.vanish(caller);
    }
}
