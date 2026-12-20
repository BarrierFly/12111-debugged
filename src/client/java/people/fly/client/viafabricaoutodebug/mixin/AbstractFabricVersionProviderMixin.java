package people.fly.client.viafabricaoutodebug.mixin;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug;
import people.fly.client.viafabricautowait.ViaFabricAutoWait;

import java.net.SocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * Observes ViaFabric's client-side server version decision in
 * {@code com.viaversion.fabric.common.provider.AbstractFabricVersionProvider#getClosestServerProtocol}.
 *
 * <p>Hooks:</p>
 * <ul>
 *   <li>HEAD / RETURN of {@code getClosestServerProtocol} to open and finalize the decision context;</li>
 *   <li>{@code checkAddressBlocked(SocketAddress)} RETURN to capture whether the address is listed in
 *       {@code client-side-force-disable};</li>
 *   <li>the {@code CompletableFuture.getNow(Object)} call site to capture the exact auto-detection
 *       result (or exception) the provider saw when deciding. The same redirect also delegates to
 *       {@link ViaFabricAutoWait}: when the detection future is still pending, it shows a waiting
 *       notice on the connecting screen and waits for the detection to complete instead of
 *       immediately returning {@code null}.</li>
 * </ul>
 *
 * <p>Targeted by name; enabled only when ViaFabric and ViaVersion are installed.</p>
 */
@Mixin(targets = "com.viaversion.fabric.common.provider.AbstractFabricVersionProvider")
public abstract class AbstractFabricVersionProviderMixin {
	private static final String GET_CLOSEST_SERVER_PROTOCOL =
			"getClosestServerProtocol(Lcom/viaversion/viaversion/api/connection/UserConnection;)Lcom/viaversion/viaversion/api/protocol/version/ProtocolVersion;";

	@Inject(method = GET_CLOSEST_SERVER_PROTOCOL, at = @At("HEAD"), require = 0)
	private void debugged$beforeGetClosestServerProtocol(UserConnection connection,
			CallbackInfoReturnable<ProtocolVersion> cir) {
		ViaFabricAutoDebug.onProviderHead(this, connection);
	}

	@Inject(method = GET_CLOSEST_SERVER_PROTOCOL, at = @At("RETURN"), require = 0)
	private void debugged$afterGetClosestServerProtocol(UserConnection connection,
			CallbackInfoReturnable<ProtocolVersion> cir) {
		ViaFabricAutoDebug.onProviderReturn(cir.getReturnValue());
	}

	@Redirect(
			method = GET_CLOSEST_SERVER_PROTOCOL,
			at = @At(
					value = "INVOKE",
					target = "Ljava/util/concurrent/CompletableFuture;getNow(Ljava/lang/Object;)Ljava/lang/Object;"),
			require = 0)
	private Object debugged$captureAutoDetectNow(CompletableFuture<?> future, Object valueIfAbsent) {
		try {
			Object result = ViaFabricAutoWait.resolve(future, valueIfAbsent);
			ViaFabricAutoDebug.onAutoDetectNow(future, result, null);
			return result;
		} catch (RuntimeException | Error e) {
			ViaFabricAutoDebug.onAutoDetectNow(future, null, e);
			throw e;
		}
	}

	@Inject(method = "checkAddressBlocked(Ljava/net/SocketAddress;)Z", at = @At("RETURN"), require = 0)
	private void debugged$afterCheckAddressBlocked(SocketAddress address, CallbackInfoReturnable<Boolean> cir) {
		ViaFabricAutoDebug.onAddressBlocked(address, Boolean.TRUE.equals(cir.getReturnValue()));
	}
}
