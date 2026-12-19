package dev.processdetails.reload;

import java.util.List;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.VideoWarningManager;
import net.minecraft.resource.ResourceReload;
import net.minecraft.text.Text;

/**
 * Detail lines for the vanilla GPU warnlist reloader (Fabric's
 * "minecraft:private/class_5407"): preparation state, active warnings, and
 * whether the warning screen will appear.
 *
 * <p>The warnlist is only evaluated on the OpenGL backend, which is the most
 * common reason for "why is this always empty".</p>
 */
public final class GpuWarnlistStatus {
	private GpuWarnlistStatus() {
	}

	public static void appendLines(List<Text> lines, ResourceReload reload) {
		VideoWarningManager manager = MinecraftClient.getInstance().getVideoWarningManager();
		GpuDevice device = RenderSystem.tryGetDevice();
		String backend = device != null ? device.getBackendName() : "?";

		if (!"OpenGL".equals(backend)) {
			lines.add(Text.translatable("process-details.gpu.line.inactive", backend));
			return;
		}

		int count = activeWarnings(manager);
		Text countText = count == 0
				? Text.translatable("process-details.gpu.count.none")
				: Text.translatable(count == 1 ? "process-details.gpu.count.one" : "process-details.gpu.count.many", count);
		lines.add(Text.translatable(
				reload.isComplete() ? "process-details.gpu.line.main.done" : "process-details.gpu.line.main.reloading",
				countText
		));

		addWarningLine(lines, "renderer", manager.getRendererWarning());
		addWarningLine(lines, "version", manager.getVersionWarning());
		addWarningLine(lines, "vendor", manager.getVendorWarning());

		if (manager.canWarn()) {
			lines.add(Text.translatable("process-details.gpu.line.willshow"));
		}
	}

	private static int activeWarnings(VideoWarningManager manager) {
		int count = 0;
		if (manager.getRendererWarning() != null) {
			count++;
		}
		if (manager.getVersionWarning() != null) {
			count++;
		}
		if (manager.getVendorWarning() != null) {
			count++;
		}
		return count;
	}

	private static void addWarningLine(List<Text> lines, String kind, String matched) {
		if (matched != null) {
			lines.add(Text.translatable("process-details.gpu.line.warning", Text.translatable("process-details.gpu.kind." + kind), matched));
		}
	}
}
