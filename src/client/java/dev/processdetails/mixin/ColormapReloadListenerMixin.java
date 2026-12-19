package dev.processdetails.mixin;

import net.minecraft.client.resource.DryFoliageColormapResourceSupplier;
import net.minecraft.client.resource.FoliageColormapResourceSupplier;
import net.minecraft.client.resource.GrassColormapResourceSupplier;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.profiler.Profiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.processdetails.reload.ColormapPhaseTracker;

/**
 * Stage timestamps for the three vanilla colormap listeners: prepare runs on
 * a reload worker thread, apply on the main thread. Both are recorded so the
 * detail lines can show the per-colormap pipeline as it happens.
 */
@Mixin({GrassColormapResourceSupplier.class, FoliageColormapResourceSupplier.class, DryFoliageColormapResourceSupplier.class})
public abstract class ColormapReloadListenerMixin {
	private static final String PREPARE_TARGETS =
			"tryLoad(Lnet/minecraft/resource/ResourceManager;Lnet/minecraft/util/profiler/Profiler;)[I";
	private static final String PREPARE_TARGETS_ALT =
			"reload(Lnet/minecraft/resource/ResourceManager;Lnet/minecraft/util/profiler/Profiler;)[I";
	private static final String APPLY_TARGET =
			"apply([ILnet/minecraft/resource/ResourceManager;Lnet/minecraft/util/profiler/Profiler;)V";

	@Inject(method = {PREPARE_TARGETS, PREPARE_TARGETS_ALT}, at = @At("HEAD"))
	private void processdetails$onPrepareStart(ResourceManager resourceManager, Profiler profiler, CallbackInfoReturnable<int[]> cir) {
		ColormapPhaseTracker.onPrepareStart(this);
	}

	@Inject(method = {PREPARE_TARGETS, PREPARE_TARGETS_ALT}, at = @At("RETURN"))
	private void processdetails$onPrepareEnd(ResourceManager resourceManager, Profiler profiler, CallbackInfoReturnable<int[]> cir) {
		ColormapPhaseTracker.onPrepareEnd(this);
	}

	@Inject(method = APPLY_TARGET, at = @At("HEAD"))
	private void processdetails$onApplyStart(int[] pixels, ResourceManager resourceManager, Profiler profiler, CallbackInfo ci) {
		ColormapPhaseTracker.onApplyStart(this);
	}

	@Inject(method = APPLY_TARGET, at = @At("RETURN"))
	private void processdetails$onApplyEnd(int[] pixels, ResourceManager resourceManager, Profiler profiler, CallbackInfo ci) {
		ColormapPhaseTracker.onApplyEnd(this);
	}
}
