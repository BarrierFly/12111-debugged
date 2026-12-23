package people.fly.client.disconnectdebug.mixin;

import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.DirectionalLayoutWidget;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.disconnectdebug.DisconnectDebug;
import people.fly.client.disconnectdebug.DisconnectDetailsWidget;

@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin implements ScreenAccessor {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");

	@Shadow
	private DirectionalLayoutWidget grid;

	@Unique
	private DisconnectDetailsWidget debugged$detailsWidget;

	@Inject(
			method = "<init>(Lnet/minecraft/client/gui/screen/Screen;Lnet/minecraft/text/Text;Lnet/minecraft/network/DisconnectionInfo;Lnet/minecraft/text/Text;)V",
			at = @At("RETURN")
	)
	private void debugged$attachTrace(Screen parent, Text title, DisconnectionInfo info, Text buttonLabel, CallbackInfo ci) {
		try {
			DisconnectDebug.attachScreen((Object) this);
		} catch (Throwable t) {
			LOGGER.debug("Failed to attach disconnect trace to screen", t);
		}
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void debugged$addDetailsWidget(CallbackInfo ci) {
		try {
			if (DisconnectDebug.traceForScreen((Object) this) == null) {
				return;
			}
			DisconnectDetailsWidget widget = new DisconnectDetailsWidget((Object) this, 0, 0, 1, 1);
			this.debugged$detailsWidget = this.debugged$addDrawableChild(widget);
			this.debugged$layoutDetails();
		} catch (Throwable t) {
			LOGGER.debug("Failed to add disconnect details widget", t);
		}
	}

	@Inject(method = "refreshWidgetPositions", at = @At("TAIL"))
	private void debugged$refreshDetailsLayout(CallbackInfo ci) {
		try {
			this.debugged$layoutDetails();
		} catch (Throwable t) {
			LOGGER.debug("Failed to refresh disconnect details layout", t);
		}
	}

	@Unique
	private void debugged$layoutDetails() {
		DisconnectDetailsWidget widget = this.debugged$detailsWidget;
		if (widget == null) {
			return;
		}
		try {
			Screen screen = (Screen) (Object) this;
			if (screen.width <= 0 || screen.height <= 0) {
				return;
			}
			int shift = this.grid.getY() - 4;
			if (shift > 0) {
				// WrapperWidget.setY shifts every child widget by the same delta.
				this.grid.setY(this.grid.getY() - shift);
			}
			int gridBottom = this.grid.getY() + this.grid.getHeight();
			int[] bottom = new int[] {gridBottom};
			this.grid.forEachChild(child -> bottom[0] = Math.max(bottom[0], child.getBottom()));
			int panelTop = Math.max(0, Math.min(screen.height - 24, gridBottom + 6));
			int panelWidth = Math.max(1, screen.width - 16);
			int panelHeight = Math.max(0, screen.height - panelTop - 4);
			widget.setDimensionsAndPosition(panelWidth, panelHeight, 8, panelTop);
			widget.visible = panelHeight > 0;
		} catch (Throwable t) {
			LOGGER.debug("Failed to lay out disconnect details widget", t);
		}
	}
}
