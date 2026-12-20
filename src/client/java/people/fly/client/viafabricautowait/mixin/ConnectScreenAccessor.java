package people.fly.client.viafabricautowait.mixin;

import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Access to {@code ConnectScreen}'s private status text so the ViaFabric auto-mode wait feature can
 * show its waiting notice directly on the connecting/loading screen and restore the previous
 * status afterwards. Registered in {@code viafabric_auto_wait.client.mixins.json}.
 */
@Mixin(ConnectScreen.class)
public interface ConnectScreenAccessor {
	@Accessor("status")
	Text viaFabricAutoWait$getStatus();

	@Accessor("status")
	void viaFabricAutoWait$setStatus(Text status);
}
