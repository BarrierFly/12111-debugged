package people.fly.client.viafabricaoutodebug.mixin;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * Hooks the return of {@code ProtocolAutoDetector.detectVersion(InetSocketAddress)} (which is also
 * what {@code FabricVersionProvider.detectVersion} delegates to) to observe the returned future.
 *
 * <p>When a version decision is active on the current thread, a {@code whenComplete} callback is
 * attached so the final success value or failure cause is recorded even if the future completes
 * after the provider already called {@code getNow(null)}. Calls from ViaFabric's own connection
 * pre-detection ({@code MixinConnection}) have no active decision context and are ignored.</p>
 */
@Mixin(targets = "com.viaversion.fabric.mc12111.service.ProtocolAutoDetector")
public abstract class ProtocolAutoDetectorMixin {
	@Inject(
			method = "detectVersion(Ljava/net/InetSocketAddress;)Ljava/util/concurrent/CompletableFuture;",
			at = @At("RETURN"),
			require = 0)
	private static void debugged$afterDetectVersion(InetSocketAddress address,
			CallbackInfoReturnable<CompletableFuture<ProtocolVersion>> cir) {
		ViaFabricAutoDebug.onDetectVersionReturned(address, cir.getReturnValue());
	}
}
