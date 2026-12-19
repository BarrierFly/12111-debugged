package peoplecanfly.preventrequestforstoppedserver.client.mixin;

import net.minecraft.network.PacketApplyBatcher;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import peoplecanfly.preventrequestforstoppedserver.client.ServerRequestGuard;

@Mixin(PacketApplyBatcher.class)
public abstract class PacketApplyBatcherMixin {
	@Shadow
	private boolean closed;

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void prss$blockClosedBatcher(PacketListener listener, Packet<?> packet, CallbackInfo ci) {
		if (this.closed && ServerRequestGuard.blockClosedBatcher(listener, packet)) {
			ci.cancel();
		}
	}
}
