package io.github.benja2007hub.combattpa;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Settings stored in {@code config/combat-tpa.json}. */
public class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** How long a player stays in combat after the last hit. */
	public int combatSeconds = 15;
	/** Whether fighting mobs counts as combat too, not only fighting players. */
	public boolean mobsCauseCombat = false;
	/** Whether players die when they leave the server in combat. */
	public boolean dieOnCombatLogout = true;
	/** Whether worn chestplates, including elytra, can't be taken off or swapped in combat. */
	public boolean lockChestplate = true;
	/** Commands from other mods that can't be used in combat, without the slash. */
	public List<String> blockedCommands = List.of("home");
	/** How many homes each player can set. */
	public int maxHomes = 3;
	/** How long a /tpa or /tpahere request can be accepted. */
	public int requestTimeoutSeconds = 60;
	/** Minutes without activity before a player is shown as AFK. 0 turns this off. */
	public int afkMinutes = 5;

	public static Config load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("combat-tpa.json");
		Config config = new Config();

		if (Files.exists(path)) {
			try {
				Config loaded = GSON.fromJson(Files.readString(path), Config.class);
				if (loaded != null) {
					config = loaded;
				}
			} catch (IOException | JsonParseException e) {
				// Leave the broken file alone so its owner can fix it.
				CombatTpa.LOGGER.error("Could not read {}, using the default settings", path, e);
				return config;
			}
		}

		if (config.blockedCommands == null) {
			config.blockedCommands = List.of();
		}

		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(config));
		} catch (IOException e) {
			CombatTpa.LOGGER.error("Could not write {}", path, e);
		}

		return config;
	}

	/** Whether a command line, with or without its slash, runs one of {@link #blockedCommands}. */
	public boolean isBlockedInCombat(String commandLine) {
		String name = stripSlash(commandLine).split(" ", 2)[0];
		return this.blockedCommands.stream().anyMatch(blocked -> blocked != null && stripSlash(blocked).equals(name));
	}

	private static String stripSlash(String command) {
		return command.startsWith("/") ? command.substring(1) : command;
	}
}
