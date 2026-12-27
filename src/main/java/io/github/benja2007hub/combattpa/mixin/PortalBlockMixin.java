package io.github.benja2007hub.combattpa.mixin;

import io.github.benja2007hub.combattpa.LockablePortal;
import io.github.benja2007hub.combattpa.WorldData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes locked portals do nothing. This covers all entities, because boats and ender pearls can take players along. */
@Mixin({NetherPortalBlock.class, EndPortalBlock.class})
public class PortalBlockMixin {
	@Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
	private void combatTpa$stopAtLockedPortal(
		BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise, CallbackInfo ci
	) {
		LockablePortal portal = (Object) this instanceof EndPortalBlock ? LockablePortal.END : LockablePortal.NETHER;
		if (level instanceof ServerLevel serverLevel && WorldData.get(serverLevel.getServer()).isLocked(portal)) {
			// This runs every tick inside the portal, so don't send the message every time.
			if (entity instanceof ServerPlayer player && player.tickCount % 5 == 0) {
				player.sendOverlayMessage(Component.literal(portal.displayName() + " are locked").withStyle(ChatFormatting.RED));
			}
			ci.cancel();
		}
	}
}
