package io.github.benja2007hub.combattpa.mixin;

import io.github.benja2007hub.combattpa.CombatTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stops players from swapping their chestplate by right-clicking, e.g. for an elytra, while in combat. */
@Mixin(Equippable.class)
public class EquippableMixin {
	@Shadow
	@Final
	private EquipmentSlot slot;

	@Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"), cancellable = true)
	private void combatTpa$lockChestplate(ItemStack inHand, Player player, CallbackInfoReturnable<InteractionResult> cir) {
		if (player instanceof ServerPlayer serverPlayer && CombatTracker.isLocked(player, this.slot)) {
			serverPlayer.sendOverlayMessage(Component.literal("Your chestplate is locked in combat").withStyle(ChatFormatting.RED));
			// The client doesn't know about the lock and already shows the swap, so correct it.
			serverPlayer.containerMenu.sendAllDataToRemote();
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
