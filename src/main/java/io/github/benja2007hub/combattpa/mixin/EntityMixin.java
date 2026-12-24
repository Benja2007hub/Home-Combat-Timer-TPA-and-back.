package io.github.benja2007hub.combattpa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.benja2007hub.combattpa.BackLocations;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;

/** Keeps /back from recording portals and getting off a vehicle. */
@Mixin(Entity.class)
public class EntityMixin {
	@WrapMethod(method = "teleportToPortalDestination")
	private void combatTpa$ignorePortal(ServerLevel level, TeleportTransition transition, Operation<Void> original) {
		BackLocations.beginNaturalTeleport();
		try {
			original.call(level, transition);
		} finally {
			BackLocations.endNaturalTeleport();
		}
	}

	@WrapMethod(method = "dismountTo")
	private void combatTpa$ignoreDismount(double x, double y, double z, Operation<Void> original) {
		BackLocations.beginNaturalTeleport();
		try {
			original.call(x, y, z);
		} finally {
			BackLocations.endNaturalTeleport();
		}
	}
}
