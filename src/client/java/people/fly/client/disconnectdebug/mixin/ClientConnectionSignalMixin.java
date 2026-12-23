package people.fly.client.disconnectdebug.mixin;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.NetworkSide;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.disconnectdebug.DisconnectDebug;
import people.fly.client.disconnectdebug.PacketSignalWatcher;
import people.fly.client.disconnectdebug.RawSignalWatcher;

@Mixin(ClientConnection.class)
public abstract class ClientConnectionSignalMixin {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");

	@Inject(
		method = "connect(Ljava/net/InetSocketAddress;Lnet/minecraft/network/NetworkingBackend;Lnet/minecraft/network/ClientConnection;)Lio/netty/channel/ChannelFuture;",
		at = @At("HEAD")
	)
	private static void debugged$registerConnectAttempt(java.net.InetSocketAddress address, net.minecraft.network.NetworkingBackend backend, ClientConnection connection, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<io.netty.channel.ChannelFuture> cir) {
		try {
			if (connection != null && connection.getSide() == NetworkSide.CLIENTBOUND) {
				DisconnectDebug.registerConnectAttempt(connection);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to register disconnect debug connect attempt", t);
		}
	}

	@Inject(method = "addFlowControlHandler", at = @At("HEAD"))
	private void debugged$installDisconnectWatchers(ChannelPipeline pipeline, CallbackInfo ci) {
		ClientConnection self = (ClientConnection) (Object) this;
		if (self.getSide() != NetworkSide.CLIENTBOUND) {
			return;
		}
		try {
			if (pipeline.get("debugging12111_raw_signals") == null) {
				pipeline.addBefore("splitter", "debugging12111_raw_signals", new RawSignalWatcher(self));
			}
			if (pipeline.get("debugging12111_packet_signals") == null) {
				pipeline.addLast("debugging12111_packet_signals", new PacketSignalWatcher(self));
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to install disconnect debug watchers", t);
		}
	}

	@Inject(method = "disconnect(Lnet/minecraft/network/DisconnectionInfo;)V", at = @At("HEAD"))
	private void debugged$onLocalDisconnect(DisconnectionInfo info, CallbackInfo ci) {
		try {
			DisconnectDebug.onLocalDisconnectRequested((ClientConnection) (Object) this, info);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record local disconnect request", t);
		}
	}

	@Inject(method = "exceptionCaught", at = @At("HEAD"))
	private void debugged$onConnectionException(ChannelHandlerContext ctx, Throwable cause, CallbackInfo ci) {
		try {
			DisconnectDebug.onPipelineException((ClientConnection) (Object) this, cause, "ClientConnection.exceptionCaught");
		} catch (Throwable t) {
			LOGGER.debug("Failed to record connection exception", t);
		}
	}
}
