package nz.co.draconicartsautomata.tensura_anotherworld.story.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nz.co.draconicartsautomata.nations.world.NationData;
import nz.co.draconicartsautomata.nations.world.NationRecord;
import nz.co.draconicartsautomata.tensura_anotherworld.quests.Milestones;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.Hollow;
import nz.co.draconicartsautomata.tensura_anotherworld.story.Story;
import nz.co.draconicartsautomata.tensura_anotherworld.story.core.Script;
import nz.co.draconicartsautomata.tensura_anotherworld.story.core.Script.Beat;
import nz.co.draconicartsautomata.tensura_anotherworld.story.entity.StoryPerson;
import nz.co.draconicartsautomata.tensura_anotherworld.story.item.NameLantern;
import nz.co.draconicartsautomata.tensura_anotherworld.story.network.StoryPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Tells the story to each player: watches the goals, brings the people, plays the scenes and moves the story on. */
public final class Teller {
    private static final ResourceLocation REINCARNATED = ResourceLocation.fromNamespaceAndPath("tensura", "reincarnated");
    /** Seconds between two scenes that follow each other without a goal between them. */
    private static final Map<String, Integer> BREATH = Map.of("voice", 4, "wick_meets", 45, "plan", 8, "ending", 8);
    private static final int HOME = 56;
    private static final int GONE = 72;
    private static final int SAFE = 20 * 180;

    private record Playing(String id, JsonArray lines, long since) {
    }

    private static final Map<UUID, Map<String, StoryPerson>> PRESENT = new HashMap<>();
    private static final Map<UUID, Playing> PLAYING = new HashMap<>();
    /** Whose coming a player has been told of already, for this beat. */
    private static final Map<UUID, String> TOLD = new HashMap<>();

    private Teller() {
    }

