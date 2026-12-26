package people.fly.client;

import com.fireworkmonitor.client.FireworkUseMonitorClient;
import dev.glerrorchat.GlErrorChatClient;
import dev.opencode.shaderfallback.ShaderFallbackClient;
import dev.processdetails.ProcessDetails;
import me.zcode.entity_render_debugger.EntityRenderDebugger;
import net.fabricmc.api.ClientModInitializer;
import people.fly.client.disconnectdebug.DisconnectDebugClient;
import people.fly.client.forwardstate.ForwardStateNotifyClient;
import people.fly.client.litematicaeasyplace.LitematicaEasyPlaceClient;
import people.fly.client.slotdebug.SlotClickDebugClient;
import people.fly.client.viafabricaoutodebug.ViaFabricAutoDebugClient;
import people.fly.client.viafabricautowait.ViaFabricAutoWaitClient;
import people.fly.config.DebuggedConfig;
import peoplecanfly.entitysyncdebug.client.EntitySyncDebugClient;
import peoplecanfly.preventrequestforstoppedserver.PreventRequestForStoppedServer;

/**
 * Unified client entrypoint of {@code debugging-12111}. It initializes every integrated debug
 * feature; each feature checks its own {@code enabled} switch (and parameters) in the unified
 * configuration at runtime, so features can be toggled live from the config screen.
 */
public class OneTwoOneOneOneDebuggedClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DebuggedConfig.get();

		// Entity render debugger (entity renderer / particle / spawn-sync guards and audits)
		EntityRenderDebugger.init();

		// Entity sync debug (singleplayer server-tracked entity check + /entitysyncdebug command)
		new EntitySyncDebugClient().onInitializeClient();

		// Prevent requests for a stopped integrated server
		new PreventRequestForStoppedServer().onInitialize();

		// Shader fallback (broken resource pack shaders fall back to vanilla)
		new ShaderFallbackClient().onInitializeClient();

		// GL error chat (reports OpenGL errors polled by vanilla or raw LWJGL calls)
		new GlErrorChatClient().onInitializeClient();

		// Process details (resource reload, world save and optional Xaero map loading details)
		new ProcessDetails().onInitializeClient();

		// Firework use monitor client observer (programmatic client-side rocket uses)
		new FireworkUseMonitorClient().onInitializeClient();

		// Inventory slot click/pickup highlight and mismatch warning
		new SlotClickDebugClient().onInitializeClient();

		// Forward state interruption notification (forward key released / screen opened / mod change)
		new ForwardStateNotifyClient().onInitializeClient();

		// Optional Litematica integration: report why easy place mode was turned on
		new LitematicaEasyPlaceClient().onInitializeClient();

		// Optional ViaFabric integration: report the auto-mode version decision on version mismatch disconnects
		new ViaFabricAutoDebugClient().onInitializeClient();

		// Optional ViaFabric integration: wait for auto-mode detection instead of using null when incomplete
		new ViaFabricAutoWaitClient().onInitializeClient();

		// Disconnect debug (disconnect signals and timing on the disconnect screen)
		new DisconnectDebugClient().onInitializeClient();
	}
}
