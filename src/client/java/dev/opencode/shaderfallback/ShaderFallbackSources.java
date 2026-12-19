package dev.opencode.shaderfallback;

import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.logging.LogUtils;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectPipeline;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gl.ShaderLoader.LoadException;
import net.minecraft.client.render.ProjectionMatrix2;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import people.fly.config.DebuggedConfig;

/**
 * Swaps a broken resource-pack shader out for the vanilla one instead of letting it take the
 * whole resource reload down with it.
 *
 * <p>Three things can go wrong with a pack-provided shader, and all three are covered here:
 *
 * <ol>
 *   <li>the shader file fails to preprocess — a {@code #moj_import} pointing at a path the
 *       game no longer ships raises an uncaught {@link NullPointerException} inside
 *       {@code GlImportProcessor.loadImport}, which used to kill the entire
 *       {@code ShaderLoader.prepare} pass before any fallback could run;</li>
 *   <li>the shader preprocesses fine but does not compile;</li>
 *   <li>the shader is simply absent, because the pack replaced it with a file that could not
 *       be read at all.</li>
 * </ol>
 *
 * <p>The vanilla copies come from {@link VanillaResourceCache}, which is built from the
 * built-in pack and therefore independent of the reloadable resource manager.
 */
public final class ShaderFallbackSources {
	private static final Logger LOGGER = LogUtils.getLogger();

	private static final Set<String> BROKEN_SHADERS = ConcurrentHashMap.newKeySet();
	private static final Set<String> ANNOUNCED_SHADERS = ConcurrentHashMap.newKeySet();
	private static final Set<Identifier> ANNOUNCED_POST_EFFECTS = ConcurrentHashMap.newKeySet();

	private static volatile @Nullable VanillaResourceCache vanillaCache;
	private static volatile @Nullable TextureManager textureManager;
	private static volatile @Nullable ProjectionMatrix2 projectionMatrix;

	private ShaderFallbackSources() {
	}

	private static boolean enabled() {
		return DebuggedConfig.get().shaderFallback.enabled;
	}

	public static void setContext(TextureManager textures, ProjectionMatrix2 projection) {
		if (!enabled()) {
			return;
		}
		textureManager = textures;
		projectionMatrix = projection;
	}

	public static void reset() {
		BROKEN_SHADERS.clear();
		ANNOUNCED_SHADERS.clear();
		ANNOUNCED_POST_EFFECTS.clear();
	}

	public static boolean isActive() {
		return enabled() && cache() != null;
	}

	/** @return the preprocessed vanilla source for {@code id}, or {@code null} if the game does not ship it */
	public static @Nullable String vanillaSource(Identifier id, ShaderType type) {
		if (!enabled()) {
			return null;
		}
		VanillaResourceCache cache = cache();
		return cache == null ? null : cache.shaderSource(id, type);
	}

	/**
	 * Decides what {@code ShaderLoader.Cache.getSource} should hand to the GPU.
	 *
	 * <p>This runs on the render thread inside {@code RenderSystem.setPipeline}, where the
	 * stock implementation simply returns {@code null} for a shader it does not know. It must
	 * therefore never throw, and it must not do any work at all in the common case where the
	 * resource pack shader is fine.
	 *
	 * @param packSource what the active resource manager provided, possibly {@code null}
	 * @return the vanilla source when the pack source is known to be broken or missing,
	 *         otherwise the pack source unchanged
	 */
	public static @Nullable String resolve(Identifier id, ShaderType type, @Nullable String packSource) {
		if (!enabled()) {
			return packSource;
		}
		if (packSource != null && !isBroken(id, type)) {
			return packSource;
		}

		try {
			String vanilla = vanillaSource(id, type);

			if (vanilla == null) {
				return packSource;
			}

			reportShaderFallback(id, type);
			return vanilla;
		} catch (Throwable t) {
			LOGGER.error("shader_fallback: could not resolve the vanilla shader {} ({}), keeping the resource pack one", id, type.getName(), t);
			return packSource;
		}
	}

	public static boolean isBroken(Identifier id, ShaderType type) {
		return BROKEN_SHADERS.contains(id + "/" + type.getName());
	}

	public static void markBroken(Identifier id, ShaderType type) {
		if (!enabled()) {
			return;
		}
		BROKEN_SHADERS.add(id + "/" + type.getName());
	}

