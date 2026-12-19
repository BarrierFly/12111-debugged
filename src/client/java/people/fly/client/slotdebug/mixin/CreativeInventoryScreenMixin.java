package people.fly.client.slotdebug.mixin;

import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.slotdebug.SlotClickDebug;

/**
 * The creative inventory overrides {@code onMouseClick(Slot, int, int, SlotActionType)} and
 * applies slot clicks locally instead of calling {@code ClientPlayerInteractionManager.clickSlot}.
 * This mixin applies the same before/after snapshot check around that override so creative
 * inventory slots are covered by the highlight/mismatch feature as well. Actions triggered by
 * keyboard shortcuts are filtered out by {@link SlotClickDebug} because no mouse flow is active.
 */
@Mixin(CreativeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin {
	@Inject(
			method = "onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
			at = @At("HEAD")
	)
	private void slotClickDebug$beforeCreativeSlotAction(@Nullable Slot slot, int slotId, int button,
			SlotActionType actionType, CallbackInfo ci) {
		SlotClickDebug.beforeCreativeSlotAction((HandledScreen<?>) (Object) this, slot, slotId, button, actionType);
	}

	@Inject(
			method = "onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
			at = @At("RETURN")
	)
	private void slotClickDebug$afterCreativeSlotAction(@Nullable Slot slot, int slotId, int button,
			SlotActionType actionType, CallbackInfo ci) {
		SlotClickDebug.afterCreativeSlotAction((HandledScreen<?>) (Object) this);
	}
}
