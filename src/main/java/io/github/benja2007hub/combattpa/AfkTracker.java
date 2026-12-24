package io.github.benja2007hub.combattpa;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.scores.PlayerTeam;
import org.jspecify.annotations.Nullable;

/** Works out who is AFK and tags them in the tab list. */
public final class AfkTracker {
	private static final int TICKS_PER_MINUTE = 20 * 60;
	private static final Map<UUID, Activity> ACTIVITY = new HashMap<>();

	private AfkTracker() {
	}

	private static final class Activity {
		private long lastActionTime;
		private float yRot;
		private float xRot;
		private int idleTicks;
		private boolean afk;
	}

	static void tick(MinecraftServer server) {
		int afkTicks = CombatTpa.config().afkMinutes * TICKS_PER_MINUTE;
		if (afkTicks <= 0) {
			return;
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Activity activity = ACTIVITY.computeIfAbsent(player.getUUID(), id -> new Activity());
			activity.idleTicks = wasActive(player, activity) ? 0 : activity.idleTicks + 1;

			boolean afk = activity.idleTicks >= afkTicks;
			if (afk != activity.afk) {
				activity.afk = afk;
				server.getPlayerList().broadcastAll(
					new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME, player)
				);
			}
		}
	}

	/** Being pushed around, e.g. by water in an AFK pool, does not count as activity. */
	private static boolean wasActive(ServerPlayer player, Activity last) {
		boolean active = player.getLastActionTime() != last.lastActionTime
			|| player.getYRot() != last.yRot
			|| player.getXRot() != last.xRot
			|| isHoldingMovementKey(player.getLastClientInput());
		last.lastActionTime = player.getLastActionTime();
		last.yRot = player.getYRot();
		last.xRot = player.getXRot();
		return active;
	}

	/** Clients only report key changes, so someone walking straight ahead sends no new actions. */
	private static boolean isHoldingMovementKey(Input input) {
		return input.forward() || input.backward() || input.left() || input.right() || input.jump();
	}

	public static boolean isAfk(ServerPlayer player) {
		Activity activity = ACTIVITY.get(player.getUUID());
		return activity != null && activity.afk;
	}

	/** @param name the tab list name set by another mod, or null for the normal name */
	public static @Nullable Component tabListName(ServerPlayer player, @Nullable Component name) {
		if (!isAfk(player)) {
			return name;
		}

		Component base = name != null ? name : PlayerTeam.formatNameForTeam(player.getTeam(), player.getName());
		return Component.empty().append(base).append(Component.literal(" [AFK]").withStyle(ChatFormatting.GRAY));
	}

	static void remove(UUID player) {
		ACTIVITY.remove(player);
	}

	static void clearAll() {
		ACTIVITY.clear();
	}
}