    public static void register(IEventBus bus) {
        bus.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
                NameLantern.warm(p);
                Siege.tick(p);
                Duel.tick(p);
                if (p.tickCount % 20 == 0 && p.isAlive()) {
                    second(p);
                }
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                forget(p);
            }
        });
        bus.addListener((LivingIncomingDamageEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && listens(p) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                e.setCanceled(true);
            }
        });
        bus.addListener((LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                Siege.lost(p);
                Duel.lost(p);
            }
        });
        bus.addListener((ServerStoppedEvent e) -> {
            PRESENT.clear();
            PLAYING.clear();
            TOLD.clear();
            Siege.clear();
            Duel.clear();
        });
        bus.addListener(Teller::onUseBlock);
    }

    /** Nobody is hurt while somebody talks to them, up to a few minutes: on a server the world doesn't stop for a scene. */
    private static boolean listens(ServerPlayer p) {
        Playing playing = PLAYING.get(p.getUUID());
        return playing != null && p.level().getGameTime() - playing.since() < SAFE;
    }

    static void forget(ServerPlayer p) {
        Siege.lost(p);
        Duel.lost(p);
        Map<String, StoryPerson> here = PRESENT.remove(p.getUUID());
        if (here != null) {
            here.values().forEach(Entity::discard);
        }
        PLAYING.remove(p.getUUID());
        TOLD.remove(p.getUUID());
    }

    public static StoryState state(ServerPlayer p) {
        return p.getData(Story.STATE);
    }

    /** The beat this player is on, or null before the story and after it. */
    @Nullable
    public static Beat beat(ServerPlayer p) {
        Script script = Story.script();
        String at = state(p).beat;
        int i = at.isEmpty() ? script.beats().size() : script.index(at);
        return i < script.beats().size() ? script.beats().get(i) : null;
    }

    static boolean ready(ServerPlayer p, @Nullable Beat beat) {
        return beat != null && state(p).wait <= 0 && beat.met(state(p).held);
    }

    private static void second(ServerPlayer p) {
        Script script = Story.script();
        if (script.beats().isEmpty() || p.isSpectator()) {
            return;
        }
        StoryState s = state(p);
        if (s.beat.isEmpty()) {
            if (!has(p, REINCARNATED)) {
                return;
            }
            s.beat = script.beats().getFirst().id();
            s.wait = BREATH.get("voice");
        }
        Beat beat = beat(p);
        look(p, s, beat);
        if (s.wait > 0 && !Siege.running(p)) {
            s.wait--;
        }
        Vell.second(p, beat);
        people(p, script, beat);
        if (ready(p, beat) && beat.when().equals("auto") && p.tickCount % 60 == 0 && !listens(p)) {
            play(p, beat.id(), Story.script().scenes().get(beat.id()));
        }
    }

    private static boolean has(ServerPlayer p, ResourceLocation id) {
        AdvancementHolder a = p.server.getAdvancements().get(id);
        return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** Notes every goal of the story that is reached now, also those of later beats: nothing done early has to be done twice. */
    private static void look(ServerPlayer p, StoryState s, @Nullable Beat now) {
        Set<Item> carried = new HashSet<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                carried.add(stack.getItem());
            }
        }
        for (Beat b : Story.script().beats()) {
            for (Script.Goal g : b.goals()) {
                boolean before = g.met(s.held);
                for (Script.Way w : g.any()) {
                    if (!s.held.contains(w.key()) && reached(p, w, b == now, carried)) {
                        s.held.add(w.key());
                    }
                }
                if (b == now && !before && g.met(s.held)) {
                    p.displayClientMessage(Component.translatable("message.tensura_anotherworld.story.goal", g.title()).withStyle(ChatFormatting.GREEN), true);
                    sound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.2F);
                }
            }
        }
    }

    private static boolean reached(ServerPlayer p, Script.Way w, boolean now, Set<Item> carried) {
        return switch (w.kind()) {
            case "item" -> BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(w.id())).map(carried::contains).orElse(false);
            case "advancement" -> has(p, ResourceLocation.parse(w.id()));
            case "dimension" -> p.level().dimension().location().toString().equals(w.id());
            case "event" -> w.id().equals("home") && now && nearHome(p);
            default -> false;
        };
    }

    // ------------------------------------------------------------------ people

    @Nullable
    static GlobalPos home(ServerPlayer p) {
        NationRecord nation = NationData.get(p.server).byOwner(p.getUUID());
        return nation == null ? null : GlobalPos.of(nation.dimension, nation.core);
    }

    /** Within reach of the nation's core; without a nation, anywhere will do. */
    static boolean nearHome(ServerPlayer p) {
        GlobalPos home = home(p);
        return home == null || home.dimension() == p.level().dimension() && home.pos().closerToCenterThan(p.position(), HOME);
    }

    private static void people(ServerPlayer p, Script script, @Nullable Beat beat) {
        Map<String, StoryPerson> here = PRESENT.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
        here.values().removeIf(Entity::isRemoved);
        String speaker = ready(p, beat) && !beat.when().equals("auto") ? beat.who() : null;
        GlobalPos home = home(p);
        boolean atHome = home != null && nearHome(p);
        here.values().removeIf(q -> {
            boolean astray = atHome && !q.who().equals(speaker) && !home.pos().closerToCenterThan(q.position(), 32);
            boolean far = q.level() != p.level() || q.distanceToSqr(p) > GONE * GONE;
            if (astray || far) {
                q.leave();
                return true;
            }
            q.call(q.who().equals(speaker));
            return false;
        });
        if (Siege.running(p) || Duel.running(p)) {
            return;
        }
        if (atHome) {
            for (String who : residents(script, p)) {
                if (!here.containsKey(who)) {
                    StoryPerson q = bring(p, who, home.pos(), 3, 9);
                    if (q != null) {
                        q.homeAt(home.pos());
                    }
                }
            }
        }
        if (speaker == null) {
            return;
        }
        boolean beside = beat.when().equals("here");
        boolean anywhere = beside || p.level().dimension() == Level.OVERWORLD || atHome;
        if (!here.containsKey(speaker) && anywhere) {
            bring(p, speaker, p.blockPosition(), beside ? 2 : 7, beside ? 5 : 14);
        }
        if (here.containsKey(speaker) && !beat.id().equals(TOLD.get(p.getUUID()))) {
            TOLD.put(p.getUUID(), beat.id());
            here.get(speaker).call(true);
            p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story.comes", Story.name(speaker)).withStyle(ChatFormatting.GOLD));
            sound(p, speaker.equals("wick") ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0F, 1.0F);
        }
    }

    /** Everybody this player has met, who lives in their town now. */
    static Set<String> residents(Script script, ServerPlayer p) {
        Set<String> out = new LinkedHashSet<>();
        String at = state(p).beat;
        if (!at.isEmpty()) {
            for (Beat b : script.beats().subList(0, script.index(at))) {
                if (!b.when().equals("auto")) {
                    out.add(b.who());
                }
            }
        }
        return out;
    }

    /** Puts somebody on the ground between min and max blocks from there, or gives null if nobody could stand anywhere. */
    @Nullable
    static StoryPerson bring(ServerPlayer p, String who, BlockPos about, int min, int max) {
        ServerLevel level = p.serverLevel();
        BlockPos at = stand(level, about, min, max, p.getRandom());
        if (at == null) {
            return null;
        }
        StoryPerson q = Story.PERSON.get().create(level);
        q.be(who, p.getUUID());
        q.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getRandom().nextFloat() * 360.0F, 0.0F);
        PRESENT.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).put(who, q);
        level.addFreshEntity(q);
        return q;
    }

    @Nullable
    static BlockPos stand(ServerLevel level, BlockPos about, int min, int max, RandomSource random) {
        for (int i = 0; i < 48; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = min + random.nextDouble() * (max - min);
            BlockPos at = about.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
            if (!level.isLoaded(at)) {
                continue;
            }
            // the nearest floor, so that nobody turns up on a roof or in the cave below
            for (int n = 0; n < 17; n++) {
                BlockPos spot = at.above(n % 2 == 0 ? -n / 2 : (n + 1) / 2);
                if (level.getBlockState(spot.below()).is(BlockTags.LEAVES) == i > 31 && floor(level, spot.below()) && free(level, spot) && free(level, spot.above())
                        && (i > 39 || free(level, spot.above(2)))) {
                    return spot;
                }
            }
        }
        return null;
    }

    private static boolean floor(ServerLevel level, BlockPos at) {
        return Block.isFaceFull(level.getBlockState(at).getCollisionShape(level, at), Direction.UP);
    }

    private static boolean free(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getFluidState(at).isEmpty() && !level.getBlockState(at).is(Blocks.FIRE);
    }

    public static boolean knows(StoryPerson q) {
        Map<String, StoryPerson> here = q.listener() == null ? null : PRESENT.get(q.listener());
        return here != null && here.get(q.who()) == q;
    }

    // ------------------------------------------------------------------ talking

    public static void talk(ServerPlayer p, StoryPerson q) {
        if (!p.getUUID().equals(q.listener())) {
            p.displayClientMessage(Component.translatable("message.tensura_anotherworld.story.busy", q.getName()), true);
            return;
        }
        Script script = Story.script();
        StoryState s = state(p);
        Beat beat = beat(p);
        String who = q.who();
        boolean ready = ready(p, beat);
        if (ready && beat.who().equals(who)) {
            play(p, beat.id(), script.scenes().get(beat.id()));
            return;
        }
        if (beat != null && !ready && beat.hintWho().equals(who)) {
            if (!beat.hintScene().isEmpty()) {
                if (s.flags.contains(Siege.HORN)) {
                    say(p, who, Component.translatable("message.tensura_anotherworld.story.horn_waits").getString());
                } else {
                    play(p, beat.hintScene(), script.scenes().get(beat.hintScene()));
                }
                return;
            }
            if (beat.id().equals("tamsin_meets") && Vell.needsMap(p)) {
                Vell.giveMap(p);
            }
            say(p, who, beat.hint());
            return;
        }
        String voice = voice(script, s, who);
        List<String> lines = script.idle(voice, script.index(s.beat), s.flags);
        if (!lines.isEmpty()) {
            say(p, voice, lines.get(p.getRandom().nextInt(lines.size())));
        }
    }

    /** Wick isn't Wick between the night his name was taken and the morning it comes home. */
    static String voice(Script script, StoryState s, String who) {
        int at = script.index(s.beat);
        return who.equals("wick") && at > script.index("wick_lost") && at <= script.index("ending") ? "wick_lost" : who;
    }

    private static void say(ServerPlayer p, String who, String text) {
        JsonObject line = new JsonObject();
        line.addProperty("who", who);
        line.addProperty("text", text);
        JsonArray scene = new JsonArray();
        scene.add(line);
        play(p, "-", scene);
    }

    private static Map<String, String> names(ServerPlayer p) {
        NationRecord nation = NationData.get(p.server).byOwner(p.getUUID());
        return Map.of("player", p.getGameProfile().getName(), "nation",
                nation == null ? Component.translatable("message.tensura_anotherworld.story.nation").getString() : nation.name);
    }

    private static void play(ServerPlayer p, String id, JsonArray scene) {
        JsonArray lines = Script.tell(scene, state(p).flags, names(p));
        PLAYING.put(p.getUUID(), new Playing(id, lines, p.level().getGameTime()));
        PacketDistributor.sendToPlayer(p, new StoryPayloads.Scene(id, lines.toString(), false));
    }

    /** The player heard a scene out. */
    public static void told(ServerPlayer p, String id, List<Integer> picks) {
        Playing playing = PLAYING.get(p.getUUID());
        if (playing == null || !playing.id().equals(id)) {
            return;
        }
        List<String> chosen = Script.chosen(playing.lines(), picks);
        PLAYING.remove(p.getUUID());
        if (chosen == null) {
            return;
        }
        StoryState s = state(p);
        Beat beat = beat(p);
        boolean completes = ready(p, beat) && beat.id().equals(id);
        for (String c : chosen) {
            if (c.startsWith("flag ") && completes) {
                s.flags.add(c.substring(5));
            } else if (c.equals("do siege") && beat != null && beat.hintScene().equals(id)) {
                Siege.arm(p);
            }
        }
        if (completes) {
            complete(p, beat);
        }
    }

    static void complete(ServerPlayer p, Beat beat) {
        Script script = Story.script();
        StoryState s = state(p);
        int next = script.index(beat.id()) + 1;
        s.beat = next < script.beats().size() ? script.beats().get(next).id() : Script.END;
        s.wait = BREATH.getOrDefault(s.beat, 2);
        TOLD.remove(p.getUUID());
        Milestones.award(p, "story/" + beat.id());
        for (String gift : beat.give().isEmpty() ? new String[0] : beat.give().split(", ")) {
            if (gift.equals("vell_map")) {
                Vell.giveMap(p);
            } else {
                String[] g = gift.split(" ");
                give(p, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(g[0])), Integer.parseInt(g[1])));
            }
        }
        if (beat.id().equals("avarel_kneels")) {
            Duel.over(p);
        }
        Beat now = beat(p);
        if (beat.id().equals("ending")) {
            title(p, Component.translatable("message.tensura_anotherworld.story.the_end"),
                    Component.translatable("message.tensura_anotherworld.story.the_end." + (s.flags.contains("struck") ? "struck" : "named")));
            sound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F);
        } else if (now != null && (now.chapter() != beat.chapter() || beat.id().equals("voice"))) {
            title(p, Component.translatable("message.tensura_anotherworld.story.chapter", now.chapter()), Component.literal(now.chapterTitle()));
        }
        if (now != null && !now.goals().isEmpty()) {
            p.sendSystemMessage(Component.translatable("message.tensura_anotherworld.story.next", now.title()).withStyle(ChatFormatting.GOLD));
            p.sendSystemMessage(Component.literal(Script.fill(now.journal(), names(p))).withStyle(ChatFormatting.GRAY));
        }
        sendPage(p);
    }

    static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) {
            p.drop(stack, false);
        }
    }

    static void title(ServerPlayer p, Component title, Component under) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(15, 70, 25));
        p.connection.send(new ClientboundSetSubtitleTextPacket(under));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    static void sound(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
        p.playNotifySound(sound, SoundSource.NEUTRAL, volume, pitch);
    }

    // ------------------------------------------------------------------ the Story page

    public static void ask(ServerPlayer p, String what) {
        if (what.equals("left")) {
            PLAYING.remove(p.getUUID());
            return;
        }
        if (what.equals("call")) {
            call(p);
        } else if (what.startsWith("again ")) {
            Script script = Story.script();
            String id = what.substring(6);
            StoryState s = state(p);
            if (!s.beat.isEmpty() && script.scenes().containsKey(id) && script.beats().stream().anyMatch(b -> b.id().equals(id))
                    && script.index(id) < script.index(s.beat)) {
                PacketDistributor.sendToPlayer(p, new StoryPayloads.Scene(id, Script.tell(script.scenes().get(id), s.flags, names(p)).toString(), true));
            }
            return;
        }
        sendPage(p);
    }

    private static String caller(ServerPlayer p) {
        Beat beat = beat(p);
        if (beat == null || state(p).wait > 0) {
            return "";
        }
        if (ready(p, beat)) {
            return beat.when().equals("auto") ? "" : beat.who();
        }
        return beat.hintWho();
    }

    private static void call(ServerPlayer p) {
        String who = caller(p);
        if (who.isEmpty() || Siege.running(p) || Duel.running(p)) {
            return;
        }
        StoryPerson was = PRESENT.getOrDefault(p.getUUID(), Map.of()).get(who);
        if (was != null && !was.isRemoved()) {
            if (was.level() == p.level() && was.distanceToSqr(p) < 100.0) {
                return;
            }
            was.leave();
        }
        if (bring(p, who, p.blockPosition(), 2, 6) == null) {
            p.displayClientMessage(Component.translatable("message.tensura_anotherworld.story.no_room"), true);
        }
    }

    static void sendPage(ServerPlayer p) {
        Script script = Story.script();
        StoryState s = state(p);
        Beat beat = beat(p);
        Map<String, String> names = names(p);
        List<StoryPayloads.Past> past = new ArrayList<>();
        if (!s.beat.isEmpty()) {
            for (Beat b : script.beats().subList(0, script.index(s.beat))) {
                past.add(new StoryPayloads.Past(b.id(), b.title(), Script.fill(b.recap(), names)));
            }
        }
        String caller = caller(p);
        PacketDistributor.sendToPlayer(p, beat == null
                ? new StoryPayloads.Page("", "", "", List.of(), "", past)
                : new StoryPayloads.Page(beat.chapterTitle(), beat.title(), Script.fill(beat.journal(), names),
                        beat.goals().stream().map(g -> new StoryPayloads.Line(g.title(), g.met(s.held))).toList(), caller, past));
    }

    // ------------------------------------------------------------------ the register

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel() instanceof ServerLevel level && e.getEntity() instanceof ServerPlayer p && level.getBlockState(e.getPos()).is(Blocks.LECTERN)
                && Vell.inside(level, e.getPos())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Beat beat = beat(p);
            if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
                boolean carries = p.getInventory().contains(new ItemStack(Story.REGISTER.get()));
                if (beat != null && beat.id().equals("tamsin_meets") && !carries) {
                    give(p, new ItemStack(Story.REGISTER.get()));
                    sound(p, SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.8F);
                } else {
                    p.displayClientMessage(Component.translatable("message.tensura_anotherworld.story.stand"), true);
                }
            }
        }
    }

    static List<Hollow> hollows(ServerPlayer p, double range) {
        return p.serverLevel().getEntitiesOfClass(Hollow.class, p.getBoundingBox().inflate(range));
    }
}
