package io.github.benja2007hub.combattpa;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

public final class ModCommands {
	private static final String PLAYER = "player";

	private ModCommands() {
	}

	static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(literal("tpa").then(argument(PLAYER, EntityArgument.player())
			.executes(context -> request(context.getSource(), EntityArgument.getPlayer(context, PLAYER), false))));
		dispatcher.register(literal("tpahere").then(argument(PLAYER, EntityArgument.player())
			.executes(context -> request(context.getSource(), EntityArgument.getPlayer(context, PLAYER), true))));
		dispatcher.register(literal("tpaccept")
			.executes(context -> accept(context.getSource(), null))
			.then(argument(PLAYER, EntityArgument.player())
				.executes(context -> accept(context.getSource(), EntityArgument.getPlayer(context, PLAYER)))));
		dispatcher.register(literal("tpdeny")
			.executes(context -> deny(context.getSource(), null))
			.then(argument(PLAYER, EntityArgument.player())
				.executes(context -> deny(context.getSource(), EntityArgument.getPlayer(context, PLAYER)))));
		dispatcher.register(literal("back").executes(context -> back(context.getSource())));
	}

	private static int request(CommandSourceStack source, ServerPlayer target, boolean here) throws CommandSyntaxException {
		ServerPlayer sender = source.getPlayerOrException();
		if (sender == target) {
			return fail(source, "You can't send a teleport request to yourself.");
		}
		if (CombatTracker.isInCombat(sender)) {
			return failInCombat(source, sender);
		}

		TeleportRequests.add(sender, target, here, source.getServer().getTickCount());

		String name = sender.getGameProfile().name();
		target.sendSystemMessage(Component.empty().withStyle(ChatFormatting.GOLD)
			.append(sender.getDisplayName())
			.append(here ? " wants you to teleport to them. " : " wants to teleport to you. ")
			.append(button("[Accept]", ChatFormatting.GREEN, "/tpaccept " + name))
			.append(" ")
			.append(button("[Deny]", ChatFormatting.RED, "/tpdeny " + name)));
		return succeed(source, Component.literal("Teleport request sent to ").append(target.getDisplayName()).append("."));
	}

	private static int accept(CommandSourceStack source, @Nullable ServerPlayer from) throws CommandSyntaxException {
		ServerPlayer target = source.getPlayerOrException();
		TeleportRequests.Request request = TeleportRequests.find(target, from, source.getServer().getTickCount());
		if (request == null) {
			return fail(source, "You have no open teleport request.");
		}

		// Requests are dropped when either player leaves, so the sender is online.
		ServerPlayer sender = source.getServer().getPlayerList().getPlayer(request.sender());
		if (sender == null) {
			return fail(source, "That player is no longer online.");
		}
		// The request stays open in these cases, so it can be accepted once the fight is over.
		if (CombatTracker.isInCombat(target)) {
			return failInCombat(source, target);
		}
		if (CombatTracker.isInCombat(sender)) {
			sender.sendSystemMessage(Component.literal("Your teleport request can't be accepted while you're in combat.").withStyle(ChatFormatting.RED));
			return fail(source, "That player is in combat right now.");
		}
		if (!sender.isAlive() || !target.isAlive()) {
			return fail(source, "You can't teleport while one of you is dead.");
		}

		TeleportRequests.remove(request);
		ServerPlayer traveller = request.here() ? target : sender;
		ServerPlayer destination = request.here() ? sender : target;
		teleport(traveller, destination.level(), new BackLocations.Location(
			destination.level().dimension(), destination.position(), destination.getYRot(), destination.getXRot()
		));

		sender.sendSystemMessage(Component.empty().withStyle(ChatFormatting.GREEN)
			.append(target.getDisplayName()).append(" accepted your teleport request."));
		return succeed(source, Component.literal("Teleport request accepted."));
	}

	private static int deny(CommandSourceStack source, @Nullable ServerPlayer from) throws CommandSyntaxException {
		ServerPlayer target = source.getPlayerOrException();
		TeleportRequests.Request request = TeleportRequests.find(target, from, source.getServer().getTickCount());
		if (request == null) {
			return fail(source, "You have no open teleport request.");
		}

		TeleportRequests.remove(request);
		ServerPlayer sender = source.getServer().getPlayerList().getPlayer(request.sender());
		if (sender != null) {
			sender.sendSystemMessage(Component.empty().withStyle(ChatFormatting.RED)
				.append(target.getDisplayName()).append(" denied your teleport request."));
		}
		return succeed(source, Component.literal("Teleport request denied."));
	}

	private static int back(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		if (CombatTracker.isInCombat(player)) {
			return failInCombat(source, player);
		}
		if (!player.isAlive()) {
			return fail(source, "You can't teleport while you're dead.");
		}

		BackLocations.Location location = BackLocations.get(player);
		ServerLevel level = location == null ? null : source.getServer().getLevel(location.dimension());
		if (level == null) {
			return fail(source, "There is nowhere to go back to.");
		}
		if (location.position().y < level.getMinY()) {
			return fail(source, "Your last location is in the void.");
		}

		// This records the current position, so using /back again returns here.
		teleport(player, level, location);
		return succeed(source, Component.literal("Teleported to your last location."));
	}

	private static void teleport(ServerPlayer player, ServerLevel level, BackLocations.Location to) {
		player.teleportTo(level, to.position().x, to.position().y, to.position().z, Set.of(), to.yRot(), to.xRot(), true);
		player.resetFallDistance();
	}

	private static MutableComponent button(String text, ChatFormatting color, String command) {
		return Component.literal(text).withStyle(style -> style
			.withColor(color)
			.withClickEvent(new ClickEvent.RunCommand(command))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(command))));
	}

	private static int succeed(CommandSourceStack source, MutableComponent message) {
		source.sendSuccess(() -> message.withStyle(ChatFormatting.GREEN), false);
		return 1;
	}

	private static int fail(CommandSourceStack source, String message) {
		source.sendFailure(Component.literal(message));
		return 0;
	}

	private static int failInCombat(CommandSourceStack source, ServerPlayer player) {
		source.sendFailure(combatMessage(player));
		return 0;
	}

	public static Component combatMessage(ServerPlayer player) {
		return Component.literal("You can't do that in combat! Wait " + CombatTracker.secondsLeft(player) + "s.");
	}
}
