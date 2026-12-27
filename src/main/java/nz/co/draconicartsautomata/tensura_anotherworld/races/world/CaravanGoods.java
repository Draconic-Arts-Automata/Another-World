package nz.co.draconicartsautomata.tensura_anotherworld.races.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import nz.co.draconicartsautomata.esicore.data.DataRegistry;
import nz.co.draconicartsautomata.tensura_anotherworld.races.Races;
import nz.co.draconicartsautomata.tensura_anotherworld.races.race.Affinity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * What caravans deal in ({@code data/<ns>/races/caravan_goods/*.json}: lists of offers, all put together), and what the
 * merchants of spirit villages do ({@code races/spirit_goods/}: {@code common.json}, and one named for each element).
 */
public record CaravanGoods(List<Deal> offers) {
    /** So many of an item. */
    public record Lot(ResourceLocation item, int count) {
        static final Codec<Lot> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Lot::item),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Lot::count)
        ).apply(i, Lot::new));

        Optional<ItemStack> stack() {
            return BuiltInRegistries.ITEM.getOptional(item).map(it -> new ItemStack(it, count));
        }
    }

    /** One offer: the price, the ware, and how often they can make the deal before the next settlement. */
    public record Deal(Lot price, Lot ware, int uses) {
        static final Codec<Deal> CODEC = RecordCodecBuilder.create(i -> i.group(
                Lot.CODEC.fieldOf("price").forGetter(Deal::price),
                Lot.CODEC.fieldOf("ware").forGetter(Deal::ware),
                Codec.intRange(1, 1000).optionalFieldOf("uses", 6).forGetter(Deal::uses)
        ).apply(i, Deal::new));
    }

    static final Codec<CaravanGoods> CODEC = RecordCodecBuilder.create(i -> i.group(
            Deal.CODEC.listOf().fieldOf("offers").forGetter(CaravanGoods::offers)
    ).apply(i, CaravanGoods::new));
    public static final DataRegistry<CaravanGoods> ALL = new DataRegistry<>(Races.MOD_ID, "races/caravan_goods", "caravan goods", CODEC);
    public static final DataRegistry<CaravanGoods> SPIRITS = new DataRegistry<>(Races.MOD_ID, "races/spirit_goods", "spirit goods", CODEC);

    /** A merchant spirit's wares: from what they all deal in, and what those of its element do. */
    public static MerchantOffers spirits(Affinity element, int kinds, Random random) {
        return load(SPIRITS.all().entrySet().stream().filter(e -> {
            String name = e.getKey().toString().replaceAll(".*[:/]", "");
            return name.equals("common") || name.equals(element.getSerializedName());
        }).map(Map.Entry::getValue).toList(), kinds, random);
    }

    /** A caravan's load of wares. */
    static MerchantOffers load(int kinds, Random random) {
        return load(ALL.all().values(), kinds, random);
    }

    /** {@code kinds} of the known deals. Deals in items this game doesn't have are left out. */
    private static MerchantOffers load(Collection<CaravanGoods> goods, int kinds, Random random) {
        List<Deal> deals = new ArrayList<>(goods.stream().flatMap(g -> g.offers().stream()).toList());
        Collections.shuffle(deals, random);
        MerchantOffers out = new MerchantOffers();
        for (Deal d : deals) {
            if (out.size() >= kinds) break;
            Optional<ItemStack> price = d.price().stack(), ware = d.ware().stack();
            if (price.isEmpty() || ware.isEmpty()) continue;
            out.add(new MerchantOffer(new ItemCost(price.get().getItem(), price.get().getCount()), ware.get(), d.uses(), 2, 0));
        }
        return out;
    }
}
