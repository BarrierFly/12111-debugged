package dev.processdetails.mixin;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ProgressListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.processdetails.worldsave.ShutdownStageTracker;
import dev.processdetails.worldsave.WorldSaveTracker;

@Mixin(ServerWorld.class)
public class ServerLevelMixin {
	@Inject(method = "save", at = @At("HEAD"))
	private void processdetails$beginDimension(ProgressListener progressListener, boolean flush, boolean suppressLog, CallbackInfo ci) {
		String dimension = ((ServerWorld) (Object) this).getRegistryKey().getValue().toString();
		WorldSaveTracker.beginDimension(dimension);
	}

	@Inject(method = "save", at = @At("RETURN"))
	private void processdetails$endDimension(ProgressListener progressListener, boolean flush, boolean suppressLog, CallbackInfo ci) {
		WorldSaveTracker.endDimension();
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void processdetails$enterLevelCloseStage(CallbackInfo ci) {
		ShutdownStageTracker.enter("process-details.save.wait.closing");
	}

	@Inject(method = "close", at = @At("RETURN"))
	private void processdetails$leaveLevelCloseStage(CallbackInfo ci) {
		ShutdownStageTracker.enter("process-details.save.wait.stopping");
	}
}
