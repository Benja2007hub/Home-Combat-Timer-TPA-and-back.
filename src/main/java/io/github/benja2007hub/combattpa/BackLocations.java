package io.github.benja2007hub.combattpa;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Remembers where each player last died or was teleported from. */
public final class BackLocations {
	private static final Map<UUID, Location> LOCATIONS = new HashMap<>();
	/** Above zero while the game itself moves a player, e.g. with an ender pearl or through a portal. */
	private static final ThreadLocal<Integer> NATURAL_TELEPORTS = ThreadLocal.withInitial(() -> 0);

	private BackLocations() {
	}

	public record Location(ResourceKey<Level> dimension, Vec3 position, float yRot, float xRot) {
		static Location of(ServerPlayer player) {
			return new Location(player.level().dimension(), player.position(), player.getYRot(), player.getXRot());
		}
	}

	public static void record(ServerPlayer player) {
		LOCATIONS.put(player.getUUID(), Location.of(player));
	}

	/** Called right before any teleport. Pearls, chorus fruit, portals and the like are not worth going back to. */
	public static void onTeleport(ServerPlayer player) {
		if (NATURAL_TELEPORTS.get() == 0 && player.isAlive()) {
			record(player);
		}
	}

	public static void beginNaturalTeleport() {
		NATURAL_TELEPORTS.set(NATURAL_TELEPORTS.get() + 1);
	}

	public static void endNaturalTeleport() {
		NATURAL_TELEPORTS.set(NATURAL_TELEPORTS.get() - 1);
	}

	public static @Nullable Location get(ServerPlayer player) {
		return LOCATIONS.get(player.getUUID());
	}

	static void clearAll() {
		LOCATIONS.clear();
	}
}
