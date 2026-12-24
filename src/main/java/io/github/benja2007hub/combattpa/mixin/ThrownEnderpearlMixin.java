package io.github.benja2007hub.combattpa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.benja2007hub.combattpa.BackLocations;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;

/** Keeps /back from recording ender pearls. */
@Mixin(ThrownEnderpearl.class)
public class ThrownEnderpearlMixin {
	@WrapMethod(method = "onHit")
	private void combatTpa$ignorePearl(HitResult hitResult, Operation<Void> original) {
		BackLocations.beginNaturalTeleport();
		try {
			original.call(hitResult);
		} finally {
			BackLocations.endNaturalTeleport();
		}
	}
}
