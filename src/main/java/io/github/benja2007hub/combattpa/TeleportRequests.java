package io.github.benja2007hub.combattpa;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Open /tpa and /tpahere requests, oldest first. */
final class TeleportRequests {
	private static final List<Request> REQUESTS = new ArrayList<>();

	private TeleportRequests() {
	}

	/** @param here true for /tpahere, where the target comes to the sender */
	record Request(UUID sender, UUID target, boolean here, int expiresAtTick) {
	}

	static void add(ServerPlayer sender, ServerPlayer target, boolean here, int now) {
		REQUESTS.removeIf(request -> request.sender.equals(sender.getUUID()) && request.target.equals(target.getUUID()));
		REQUESTS.add(new Request(sender.getUUID(), target.getUUID(), here, now + CombatTpa.config().requestTimeoutSeconds * 20));
	}

	/** Finds the newest open request to a player, optionally only from one sender. */
	static @Nullable Request find(ServerPlayer target, @Nullable ServerPlayer sender, int now) {
		REQUESTS.removeIf(request -> request.expiresAtTick <= now);
		for (Request request : REQUESTS.reversed()) {
			if (request.target.equals(target.getUUID()) && (sender == null || request.sender.equals(sender.getUUID()))) {
				return request;
			}
		}
		return null;
	}

	static void remove(Request request) {
		REQUESTS.remove(request);
	}

	static void removeAll(UUID player) {
		REQUESTS.removeIf(request -> request.sender.equals(player) || request.target.equals(player));
	}

	static void clearAll() {
		REQUESTS.clear();
	}
}
