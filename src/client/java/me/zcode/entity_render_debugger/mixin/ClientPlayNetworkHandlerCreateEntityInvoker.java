package me.zcode.entity_render_debugger.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes the private {@code ClientPlayNetworkHandler#createEntity(EntitySpawnS2CPacket)} for
 * {@link ClientPlayNetworkHandlerMixin}: the guarded call site has to run the original entity
 * construction while wrapping it in a catch-all, which is impossible from an {@code @Redirect}
 * alone.
 */
@Mixin(ClientPlayNetworkHandler.class)
public interface ClientPlayNetworkHandlerCreateEntityInvoker {
	@Invoker("createEntity")
	@Nullable Entity erd$createEntity(EntitySpawnS2CPacket packet);
}
