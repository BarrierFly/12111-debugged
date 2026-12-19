package people.fly.client.viafabricaoutodebug.mixin;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug;

/**
 * Captures the result of ViaFabric's {@code ProtocolUtils.isSupported(server, client)} check while a
 * version decision is being made on the current thread.
 */
@Mixin(targets = "com.viaversion.fabric.common.util.ProtocolUtils")
public abstract class ProtocolUtilsMixin {
	@Inject(
			method = "isSupported(Lcom/viaversion/viaversion/api/protocol/version/ProtocolVersion;Lcom/viaversion/viaversion/api/protocol/version/ProtocolVersion;)Z",
			at = @At("RETURN"),
			require = 0)
	private static void debugged$afterIsSupported(ProtocolVersion server, ProtocolVersion client,
			CallbackInfoReturnable<Boolean> cir) {
		ViaFabricAutoDebug.onIsSupported(server, client, Boolean.TRUE.equals(cir.getReturnValue()));
	}
}
