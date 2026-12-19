package com.fireworkmonitor.mixins;

import com.fireworkmonitor.FireworkUseContext;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the arrival of {@code PlayerInteractItemC2SPacket} ("use item", right-click into the air,
 * which includes gliding-boost rocket usage).
 *
 * <p>Same contract as {@link ServerboundUseItemOnPacketMixin}: the marker is stamped at the packet
 * boundary and consumed inside the entity constructor capture; the RETURN-side cleanup clears the
 * thread local unconditionally, and the tick freshness check in {@link FireworkUseContext} makes a
 * leftover marker (e.g. from an exception between HEAD and RETURN) unusable for later ticks.</p>
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerboundUseItemPacketMixin
{
	private static final String TARGET =
			"onPlayerInteractItem(Lnet/minecraft/network/packet/c2s/play/PlayerInteractItemC2SPacket;)V";

	@Inject(method = TARGET, at = @At("HEAD"))
	private void fum$onUseItem(PlayerInteractItemC2SPacket packet, CallbackInfo ci)
	{
		ServerPlayNetworkHandler self = (ServerPlayNetworkHandler) (Object) this;
		FireworkUseContext.push(FireworkUseContext.Source.NETWORK, self.getPlayer(), null, null, packet.getHand(),
				FireworkUseContext.currentTick(self.getPlayer().getEntityWorld()));
	}

	@Inject(method = TARGET, at = @At("RETURN"))
	private void fum$afterUseItem(PlayerInteractItemC2SPacket packet, CallbackInfo ci)
	{
		FireworkUseContext.clear();
	}
}
