package io.github.benja2007hub.combattpa.test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.suggestion.Suggestion;
import io.github.benja2007hub.combattpa.AfkTracker;
import io.github.benja2007hub.combattpa.CombatTpa;
import io.github.benja2007hub.combattpa.CombatTracker;
import io.github.benja2007hub.combattpa.LockablePortal;
import io.github.benja2007hub.combattpa.WorldData;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.ServerPlayerSuggestionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.phys.Vec3;

public class CombatTpaTests {
	private static int players;

	/** Joins a real survival player to the server, far away from every other one. */
	private static ServerPlayer join(GameTestHelper test) {
		int id = ++players;
		var server = test.getLevel().getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "Tester" + id), false);
		ServerPlayer player = new ServerPlayer(server, test.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		player.setNoGravity(true);
		player.snapTo(test.absoluteVec(new Vec3(1, 2, 1)).add(id * 5, 0, 0));
		return player;
	}

	private static void run(ServerPlayer player, String command) {
		player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
	}

	/** The game test server gives operators no permissions by default. */
	private static void makeOp(ServerPlayer player) {
		player.level().getServer().getPlayerList().op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
	}

	private static void hit(ServerPlayer victim, ServerPlayer attacker, float damage) {
		victim.hurtServer(victim.level(), victim.damageSources().playerAttack(attacker), damage);
	}

	private static void assertAt(GameTestHelper test, Entity entity, Vec3 expected, String what) {
		test.assertTrue(entity.position().distanceTo(expected) < 0.1, what + ": expected " + expected + " but was " + entity.position());
	}

	private static String name(ServerPlayer player) {
		return player.getGameProfile().name();
	}

	private static void finish(GameTestHelper test, ServerPlayer... joined) {
		for (ServerPlayer player : joined) {
			player.level().getServer().getPlayerList().remove(player);
		}
		test.succeed();
	}

	@GameTest
	public void tpaMovesSenderAndBackTogglesBetweenPlaces(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		Vec3 start = a.position();

		run(a, "tpa " + name(b));
		assertAt(test, a, start, "must wait for accept");
		run(b, "tpaccept " + name(a));
		assertAt(test, a, b.position(), "sender goes to target");

		run(a, "back");
		assertAt(test, a, start, "/back returns");
		run(a, "back");
		assertAt(test, a, b.position(), "/back again goes forward");
		run(b, "tpaccept");
		assertAt(test, a, b.position(), "a request works only once");
		finish(test, a, b);
	}

	@GameTest
	public void tpahereMovesTarget(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		Vec3 start = a.position();
		run(a, "tpahere " + name(b));
		run(b, "tpaccept");
		assertAt(test, a, start, "sender stays");
		assertAt(test, b, start, "target comes to sender");
		finish(test, a, b);
	}

	@GameTest
	public void denyClosesRequest(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		Vec3 start = a.position();
		run(a, "tpa " + name(b));
		run(b, "tpdeny");
		run(b, "tpaccept");
		assertAt(test, a, start, "denied request can't be accepted");
		finish(test, a, b);
	}

	@GameTest(maxTicks = 400)
	public void combatBlocksEverythingUntilItEnds(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		ServerPlayer c = join(test);
		run(a, "warp");
		run(a, "back");
		Vec3 start = a.position();
		Vec3 startB = b.position();
		Vec3 startC = c.position();

		run(c, "tpa " + name(a));
		run(a, "tpahere " + name(c));
		hit(a, b, 1);
		test.assertTrue(CombatTracker.isInCombat(a) && CombatTracker.isInCombat(b), "both fighters are in combat");
		test.assertTrue(!CombatTracker.isInCombat(c), "bystander is not");

		run(a, "warp");
		assertAt(test, a, start, "/warp in combat");
		run(a, "/warp");
		assertAt(test, a, start, "/warp with slash in combat");
		run(a, "back");
		assertAt(test, a, start, "/back in combat");
		run(b, "warp");
		assertAt(test, b, startB, "attacker's /warp");
		run(a, "tpaccept");
		assertAt(test, c, startC, "accepting in combat");
		run(c, "tpaccept");
		assertAt(test, c, startC, "accepting someone who is in combat");
		run(b, "tpa " + name(c));
		run(c, "tpaccept " + name(b));
		assertAt(test, b, startB, "/tpa in combat");
		run(c, "warp");
		assertAt(test, c, startC.add(0, 40, 0), "bystander's /warp");

		test.runAfterDelay(280, () -> test.assertTrue(CombatTracker.isInCombat(a), "still in combat after 14s"));
		test.runAfterDelay(305, () -> {
			test.assertTrue(!CombatTracker.isInCombat(a), "combat is over after 15s");
			run(a, "warp");
			assertAt(test, a, start.add(0, 40, 0), "/warp after combat");
			run(a, "back");
			assertAt(test, a, start, "/back after /warp from another mod");
			finish(test, a, b, c);
		});
	}

	@GameTest
	public void mobsDoNotCauseCombatByDefault(GameTestHelper test) {
		ServerPlayer a = join(test);
		var zombie = test.spawn(EntityTypes.ZOMBIE, 1, 2, 1);
		a.hurtServer(a.level(), a.damageSources().mobAttack(zombie), 1);
		test.assertTrue(a.getHealth() < a.getMaxHealth(), "the hit landed");
		test.assertTrue(!CombatTracker.isInCombat(a), "mob hit is not combat");
		finish(test, a);
	}

	@GameTest
	public void backReturnsToDeath(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		Vec3 death = a.position();
		hit(a, b, 1000);
		test.assertTrue(!a.isAlive(), "player died");
		run(a, "back");
		a.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
		ServerPlayer respawned = a.connection.player;
		test.assertTrue(respawned != a && respawned.isAlive(), "respawned");
		test.assertTrue(respawned.position().distanceTo(death) > 1, "respawned elsewhere");
		test.assertTrue(!CombatTracker.isInCombat(respawned), "dying ends combat");
		run(respawned, "back");
		assertAt(test, respawned, death, "/back after death");
		finish(test, respawned, b);
	}

	private static void disconnect(ServerPlayer player) {
		player.connection.onDisconnect(new DisconnectionDetails(Component.literal("Disconnected")));
	}

	/** Reads the player file, which is what decides whether they come back to the death screen. */
	private static boolean isSavedDead(ServerPlayer player) {
		var saved = player.level().getServer().getPlayerList().loadPlayerData(player.nameAndId()).orElseThrow();
		return saved.getFloatOr("Health", -1) == 0;
	}

	private static int droppedDiamonds(ServerPlayer player) {
		return player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3), item -> item.getItem().is(Items.DIAMOND)).size();
	}

	@GameTest
	public void disconnectingInCombatKills(GameTestHelper test) {
		ServerPlayer victim = join(test);
		ServerPlayer attacker = join(test);
		ServerPlayer bystander = join(test);
		for (ServerPlayer player : new ServerPlayer[] {victim, attacker, bystander}) {
			player.getInventory().add(new ItemStack(Items.DIAMOND));
			// Dropped items can only be found in loaded chunks.
			player.snapTo(test.absoluteVec(new Vec3(1, 2, 1)));
		}
		hit(victim, attacker, 1);

		disconnect(bystander);
		test.assertTrue(!isSavedDead(bystander), "leaving outside combat is safe");
		test.assertValueEqual(droppedDiamonds(bystander), 0, "bystander drops");

		disconnect(victim);
		test.assertTrue(isSavedDead(victim), "victim dies");
		test.assertValueEqual(droppedDiamonds(victim), 1, "victim drops");
		test.assertTrue(victim.getInventory().isEmpty(), "victim's inventory is empty, so nothing is duplicated");
		test.assertTrue(!CombatTracker.isInCombat(victim), "dying ends combat");

		test.assertTrue(!attacker.isDeadOrDying() && CombatTracker.isInCombat(attacker), "attacker is still fighting");
		disconnect(attacker);
		test.assertTrue(isSavedDead(attacker), "attacker dies too");
		test.succeed();
	}

	@GameTest
	public void disconnectingWhileLoadingStillKills(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		hit(a, b, 1);
		a.connection.markClientUnloadedAfterDeath();
		test.assertTrue(!a.connection.hasClientLoaded(), "player is on a loading screen");
		disconnect(a);
		test.assertTrue(isSavedDead(a), "loading screens don't protect");
		finish(test, b);
	}

	/** The chest armor slot in the player's own inventory screen. */
	private static final int CHEST_SLOT = 6;

	private static void assertWearing(GameTestHelper test, ServerPlayer player, Item item, String what) {
		test.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(item), what + ": wearing " + player.getItemBySlot(EquipmentSlot.CHEST));
	}

	/** Tries every way a player can change armor. The elytra is in the first hotbar slot, which is also the main hand. */
	private static void tryToRemoveChestplate(GameTestHelper test, ServerPlayer player, Item worn) {
		var menu = player.inventoryMenu;
		menu.clicked(CHEST_SLOT, 0, ContainerInput.PICKUP, player);
		test.assertTrue(menu.getCarried().isEmpty(), "nothing picked up");
		assertWearing(test, player, worn, "click");
		menu.clicked(CHEST_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		assertWearing(test, player, worn, "shift-click");
		menu.clicked(CHEST_SLOT, 0, ContainerInput.SWAP, player);
		assertWearing(test, player, worn, "number key");
		menu.clicked(CHEST_SLOT, 1, ContainerInput.THROW, player);
		assertWearing(test, player, worn, "drop key");
		useMainHand(player);
		assertWearing(test, player, worn, "right-click");
		test.assertTrue(player.getMainHandItem().is(Items.ELYTRA), "elytra is still in the hand");
	}

	private static void useMainHand(ServerPlayer player) {
		player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
	}

	@GameTest(maxTicks = 400)
	public void chestplateIsLockedInCombat(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		a.getInventory().setSelectedSlot(0);
		a.getInventory().setItem(0, new ItemStack(Items.ELYTRA));
		a.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		a.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));

		hit(a, b, 1);
		tryToRemoveChestplate(test, a, Items.DIAMOND_CHESTPLATE);
		a.inventoryMenu.clicked(CHEST_SLOT - 1, 0, ContainerInput.QUICK_MOVE, a);
		test.assertTrue(a.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "other armor isn't locked");

		b.getInventory().setSelectedSlot(0);
		b.getInventory().setItem(0, new ItemStack(Items.IRON_CHESTPLATE));
		useMainHand(b);
		assertWearing(test, b, Items.IRON_CHESTPLATE, "an empty slot can be filled in combat");
		b.getInventory().setItem(0, new ItemStack(Items.ELYTRA));
		tryToRemoveChestplate(test, b, Items.IRON_CHESTPLATE);

		test.runAfterDelay(305, () -> {
			useMainHand(a);
			assertWearing(test, a, Items.ELYTRA, "swapping works after combat");
			b.inventoryMenu.clicked(CHEST_SLOT, 0, ContainerInput.QUICK_MOVE, b);
			test.assertTrue(b.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "taking off works after combat");
			finish(test, a, b);
		});
	}

	@GameTest
	public void onlyOperatorsSetSpawnAndEveryoneUsesIt(GameTestHelper test) {
		ServerPlayer op = join(test);
		ServerPlayer player = join(test);
		ServerPlayer fighter = join(test);
		var server = test.getLevel().getServer();
		makeOp(op);
		Vec3 start = player.position();
		Vec3 spawn = op.position();

		run(player, "spawn");
		assertAt(test, player, start, "/spawn before it is set");
		run(player, "setspawn");
		test.assertTrue(WorldData.get(server).spawn().isEmpty(), "normal players can't set the spawn");

		op.setYRot(90);
		run(op, "setspawn");
		run(player, "spawn");
		assertAt(test, player, spawn, "/spawn");
		test.assertValueEqual(player.getYRot(), 90F, "direction");
		run(player, "back");
		assertAt(test, player, start, "/back after /spawn");

		run(player, "setspawn");
		run(player, "spawn");
		assertAt(test, player, spawn, "a normal player can't move the spawn");

		Vec3 fight = fighter.position();
		hit(fighter, player, 1);
		run(fighter, "spawn");
		assertAt(test, fighter, fight, "/spawn in combat");

		// Read it back from disk like a restarted server does.
		server.getDataStorage().saveAndJoin();
		try (var restarted = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), DataFixers.getDataFixer(), server.registryAccess())) {
			WorldData saved = restarted.get(WorldData.TYPE);
			test.assertTrue(saved != null, "spawn is saved");
			test.assertValueEqual(saved.spawn(), WorldData.get(server).spawn(), "saved spawn");
		}
		server.getPlayerList().deop(op.nameAndId());
		finish(test, op, player, fighter);
	}

	/** Puts a player into a portal block and reports whether the portal starts working on them. */
	private static boolean portalWorks(ServerPlayer player, Block portal) {
		player.portalProcess = null;
		player.seenCredits = true;
		portal.defaultBlockState().entityInside(player.level(), player.blockPosition(), player, InsideBlockEffectApplier.NOOP, true);
		return player.portalProcess != null;
	}

	@GameTest(maxTicks = 200)
	public void onlyOperatorsLockPortals(GameTestHelper test) {
		ServerPlayer op = join(test);
		ServerPlayer player = join(test);
		var server = test.getLevel().getServer();
		makeOp(op);

		test.assertTrue(portalWorks(player, Blocks.NETHER_PORTAL) && portalWorks(player, Blocks.END_PORTAL), "portals work by default");
		run(player, "lockportal end");
		test.assertTrue(portalWorks(player, Blocks.END_PORTAL), "normal players can't lock");

		run(op, "lockportal end");
		test.assertTrue(!portalWorks(player, Blocks.END_PORTAL), "end is locked");
		test.assertTrue(portalWorks(player, Blocks.NETHER_PORTAL), "nether is separate");
		run(op, "lockportal nether");
		test.assertTrue(!portalWorks(player, Blocks.NETHER_PORTAL), "nether is locked");
		run(player, "unlockportal end");
		run(player, "unlockportal nether");
		test.assertTrue(!portalWorks(player, Blocks.NETHER_PORTAL) && !portalWorks(player, Blocks.END_PORTAL), "normal players can't unlock");

		server.getDataStorage().saveAndJoin();
		try (var restarted = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), DataFixers.getDataFixer(), server.registryAccess())) {
			WorldData saved = restarted.get(WorldData.TYPE);
			test.assertTrue(saved.isLocked(LockablePortal.END) && saved.isLocked(LockablePortal.NETHER), "locks are saved");
		}

		run(op, "unlockportal nether");
		test.assertTrue(portalWorks(player, Blocks.NETHER_PORTAL), "nether is unlocked");

		// A real trip: the item only leaves once the end portal is unlocked.
		BlockPos portal = new BlockPos(1, 1, 1);
		test.setBlock(portal.below(), Blocks.STONE);
		test.setBlock(portal, Blocks.END_PORTAL);
		ItemEntity item = test.spawnItem(Items.STICK, 1.5F, 1.4F, 1.5F);
		// Keep it floating in the portal's thin active layer.
		item.setNoGravity(true);
		item.setDeltaMovement(Vec3.ZERO);
		test.runAfterDelay(40, () -> {
			test.assertTrue(!item.isRemoved(), "item stays while the portal is locked");
			run(op, "unlockportal end");
		});
		test.runAfterDelay(80, () -> {
			test.assertTrue(item.isRemoved(), "item goes to the End once unlocked");
			finish(test, op, player);
		});
	}

	private static List<String> suggestions(ServerPlayer player, String command) {
		var suggestions = player.level().getServer().getCommands().suggestionBox()
			.parse(command, new ServerPlayerSuggestionContext(player)).computeSuggestions().join();
		return suggestions.getList().stream().map(Suggestion::getText).toList();
	}

	@GameTest
	public void playersHaveThreeNamedHomes(GameTestHelper test) {
		ServerPlayer a = join(test);
		ServerPlayer b = join(test);
		var server = test.getLevel().getServer();
		Vec3 start = a.position();
		run(a, "home");
		assertAt(test, a, start, "/home without homes");

		Vec3 base = start.add(0, 10, 0);
		Vec3 farm = start.add(0, 20, 0);
		Vec3 mine = start.add(0, 30, 0);
		a.snapTo(base);
		run(a, "sethome Base");
		a.snapTo(start);
		run(a, "home");
		assertAt(test, a, base, "/home with a single home");
		run(a, "back");
		assertAt(test, a, start, "/back after /home");

		a.snapTo(farm);
		run(a, "sethome farm");
		a.snapTo(mine);
		run(a, "sethome");
		a.snapTo(start);
		run(a, "sethome fourth");
		test.assertValueEqual(WorldData.get(server).homes(a.getUUID()).keySet(), Set.of("base", "farm", "home"), "only three homes");
		run(a, "home fourth");
		assertAt(test, a, start, "unknown home");
		run(a, "home FARM");
		assertAt(test, a, farm, "/home by name");
		run(a, "home");
		assertAt(test, a, mine, "/home goes to the one called home");
		test.assertValueEqual(suggestions(a, "home "), List.of("base", "farm", "home"), "suggestions");
		test.assertValueEqual(suggestions(b, "home "), List.of(), "other players' suggestions");
		run(b, "home farm");
		test.assertTrue(b.position().distanceTo(farm) > 1, "homes belong to one player");

		a.snapTo(start);
		run(a, "sethome farm");
		run(a, "home base");
		run(a, "home farm");
		assertAt(test, a, start, "an existing home can be moved at the limit");
		run(a, "delhome base");
		run(a, "sethome fourth");
		test.assertValueEqual(WorldData.get(server).homes(a.getUUID()).keySet(), Set.of("farm", "fourth", "home"), "deleting makes room");

		CombatTpa.config().blockedCommands = List.of("warp");
		hit(a, b, 1);
		run(a, "home home");
		assertAt(test, a, start, "/home in combat, even if it isn't in the settings");
		CombatTpa.config().blockedCommands = List.of("home", "warp");

		server.getDataStorage().saveAndJoin();
		try (var restarted = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), DataFixers.getDataFixer(), server.registryAccess())) {
			test.assertValueEqual(restarted.get(WorldData.TYPE).homes(a.getUUID()), WorldData.get(server).homes(a.getUUID()), "saved homes");
		}
		finish(test, a, b);
	}

	@GameTest
	public void backIgnoresChorusFruit(GameTestHelper test) {
		ServerPlayer a = join(test);
		Vec3 start = a.position();
		run(a, "warp");
		Vec3 ground = test.absoluteVec(new Vec3(3.5, 2, 3.5));
		test.setBlock(3, 1, 3, Blocks.STONE);
		test.assertTrue(a.randomTeleport(ground.x, ground.y, ground.z, false, state -> false), "chorus teleport worked");
		run(a, "back");
		assertAt(test, a, start, "/back skips the chorus teleport");
		finish(test, a);
	}

	@GameTest(maxTicks = 1400)
	public void afkTagAppearsAndClears(GameTestHelper test) {
		CombatTpa.config().afkMinutes = 1;
		ServerPlayer a = join(test);
		test.runAfterDelay(1150, () -> test.assertTrue(a.getTabListDisplayName() == null, "no tag before a minute"));
		test.runAfterDelay(1210, () -> {
			test.assertTrue(AfkTracker.isAfk(a), "AFK after a minute");
			test.assertValueEqual(a.getTabListDisplayName().getString(), name(a) + " [AFK]", "tab name");
			a.resetLastActionTime();
		});
		test.runAfterDelay(1213, () -> {
			test.assertTrue(a.getTabListDisplayName() == null, "tag clears on activity");
			finish(test, a);
		});
	}
}
