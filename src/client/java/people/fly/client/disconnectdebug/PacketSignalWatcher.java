package people.fly.client.disconnectdebug;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PacketSignalWatcher extends ChannelInboundHandlerAdapter {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");
	private final ClientConnection connection;

	public PacketSignalWatcher(ClientConnection connection) {
		this.connection = connection;
	}

	@Override
	public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
		if (msg instanceof Packet<?> packet) {
			try {
				DisconnectDebug.onPacketSignal(this.connection, packet);
			} catch (Throwable t) {
				LOGGER.debug("Failed to record packet signal", t);
			}
		}
		ctx.fireChannelRead(msg);
	}

	@Override
	public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
		try {
			DisconnectDebug.onPipelineException(this.connection, cause, "pipeline");
		} catch (Throwable t) {
			LOGGER.debug("Failed to record pipeline exception", t);
		}
		ctx.fireExceptionCaught(cause);
	}

	@Override
	public void channelInactive(ChannelHandlerContext ctx) throws Exception {
		ctx.fireChannelInactive();
	}

	@Override
	public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
		ctx.fireUserEventTriggered(evt);
	}
}
