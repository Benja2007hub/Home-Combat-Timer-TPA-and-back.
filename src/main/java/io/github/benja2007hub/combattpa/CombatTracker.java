package io.github.benja2007hub.combattpa;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Remembers who is in combat. Leaving the server does not end combat early. */
public final class CombatTracker {
	private static final int TICKS_PER_SECOND = 20;
	private static final Map<UUID, Integer> TICKS_LEFT = new HashMap<>();

	private CombatTracker() {
	}

	static void onDamage(LivingEntity victim, DamageSource source) {
		Entity attacker = source.getEntity();
		if (attacker == victim || !(attacker instanceof LivingEntity)) {
			return;
		}

		boolean pvp = victim instanceof ServerPlayer && attacker instanceof ServerPlayer;
		if (!pvp && !CombatTpa.config().mobsCauseCombat) {
			return;
		}

		if (victim instanceof ServerPlayer player) {
			tag(player);
		}

		if (attacker instanceof ServerPlayer player) {
			tag(player);
		}
	}

	static void onLeave(ServerPlayer player) {
		if (!CombatTpa.config().dieOnCombatLogout || !isInCombat(player) || !player.isAlive() || player.isCreative() || player.isSpectator()) {
			return;
		}

		// Not kill(), because players can't be hurt while they are loading into another dimension.
		player.setHealth(0);
		player.die(player.damageSources().genericKill());
	}

	private static void tag(ServerPlayer player) {
		TICKS_LEFT.put(player.getUUID(), CombatTpa.config().combatSeconds * TICKS_PER_SECOND);
	}

	public static boolean isInCombat(ServerPlayer player) {
		return secondsLeft(player) > 0;
	}

	/** Whether the item a player wears in this slot has to stay on. An empty slot is never locked, so broken armor can be replaced. */
	public static boolean isLocked(Player player, EquipmentSlot slot) {
		return slot == EquipmentSlot.CHEST
			&& CombatTpa.config().lockChestplate
			&& player instanceof ServerPlayer serverPlayer
			&& isInCombat(serverPlayer)
			&& !player.isCreative()
			&& player.hasItemInSlot(slot);
	}

	public static int secondsLeft(ServerPlayer player) {
		return Math.ceilDiv(TICKS_LEFT.getOrDefault(player.getUUID(), 0), TICKS_PER_SECOND);
	}

	static void tick(MinecraftServer server) {
		Iterator<Map.Entry<UUID, Integer>> entries = TICKS_LEFT.entrySet().iterator();
		while (entries.hasNext()) {
			Map.Entry<UUID, Integer> entry = entries.next();
			int ticks = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());

			if (ticks <= 0) {
				entries.remove();
				if (player != null) {
					player.sendOverlayMessage(Component.literal("You are no longer in combat").withStyle(ChatFormatting.GREEN));
				}
				continue;
			}

			if (player != null && ticks % TICKS_PER_SECOND == 0) {
				player.sendOverlayMessage(Component.literal("In combat: " + secondsLeft(player) + "s").withStyle(ChatFormatting.RED));
			}
			entry.setValue(ticks - 1);
		}
	}

	static void clear(ServerPlayer player) {
		TICKS_LEFT.remove(player.getUUID());
	}

	static void clearAll() {
		TICKS_LEFT.clear();
	}
}
