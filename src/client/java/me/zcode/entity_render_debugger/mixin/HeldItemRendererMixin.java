package me.zcode.entity_render_debugger.mixin;

import me.zcode.entity_render_debugger.IncidentCenter;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Guards the first-person hand/arm pass of {@code HeldItemRenderer} (the local player's own
 * arms, i.e. {@code net.minecraft.class_1007.method_4220} / {@code method_4221}):
 *
 * <p>{@code renderArm} and {@code renderArmHoldingItem} both do
 * {@code entityRenderDispatcher.getPlayerRenderer(client.player)} without a null check and then
 * dereference the result, so a missing player renderer (avatar renderer maps not built yet during
 * startup / a resource reload, or a failed {@code reloadPlayerRenderers}) NPEs the whole frame
 * here. A throwing {@code renderRightArm} / {@code renderLeftArm} (broken arm model, missing skin
 * texture layer, modded renderer) crashes the frame as well. Both cases are reported and the arm
 * is skipped instead of closing the client.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	private static final String RENDER_RIGHT_ARM =
			"Lnet/minecraft/client/render/entity/PlayerEntityRenderer;renderRightArm"
					+ "(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;"
					+ "ILnet/minecraft/util/Identifier;Z)V";
	private static final String RENDER_LEFT_ARM =
			"Lnet/minecraft/client/render/entity/PlayerEntityRenderer;renderLeftArm"
					+ "(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;"
					+ "ILnet/minecraft/util/Identifier;Z)V";

	@Redirect(method = "renderArm", at = @At(value = "INVOKE", target = RENDER_RIGHT_ARM))
	private void erd$guardRenderRightArmInRenderArm(@Nullable PlayerEntityRenderer<?> renderer, MatrixStack matrices,
			OrderedRenderCommandQueue queue, int light, Identifier texture, boolean sleeveVisible) {
		this.erd$renderRightArm(renderer, matrices, queue, light, texture, sleeveVisible);
	}

	@Redirect(method = "renderArm", at = @At(value = "INVOKE", target = RENDER_LEFT_ARM))
	private void erd$guardRenderLeftArmInRenderArm(@Nullable PlayerEntityRenderer<?> renderer, MatrixStack matrices,
			OrderedRenderCommandQueue queue, int light, Identifier texture, boolean sleeveVisible) {
		this.erd$renderLeftArm(renderer, matrices, queue, light, texture, sleeveVisible);
	}

	@Redirect(method = "renderArmHoldingItem", at = @At(value = "INVOKE", target = RENDER_RIGHT_ARM))
	private void erd$guardRenderRightArmHoldingItem(@Nullable PlayerEntityRenderer<?> renderer, MatrixStack matrices,
			OrderedRenderCommandQueue queue, int light, Identifier texture, boolean sleeveVisible) {
		this.erd$renderRightArm(renderer, matrices, queue, light, texture, sleeveVisible);
	}

	@Redirect(method = "renderArmHoldingItem", at = @At(value = "INVOKE", target = RENDER_LEFT_ARM))
	private void erd$guardRenderLeftArmHoldingItem(@Nullable PlayerEntityRenderer<?> renderer, MatrixStack matrices,
			OrderedRenderCommandQueue queue, int light, Identifier texture, boolean sleeveVisible) {
		this.erd$renderLeftArm(renderer, matrices, queue, light, texture, sleeveVisible);
	}

	private void erd$renderRightArm(@Nullable PlayerEntityRenderer<?> renderer, MatrixStack matrices,
			OrderedRenderCommandQueue queue, int light, Identifier texture, boolean sleeveVisible) {
		if (!IncidentCenter.isEnabled()) {
			renderer.renderRightArm(matrices, queue, light, texture, sleeveVisible);
			return;
		}
		if (renderer == null) {
			IncidentCenter.onPlayerHandRenderFailure(null, "right arm (renderRightArm / method_4220)", null);
			return;
		}
		try {
			renderer.renderRightArm(matrices, queue, light, texture, sleeveVisible);
		} catch (Throwable throwable) {
			IncidentCenter.onPlayerHandRenderFailure(renderer, "right arm (renderRightArm / method_4220)", throwable);
		}
	}

	private void erd$renderLeftArm(@Nullable PlayerEntityRenderer<?> renderer, MatrixStack matrices,
			OrderedRenderCommandQueue queue, int light, Identifier texture, boolean sleeveVisible) {
		if (!IncidentCenter.isEnabled()) {
			renderer.renderLeftArm(matrices, queue, light, texture, sleeveVisible);
			return;
		}
		if (renderer == null) {
			IncidentCenter.onPlayerHandRenderFailure(null, "left arm (renderLeftArm / method_4221)", null);
			return;
		}
		try {
			renderer.renderLeftArm(matrices, queue, light, texture, sleeveVisible);
		} catch (Throwable throwable) {
			IncidentCenter.onPlayerHandRenderFailure(renderer, "left arm (renderLeftArm / method_4221)", throwable);
		}
	}
}
