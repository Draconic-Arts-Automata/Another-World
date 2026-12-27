package nz.co.draconicartsautomata.tensura_anotherworld.skills.ability;

import io.github.manasmods.tensura.enchantment.EngravingHelper;
import io.github.manasmods.tensura.handler.GearHandler;
import io.github.manasmods.tensura.registry.item.misc.TensuraDataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Multiple Weapons, Lord of Martial Creation: god-grade equipment materialised in any form the user wants, to use or
 * lend - a limited number at once, and all of it gone when the user dies. Built on Tensura's own god grade: the form is
 * Tensura's hihi'irokane gear, given its existence at 1,000,000 EP (God) and the engravings it would have earned on
 * the way. The server keeps which pieces are live; a piece that isn't (its maker died, dismissed it, or made too many)
 * vanishes the next time it is looked at - in an inventory, in a hand or on the ground.
 */
public final class Manifest {
    /** Tensura's god grade (its gear existence data: God from 1,000,000 EP). */
    public static final double GOD_EP = 1_000_000;
    private static final String TAG = "SkillsManifest";
    /** Every hihi'irokane form Tensura makes. */
    static final List<String> FORMS = List.of("sword", "long_sword", "short_sword", "great_sword", "katana", "kodachi", "tachi", "odachi",
            "spear", "scythe", "sickle", "axe", "pickaxe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots");

    private Manifest() {
    }

    /** The live pieces, by maker (oldest first). */
    static final class Live extends SavedData {
        final Map<UUID, List<UUID>> byOwner = new HashMap<>();

        static Live of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Live::new, Live::load, null), "skills_manifested");
        }

        static Live load(CompoundTag tag, HolderLookup.Provider registries) {
            Live live = new Live();
            for (String owner : tag.getAllKeys()) {
                List<UUID> ids = new ArrayList<>();
                for (Tag t : tag.getList(owner, Tag.TAG_INT_ARRAY)) ids.add(NbtUtils.loadUUID(t));
                live.byOwner.put(UUID.fromString(owner), ids);
            }
            return live;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            byOwner.forEach((owner, ids) -> {
                ListTag list = new ListTag();
                for (UUID id : ids) list.add(NbtUtils.createUUID(id));
                tag.put(owner.toString(), list);
            });
            return tag;
        }

        boolean alive(UUID owner, UUID id) {
            return byOwner.getOrDefault(owner, List.of()).contains(id);
        }
    }

    /**
     * Materialise: the chosen form at god grade into the user's hand (or inventory). Sneak to choose the form. At the
     * limit ({@code max} pieces) the oldest piece is unmade.
     */
    public static Ability materialise(double magicules, int cooldown, int max) {
        return new Strikes.Simple("materialise", magicules, cooldown, use -> {
            LivingEntity u = use.user();
            CompoundTag tag = use.instance().getOrCreateTag();
            int chosen = Math.floorMod(tag.getInt("Form"), FORMS.size());
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tensura", "hihiirokane_" + FORMS.get(chosen)));
            if (u.isShiftKeyDown()) {
                chosen = (chosen + 1) % FORMS.size();
                tag.putInt("Form", chosen);
                use.instance().markDirty();
                use.tell("tensura_anotherworld.manifest.form", BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tensura", "hihiirokane_" + FORMS.get(chosen))).getDescription());
                return false;
            }
            ItemStack stack = make(use.level(), u, item);
            Live live = Live.of(use.level().getServer());
            List<UUID> mine = live.byOwner.computeIfAbsent(u.getUUID(), k -> new ArrayList<>());
            mine.add(id(stack));
            while (mine.size() > max) mine.remove(0);
            live.setDirty();
            if (!(u instanceof Player player) || !player.getInventory().add(stack)) {
                if (u.getMainHandItem().isEmpty()) u.setItemSlot(EquipmentSlot.MAINHAND, stack);
                else u.spawnAtLocation(stack);
            }
            use.level().sendParticles(ParticleTypes.END_ROD, u.getX(), u.getY() + 1, u.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
            use.cast();
            return true;
        });
    }

    /** Dismiss: every piece the user made is unmade. */
    public static Ability dismiss() {
        return new Strikes.Simple("dismiss", 0, 20, use -> {
            Live live = Live.of(use.level().getServer());
            if (live.byOwner.remove(use.user().getUUID()) == null) return false;
            live.setDirty();
            sweep(use.user());
            use.cast();
            return true;
        });
    }

    /** Tensura hihi'irokane gear at god grade, marked as the user's piece. */
    static ItemStack make(ServerLevel level, LivingEntity user, Item item) {
        ItemStack stack = new ItemStack(item);
        GearHandler.initiateGearExistence(level, stack);
        stack.set(TensuraDataComponents.EP.get(), GOD_EP);
        stack.set(TensuraDataComponents.EP_DURABILITY.get(), GOD_EP);
        // the engravings of each grade passed on the way up: Unique, Legend, God
        for (int i = 0; i < 3; i++) EngravingHelper.grantRandomEngraving(user, stack, GOD_EP);
        CompoundTag mark = new CompoundTag();
        mark.putUUID("Owner", user.getUUID());
        mark.putUUID("Id", UUID.randomUUID());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.put(TAG, mark));
        return stack;
    }

    static UUID id(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(TAG).getUUID("Id");
    }

    /** Whether the stack is a materialised piece that is no longer live. */
    static boolean unmade(MinecraftServer server, ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(TAG)) return false;
        CompoundTag mark = data.copyTag().getCompound(TAG);
        return !Live.of(server).alive(mark.getUUID("Owner"), mark.getUUID("Id"));
    }

    /** Removes unmade pieces from a creature's inventory and equipment. */
    static void sweep(LivingEntity e) {
        MinecraftServer server = e.level().getServer();
        if (server == null) return;
        if (e instanceof Player player) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (unmade(server, player.getInventory().getItem(i))) player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        } else {
            for (EquipmentSlot slot : EquipmentSlot.values()) if (unmade(server, e.getItemBySlot(slot))) e.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    // --- where pieces are looked at -----------------------------------------------------------------------------------

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide && event.getEntity().tickCount % 20 == 0) sweep(event.getEntity());
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide || event.getEntity().tickCount % 40 != 0) return;
        if (event.getEntity() instanceof ItemEntity item && item.level().getServer() != null && unmade(item.level().getServer(), item.getItem())) {
            item.discard();
        } else if (event.getEntity() instanceof LivingEntity living && !(living instanceof Player)) {
            sweep(living);
        }
    }

    /** The maker dies: everything they made is gone. */
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide || dead.level().getServer() == null) return;
        Live live = Live.of(dead.level().getServer());
        if (live.byOwner.remove(dead.getUUID()) != null) {
            live.setDirty();
            sweep(dead);
        }
    }

    /** For the status command / tests: how many pieces of {@code owner} are live. */
    public static int live(MinecraftServer server, UUID owner) {
        return Live.of(server).byOwner.getOrDefault(owner, List.of()).size();
    }

}
