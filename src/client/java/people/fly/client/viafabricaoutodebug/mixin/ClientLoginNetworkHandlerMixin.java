package people.fly.client.viafabricaoutodebug.mixin;

import net.minecraft.client.network.ClientLoginNetworkHandler;
import net.minecraft.network.DisconnectionInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug;

/**
 * Appends the ViaFabric auto-mode diagnostics to the disconnect reason shown on the
 * {@code DisconnectedScreen} when a login-phase disconnect looks like a version mismatch.
 */
@Mixin(ClientLoginNetworkHandler.class)
public abstract class ClientLoginNetworkHandlerMixin {
	@ModifyVariable(method = "onDisconnected", at = @At("HEAD"), argsOnly = true)
	private DisconnectionInfo debugged$appendViaFabricAutoDiagnostics(DisconnectionInfo info) {
		return ViaFabricAutoDebug.handleDisconnect(info, "login", this);
	}
}
