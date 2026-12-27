package nz.co.draconicartsautomata.tensura_anotherworld.people.world;

import nz.co.draconicartsautomata.nations.people.PeopleConfig;
import nz.co.draconicartsautomata.nations.people.core.Bond;
import nz.co.draconicartsautomata.nations.people.core.Genes;
import nz.co.draconicartsautomata.nations.people.data.PeopleCodecs;
import nz.co.draconicartsautomata.nations.people.world.FamilyRegister;
import nz.co.draconicartsautomata.nations.people.world.Lives;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The people a hamlet's houses are built with. Worldgen only places them, marked with their household (worldgen runs
 * off the server thread, where the family register can't be touched); the first of a household to tick makes the whole
 * household someone at once: a couple, married, and their children - born to them, with their looks.
 */
public final class Hamlets {
    private static final String TAG = "PeopleHamlet";

    private Hamlets() {
    }

    /** Marks a person placed by a hamlet: their race, their household, whether they're one of its children, the house's trade. */
    public static void mark(PersonEntity p, String race, String household, boolean child, String profession) {
        CompoundTag t = new CompoundTag();
        t.putString("race", race);
        t.putString("household", household);
        t.putBoolean("child", child);
        t.putString("profession", profession);
        p.getPersistentData().put(TAG, t);
    }

    /** If {@code p} was placed by a hamlet, its household becomes a family. False if it wasn't. */
    public static boolean settle(ServerLevel level, PersonEntity p) {
        if (!p.getPersistentData().contains(TAG)) return false;
        CompoundTag tag = p.getPersistentData().getCompound(TAG);
        String household = tag.getString("household"), race = tag.getString("race"), trade = tag.getString("profession");
        List<PersonEntity> members = level.getEntitiesOfClass(PersonEntity.class, p.getBoundingBox().inflate(32), o -> !o.hasIdentity()
                && household.equals(o.getPersistentData().getCompound(TAG).getString("household")));
        members.sort(Comparator.comparing(o -> o.getPersistentData().getCompound(TAG).getBoolean("child")));   // the couple first
        PersonEntity mother = null, father = null;
        double adultAt = PeopleConfig.ADULT_AT.get();
        for (PersonEntity m : members) {
            boolean child = m.getPersistentData().getCompound(TAG).getBoolean("child");
            m.getPersistentData().remove(TAG);
            if (!child && (mother == null || father == null)) {
                PeopleCodecs.Sex sex = mother == null && father == null ? Lives.anySex() : mother == null ? PeopleCodecs.Sex.FEMALE : PeopleCodecs.Sex.MALE;
                double age = adultAt + 4 + Lives.rng().nextInt(40);
                Optional<String> profession = mother == null && father == null && !trade.isEmpty() ? Optional.of(trade) : Optional.empty();   // the first adult
                if (!Lives.identify(level, m, race, sex, age, null, null, null, profession, 1 + Lives.rng().nextInt(3))) return true;
                if (sex == PeopleCodecs.Sex.FEMALE) mother = m;
                else father = m;
                if (mother != null && father != null) {
                    Lives.marry(level, father, mother);
                    fond(father, mother, Bond.PROPOSE_AT + Lives.rng().nextInt(15));
                }
            } else if (mother != null || father != null) {                    // a child of the couple (or of the one parent there is)
                PersonEntity parent = mother != null ? mother : father;
                Genes other = father != null && mother != null ? father.identity().genes() : Genes.random(parent.race().orElseThrow(), Lives.rng());
                Genes genes = Genes.child(parent.identity().genes(), other, parent.race().orElseThrow(), Lives.rng());
                double age = 1 + Lives.rng().nextDouble() * (adultAt - 2);
                Lives.identify(level, m, race, Lives.anySex(), age, mother, father, genes, Optional.empty(), 1);
                FamilyRegister.of(level.getServer()).birth(m.getUUID(), m.identity().fullName(), race,
                        Optional.ofNullable(mother).map(PersonEntity::getUUID), Optional.ofNullable(father).map(PersonEntity::getUUID));
                if (mother != null) fond(m, mother, 50 + Lives.rng().nextInt(30));
                if (father != null) fond(m, father, 50 + Lives.rng().nextInt(30));
            } else {
                Lives.identify(level, m, race, Lives.anySex(), adultAt + 2 + Lives.rng().nextInt(30), null, null, null, Optional.empty(), 1);
            }
        }
        return true;
    }

    /** Two people who feel {@code affinity} for each other. */
    private static void fond(PersonEntity a, PersonEntity b, int affinity) {
        a.relations().setAffinity(b.getUUID(), affinity);
        b.relations().setAffinity(a.getUUID(), affinity);
    }
}
