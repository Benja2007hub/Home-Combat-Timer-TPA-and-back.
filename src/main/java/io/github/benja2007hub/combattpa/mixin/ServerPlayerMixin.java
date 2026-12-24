package io.github.benja2007hub.combattpa.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.benja2007hub.combattpa.AfkTracker;
import io.github.benja2007hub.combattpa.BackLocations;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
	@Inject(
		method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;",
		at = @At("HEAD")
	)
	private void combatTpa$recordTeleport(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
		BackLocations.onTeleport((ServerPlayer) (Object) this);
	}

	@Inject(method = "teleportTo(DDD)V", at = @At("HEAD"))
	private void combatTpa$recordTeleport(double x, double y, double z, CallbackInfo ci) {
		BackLocations.onTeleport((ServerPlayer) (Object) this);
	}

	/** Spectating an entity moves the player to it. */
	@WrapMethod(method = "setCamera")
	private void combatTpa$ignoreSpectating(@Nullable Entity camera, Operation<Void> original) {
		BackLocations.beginNaturalTeleport();
		try {
			original.call(camera);
		} finally {
			BackLocations.endNaturalTeleport();
		}
	}

	@ModifyReturnValue(method = "getTabListDisplayName", at = @At("RETURN"))
	private @Nullable Component combatTpa$addAfkTag(@Nullable Component name) {
		return AfkTracker.tabListName((ServerPlayer) (Object) this, name);
	}
}
