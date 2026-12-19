package com.fireworkmonitor.mixins;

import com.fireworkmonitor.FireworkUseContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.FireworkRocketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Position;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Refines the source marker when the firework rocket item API runs.
 *
 * <p>On the server, {@code use}/{@code useOnBlock} push a {@code PLAYER} marker only when no fresh
 * marker is present. Two cases:</p>
 * <ul>
 *   <li>A use packet is in flight (pushed by {@code ServerPlayNetworkHandlerMixin}):
 *       the fresh NETWORK marker is kept — a real click and a client-mod click are
 *       indistinguishable on the server side.</li>
 *   <li>No packet in flight: the resulting PLAYER marker means some server-side code called the
 *       item API directly (typically another mod) — vanilla never does this for firework rockets.</li>
 * </ul>
 *
 * <p>On the client the marker is pushed unconditionally and consumed by the client-side
 * {@code FireworkRocketEntity} constructor capture, so client prediction is classified too.</p>
 */
@Mixin(FireworkRocketItem.class)
public abstract class FireworkRocketItemMixin
{
	private static final String USE_TARGET =
			"use(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;";
	private static final String USE_ON_TARGET =
			"useOnBlock(Lnet/minecraft/item/ItemUsageContext;)Lnet/minecraft/util/ActionResult;";
	private static final String CREATE_ENTITY_TARGET =
			"createEntity(Lnet/minecraft/world/World;Lnet/minecraft/util/math/Position;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/math/Direction;)Lnet/minecraft/entity/projectile/ProjectileEntity;";

	@Inject(method = USE_TARGET, at = @At("HEAD"))
	private void fum$onUse(World level, PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir)
	{
		if (level instanceof ServerWorld serverLevel)
		{
			FireworkUseContext.pushIfAbsent(FireworkUseContext.Source.PLAYER, player, player, null, hand,
					FireworkUseContext.currentTick(serverLevel));
		}
		else
		{
			FireworkUseContext.push(FireworkUseContext.Source.PLAYER, player, player, null, hand, -1);
		}
	}

	@Inject(method = USE_TARGET, at = @At("RETURN"))
	private void fum$afterUse(World level, PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir)
	{
		if (level instanceof ServerWorld serverLevel)
		{
			FireworkUseContext.clearIf(FireworkUseContext.Source.PLAYER, FireworkUseContext.currentTick(serverLevel));
		}
	}

	@Inject(method = USE_ON_TARGET, at = @At("HEAD"))
	private void fum$onUseOn(ItemUsageContext context, CallbackInfoReturnable<ActionResult> cir)
	{
		World level = context.getWorld();
		if (level instanceof ServerWorld serverLevel)
		{
			FireworkUseContext.pushIfAbsent(FireworkUseContext.Source.PLAYER, context.getPlayer(), null,
					context.getBlockPos(), context.getHand(), FireworkUseContext.currentTick(serverLevel));
		}
		else
		{
			FireworkUseContext.push(FireworkUseContext.Source.PLAYER, context.getPlayer(), null,
					context.getBlockPos(), context.getHand(), -1);
		}
	}

	@Inject(method = USE_ON_TARGET, at = @At("RETURN"))
	private void fum$afterUseOn(ItemUsageContext context, CallbackInfoReturnable<ActionResult> cir)
	{
		World level = context.getWorld();
		if (level instanceof ServerWorld serverLevel)
		{
			FireworkUseContext.clearIf(FireworkUseContext.Source.PLAYER, FireworkUseContext.currentTick(serverLevel));
		}
	}

	@Inject(method = CREATE_ENTITY_TARGET, at = @At("HEAD"))
	private void fum$onAsProjectile(World level, Position pos, ItemStack stack, Direction direction, CallbackInfoReturnable<ProjectileEntity> cir)
	{
		FireworkUseContext.push(FireworkUseContext.Source.DISPENSER, null, null, BlockPos.ofFloored(pos), null, -1);
	}

	@Inject(method = CREATE_ENTITY_TARGET, at = @At("RETURN"))
	private void fum$afterAsProjectile(World level, Position pos, ItemStack stack, Direction direction, CallbackInfoReturnable<ProjectileEntity> cir)
	{
		FireworkUseContext.clear();
	}
}
