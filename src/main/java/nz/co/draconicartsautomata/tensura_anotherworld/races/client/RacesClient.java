package nz.co.draconicartsautomata.tensura_anotherworld.races.client;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.BodyEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.CaravanKobold;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.ElementalLord;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.InsectSoldier;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.Labyrinth;
import nz.co.draconicartsautomata.tensura_anotherworld.nation.labyrinth.Ramiris;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.SpiritMerchant;
import nz.co.draconicartsautomata.tensura_anotherworld.races.entity.WildFolk;
import nz.co.draconicartsautomata.tensura_anotherworld.races.network.RacesPayloads;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import nz.co.draconicartsautomata.tensura_anotherworld.races.registry.RacesEntities;
import nz.co.draconicartsautomata.tensura_anotherworld.races.world.Variants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import org.joml.Vector3f;

/** Client side of Races: our creatures' sculpted bodies and renderers, the elemental glow on players, regional looks. */
public final class RacesClient {
    /** The elementals' bodies, one an element ({@code geometry/elemental_<element>.json}). */
    private static final List<String> ELEMENTALS = Arrays.stream(Affinity.values()).map(a -> "elemental_" + a.getSerializedName()).toList();

    private static final DustParticleOptions ELITE = new DustParticleOptions(new Vector3f(0.75F, 0.85F, 1.0F), 0.8F),
            CHAMPION = new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.25F), 1.0F);

    /** Bodies that hang in the air on beating wings. */
    private static final Set<String> FLYING = Set.of("pixie", "fairy_noble", "fairy_queen");

    /** What Tensura's transformations turn into: whatever is worn is under it. */
    private static final Set<String> UNCLAD = Set.of("beast_wolf", "beast_tiger", "beast_bear", "beast_rabbit", "dragon_mode", "ogre_berserker", "mad_ogre");

    public RacesClient(IEventBus modBus) {
        modBus.addListener(RacesClient::renderers);
        modBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer)
                    renderer.addLayer(new ElementalAuraLayer(renderer, skin == PlayerSkin.Model.SLIM));
            }
        });
        NeoForge.EVENT_BUS.addListener(RegionalLook::onRender);
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent event) -> {
            if (!event.getLevel().isClientSide()) return;
            RacesPayloads.SHOWN.remove(event.getEntity().getId());
            RacesPayloads.RANKS.remove(event.getEntity().getId());
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            RacesPayloads.SHOWN.clear();
            RacesPayloads.RANKS.clear();
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> shimmer());
    }

    /** An elite is known by a silver shimmer about it, a champion by a golden one. */
    private static void shimmer() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || Minecraft.getInstance().isPaused() || level.getGameTime() % 6 != 0) return;
        RacesPayloads.RANKS.forEach((id, rank) -> {
            Entity e = level.getEntity(id);
            if (e == null || !e.isAlive() || e.isInvisible()) return;
            boolean champion = rank >= Variants.Rank.CHAMPION.ordinal();
            for (int i = 0; i < (champion ? 2 : 1); i++)
                level.addParticle(champion ? CHAMPION : ELITE, e.getRandomX(0.7), e.getRandomY(), e.getRandomZ(0.7), 0, 0.02, 0);
        });
    }

    /** An elemental's renderer: the body of its element; only a lord wears the crown. */
    private static <T extends ElementalEntity> CreatureRenderer<T> elemental(EntityRendererProvider.Context ctx, boolean lord) {
        return new CreatureRenderer<>(ctx, ELEMENTALS, e -> "elemental_" + e.affinity().getSerializedName(), true, lord ? 2.0F : 1.0F, 0.0F,
                model -> model.part("crown").visible = lord);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.<ElementalEntity>registerEntityRenderer(RacesEntities.ELEMENTAL.get(), ctx -> elemental(ctx, false));
        event.<ElementalLord>registerEntityRenderer(RacesEntities.ELEMENTAL_LORD.get(), ctx -> elemental(ctx, true));
        RacesEntities.DRAGONS.forEach((kind, type) -> event.registerEntityRenderer(type.get(), ctx -> new DragonRenderer(ctx, "true_dragon_" + kind.getSerializedName())));
        event.<SpiritMerchant>registerEntityRenderer(RacesEntities.SPIRIT_MERCHANT.get(), ctx -> new CreatureRenderer<>(ctx, ELEMENTALS,
                e -> "elemental_" + e.affinity().getSerializedName(), true, 1.0F, 0.0F, model -> model.part("crown").visible = false));
        event.<Ramiris>registerEntityRenderer(Labyrinth.RAMIRIS.get(), ctx -> CreatureRenderer.of(ctx, "ramiris", true, 0.85F, 0.2F));
        event.<InsectSoldier>registerEntityRenderer(RacesEntities.INSECT_SOLDIER.get(), ctx -> CreatureRenderer.of(ctx, "insect_soldier", false, 1.0F, 0.5F));
        event.<CaravanKobold>registerEntityRenderer(RacesEntities.CARAVAN_KOBOLD.get(), ctx -> new CreatureRenderer<>(ctx, List.of("kobold", "high_kobold"),
                k -> k.guard() ? "high_kobold" : "kobold", false, 1.0F, 0.4F, m -> {
                }));
        RacesEntities.WILD.forEach((name, type) -> event.<WildFolk>registerEntityRenderer(type.get(), ctx -> new CreatureRenderer<>(ctx,
                RacesEntities.WILD_KINDS.get(name).bodies(), WildFolk::body, RacesEntities.WILD_KINDS.get(name).flies(), 1.0F, 0.4F, m -> {
                })));
        RacesEntities.BODIES.forEach((name, type) -> event.<BodyEntity>registerEntityRenderer((EntityType<BodyEntity>) type.get(),
                ctx -> new CreatureRenderer<>(ctx, List.of(name), e -> name, FLYING.contains(name), 1.0F, 0.4F, !UNCLAD.contains(name), m -> {
                    if (name.equals("dragon_mode")) m.sweepWings();
                })));
    }
}
