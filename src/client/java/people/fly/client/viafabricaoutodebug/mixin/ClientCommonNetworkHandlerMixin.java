package people.fly.client.viafabricaoutodebug.mixin;

import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.DisconnectionInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebug;

/**
 * Appends the ViaFabric auto-mode diagnostics to the disconnect reason shown on the
 * {@code DisconnectedScreen} when a configuration/play-phase disconnect looks like a version
 * mismatch. Subclasses such as {@code ClientConfigurationNetworkHandler} and
 * {@code ClientPlayNetworkHandler} inherit this method.
 */
@Mixin(ClientCommonNetworkHandler.class)
public abstract class ClientCommonNetworkHandlerMixin {
	@ModifyVariable(method = "onDisconnected", at = @At("HEAD"), argsOnly = true)
	private DisconnectionInfo debugged$appendViaFabricAutoDiagnostics(DisconnectionInfo info) {
		return ViaFabricAutoDebug.handleDisconnect(info, "common", this);
	}
}
