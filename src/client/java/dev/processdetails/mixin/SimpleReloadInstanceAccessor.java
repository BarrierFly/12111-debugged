package dev.processdetails.mixin;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.resource.ResourceReloader;
import net.minecraft.resource.SimpleResourceReload;
import net.minecraft.util.Unit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the internals of {@link SimpleResourceReload} so the detailed
 * progress line can report task counts and pending reloaders.
 */
@Mixin(SimpleResourceReload.class)
public interface SimpleReloadInstanceAccessor {
	@Accessor("toPrepareCount")
	AtomicInteger processdetails$getToPrepareCount();

	@Accessor("preparedCount")
	AtomicInteger processdetails$getPreparedCount();

	@Accessor("toApplyCount")
	AtomicInteger processdetails$getToApplyCount();

	@Accessor("appliedCount")
	AtomicInteger processdetails$getAppliedCount();

	@Accessor("waitingReloaders")
	Set<ResourceReloader> processdetails$getWaitingReloaders();

	@Accessor("prepareStageFuture")
	CompletableFuture<Unit> processdetails$getPrepareStageFuture();
}
