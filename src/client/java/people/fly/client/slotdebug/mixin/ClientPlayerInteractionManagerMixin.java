package people.fly.client.slotdebug.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.slotdebug.SlotClickDebug;

/**
 * Observes {@code ClientPlayerInteractionManager.clickSlot}. {@link SlotClickDebug} only accepts
 * calls made from inside a {@code HandledScreen} mouse-event flow, so programmatic calls (other
 * mods, keyboard hotbar swaps, pick-block, scroll wheel handling, etc.) are ignored.
 *
 * <p>The screen handler is snapshotted before and compared after the call; actions that do not
 * actually move any item (for example clicking an empty slot with an empty cursor, which still
 * sends a PICKUP action in vanilla) are not treated as pickup/place operations.</p>
 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
	@Inject(
			method = "clickSlot(IIILnet/minecraft/screen/slot/SlotActionType;Lnet/minecraft/entity/player/PlayerEntity;)V",
			at = @At("HEAD")
	)
	private void slotClickDebug$beforeClickSlot(int syncId, int slotId, int button, SlotActionType actionType,
			PlayerEntity player, CallbackInfo ci) {
		SlotClickDebug.beforeClickSlot(syncId, slotId, button, actionType, player);
	}

	@Inject(
			method = "clickSlot(IIILnet/minecraft/screen/slot/SlotActionType;Lnet/minecraft/entity/player/PlayerEntity;)V",
			at = @At("RETURN")
	)
	private void slotClickDebug$afterClickSlot(int syncId, int slotId, int button, SlotActionType actionType,
			PlayerEntity player, CallbackInfo ci) {
		SlotClickDebug.afterClickSlot(player);
	}
}
