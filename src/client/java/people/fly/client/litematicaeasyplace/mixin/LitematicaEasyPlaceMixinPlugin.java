package people.fly.client.litematicaeasyplace.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Applies the malilib {@code ConfigBoolean} mixin only when Litematica (and its malilib dependency)
 * is installed. Without Litematica the target class may not exist at all, so the mixin must be
 * skipped entirely rather than fail during class transformation.
 */
public class LitematicaEasyPlaceMixinPlugin implements IMixinConfigPlugin {
	private boolean litematicaPresent;

	@Override
	public void onLoad(String mixinPackage) {
		FabricLoader loader = FabricLoader.getInstance();
		this.litematicaPresent = loader.isModLoaded("litematica") && loader.isModLoaded("malilib");
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		return this.litematicaPresent;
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
