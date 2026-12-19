package people.fly.client.viafabricaoutodebug.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Applies the ViaFabric / ViaVersion mixins only when the corresponding mods are installed, so the
 * mod works (and does not crash) without ViaFabric. ViaFabric 1.21.11 ships its common code under
 * the "viafabric" mod id plus the version-specific "viafabric-mc12111" module, so the shared hooks
 * accept either id (together with "viaversion"). The Minecraft disconnect-handler mixins are gated
 * on ViaFabric as well because they only produce output for a captured ViaFabric decision.
 */
public class ViaFabricAutoDebugMixinPlugin implements IMixinConfigPlugin {
	private static final String PROVIDER_MIXIN = "AbstractFabricVersionProviderMixin";
	private static final String PROTOCOL_UTILS_MIXIN = "ProtocolUtilsMixin";
	private static final String AUTO_DETECTOR_MIXIN = "ProtocolAutoDetectorMixin";

	private boolean viaFabricPresent;
	private boolean viaFabricMc12111Present;
	private boolean viaVersionPresent;

	@Override
	public void onLoad(String mixinPackage) {
		FabricLoader loader = FabricLoader.getInstance();
		this.viaFabricPresent = loader.isModLoaded("viafabric");
		this.viaFabricMc12111Present = loader.isModLoaded("viafabric-mc12111");
		this.viaVersionPresent = loader.isModLoaded("viaversion");
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		if (mixinClassName.endsWith("." + AUTO_DETECTOR_MIXIN)) {
			// ProtocolAutoDetector lives in the 1.21.11-specific ViaFabric module.
			return this.viaFabricMc12111Present && this.viaVersionPresent;
		}
		if (mixinClassName.endsWith("." + PROVIDER_MIXIN) || mixinClassName.endsWith("." + PROTOCOL_UTILS_MIXIN)) {
			// AbstractFabricVersionProvider / ProtocolUtils live in the ViaFabric common code, which is
			// provided by the "viafabric" mod and (for 1.21.11) by the "viafabric-mc12111" module.
			return (this.viaFabricPresent || this.viaFabricMc12111Present) && this.viaVersionPresent;
		}
		// ClientLoginNetworkHandlerMixin / ClientCommonNetworkHandlerMixin: harmless without ViaFabric,
		// but there is nothing to report then, so skip them unless ViaFabric + ViaVersion are present.
		return (this.viaFabricPresent || this.viaFabricMc12111Present) && this.viaVersionPresent;
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
