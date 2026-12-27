package io.github.benja2007hub.combattpa.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.benja2007hub.combattpa.CombatTracker;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ArmorSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Stops players from taking off their chestplate in the inventory while in combat. */
@Mixin(ArmorSlot.class)
public class ArmorSlotMixin {
	@Shadow
	@Final
	private LivingEntity owner;

	@Shadow
	@Final
	private EquipmentSlot slot;

	@ModifyReturnValue(method = "mayPickup", at = @At("RETURN"))
	private boolean combatTpa$lockChestplate(boolean mayPickup, Player player) {
		return mayPickup && !(this.owner == player && CombatTracker.isLocked(player, this.slot));
	}
}
