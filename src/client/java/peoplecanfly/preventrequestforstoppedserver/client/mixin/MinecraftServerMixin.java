package peoplecanfly.preventrequestforstoppedserver.client.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import peoplecanfly.preventrequestforstoppedserver.client.ServerRequestGuard;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@Inject(method = "stop(Z)V", at = @At("HEAD"))
	private void prss$onStopRequested(boolean waitForShutdown, CallbackInfo ci) {
		ServerRequestGuard.onStopRequested((MinecraftServer) (Object) this);
	}

	@Inject(method = "shutdown()V", at = @At("HEAD"))
	private void prss$onShutdownStarted(CallbackInfo ci) {
		ServerRequestGuard.onStopRequested((MinecraftServer) (Object) this);
	}

	@Inject(method = "shutdown()V", at = @At("TAIL"))
	private void prss$onShutdownFinished(CallbackInfo ci) {
		ServerRequestGuard.onShutdownFinished((MinecraftServer) (Object) this);
	}

	@Inject(method = "executeSync(Ljava/lang/Runnable;)V", at = @At("HEAD"), cancellable = true)
	private void prss$blockExecuteSync(Runnable task, CallbackInfo ci) {
		if (ServerRequestGuard.blockTask((MinecraftServer) (Object) this, "executeSync()", task)) {
			ci.cancel();
		}
	}
}
