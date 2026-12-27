package io.github.benja2007hub.combattpa;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/** Everything set with commands that is saved with the world: the spawn, locked portals and players' homes. */
public final class WorldData extends SavedData {
	private static final Codec<BackLocations.Location> LOCATION_CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(BackLocations.Location::dimension),
		Vec3.CODEC.fieldOf("position").forGetter(BackLocations.Location::position),
		Codec.FLOAT.fieldOf("y_rot").forGetter(BackLocations.Location::yRot),
		Codec.FLOAT.fieldOf("x_rot").forGetter(BackLocations.Location::xRot)
	).apply(instance, BackLocations.Location::new));

	private static final Codec<WorldData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		LOCATION_CODEC.optionalFieldOf("spawn").forGetter(WorldData::spawn),
		LockablePortal.CODEC.listOf().optionalFieldOf("locked_portals", List.of()).forGetter(data -> List.copyOf(data.lockedPortals)),
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, LOCATION_CODEC))
			.optionalFieldOf("homes", Map.of()).forGetter(data -> data.homes)
	).apply(instance, WorldData::new));

	/** Mods can't add their own data fix type. The one for command storage leaves unknown data alone. */
	public static final SavedDataType<WorldData> TYPE = new SavedDataType<>(
		Identifier.fromNamespaceAndPath("combat-tpa", "world"),
		() -> new WorldData(Optional.empty(), List.of(), Map.of()),
		CODEC,
		DataFixTypes.SAVED_DATA_COMMAND_STORAGE
	);

	private Optional<BackLocations.Location> spawn;
	private final Set<LockablePortal> lockedPortals = EnumSet.noneOf(LockablePortal.class);
	private final Map<UUID, Map<String, BackLocations.Location>> homes = new HashMap<>();

	private WorldData(
		Optional<BackLocations.Location> spawn, List<LockablePortal> lockedPortals, Map<UUID, Map<String, BackLocations.Location>> homes
	) {
		this.spawn = spawn;
		this.lockedPortals.addAll(lockedPortals);
		homes.forEach((player, playerHomes) -> this.homes.put(player, new TreeMap<>(playerHomes)));
	}

	public static WorldData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public Optional<BackLocations.Location> spawn() {
		return this.spawn;
	}

	void setSpawn(BackLocations.Location spawn) {
		this.spawn = Optional.of(spawn);
		this.setDirty();
	}

	public boolean isLocked(LockablePortal portal) {
		return this.lockedPortals.contains(portal);
	}

	/** A player's homes by name, in alphabetical order. */
	public Map<String, BackLocations.Location> homes(UUID player) {
		return Collections.unmodifiableMap(this.homes.getOrDefault(player, Map.of()));
	}

	void setHome(UUID player, String name, BackLocations.Location home) {
		this.homes.computeIfAbsent(player, id -> new TreeMap<>()).put(name, home);
		this.setDirty();
	}

	/** @return whether there was a home with that name */
	boolean deleteHome(UUID player, String name) {
		Map<String, BackLocations.Location> playerHomes = this.homes.get(player);
		if (playerHomes == null || playerHomes.remove(name) == null) {
			return false;
		}
		if (playerHomes.isEmpty()) {
			this.homes.remove(player);
		}
		this.setDirty();
		return true;
	}

	/** @return whether this changed anything */
	boolean setLocked(LockablePortal portal, boolean locked) {
		boolean changed = locked ? this.lockedPortals.add(portal) : this.lockedPortals.remove(portal);
		if (changed) {
			this.setDirty();
		}
		return changed;
	}
}
