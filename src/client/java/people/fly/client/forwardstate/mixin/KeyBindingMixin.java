package people.fly.client.forwardstate.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import people.fly.client.forwardstate.ForwardStateNotifier;

/**
 * Observes the pressed state of vanilla key bindings for the forward-state interruption
 * notification. The callback runs at HEAD, before the {@code pressed} field is written, so
 * {@link ForwardStateNotifier#onKeyBindingSetPressed(KeyBinding, boolean)} still sees the old
 * pressed state.
 */
@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
	@Inject(method = "setPressed(Z)V", at = @At("HEAD"))
	private void forwardStateNotify$onSetPressed(boolean pressed, CallbackInfo ci) {
		ForwardStateNotifier.onKeyBindingSetPressed((KeyBinding) (Object) this, pressed);
	}
}
