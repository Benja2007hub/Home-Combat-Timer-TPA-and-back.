package io.github.benja2007hub.combattpa.test;

import io.github.benja2007hub.combattpa.WorldData;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** Stands in for a separate mod that adds /home, which moves the player 40 blocks up. */
public class OtherHomeMod implements ModInitializer {
	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
			Commands.literal("home").executes(command -> {
				ServerPlayer player = command.getSource().getPlayerOrException();
				player.teleportTo(player.level(), player.getX(), player.getY() + 40, player.getZ(), Set.of(), 0, 0, true);
				return 1;
			})
		));

		// The test world is kept between runs, so forget the spawn and locks of the last one.
		ServerLifecycleEvents.SERVER_STARTED.register(
			server -> server.getDataStorage().set(WorldData.TYPE, WorldData.TYPE.constructor().get())
		);
	}
}
