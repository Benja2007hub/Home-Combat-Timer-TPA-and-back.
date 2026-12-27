package io.github.benja2007hub.combattpa.test;

import com.mojang.authlib.GameProfile;
import io.github.benja2007hub.combattpa.AfkTracker;
import io.github.benja2007hub.combattpa.CombatTpa;
import io.github.benja2007hub.combattpa.CombatTracker;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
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
		run(a, "home");
		run(a, "back");
		Vec3 start = a.position();
		Vec3 startB = b.position();
		Vec3 startC = c.position();

		run(c, "tpa " + name(a));
		run(a, "tpahere " + name(c));
		hit(a, b, 1);
		test.assertTrue(CombatTracker.isInCombat(a) && CombatTracker.isInCombat(b), "both fighters are in combat");
		test.assertTrue(!CombatTracker.isInCombat(c), "bystander is not");

		run(a, "home");
		assertAt(test, a, start, "/home in combat");
		run(a, "/home");
		assertAt(test, a, start, "/home with slash in combat");
		run(a, "back");
		assertAt(test, a, start, "/back in combat");
		run(b, "home");
		assertAt(test, b, startB, "attacker's /home");
		run(a, "tpaccept");
		assertAt(test, c, startC, "accepting in combat");
		run(c, "tpaccept");
		assertAt(test, c, startC, "accepting someone who is in combat");
		run(b, "tpa " + name(c));
		run(c, "tpaccept " + name(b));
		assertAt(test, b, startB, "/tpa in combat");
		run(c, "home");
		assertAt(test, c, startC.add(0, 40, 0), "bystander's /home");

		test.runAfterDelay(280, () -> test.assertTrue(CombatTracker.isInCombat(a), "still in combat after 14s"));
		test.runAfterDelay(305, () -> {
			test.assertTrue(!CombatTracker.isInCombat(a), "combat is over after 15s");
			run(a, "home");
			assertAt(test, a, start.add(0, 40, 0), "/home after combat");
			run(a, "back");
			assertAt(test, a, start, "/back after /home from another mod");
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

	@GameTest
	public void backIgnoresChorusFruit(GameTestHelper test) {
		ServerPlayer a = join(test);
		Vec3 start = a.position();
		run(a, "home");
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
