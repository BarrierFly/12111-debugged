package dev.opencode.shaderfallback;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.gl.GlImportProcessor;
import net.minecraft.client.gl.PostEffectPipeline;
import net.minecraft.resource.DefaultResourcePack;
import net.minecraft.resource.ResourceFinder;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.path.PathUtil;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Reads pristine copies of the assets the game ships with straight out of
 * {@link DefaultResourcePack}, i.e. the built-in pack exposed by
 * {@code MinecraftClient.getDefaultResourcePack()}.
 *
 * <p>The built-in pack is deliberately used instead of a second pass over the reloadable
 * {@code ResourceManager}. The reloadable manager is closed and rebuilt by
 * {@code ReloadableResourceManager.createReload} on the main thread while background
 * preparation tasks may still be reading from it, and recovering the built-in copy of an
 * overridden resource is only possible through {@code findAllResources}, which walks the raw
 * {@code ZipFile} entry index of every pack. That combination reliably ends in
 * {@code IllegalStateException: zip file closed}. The built-in pack has the lifetime of the
 * client and never takes part in that lifecycle.
 *
 * <p>Everything here is lazy and cached, so nothing is read until the game actually asks
 * for a shader that the active resource packs failed to provide.
 */
public final class VanillaResourceCache {
	private static final Logger LOGGER = LogUtils.getLogger();

	private static final ResourceFinder POST_EFFECT_FINDER = ResourceFinder.json("post_effect");

	private final DefaultResourcePack pack;
	private final Map<String, String> shaders = new ConcurrentHashMap<>();
	private final Set<String> missingShaders = ConcurrentHashMap.newKeySet();
	private final Map<Identifier, PostEffectPipeline> postEffects = new ConcurrentHashMap<>();
	private final Set<Identifier> missingPostEffects = ConcurrentHashMap.newKeySet();

	public VanillaResourceCache(DefaultResourcePack pack) {
		this.pack = pack;
	}

	/**
	 * @return the preprocessed vanilla source for {@code id}, or {@code null} when the game
	 *         does not ship that shader. Never throws: this is reached from the render thread,
	 *         where vanilla would simply have returned {@code null} as well.
	 */
	public @Nullable String shaderSource(Identifier id, ShaderType type) {
		String key = id + "/" + type.getName();
		String cached = this.shaders.get(key);

		if (cached != null) {
			return cached;
		}

		if (this.missingShaders.contains(key)) {
			return null;
		}

		try {
			// The conversion is shader id -> file id. The reverse direction strips "shaders/"
			// and the extension off with substring, which throws for any id the game does not
			// ship under the built-in shaders directory (for example a pipeline that references
			// "minecraft:position").
			Identifier fileId = type.idConverter().toResourcePath(id);
			String raw = this.read(fileId);

			if (raw == null) {
				this.missingShaders.add(key);
				return null;
			}

			String processed = String.join("", this.createImportProcessor(fileId).readSource(raw));
			this.shaders.put(key, processed);
			LOGGER.info("shader_fallback: loaded the vanilla shader {} ({}) as a fallback candidate", id, type.getName());
			return processed;
		} catch (Throwable e) {
			LOGGER.warn("shader_fallback: the vanilla shader {} ({}) could not be loaded, it will not be used as a fallback", id, type.getName(), e);
			this.missingShaders.add(key);
			return null;
		}
	}

	/** @return the vanilla post effect chain with the given id, or {@code null} if the game does not ship one */
	public @Nullable PostEffectPipeline postEffect(Identifier id) {
		PostEffectPipeline cached = this.postEffects.get(id);

		if (cached != null) {
			return cached;
		}

		if (this.missingPostEffects.contains(id)) {
			return null;
		}

		try {
			String json = this.read(POST_EFFECT_FINDER.toResourcePath(id));

			if (json == null) {
				this.missingPostEffects.add(id);
				return null;
			}

			JsonElement element = JsonParser.parseString(json);
			PostEffectPipeline pipeline = PostEffectPipeline.CODEC.parse(JsonOps.INSTANCE, element).getOrThrow(JsonSyntaxException::new);
			this.postEffects.put(id, pipeline);
			return pipeline;
		} catch (Throwable e) {
			LOGGER.warn("shader_fallback: the vanilla post effect {} could not be loaded, it will not be used as a fallback", id, e);
			this.missingPostEffects.add(id);
			return null;
		}
	}

	private @Nullable String read(Identifier fileId) {
		try (InputStream stream = this.pack.open(ResourceType.CLIENT_RESOURCES, fileId).get()) {
			return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException | RuntimeException e) {
			LOGGER.debug("shader_fallback: {} does not exist in the built-in pack", fileId, e);
			return null;
		}
	}

	/**
	 * A copy of {@code ShaderLoader.createImportProcessor}, which is private. It resolves
	 * {@code #moj_import "relative.glsl"} against the importing shader's own directory and
	 * {@code #moj_import <namespace:name.glsl>} against {@code shaders/include/}.
	 */
	private GlImportProcessor createImportProcessor(Identifier fileId) {
		Identifier base = fileId.withPath(PathUtil::getPosixFullPath);

		return new GlImportProcessor() {
			private final Set<Identifier> processed = new HashSet<>();

			@Override
			public @Nullable String loadImport(boolean quoted, String path) {
				Identifier target;

				if (quoted) {
					target = base.withPath(directory -> PathUtil.normalizeToPosix(directory + path));
				} else {
					try {
						target = Identifier.of(path).withPrefixedPath("shaders/include/");
					} catch (RuntimeException e) {
						LOGGER.error("shader_fallback: malformed GLSL import {}: {}", path, e.getMessage());
						return "#error " + e.getMessage();
					}
				}

				if (!this.processed.add(target)) {
					return null;
				}

				String content = VanillaResourceCache.this.read(target);

				if (content == null) {
					return "#error could not open GLSL import " + target;
				}

				return content;
			}
		};
	}
}
