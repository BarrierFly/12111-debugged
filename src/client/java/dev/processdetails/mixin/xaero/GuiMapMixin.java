package dev.processdetails.mixin.xaero;

import dev.processdetails.xaero.LoadingScreenRenderer;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.MapProcessor;
import xaero.map.gui.GuiMap;
import people.fly.config.DebuggedConfig;

@Mixin(GuiMap.class)
public class GuiMapMixin {
	@Inject(method = "renderLoadingScreen", at = @At("HEAD"), cancellable = true)
	private void pd$renderLoadingScreen(DrawContext graphics, CallbackInfo ci) {
		DebuggedConfig.ProcessDetailsConfig config = DebuggedConfig.get().processDetails;
		if (!config.enabled || !config.xaeroDetails) {
			return;
		}
		MapProcessor processor = ((GuiMap) (Object) this).getMapProcessor();
		LoadingScreenRenderer.render(graphics, processor);
		ci.cancel();
	}
}
