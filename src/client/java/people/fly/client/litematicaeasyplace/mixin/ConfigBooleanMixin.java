package people.fly.client.litematicaeasyplace.mixin;

import com.google.gson.JsonElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.litematicaeasyplace.LitematicaEasyPlaceNotifier;

/**
 * Observes value changes of malilib's {@code ConfigBoolean} and forwards them to
 * {@link LitematicaEasyPlaceNotifier}, which filters for Litematica's
 * {@code Configs.Generic.EASY_PLACE_MODE} instance.
 *
 * <p>All three public mutating entry points are covered: {@code setBooleanValue} (hotkey toggle,
 * GUI buttons, reset to default, other mods), {@code setValueFromString} (text fields / string based
 * config edits) and {@code setValueFromJsonElement} (config file loading; it writes the field directly
 * and does not call {@code setBooleanValue}).</p>
 *
 * <p>The target is referenced by name so the mod neither needs malilib at compile time nor crashes
 * when malilib/Litematica is absent: {@code LitematicaEasyPlaceMixinPlugin} only enables this mixin
 * when Litematica is loaded.</p>
 */
@Mixin(targets = "fi.dy.masa.malilib.config.options.ConfigBoolean")
public abstract class ConfigBooleanMixin {
	@Inject(method = "setBooleanValue(Z)V", at = @At("HEAD"), require = 0)
	private void debugged$beforeSetBooleanValue(boolean value, CallbackInfo ci) {
		LitematicaEasyPlaceNotifier.onBeforeChange(this, "setBooleanValue");
	}

	@Inject(method = "setBooleanValue(Z)V", at = @At("RETURN"), require = 0)
	private void debugged$afterSetBooleanValue(boolean value, CallbackInfo ci) {
		LitematicaEasyPlaceNotifier.onAfterChange(this, "setBooleanValue");
	}

	@Inject(method = "setValueFromString(Ljava/lang/String;)V", at = @At("HEAD"), require = 0)
	private void debugged$beforeSetValueFromString(String value, CallbackInfo ci) {
		LitematicaEasyPlaceNotifier.onBeforeChange(this, "setValueFromString");
	}

	@Inject(method = "setValueFromString(Ljava/lang/String;)V", at = @At("RETURN"), require = 0)
	private void debugged$afterSetValueFromString(String value, CallbackInfo ci) {
		LitematicaEasyPlaceNotifier.onAfterChange(this, "setValueFromString");
	}

	@Inject(method = "setValueFromJsonElement(Lcom/google/gson/JsonElement;)V", at = @At("HEAD"), require = 0)
	private void debugged$beforeSetValueFromJsonElement(JsonElement element, CallbackInfo ci) {
		LitematicaEasyPlaceNotifier.onBeforeChange(this, "setValueFromJsonElement");
	}

	@Inject(method = "setValueFromJsonElement(Lcom/google/gson/JsonElement;)V", at = @At("RETURN"), require = 0)
	private void debugged$afterSetValueFromJsonElement(JsonElement element, CallbackInfo ci) {
		LitematicaEasyPlaceNotifier.onAfterChange(this, "setValueFromJsonElement");
	}
}
