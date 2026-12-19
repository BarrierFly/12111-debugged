package com.fireworkmonitor.mixins;

import com.fireworkmonitor.FireworkUseContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.command.SummonCommand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code /summon firework_rocket} is reported as an abnormal source.
 */
@Mixin(SummonCommand.class)
public abstract class SummonCommandMixin
{
	private static final String TARGET =
			"summon(Lnet/minecraft/server/command/ServerCommandSource;Lnet/minecraft/registry/entry/RegistryEntry$Reference;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/nbt/NbtCompound;Z)Lnet/minecraft/entity/Entity;";

	@Inject(method = TARGET, at = @At("HEAD"))
	private static void fum$onCreateEntity(ServerCommandSource source, RegistryEntry.Reference<EntityType<?>> type, Vec3d pos, NbtCompound tag, boolean randomizeProperties, CallbackInfoReturnable<Entity> cir)
	{
		if (type.value() == EntityType.FIREWORK_ROCKET)
		{
			FireworkUseContext.push(FireworkUseContext.Source.COMMAND, source.getPlayer(), null, BlockPos.ofFloored(pos), null,
					FireworkUseContext.currentTick(source.getWorld()));
		}
	}

	@Inject(method = TARGET, at = @At("RETURN"))
	private static void fum$afterCreateEntity(ServerCommandSource source, RegistryEntry.Reference<EntityType<?>> type, Vec3d pos, NbtCompound tag, boolean randomizeProperties, CallbackInfoReturnable<Entity> cir)
	{
		if (type.value() == EntityType.FIREWORK_ROCKET)
		{
			FireworkUseContext.clear();
		}
	}
}
