package people.fly.client.slotdebug.mixin;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import people.fly.client.slotdebug.SlotClickDebug;

/**
 * Hooks the mouse click flow and rendering of every {@link HandledScreen} (player inventory,
 * chests, creative inventory, etc.) for the slot click debugger.
 *
 * <p>1.21.11 uses {@code Click}-based mouse callbacks:
 * {@code mouseClicked(Click, boolean)}, {@code mouseDragged(Click, double, double)} and
 * {@code mouseReleased(Click)}. The click event is recorded right before the first
 * {@code getSlotAt} call in {@code mouseClicked}, i.e. after {@code super.mouseClicked} returned
 * {@code false} (clicks consumed by widgets never reach the slot logic).</p>
 */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
	@Inject(method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z", at = @At("HEAD"))
	private void slotClickDebug$onMouseClickedHead(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
		SlotClickDebug.onMouseClickedHead(asScreen());
	}

	@Inject(
			method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;getSlotAt(DD)Lnet/minecraft/screen/slot/Slot;",
					ordinal = 0,
					shift = At.Shift.BEFORE
			)
	)
	private void slotClickDebug$recordSlotClick(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
		HandledScreenAccessor access = (HandledScreenAccessor) (Object) this;
		Slot slot = access.slotClickDebug$getSlotAt(click.x(), click.y());
		SlotClickDebug.onSlotClicked(asScreen(), click, slot);
	}

	@Inject(method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z", at = @At("RETURN"))
	private void slotClickDebug$onMouseClickedReturn(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
		SlotClickDebug.exitFlow();
	}

	@Inject(method = "mouseDragged(Lnet/minecraft/client/gui/Click;DD)Z", at = @At("HEAD"))
	private void slotClickDebug$onMouseDraggedHead(Click click, double offsetX, double offsetY,
			CallbackInfoReturnable<Boolean> cir) {
		SlotClickDebug.enterFlow(asScreen());
	}

	@Inject(method = "mouseDragged(Lnet/minecraft/client/gui/Click;DD)Z", at = @At("RETURN"))
	private void slotClickDebug$onMouseDraggedReturn(Click click, double offsetX, double offsetY,
			CallbackInfoReturnable<Boolean> cir) {
		HandledScreenAccessor access = (HandledScreenAccessor) (Object) this;
		if (access.slotClickDebug$isCursorDragging()) {
			Slot slot = access.slotClickDebug$getSlotAt(click.x(), click.y());
			if (slot != null && access.slotClickDebug$getCursorDragSlots().contains(slot)) {
				SlotClickDebug.onDragSlot(asScreen(), slot);
			}
		}
		SlotClickDebug.exitFlow();
	}

	@Inject(method = "mouseReleased(Lnet/minecraft/client/gui/Click;)Z", at = @At("HEAD"))
	private void slotClickDebug$onMouseReleasedHead(Click click, CallbackInfoReturnable<Boolean> cir) {
		SlotClickDebug.enterFlow(asScreen());
	}

	@Inject(method = "mouseReleased(Lnet/minecraft/client/gui/Click;)Z", at = @At("RETURN"))
	private void slotClickDebug$onMouseReleasedReturn(Click click, CallbackInfoReturnable<Boolean> cir) {
		SlotClickDebug.onMouseReleasedReturn(asScreen());
		SlotClickDebug.exitFlow();
	}

	@Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("TAIL"))
	private void slotClickDebug$renderHighlights(DrawContext context, int mouseX, int mouseY, float deltaTicks,
			CallbackInfo ci) {
		SlotClickDebug.render(asScreen(), context);
	}

	@Inject(method = "removed()V", at = @At("HEAD"))
	private void slotClickDebug$onRemoved(CallbackInfo ci) {
		SlotClickDebug.onScreenRemoved(asScreen());
	}

	@SuppressWarnings("unchecked")
	private HandledScreen<?> asScreen() {
		return (HandledScreen<?>) (Object) this;
	}
}
