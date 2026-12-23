package people.fly.client.disconnectdebug.mixin;

import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.packet.Packet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.disconnectdebug.DisconnectDebug;

@Mixin(ClientCommonNetworkHandler.class)
public abstract class ClientCommonNetworkHandlerTimingMixin {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");

	@Shadow
	protected ClientConnection connection;

	@Inject(method = "onDisconnected", at = @At("HEAD"))
	private void debugged$prepareDisconnectScreen(DisconnectionInfo info, CallbackInfo ci) {
		try {
			DisconnectDebug.prepareScreenForConnection(this.connection);
		} catch (Throwable t) {
			LOGGER.debug("Failed to prepare disconnect screen trace", t);
		}
	}

	@Inject(method = "onPacketException", at = @At("HEAD"))
	private void debugged$onPacketException(Packet<?> packet, Exception exception, CallbackInfo ci) {
		try {
			DisconnectDebug.onPacketHandlingException(this.connection, exception,
					packet != null ? packet.getClass().getSimpleName() : "?");
		} catch (Throwable t) {
			LOGGER.debug("Failed to record packet handling exception stage", t);
		}
	}
}
