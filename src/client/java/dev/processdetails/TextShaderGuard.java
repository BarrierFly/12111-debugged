package dev.processdetails;

import java.io.IOException;
import java.io.Reader;
import java.util.stream.Collectors;

import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.ShaderLoader;
import net.minecraft.client.gl.ShaderSourceGetter;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceFactory;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourcePack;
import net.minecraft.util.Identifier;
import org.apache.commons.io.IOUtils;

/**
 * Keeps the GUI text render pipeline usable even while the shader loader's
 * shader source cache is still empty.
 *
 * <p>Vanilla preloads only {@code pipeline/gui} and {@code pipeline/gui_textured}
 * from the vanilla pack ({@code GameRenderer#preloadPrograms}); the text
 * pipeline {@code pipeline/gui_text} compiles lazily on the first text draw.
 * Before {@link ShaderLoader}'s first apply of a session its source cache is
 * empty, so that lazy compile fails with "Couldn't find source for ... shader",
 * the invalid pipeline stays cached in the device until the next pipeline-cache
 * clear, and every font draw silently no-ops afterwards. Precompiling gui_text
 * here — mirroring preloadPrograms, but from the current pack stack with a
 * vanilla-pack fallback — keeps the pipeline valid from the first overlay frame
 * on, so the detail lines render as soon as fonts are available instead of
 * disappearing for the rest of the load.</p>
 */
public final class TextShaderGuard {
	private static boolean episodeLogged;
	private static boolean precompileSucceeded;

	private TextShaderGuard() {
	}

	public static void ensureTextPipeline() {
		GpuDevice device = RenderSystem.tryGetDevice();
		if (device == null) {
			return;
		}

		RenderPipeline guiText = RenderPipelines.GUI_TEXT;
		ShaderLoader shaderLoader = MinecraftClient.getInstance().getShaderLoader();
		if (shaderLoader.getSource(guiText.getVertexShader(), ShaderType.VERTEX) != null) {
			episodeLogged = false;
			precompileSucceeded = false;
			return;
		}

		if (precompileSucceeded) {
			return;
		}

		CompiledRenderPipeline compiled = device.precompilePipeline(guiText, shaderSource(MinecraftClient.getInstance()));
		if (compiled.isValid()) {
			precompileSucceeded = true;
			ProcessDetails.LOGGER.info(
					"Precompiled {} from the current pack stack because the shader loader has no shader sources yet; overlay text will render once fonts are applied",
					guiText.getLocation());
			return;
		}

		if (!episodeLogged) {
			episodeLogged = true;
			ProcessDetails.LOGGER.warn(
					"{} is still invalid after precompiling; overlay text cannot render until the next shader reload. Shader diagnostics follow",
					guiText.getLocation());
			logShaderDiagnostics(MinecraftClient.getInstance());
		}
	}

	private static ShaderSourceGetter shaderSource(MinecraftClient minecraft) {
		ResourceManager resources = minecraft.getResourceManager();
		ResourceFactory vanilla = minecraft.getDefaultResourcePack().getFactory();
		return (identifier, shaderType) -> {
			String source = read(resources, identifier, shaderType);
			return source != null ? source : read(vanilla, identifier, shaderType);
		};
	}

	private static String read(ResourceFactory provider, Identifier shaderId, ShaderType shaderType) {
		Resource resource = provider.getResource(shaderType.idConverter().toResourcePath(shaderId)).orElse(null);
		if (resource == null) {
			return null;
		}
		try (Reader reader = resource.getReader()) {
			return IOUtils.toString(reader);
		} catch (IOException failure) {
			ProcessDetails.LOGGER.warn("Failed to read shader source {} for precompilation", shaderId, failure);
			return null;
		}
	}

	private static void logShaderDiagnostics(MinecraftClient minecraft) {
		try {
			ResourceManager resources = minecraft.getResourceManager();
			String packs = resources.streamResourcePacks().map(ResourcePack::getId).collect(Collectors.joining(" > "));
			ProcessDetails.LOGGER.info("Shader diagnostics: effective packs, first has highest priority: {}", packs);
			logShaderFile(resources, "core/rendertype_text.vsh");
			logShaderFile(resources, "core/rendertype_text.fsh");
		} catch (Throwable failure) {
			ProcessDetails.LOGGER.error("Shader diagnostics failed", failure);
		}
	}

	private static void logShaderFile(ResourceManager resources, String path) {
		Resource resource = resources.getResource(Identifier.ofVanilla("shaders/" + path)).orElse(null);
		if (resource == null) {
			ProcessDetails.LOGGER.info("Shader diagnostics: shaders/{} is not present in the current pack stack", path);
		} else {
			ProcessDetails.LOGGER.info("Shader diagnostics: shaders/{} is served by pack '{}'", path, resource.getPackId());
		}
	}
}
