package dev.processdetails.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.processdetails.worldsave.DaemonThreads;

/**
 * Keeps the daemon-thread uptime baseline ticking. Sampling on the client tick
 * (instead of only while the save screen renders) means a thread's uptime is
 * measured from shortly after it was spawned, not from when it was first
 * displayed, so the value stays meaningful across a session.
 */
@Mixin(MinecraftClient.class)
public class MinecraftTickMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void processdetails$sampleDaemonThreads(CallbackInfo ci) {
		DaemonThreads.sample();
	}
}
