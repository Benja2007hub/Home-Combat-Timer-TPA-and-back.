package io.github.benja2007hub.combattpa.test;

import io.github.benja2007hub.combattpa.CombatTpa;
import io.github.benja2007hub.combattpa.WorldData;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** Stands in for a separate mod that adds /warp, which moves the player 40 blocks up. */
public class OtherWarpMod implements ModInitializer {
	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
			Commands.literal("warp").executes(command -> {
				ServerPlayer player = command.getSource().getPlayerOrException();
				player.teleportTo(player.level(), player.getX(), player.getY() + 40, player.getZ(), Set.of(), 0, 0, true);
				return 1;
			})
		));

		CombatTpa.config().blockedCommands = List.of("home", "warp");

		// The test world is kept between runs, so forget the spawn, locks and homes of the last one.
		ServerLifecycleEvents.SERVER_STARTED.register(
			server -> server.getDataStorage().set(WorldData.TYPE, WorldData.TYPE.constructor().get())
		);
	}
}
