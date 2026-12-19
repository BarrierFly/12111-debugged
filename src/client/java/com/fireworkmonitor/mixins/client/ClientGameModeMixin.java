package com.fireworkmonitor.mixins.client;

import com.fireworkmonitor.client.ClientUseObserver;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side observer on {@code ClientPlayerInteractionManager.interactItem/interactBlock}.
 *
 * <p>When the local player uses a firework rocket item, the client call stack is classified:
 * physical input (mouse right button / use key) is silent, anything else is a programmatic use by
 * some client code and is reported locally with the initiating frame. This is the only layer that
 * can tell a real click apart from a client mod clicking for the player — on the server both look
 * identical (see HANDOVER.md).</p>
 *
 * <p>The mixin is registered in the {@code client} section of the mixin config, which dedicated
 * servers skip entirely — {@code ClientPlayerInteractionManager} never loads there.</p>
 */
@Mixin(value = ClientPlayerInteractionManager.class, remap = true)
public abstract class ClientGameModeMixin
{
	private static final String INTERACT_ITEM_TARGET =
			"interactItem(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;";
	private static final String INTERACT_BLOCK_TARGET =
			"interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;";

	@Inject(method = INTERACT_ITEM_TARGET, at = @At("HEAD"))
	private void fum$onUseItem(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir)
	{
		ClientUseObserver.observe(player, hand);
	}

	@Inject(method = INTERACT_BLOCK_TARGET, at = @At("HEAD"))
	private void fum$onUseItemOn(ClientPlayerEntity player, Hand hand, BlockHitResult hitResult, CallbackInfoReturnable<ActionResult> cir)
	{
		ClientUseObserver.observe(player, hand);
	}
}
