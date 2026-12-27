package io.github.benja2007hub.combattpa;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** /home, /sethome, /delhome and /homes. */
final class HomeCommands {
	private static final String NAME = "name";
	private static final String DEFAULT_NAME = "home";
	private static final int MAX_NAME_LENGTH = 32;

	/** Suggests the names of the player's own homes. */
	private static final SuggestionProvider<CommandSourceStack> OWN_HOMES = SuggestionProviders.serverOnly((server, context, builder) ->
		SuggestionContext.suggest(
			context.getSource().entity() instanceof ServerPlayer player ? homes(player).keySet() : List.of(), builder
		)
	);

	private HomeCommands() {
	}

	static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(literal("home")
			.executes(context -> home(context.getSource(), null))
			.then(argument(NAME, StringArgument.word()).suggests(OWN_HOMES)
				.executes(context -> home(context.getSource(), StringArgument.getString(context, NAME)))));
		dispatcher.register(literal("sethome")
			.executes(context -> setHome(context.getSource(), DEFAULT_NAME))
			.then(argument(NAME, StringArgument.word()).suggests(OWN_HOMES)
				.executes(context -> setHome(context.getSource(), StringArgument.getString(context, NAME)))));
		dispatcher.register(literal("delhome")
			.then(argument(NAME, StringArgument.word()).suggests(OWN_HOMES)
				.executes(context -> deleteHome(context.getSource(), StringArgument.getString(context, NAME)))));
		dispatcher.register(literal("homes").executes(context -> listHomes(context.getSource())));
	}

	private static Map<String, BackLocations.Location> homes(ServerPlayer player) {
		return WorldData.get(player.level().getServer()).homes(player.getUUID());
	}

	private static String normalize(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	/** @param name the home to go to, or null for the one called "home" or the only one there is */
	private static int home(CommandSourceStack source, @Nullable String name) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		if (!ModCommands.canTeleport(source, player)) {
			return 0;
		}

		Map<String, BackLocations.Location> homes = homes(player);
		if (homes.isEmpty()) {
			return ModCommands.fail(source, "You have no homes yet. Set one with /sethome <name>.");
		}

		String key = name != null ? normalize(name) : homes.size() == 1 ? homes.keySet().iterator().next() : DEFAULT_NAME;
		BackLocations.Location home = homes.get(key);
		if (home == null) {
			return ModCommands.fail(source, (name == null ? "Which home?" : "You have no home called " + key + ".") + " Your homes: " + String.join(", ", homes.keySet()));
		}

		ServerLevel level = source.getServer().getLevel(home.dimension());
		if (level == null) {
			return ModCommands.fail(source, "The dimension of that home no longer exists.");
		}

		ModCommands.teleport(player, level, home);
		return ModCommands.succeed(source, Component.literal("Teleported to " + key + "."));
	}

	private static int setHome(CommandSourceStack source, String name) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		String key = normalize(name);
		if (key.length() > MAX_NAME_LENGTH) {
			return ModCommands.fail(source, "That name is too long.");
		}

		Map<String, BackLocations.Location> homes = homes(player);
		int max = CombatTpa.config().maxHomes;
		if (!homes.containsKey(key) && homes.size() >= max) {
			return ModCommands.fail(source, "You can only have " + max + " homes. Remove one with /delhome or move one by using its name: " + String.join(", ", homes.keySet()));
		}

		WorldData.get(source.getServer()).setHome(player.getUUID(), key, BackLocations.Location.of(player));
		return ModCommands.succeed(source, Component.literal("Home " + key + " set. (" + homes(player).size() + "/" + max + ")"));
	}

	private static int deleteHome(CommandSourceStack source, String name) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		String key = normalize(name);
		if (!WorldData.get(source.getServer()).deleteHome(player.getUUID(), key)) {
			return ModCommands.fail(source, "You have no home called " + key + ".");
		}
		return ModCommands.succeed(source, Component.literal("Home " + key + " deleted."));
	}

	private static int listHomes(CommandSourceStack source) throws CommandSyntaxException {
		Map<String, BackLocations.Location> homes = homes(source.getPlayerOrException());
		if (homes.isEmpty()) {
			return ModCommands.fail(source, "You have no homes yet. Set one with /sethome <name>.");
		}
		return ModCommands.succeed(source, Component.literal(
			"Your homes (" + homes.size() + "/" + CombatTpa.config().maxHomes + "): " + String.join(", ", homes.keySet())
		));
	}
}
