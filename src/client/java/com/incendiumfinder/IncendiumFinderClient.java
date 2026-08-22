package com.incendiumfinder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

/**
 * Kliensoldali belépési pont.
 * A mod NEM módosít semmit a szerveren / más játékosoknál - kizárólag a saját
 * kliens képernyőjén rajzol ki extra információt (HUD nyíl + glow keret),
 * és csak akkor tud pontosan struktúrát keresni, ha a helyi (singleplayer)
 * integrált szerverhez van hozzáférés.
 */
public class IncendiumFinderClient implements ClientModInitializer {

	// Ide írd a keresett struktúrák namespace-ét. Az Incendium mod
	// struktúráinak azonosítója jellemzően "incendium:..." formátumú.
	public static final String TARGET_NAMESPACE = "incendium";

	// Milyen gyakran keressünk újra (tick-ekben). 100 tick = 5 másodperc.
	private static final int SEARCH_INTERVAL_TICKS = 100;

	private static int tickCounter = 0;

	@Override
	public void onInitializeClient() {
		StructureLocator locator = new StructureLocator(TARGET_NAMESPACE);

		// Időzített keresés, hogy ne terheljük feleslegesen a klienst minden tick-ben.
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null || client.world == null) {
				return;
			}
			tickCounter++;
			if (tickCounter >= SEARCH_INTERVAL_TICKS) {
				tickCounter = 0;
				locator.refresh(client);
			}
		});

		// HUD iránytű/nyíl kirajzolása.
		HudRenderCallback.EVENT.register((drawContext, tickCounterObj) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.player == null || client.options.hudHidden) {
				return;
			}
			HudCompassRenderer.render(drawContext, client, locator.getLastResult());
		});

		// Világban rajzolt, falon átlátszó glow keret, ha a struktúra chunkja
		// már generálva van és van pontos bounding box-unk.
		WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
			StructureLocator.Result result = locator.getLastResult();
			if (result != null && result.boundingBox() != null) {
				GlowBoxRenderer.render(context, result.boundingBox());
			}
		});
	}
}
