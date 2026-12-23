package people.fly.client.disconnectdebug.mixin;

import net.minecraft.network.ClientConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.disconnectdebug.DisconnectDebug;

@Mixin(ClientConnection.class)
public abstract class ClientConnectionTimingMixin {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");

	@Inject(method = "handleDisconnection", at = @At("HEAD"))
	private void debugged$handleDisconnectionStart(CallbackInfo ci) {
		try {
			DisconnectDebug.onHandleDisconnectionStart((ClientConnection) (Object) this);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record handleDisconnection start stage", t);
		}
	}

	@Inject(method = "handleDisconnection", at = @At("RETURN"))
	private void debugged$handleDisconnectionEnd(CallbackInfo ci) {
		try {
			DisconnectDebug.onHandleDisconnectionEnd((ClientConnection) (Object) this);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record handleDisconnection end stage", t);
		}
	}
}
