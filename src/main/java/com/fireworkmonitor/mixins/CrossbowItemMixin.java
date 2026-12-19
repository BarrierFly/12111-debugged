package com.fireworkmonitor.mixins;

import com.fireworkmonitor.FireworkUseContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A crossbow firing a firework rocket is considered a normal use.
 */
@Mixin(CrossbowItem.class)
public abstract class CrossbowItemMixin
{
	private static final String TARGET =
			"createArrowEntity(Lnet/minecraft/world/World;Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;Z)Lnet/minecraft/entity/projectile/ProjectileEntity;";

	@Inject(method = TARGET, at = @At("HEAD"))
	private void fum$onCreateProjectile(World level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit, CallbackInfoReturnable<ProjectileEntity> cir)
	{
		PlayerEntity player = shooter instanceof PlayerEntity p ? p : null;
		FireworkUseContext.push(FireworkUseContext.Source.CROSSBOW, player, shooter, null, null,
				level instanceof ServerWorld serverLevel ? FireworkUseContext.currentTick(serverLevel) : -1);
	}

	@Inject(method = TARGET, at = @At("RETURN"))
	private void fum$afterCreateProjectile(World level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit, CallbackInfoReturnable<ProjectileEntity> cir)
	{
		FireworkUseContext.clear();
	}
}
