package nz.co.draconicartsautomata.tensura_anotherworld.people.world;

import nz.co.draconicartsautomata.nations.people.PeopleConfig;
import nz.co.draconicartsautomata.nations.people.world.Lives;
import nz.co.draconicartsautomata.nations.people.world.PersonEntity;
import nz.co.draconicartsautomata.tensura_anotherworld.people.People;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * A person who is always of one people ({@code tensura_anotherworld:elf}, {@code beastfolk}, {@code ogre}), where the
 * framework's own person is of any that travels: what elven, beastfolk and ogre rival settlements and tavern guests are
 * made of. The type's name is the people's race ({@code people/race/<name>}) and its building style. Everything else -
 * talk, trade, marriage, children, work - is as for any person.
 */
public class RacePerson extends PersonEntity {
    public RacePerson(EntityType<? extends PersonEntity> type, Level level) {
        super(type, level);
    }

    /** Someone new of their people, grown up; false if they are someone already (or the race's data is gone). */
    public boolean settle(ServerLevel level) {
        if (hasIdentity()) return false;
        String race = People.id(BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath()).toString();
        return Lives.identify(level, this, race, Lives.anySex(), PeopleConfig.ADULT_AT.get() + 2 + Lives.rng().nextInt(30), null, null, null, Optional.empty(), 1);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        settle(level.getLevel());
        return super.finalizeSpawn(level, difficulty, reason, data);
    }
}
