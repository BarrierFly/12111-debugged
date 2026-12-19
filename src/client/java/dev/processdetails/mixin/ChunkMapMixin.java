package dev.processdetails.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerChunkLoadingManager;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.processdetails.worldsave.WorldSaveTracker;

@Mixin(ServerChunkLoadingManager.class)
public class ChunkMapMixin {
	@Shadow
	private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> chunkHolders;

	@Inject(method = "save(Z)V", at = @At("HEAD"))
	private void processdetails$setChunkTotal(boolean flush, CallbackInfo ci) {
		// The flush path (quit save) saves every loaded chunk, so its holder
		// count is the total we can measure per-chunk writes against.
		if (flush) {
			WorldSaveTracker.setChunkTotal(this.chunkHolders.size());
		}
	}

	@Inject(method = "save(Lnet/minecraft/world/chunk/Chunk;)Z", at = @At("RETURN"))
	private void processdetails$countChunkSave(Chunk chunk, CallbackInfoReturnable<Boolean> cir) {
		WorldSaveTracker.incrementChunk();
	}
}
