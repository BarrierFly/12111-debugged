package dev.processdetails.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.processdetails.worldsave.ShutdownStageTracker;
import dev.processdetails.worldsave.WorldSaveTracker;

/**
 * Marks the save session that overlaps with the client's "Saving world" screen:
 * {@code shutdown} only runs when the integrated server is being shut down
 * (quitting a singleplayer world), not on autosaves.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@Shadow
	public abstract Iterable<ServerWorld> getWorlds();

	@Inject(method = "shutdown", at = @At("HEAD"))
	private void processdetails$beginSaveSession(CallbackInfo ci) {
		if (!WorldSaveTracker.isTrackingEnabled()) {
			return;
		}
		int dimensions = 0;
		for (ServerWorld level : this.getWorlds()) {
			dimensions++;
		}
		WorldSaveTracker.begin(dimensions);
		ShutdownStageTracker.begin();
	}

	@Inject(method = "save(ZZZ)Z", at = @At("HEAD"))
	private void processdetails$enterChunkSaveStage(boolean suppressLogs, boolean flush, boolean force, CallbackInfoReturnable<Boolean> cir) {
		ShutdownStageTracker.enter("process-details.save.wait.chunks");
	}

	@Inject(method = "shutdown", at = @At("RETURN"))
	private void processdetails$finishSaveSession(CallbackInfo ci) {
		WorldSaveTracker.finish();
		ShutdownStageTracker.finish();
	}
}
