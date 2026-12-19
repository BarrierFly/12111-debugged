package com.fireworkmonitor.mixins.client;

import com.fireworkmonitor.client.ClientUseObserver;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Increments a client frame counter on every {@code MinecraftClient.tick}. The counter stamps each
 * detected client-side use (see {@link ClientUseObserver}) so it can be correlated with future
 * server-side events; the physical-input classification itself is purely stack-based and does not
 * need it.
 */
@Mixin(MinecraftClient.class)
public abstract class ClientMinecraftTickMixin
{
	@Inject(method = "tick", at = @At("HEAD"))
	private void fum$onTick(CallbackInfo ci)
	{
		ClientUseObserver.clientTick();
	}
}
