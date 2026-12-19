package me.zcode.entity_render_debugger.mixin;

import me.zcode.entity_render_debugger.IncidentCenter;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.util.crash.CrashException;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Guards the client side of a server entity spawn — the path that delivers every freshly spawned
 * entity of newly generated chunks (villagers, animals, modded entities) to the client:
 * {@code ClientPlayNetworkHandler#onEntitySpawn -> createEntity -> Entity#onSpawnPacket ->
 * ClientWorld#addEntity}.
 *
 * <p>Vanilla lets any exception from those three steps escape into {@code PacketApplyBatcher},
 * whose {@code onPacketException} disconnects the client with {@code disconnect.packetError}; an
 * {@code Error} crashes the game outright. Each step is guarded individually here: the failing
 * entity is skipped (and reported) while the rest of the spawn batch — i.e. the surrounding chunk
 * sync — keeps working. A {@code createEntity} returning null is vanilla's own
 * "Skipping Entity with id" path and is passed through unchanged.
 */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
	/** Network id of the entity whose {@code Entity#onSpawnPacket} failed; {@code addEntity} then skips it. */
	@Unique
	private int erd$failedSpawnEntityId = Integer.MIN_VALUE;

	/**
	 * Guarded {@code createEntity}: a failed entity construction reports and returns null, which is
	 * exactly the path vanilla takes for an unknown entity type ("Skipping Entity with id").
	 */
	@Redirect(
			method = "onEntitySpawn",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/network/ClientPlayNetworkHandler;createEntity"
							+ "(Lnet/minecraft/network/packet/s2c/play/EntitySpawnS2CPacket;)Lnet/minecraft/entity/Entity;"
			)
	)
	private @Nullable Entity erd$guardCreateEntity(ClientPlayNetworkHandler handler, EntitySpawnS2CPacket packet) {
		if (!IncidentCenter.isEnabled()) {
			return ((ClientPlayNetworkHandlerCreateEntityInvoker) handler).erd$createEntity(packet);
		}
		try {
			return ((ClientPlayNetworkHandlerCreateEntityInvoker) handler).erd$createEntity(packet);
		} catch (Throwable throwable) {
			IncidentCenter.onEntitySpawnSyncFailure(packet, null, "createEntity", throwable);
			return null;
		}
	}

	/** Guarded {@code Entity#onSpawnPacket}: a failure skips the entity instead of disconnecting. */
	@Redirect(
			method = "onEntitySpawn",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/entity/Entity;onSpawnPacket"
							+ "(Lnet/minecraft/network/packet/s2c/play/EntitySpawnS2CPacket;)V"
			)
	)
	private void erd$guardOnSpawnPacket(Entity entity, EntitySpawnS2CPacket packet) {
		if (!IncidentCenter.isEnabled()) {
			entity.onSpawnPacket(packet);
			return;
		}
		try {
			entity.onSpawnPacket(packet);
		} catch (Throwable throwable) {
			this.erd$failedSpawnEntityId = packet.getEntityId();
			IncidentCenter.onEntitySpawnSyncFailure(packet, entity, "Entity#onSpawnPacket", throwable);
		}
	}

	/**
	 * Guarded {@code ClientWorld#addEntity}: an entity whose spawn-packet handling already failed is
	 * not added (it would stay half-initialized), a throwing add is skipped as well. Vanilla's own
	 * {@code CrashException} (e.g. for a duplicate network id) is passed through untouched.
	 */
	@Redirect(
			method = "onEntitySpawn",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/world/ClientWorld;addEntity(Lnet/minecraft/entity/Entity;)V"
			)
	)
	private void erd$guardAddEntity(ClientWorld world, Entity entity, EntitySpawnS2CPacket packet) {
		if (!IncidentCenter.isEnabled()) {
			world.addEntity(entity);
			return;
		}
		boolean spawnPacketFailed = this.erd$failedSpawnEntityId == packet.getEntityId();
		this.erd$failedSpawnEntityId = Integer.MIN_VALUE;
		if (spawnPacketFailed) {
			return;
		}
		try {
			world.addEntity(entity);
		} catch (CrashException crashException) {
			throw crashException;
		} catch (Throwable throwable) {
			IncidentCenter.onEntitySpawnSyncFailure(packet, entity, "ClientWorld#addEntity", throwable);
		}
	}
}
