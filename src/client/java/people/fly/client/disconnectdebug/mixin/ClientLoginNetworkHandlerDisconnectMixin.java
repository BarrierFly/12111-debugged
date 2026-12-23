package people.fly.client.disconnectdebug.mixin;

import net.minecraft.client.network.ClientLoginNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.disconnectdebug.DisconnectDebug;

@Mixin(ClientLoginNetworkHandler.class)
public abstract class ClientLoginNetworkHandlerDisconnectMixin {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");

	@Shadow
	private ClientConnection connection;

	@Inject(method = "onDisconnected", at = @At("HEAD"))
	private void debugged$prepareDisconnectScreen(DisconnectionInfo info, CallbackInfo ci) {
		try {
			DisconnectDebug.prepareScreenForConnection(this.connection);
		} catch (Throwable t) {
			LOGGER.debug("Failed to prepare disconnect screen trace", t);
		}
	}
}
