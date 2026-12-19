package com.fireworkmonitor.client;

import com.fireworkmonitor.FireworkUseMonitor;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.FireworkRocketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import people.fly.config.DebuggedConfig;

/**
 * Gathers the classification for one client-side item use and forwards it to the reporter.
 * Also keeps a client frame counter (incremented from {@code MinecraftClient.tick}).
 *
 * <p>Lives in {@code com.fireworkmonitor.client} rather than next to the mixins in
 * {@code com.fireworkmonitor.mixins.client}: everything under the mixin config's {@code package}
 * prefix is reserved for mixin classes and cannot be loaded as ordinary classes.</p>
 */
public final class ClientUseObserver
{
	private static long clientFrame;

	private ClientUseObserver()
	{
	}

	public static void clientTick()
	{
		if (!DebuggedConfig.get().fireworkUseMonitor.enabled)
		{
			return;
		}
		clientFrame++;
	}

	public static long currentClientFrame()
	{
		return clientFrame;
	}

	public static void observe(PlayerEntity player, Hand hand)
	{
		if (!DebuggedConfig.get().fireworkUseMonitor.enabled)
		{
			return;
		}
		if (player == null)
		{
			return;
		}

		ItemStack stack = player.getStackInHand(hand);
		if (!(stack.getItem() instanceof FireworkRocketItem))
		{
			return;
		}

		boolean physical = ClientPhysicalInputClassifier.isPhysicalInputUse();
		if (physical)
		{
			// Real mouse click / use key: exactly what vanilla players do, never reported.
			return;
		}

		String modFrame = ClientPhysicalInputClassifier.findInitiatorFrame();
		String message = FireworkUseMonitor.handleClientUse(stack,
				new FireworkUseMonitor.ClientUseInfo(false, modFrame, currentClientFrame()));
		if (message == null)
		{
			return;
		}

		if (player instanceof ClientPlayerEntity localPlayer)
		{
			localPlayer.sendMessage(Text.literal(message), true);
		}
	}
}
