package dev.processdetails.mixin;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceReload;
import net.minecraft.resource.SimpleResourceReload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.processdetails.reload.PrepareOrderTracker;

/**
 * Captures the reloader registration order once per reload, at the dispatch
 * funnel. {@code SimpleResourceReload.start} is the single entry point every
 * vanilla reload passes through on the thread that starts the reload: the
 * production simple path runs inline and the profiled debug path is what it
 * forwards to.
 *
 * <p>The handler must mirror the target's full parameter list and return type,
 * and {@code start} returns {@link ResourceReload} — hence
 * {@link CallbackInfoReturnable}. Injecting into the instance
 * {@code start} overload instead is not an option: its extra parameters include
 * the protected nested {@code Factory}, which cannot be named outside the
 * target class.</p>
 */
@Mixin(SimpleResourceReload.class)
public abstract class ReloadDispatchMixin {
	@Inject(
			method = "start(Lnet/minecraft/resource/ResourceManager;Ljava/util/List;Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;Ljava/util/concurrent/CompletableFuture;Z)Lnet/minecraft/resource/ResourceReload;",
			at = @At("HEAD")
	)
	private static void processdetails$onDispatchReloaders(ResourceManager resourceManager, List<?> listeners, Executor prepareExecutor, Executor applyExecutor, CompletableFuture<?> waitingFor, boolean profiled, CallbackInfoReturnable<ResourceReload> cir) {
		PrepareOrderTracker.captureOrder(listeners);
	}
}
