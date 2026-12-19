package net.minecraft.client.gl;

import com.mojang.blaze3d.shaders.ShaderType;
import dev.opencode.shaderfallback.ShaderFallbackSources;
import java.util.Set;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.gl.ShaderLoader$Cache")
abstract class ShaderLoaderCacheMixin {
	@Shadow
	private PostEffectProcessor loadProcessor(Identifier id, Set<Identifier> availableExternalTargets) throws ShaderLoader.LoadException {
		throw new AssertionError();
	}

	@Unique
	private boolean shaderFallback$delegating;

	/**
	 * Runs at RETURN rather than HEAD so the vanilla source can also stand in for a shader
	 * the resource manager could not supply at all, which is what produces the
	 * "Couldn't find source for VERTEX shader (...)" errors.
	 */
	@Inject(method = "getSource", at = @At("RETURN"), cancellable = true)
	private void shaderFallback$getSource(Identifier id, ShaderType type, CallbackInfoReturnable<String> cir) {
		cir.setReturnValue(ShaderFallbackSources.resolve(id, type, cir.getReturnValue()));
	}

	@Inject(method = "loadProcessor", at = @At("HEAD"), cancellable = true)
	private void shaderFallback$loadProcessor(
		Identifier id, Set<Identifier> availableExternalTargets, CallbackInfoReturnable<PostEffectProcessor> cir
	) {
		if (this.shaderFallback$delegating || !ShaderFallbackSources.isActive()) {
			return;
		}

		ShaderLoader.LoadException failure;
		this.shaderFallback$delegating = true;

		try {
			cir.setReturnValue(this.loadProcessor(id, availableExternalTargets));
			return;
		} catch (ShaderLoader.LoadException e) {
			failure = e;
		} finally {
			this.shaderFallback$delegating = false;
		}

		try {
			PostEffectProcessor fallback = ShaderFallbackSources.createVanillaPostEffect(id, availableExternalTargets);

			if (fallback != null) {
				ShaderFallbackSources.reportPostEffectFallback(id, failure);
				cir.setReturnValue(fallback);
				return;
			}
		} catch (ShaderLoader.LoadException | RuntimeException e) {
			ShaderFallbackSources.reportVanillaPostEffectUnavailable(id, e);
			return;
		}

		ShaderFallbackSources.reportVanillaPostEffectUnavailable(id, failure);
	}
}