	/** @return whether {@code id} is a shader the game ships and it differs from {@code packSource} */
	public static boolean canFallBack(Identifier id, ShaderType type, @Nullable String packSource) {
		if (!enabled()) {
			return false;
		}
		String vanilla = vanillaSource(id, type);

		if (vanilla == null) {
			return false;
		}

		return packSource == null || !vanilla.equals(packSource);
	}

	/**
	 * Records that a shader file could not even be preprocessed. The caller replaces the
	 * source with a {@code #error} directive so the failure surfaces at compile time, where
	 * {@link #resolve} can swap in the vanilla shader.
	 */
	public static void markUnpreprocessable(Identifier id, ShaderType type, Throwable cause) {
		if (!enabled()) {
			return;
		}
		markBroken(id, type);
		LOGGER.warn("shader_fallback: could not preprocess {} ({}), the vanilla shader will be used instead", id, type.getName(), cause);
	}

	public static @Nullable PostEffectProcessor createVanillaPostEffect(Identifier id, Set<Identifier> availableExternalTargets) throws LoadException {
		if (!enabled()) {
			return null;
		}
		VanillaResourceCache cache = cache();
		PostEffectPipeline pipeline = cache == null ? null : cache.postEffect(id);
		TextureManager textures = textureManager;
		ProjectionMatrix2 projection = projectionMatrix;

		if (pipeline == null || textures == null || projection == null) {
			return null;
		}

		return PostEffectProcessor.parseEffect(pipeline, textures, availableExternalTargets, id, projection);
	}

	public static void reportShaderFallback(Identifier id, ShaderType type) {
		if (!enabled()) {
			return;
		}
		if (!ANNOUNCED_SHADERS.add(id + "/" + type.getName())) {
			return;
		}

		LOGGER.warn("shader_fallback: resource pack shader {} ({}) failed to load, falling back to the vanilla shader", id, type.getName());
		showToast(Text.translatable("shader_fallback.toast.title"), Text.translatable("shader_fallback.toast.shader", id.toString()));
	}

	public static void reportUnrepairablePipeline(Identifier pipelineId, Identifier vertexShader, Identifier fragmentShader) {
		if (!enabled()) {
			return;
		}
		LOGGER.error("shader_fallback: {} is still invalid after falling back to the vanilla shaders ({} / {}); the vanilla shaders may also be broken, or the pipeline may reference a shader the game does not ship", pipelineId, vertexShader, fragmentShader);
	}

	public static void reportPostEffectFallback(Identifier id, Throwable cause) {
		if (!enabled()) {
			return;
		}
		if (!ANNOUNCED_POST_EFFECTS.add(id)) {
			return;
		}

		LOGGER.warn("shader_fallback: resource pack post effect {} failed to load, falling back to the vanilla post effect", id, cause);
		showToast(Text.translatable("shader_fallback.toast.title"), Text.translatable("shader_fallback.toast.post_effect", id.toString()));
	}

	public static void reportVanillaPostEffectUnavailable(Identifier id, Throwable cause) {
		if (!enabled()) {
			return;
		}
		LOGGER.warn("shader_fallback: no vanilla post effect named {} is available to replace the broken one", id, cause);
	}

	private static @Nullable VanillaResourceCache cache() {
		if (!enabled()) {
			return null;
		}
		VanillaResourceCache cached = vanillaCache;

		if (cached != null) {
			return cached;
		}

		try {
			MinecraftClient client = MinecraftClient.getInstance();

			if (client == null) {
				return null;
			}

			VanillaResourceCache created = new VanillaResourceCache(client.getDefaultResourcePack());
			vanillaCache = created;
			LOGGER.info("shader_fallback: falling back to the built-in pack is enabled");
			return created;
		} catch (Throwable t) {
			LOGGER.warn("shader_fallback: the built-in resource pack is not reachable, no shader can be swapped out", t);
			return null;
		}
	}

	private static void showToast(Text title, Text description) {
		try {
			MinecraftClient client = MinecraftClient.getInstance();

			if (client == null) {
				return;
			}

			ToastManager toastManager = client.getToastManager();

			if (toastManager == null) {
				return;
			}

			SystemToast.show(toastManager, SystemToast.Type.PACK_LOAD_FAILURE, title, description);
		} catch (Throwable t) {
			LOGGER.warn("shader_fallback: could not show the fallback notification", t);
		}
	}
}
