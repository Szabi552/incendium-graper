package com.incendiumfinder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

public class IncendiumFinderClient implements ClientModInitializer {

	public static final String TARGET_NAMESPACE = "incendium";
	private static final int SEARCH_INTERVAL_TICKS = 200;
	private static int tickCounter = SEARCH_INTERVAL_TICKS;

	@Override
	public void onInitializeClient() {
		StructureLocator locator = new StructureLocator(TARGET_NAMESPACE);
		locator.registerMessageListener();

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null || client.world == null) {
				return;
			}
			locator.tick(client);

			tickCounter++;
			if (tickCounter >= SEARCH_INTERVAL_TICKS) {
				tickCounter = 0;
				locator.startSearch(client);
			}
		});

		HudRenderCallback.EVENT.register((drawContext, tickCounterObj) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.player == null || client.options.hudHidden) {
				return;
			}
			HudCompassRenderer.render(drawContext, client, locator.getLastResult());
			
			// Render beam in HUD context as alternative
			StructureLocator.Result result = locator.getLastResult();
			if (result != null) {
				BeamRenderer.render(drawContext, result.pos());
			}
		});
	}
}
