package dev.processdetails.mixin;

import java.util.Map;

import net.minecraft.client.texture.AtlasManager;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.SpriteIdentifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.processdetails.reload.AtlasStatus;

/**
 * Times the upload step of {@code AtlasManager}: once every atlas is stitched
 * the main thread still has to join the futures and push all of them to the
 * GPU, which the "Applying resources" stage line alone does not attribute to
 * any reloader.
 */
@Mixin(AtlasManager.Stitch.class)
public abstract class PendingStitchResultsMixin {
	@Inject(method = "createSpriteMap", at = @At("HEAD"))
	private void processdetails$onUploadStart(CallbackInfoReturnable<Map<SpriteIdentifier, Sprite>> cir) {
		AtlasStatus.onUploadStart();
	}

	@Inject(method = "createSpriteMap", at = @At("RETURN"))
	private void processdetails$onUploadEnd(CallbackInfoReturnable<Map<SpriteIdentifier, Sprite>> cir) {
		AtlasStatus.onUploadEnd();
	}
}
