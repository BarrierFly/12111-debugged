package peoplecanfly.preventrequestforstoppedserver.client.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import peoplecanfly.preventrequestforstoppedserver.client.ServerRequestGuard;

@Mixin(IntegratedServer.class)
public abstract class IntegratedServerMixin {
	@Inject(method = "stop(Z)V", at = @At("HEAD"), cancellable = true)
	private void prss$blockRepeatedStop(boolean waitForShutdown, CallbackInfo ci) {
		if (ServerRequestGuard.blockStop((MinecraftServer) (Object) this, waitForShutdown)) {
			ci.cancel();
		}
	}
}
