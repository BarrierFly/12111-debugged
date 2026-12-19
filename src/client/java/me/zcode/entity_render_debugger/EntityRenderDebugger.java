package me.zcode.entity_render_debugger;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import people.fly.OneTwoOneOneOneDebugged;

/**
 * Entity Render Debugger — merged from entity-renderer-debugger (missing entity renderer
 * reporting by Fallen_Breath) and particle-render-monitor (particle failure interception).
 *
 * <p>Prevents client crashes caused by broken entity rendering — including every call of
 * {@code net.minecraft.class_898.method_3950} (EntityRenderManager#shouldRender),
 * {@code method_23839} (EntityRenderManager#getLight, used by GameRenderer#renderHand) and
 * {@code net.minecraft.class_1007.method_4220} / {@code method_4221} (the local player's
 * first-person arms) — by server entity spawn packets that fail to apply
 * ({@code ClientPlayNetworkHandler#onEntitySpawn}, e.g. newly spawned villagers of new chunks,
 * where vanilla disconnects the client) and by broken particle creation/ticking/rendering. At the
 * end of every resource reload it also audits the monitored resources (entity renderer factories,
 * particle sprite sets, particle factories) and reports anything missing with full attribution.
 * Core info goes to the client chat and the log, and a detailed root-cause report is written to
 * {@code <game dir>/entity_render_debugger/reports/}.
 *
 * <p>This module is initialized by the unified client entrypoint
 * ({@code people.fly.client.OneTwoOneOneOneDebuggedClient}). Its options live in the unified
 * configuration ({@code config/debugging-12111.json}, section {@code entityRenderDebugger}).
 */
public final class EntityRenderDebugger {
	/** Feature id; kept for the translation keys and the report directory ({@code entity_render_debugger/reports}). */
	public static final String MOD_ID = "entity_render_debugger";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final String MOD_VERSION = FabricLoader.getInstance()
			.getModContainer(OneTwoOneOneOneDebugged.MOD_ID)
			.map(container -> container.getMetadata().getVersion().getFriendlyString())
			.orElse("?");

	private EntityRenderDebugger() {
	}

	/** Called from the unified client entrypoint; the feature stays live-togglable through the config. */
	public static void init() {
		IncidentCenter.init();
		LOGGER.info("[ERD] initialized: {}", DebugConfig.describe());
	}
}
