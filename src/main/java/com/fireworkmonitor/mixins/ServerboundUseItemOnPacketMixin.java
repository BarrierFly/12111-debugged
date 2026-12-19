package com.fireworkmonitor.mixins;

import com.fireworkmonitor.FireworkUseContext;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the arrival of {@code PlayerInteractBlockC2SPacket} ("use item on a block", which includes
 * right-clicking a block while holding the rocket).
 *
 * <p>Everything the server does afterwards (game mode -> item -> entity construction) runs on this
 * same thread inside this method, so a fresh marker stamped here is authoritative for the whole
 * use. A real mouse click and a client mod clicking for the player both produce this packet and
 * are intentionally indistinguishable here — see HANDOVER.md.</p>
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerboundUseItemOnPacketMixin
{
	private static final String TARGET =
			"onPlayerInteractBlock(Lnet/minecraft/network/packet/c2s/play/PlayerInteractBlockC2SPacket;)V";

	@Inject(method = TARGET, at = @At("HEAD"))
	private void fum$onUseItemOn(PlayerInteractBlockC2SPacket packet, CallbackInfo ci)
	{
		ServerPlayNetworkHandler self = (ServerPlayNetworkHandler) (Object) this;
		FireworkUseContext.push(FireworkUseContext.Source.NETWORK, self.getPlayer(), null, null, packet.getHand(),
				FireworkUseContext.currentTick(self.getPlayer().getEntityWorld()));
	}

	@Inject(method = TARGET, at = @At("RETURN"))
	private void fum$afterUseItemOn(PlayerInteractBlockC2SPacket packet, CallbackInfo ci)
	{
		FireworkUseContext.clear();
	}
}
