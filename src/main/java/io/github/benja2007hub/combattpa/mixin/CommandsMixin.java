package io.github.benja2007hub.combattpa.mixin;

import io.github.benja2007hub.combattpa.CombatTpa;
import io.github.benja2007hub.combattpa.CombatTracker;
import io.github.benja2007hub.combattpa.ModCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseBox;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Blocks other mods' commands, such as /home, while the player is in combat. */
@Mixin(Commands.class)
public class CommandsMixin {
	@Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
	private static void combatTpa$blockInCombat(CommandSourceStack source, ParseBox.Result command, String commandString, CallbackInfo ci) {
		if (source.getEntity() instanceof ServerPlayer player
			&& CombatTracker.isInCombat(player)
			&& CombatTpa.config().isBlockedInCombat(commandString)) {
			source.sendFailure(ModCommands.combatMessage(player));
			ci.cancel();
		}
	}
}
