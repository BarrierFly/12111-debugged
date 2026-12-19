package dev.processdetails.mixin;

import java.util.Map;

import net.minecraft.client.texture.AtlasManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the atlas id set of {@link AtlasManager} so the detail lines can
 * enumerate the atlases of the live reload. The value type
 * ({@code AtlasManager.Entry}) is package private, so only the map keys
 * are ever used and the accessor keeps the wildcard out of the mixin source.
 */
@Mixin(AtlasManager.class)
public interface AtlasManagerAccessor {
	@Accessor("entriesByDefinitionId")
	Map<Identifier, ?> processdetails$getAtlasById();
}
