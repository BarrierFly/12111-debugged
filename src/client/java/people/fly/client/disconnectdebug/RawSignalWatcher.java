package people.fly.client.disconnectdebug;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.network.ClientConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RawSignalWatcher extends ChannelInboundHandlerAdapter {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");
	private final ClientConnection connection;

	public RawSignalWatcher(ClientConnection connection) {
		this.connection = connection;
	}

	@Override
	public void channelInactive(ChannelHandlerContext ctx) throws Exception {
		try {
			DisconnectDebug.onRawChannelInactive(this.connection);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record raw channelInactive signal", t);
		}
		ctx.fireChannelInactive();
	}

	@Override
	public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
		try {
			DisconnectDebug.onRawException(this.connection, cause);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record raw exception signal", t);
		}
		ctx.fireExceptionCaught(cause);
	}

	@Override
	public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
		ctx.fireChannelRead(msg);
	}

	@Override
	public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
		ctx.fireUserEventTriggered(evt);
	}
}
