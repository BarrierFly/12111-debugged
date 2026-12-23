package people.fly.client.disconnectdebug.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.disconnectdebug.DisconnectDebug;
import people.fly.client.disconnectdebug.StageKey;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientTimingMixin {
	private static final Logger LOGGER = LoggerFactory.getLogger("debugging-12111/disconnectdebug");

	@Inject(method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V", at = @At("HEAD"))
	private void debugged$disconnectStart(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
		try {
			DisconnectDebug.onActiveStage(StageKey.STOP_FLOWS_START);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record disconnect start stage", t);
		}
	}

	@Inject(
			method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;cancelTasks()V", shift = At.Shift.AFTER)
	)
	private void debugged$disconnectCancelTasks(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
		try {
			DisconnectDebug.onActiveStage(StageKey.CANCEL_TASKS);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record cancelTasks stage", t);
		}
	}

	@Inject(
			method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayNetworkHandler;unloadWorld()V", shift = At.Shift.AFTER)
	)
	private void debugged$disconnectUnloadWorld(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
		try {
			DisconnectDebug.onActiveStage(StageKey.UNLOAD_WORLD);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record unloadWorld stage", t);
		}
	}

	@Inject(
			method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;onDisconnected()V", shift = At.Shift.AFTER)
	)
	private void debugged$disconnectOnDisconnected(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
		try {
			DisconnectDebug.onActiveStage(StageKey.ON_DISCONNECTED);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record onDisconnected stage", t);
		}
	}

	@Inject(
			method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/SocialInteractionsManager;unloadBlockList()V", shift = At.Shift.AFTER)
	)
	private void debugged$disconnectUnloadBlockList(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
		try {
			DisconnectDebug.onActiveStage(StageKey.UNLOAD_BLOCK_LIST);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record unloadBlockList stage", t);
		}
	}

	@Inject(
			method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;forceStopRecorder()V", shift = At.Shift.AFTER)
	)
	private void debugged$disconnectStopRecorder(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
		try {
			DisconnectDebug.onActiveStage(StageKey.STOP_RECORDER);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record forceStopRecorder stage", t);
		}
	}

	@Inject(
			method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;setScreenAndRender(Lnet/minecraft/client/gui/screen/Screen;)V", shift = At.Shift.BEFORE)
	)
	private void debugged$disconnectEnd(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
		try {
			DisconnectDebug.onActiveStage(StageKey.STOP_FLOWS_END);
		} catch (Throwable t) {
			LOGGER.debug("Failed to record disconnect end stage", t);
		}
	}

	@Inject(method = "setScreen(Lnet/minecraft/client/gui/screen/Screen;)V", at = @At("HEAD"))
	private void debugged$setScreenHead(Screen screen, CallbackInfo ci) {
		try {
			if (screen instanceof DisconnectedScreen) {
				DisconnectDebug.onScreenShowStart(screen);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to record disconnect screen show start", t);
		}
	}

	@Inject(method = "setScreen(Lnet/minecraft/client/gui/screen/Screen;)V", at = @At("RETURN"))
	private void debugged$setScreenReturn(Screen screen, CallbackInfo ci) {
		try {
			if (screen instanceof DisconnectedScreen) {
				DisconnectDebug.onScreenInitEnd(screen);
			}
		} catch (Throwable t) {
			LOGGER.debug("Failed to record disconnect screen init end", t);
		}
	}
}
