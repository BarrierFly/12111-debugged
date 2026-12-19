package net.minecraft.client.gl;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.GpuDevice;
import dev.opencode.shaderfallback.ShaderFallbackSources;
import java.util.List;
import java.util.Map;
import net.minecraft.client.render.ProjectionMatrix2;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceFinder;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.profiler.Profiler;
import people.fly.config.DebuggedConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderLoader.class)
abstract class ShaderLoaderMixin {
	@Shadow
	@Final
	private TextureManager textureManager;

	@Shadow
	@Final
	private ProjectionMatrix2 projectionMatrix;

	@Inject(method = "prepare", at = @At("HEAD"))
	private void shaderFallback$onPrepareBegin(ResourceManager resourceManager, Profiler profiler, CallbackInfoReturnable<ShaderLoader.Definitions> cir) {
		if (!DebuggedConfig.get().shaderFallback.enabled) {
			return;
		}
		ShaderFallbackSources.setContext(this.textureManager, this.projectionMatrix);
		ShaderFallbackSources.reset();
	}

	/**
	 * {@code GlImportProcessor.loadImport} dereferences the resource map without a null
	 * check, so a pack shader whose {@code #moj_import} points at a path the game no longer
	 * ships (for example {@code <light.glsl>}, which lives in {@code shaders/include/} these
	 * days) throws a {@link NullPointerException} out of {@code prepare} and takes the entire
	 * resource reload down with it. Swapping the source for a {@code #error} directive keeps
	 * the failure local to that one shader: it fails to compile, and the normal fallback path
	 * then replaces it with the vanilla source.
	 */
	@Redirect(
		method = "loadShaderSource",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/GlImportProcessor;readSource(Ljava/lang/String;)Ljava/util/List;")
	)
	private static List<String> shaderFallback$readSource(
		GlImportProcessor processor,
		String source,
		Identifier fileId,
		Resource resource,
		ShaderType type,
		Map<Identifier, Resource> map,
		ImmutableMap.Builder<?, ?> builder
	) {
		if (!DebuggedConfig.get().shaderFallback.enabled) {
			return processor.readSource(source);
		}
		try {
			return processor.readSource(source);
		} catch (RuntimeException t) {
			// fileId always comes from findResources("shaders", ...), so toResourceId is safe here,
			// but nothing this method returns may ever take the resource reload down with it.
			ShaderFallbackSources.markUnpreprocessable(shaderFallback$shaderId(type, fileId), type, t);
			return List.of("#error shader_fallback: could not preprocess this resource pack shader");
		}
	}

	/**
	 * {@link ResourceFinder#toResourceId} strips {@code "shaders/"} and the extension off with
	 * {@link String#substring}, so it throws for any file that is not laid out the way the
	 * built-in shaders are. Falling back to the file id keeps the log usable in that case.
	 */
	@Unique
	private static Identifier shaderFallback$shaderId(ShaderType type, Identifier fileId) {
		try {
			return type.idConverter().toResourceId(fileId);
		} catch (RuntimeException e) {
			return fileId;
		}
	}

	@Redirect(
		method = "apply",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/GpuDevice;precompilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gl/ShaderSourceGetter;)Lcom/mojang/blaze3d/pipeline/CompiledRenderPipeline;"
		)
	)
	private CompiledRenderPipeline shaderFallback$precompilePipeline(
		GpuDevice device,
		RenderPipeline pipeline,
		ShaderSourceGetter sourceGetter,
		ShaderLoader.Definitions definitions,
		ResourceManager resourceManager,
		Profiler profiler
	) {
		CompiledRenderPipeline compiled = device.precompilePipeline(pipeline, sourceGetter);

		if (compiled.isValid() || !ShaderFallbackSources.isActive()) {
			return compiled;
		}

		Identifier vertexShader = pipeline.getVertexShader();
		Identifier fragmentShader = pipeline.getFragmentShader();

		if (ShaderFallbackSources.isBroken(vertexShader, ShaderType.VERTEX) || ShaderFallbackSources.isBroken(fragmentShader, ShaderType.FRAGMENT)) {
			device.clearPipelineCache();
			return device.precompilePipeline(pipeline, sourceGetter);
		}

		if (shaderFallback$tryFallBack(device, sourceGetter, vertexShader, ShaderType.VERTEX)) {
			compiled = device.precompilePipeline(pipeline, sourceGetter);

			if (compiled.isValid()) {
				return compiled;
			}
		}

		if (shaderFallback$tryFallBack(device, sourceGetter, fragmentShader, ShaderType.FRAGMENT)) {
			compiled = device.precompilePipeline(pipeline, sourceGetter);

			if (compiled.isValid()) {
				return compiled;
			}
		}

		ShaderFallbackSources.reportUnrepairablePipeline(pipeline.getLocation(), vertexShader, fragmentShader);
		return compiled;
	}

	/**
	 * Marks one stage as broken and clears the driver's shader cache, so the next
	 * {@code precompilePipeline} call actually recompiles instead of handing back the cached
	 * {@code INVALID_SHADER}.
	 */
	@Unique
	private static boolean shaderFallback$tryFallBack(GpuDevice device, ShaderSourceGetter sourceGetter, Identifier shader, ShaderType type) {
		String packSource = sourceGetter.get(shader, type);

		if (!ShaderFallbackSources.canFallBack(shader, type, packSource)) {
			return false;
		}

		ShaderFallbackSources.markBroken(shader, type);
		device.clearPipelineCache();
		return true;
	}
}
