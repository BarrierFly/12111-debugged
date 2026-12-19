package people.fly.client.slotdebug.mixin;

import java.util.Set;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Access to {@code HandledScreen}'s private slot lookup and the drag state fields used by the slot
 * click debugger. Registered in the {@code client} list of {@code slot_click_debug.client.mixins.json}.
 */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
	@Invoker("getSlotAt")
	Slot slotClickDebug$getSlotAt(double mouseX, double mouseY);

	@Accessor("x")
	int slotClickDebug$getX();

	@Accessor("y")
	int slotClickDebug$getY();

	@Accessor("cursorDragging")
	boolean slotClickDebug$isCursorDragging();

	@Accessor("cursorDragSlots")
	Set<Slot> slotClickDebug$getCursorDragSlots();
}
