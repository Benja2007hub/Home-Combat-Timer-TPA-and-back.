package io.github.benja2007hub.combattpa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.benja2007hub.combattpa.BackLocations;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Keeps /back from recording chorus fruit. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@WrapMethod(method = "randomTeleport(DDDZLjava/util/function/Predicate;)Z")
	private boolean combatTpa$ignoreRandomTeleport(
		double x, double y, double z, boolean showParticles, Predicate<BlockState> isInvalidPosition, Operation<Boolean> original
	) {
		BackLocations.beginNaturalTeleport();
		try {
			return original.call(x, y, z, showParticles, isInvalidPosition);
		} finally {
			BackLocations.endNaturalTeleport();
		}
	}
}
