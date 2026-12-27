package io.github.benja2007hub.combattpa;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CombatTpa implements ModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("combat-tpa");

	private static Config config = new Config();

	public static Config config() {
		return config;
	}

	@Override
	public void onInitialize() {
		config = Config.load();

		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
			ModCommands.register(dispatcher);
			HomeCommands.register(dispatcher);
		});

		ServerLivingEntityEvents.AFTER_DAMAGE.register(
			(entity, source, baseDamage, damageTaken, blocked) -> CombatTracker.onDamage(entity, source)
		);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) {
				BackLocations.record(player);
				CombatTracker.clear(player);
			}
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			CombatTracker.tick(server);
			AfkTracker.tick(server);
		});

		// Runs before the player is saved, so they come back to the death screen.
		ServerPlayerEvents.LEAVE.register(CombatTracker::onLeave);

		// Players also leave when the server stops, which must not kill anyone.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CombatTracker.clearAll());

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			TeleportRequests.removeAll(handler.player.getUUID());
			AfkTracker.remove(handler.player.getUUID());
		});

		// Single player can start several servers in one game session.
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BackLocations.clearAll();
			CombatTracker.clearAll();
			TeleportRequests.clearAll();
			AfkTracker.clearAll();
		});
	}
}
