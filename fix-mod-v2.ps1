# Incendium Finder - automatikus frissito szkript (v2 - BOM nelkuli iras)
# Ezt a szkriptet a projekt mappajaban (incendium-finder) kell futtatni.

$ErrorActionPreference = "Stop"

$baseDir = "src\client\java\com\incendiumfinder"

if (-not (Test-Path $baseDir)) {
    Write-Host "HIBA: Nem talalom a(z) '$baseDir' mappat." -ForegroundColor Red
    Write-Host "Biztosan az incendium-finder mappaban vagy? Aktualis hely: $(Get-Location)" -ForegroundColor Red
    exit 1
}

# Segedfuggveny: fajl irasa UTF-8-ban, BOM (lathatatlan jelolo karakter) NELKUL.
# A Java fordito nem szereti a BOM-ot, ezert ezt kulon kell kezelni.
function Write-Utf8NoBom {
    param(
        [string]$Path,
        [string]$Content
    )
    $encoding = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($Path, $Content, $encoding)
}

Write-Host "Regi GlowBoxRenderer.java torlese (ha van)..." -ForegroundColor Cyan
$oldFile = Join-Path $baseDir "GlowBoxRenderer.java"
if (Test-Path $oldFile) {
    Remove-Item $oldFile
}

Write-Host "StructureLocator.java irasa..." -ForegroundColor Cyan
$structureLocator = @'
package com.incendiumfinder;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StructureLocator {

	private final String targetNamespace;

	private static final Pattern COORD_PATTERN =
			Pattern.compile("[\\[(]\\s*(-?\\d+)\\s*,\\s*(?:~|-?\\d+)\\s*,\\s*(-?\\d+)\\s*[\\])]");

	private final Deque<Identifier> queue = new ArrayDeque<>();
	private Identifier awaiting;
	private int ticksSinceSent;
	private static final int RESPONSE_TIMEOUT_TICKS = 100;

	private volatile Result lastResult;
	private Result bestThisPass;

	public StructureLocator(String targetNamespace) {
		this.targetNamespace = targetNamespace;
	}

	public Result getLastResult() {
		return lastResult;
	}

	public void registerMessageListener() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (awaiting == null) {
				return;
			}
			String plain = message.getString();
			Matcher matcher = COORD_PATTERN.matcher(plain);
			if (matcher.find()) {
				int x = Integer.parseInt(matcher.group(1));
				int z = Integer.parseInt(matcher.group(2));
				MinecraftClient client = MinecraftClient.getInstance();
				BlockPos playerPos = client.player != null ? client.player.getBlockPos() : BlockPos.ORIGIN;
				BlockPos pos = new BlockPos(x, playerPos.getY(), z);

				Result candidate = new Result(awaiting.toString(), pos);
				if (bestThisPass == null || distSq(candidate.pos(), playerPos) < distSq(bestThisPass.pos(), playerPos)) {
					bestThisPass = candidate;
				}
			}
			awaiting = null;
		});
	}

	private static double distSq(BlockPos a, BlockPos b) {
		double dx = a.getX() - b.getX();
		double dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz;
	}

	public void startSearch(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return;
		}
		if (!queue.isEmpty() || awaiting != null) {
			return;
		}

		Registry<net.minecraft.world.gen.structure.Structure> structureRegistry =
				client.world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);

		List<Identifier> matches = new ArrayList<>();
		structureRegistry.getIds().forEach(id -> {
			if (id.getNamespace().equals(targetNamespace)) {
				matches.add(id);
			}
		});

		if (matches.isEmpty()) {
			lastResult = null;
			return;
		}

		bestThisPass = null;
		queue.addAll(matches);
		sendNext(client);
	}

	public void tick(MinecraftClient client) {
		if (awaiting != null) {
			ticksSinceSent++;
			if (ticksSinceSent > RESPONSE_TIMEOUT_TICKS) {
				awaiting = null;
				sendNext(client);
			}
			return;
		}
		if (!queue.isEmpty()) {
			sendNext(client);
		} else if (bestThisPass != null) {
			lastResult = bestThisPass;
			bestThisPass = null;
		}
	}

	private void sendNext(MinecraftClient client) {
		Identifier next = queue.poll();
		if (next == null) {
			return;
		}
		if (client.player == null || client.getNetworkHandler() == null) {
			queue.clear();
			return;
		}
		awaiting = next;
		ticksSinceSent = 0;
		client.getNetworkHandler().sendCommand("locate structure " + next);
	}

	public record Result(String structureId, BlockPos pos) {
	}
}
'@
Write-Utf8NoBom -Path (Join-Path $baseDir "StructureLocator.java") -Content $structureLocator

Write-Host "BeamRenderer.java irasa..." -ForegroundColor Cyan
$beamRenderer = @'
package com.incendiumfinder;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class BeamRenderer {

	private BeamRenderer() {
	}

	private static final int MIN_Y = -64;
	private static final int MAX_Y = 320;
	private static final double HALF_WIDTH = 0.5;

	public static void render(WorldRenderContext context, BlockPos target) {
		Vec3d cameraPos = context.camera().getPos();
		MatrixStack matrices = context.matrixStack();
		if (matrices == null) {
			return;
		}

		double x = target.getX() + 0.5 - cameraPos.x;
		double z = target.getZ() + 0.5 - cameraPos.z;
		double yMin = MIN_Y - cameraPos.y;
		double yMax = MAX_Y - cameraPos.y;

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		RenderSystem.lineWidth(3.0f);

		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

		matrices.push();
		var matrix = matrices.peek().getPositionMatrix();

		float r = 1.0f, g = 0.55f, b = 0.0f, a = 0.9f;

		line(buffer, matrix, x - HALF_WIDTH, yMin, z - HALF_WIDTH, x - HALF_WIDTH, yMax, z - HALF_WIDTH, r, g, b, a);
		line(buffer, matrix, x + HALF_WIDTH, yMin, z - HALF_WIDTH, x + HALF_WIDTH, yMax, z - HALF_WIDTH, r, g, b, a);
		line(buffer, matrix, x + HALF_WIDTH, yMin, z + HALF_WIDTH, x + HALF_WIDTH, yMax, z + HALF_WIDTH, r, g, b, a);
		line(buffer, matrix, x - HALF_WIDTH, yMin, z + HALF_WIDTH, x - HALF_WIDTH, yMax, z + HALF_WIDTH, r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.end());

		matrices.pop();

		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}

	private static void line(BufferBuilder buffer, org.joml.Matrix4f matrix,
							  double x1, double y1, double z1, double x2, double y2, double z2,
							  float r, float g, float b, float a) {
		buffer.vertex(matrix, (float) x1, (float) y1, (float) z1).color(r, g, b, a);
		buffer.vertex(matrix, (float) x2, (float) y2, (float) z2).color(r, g, b, a);
	}
}
'@
Write-Utf8NoBom -Path (Join-Path $baseDir "BeamRenderer.java") -Content $beamRenderer

Write-Host "IncendiumFinderClient.java irasa..." -ForegroundColor Cyan
$clientMain = @'
package com.incendiumfinder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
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
		});

		WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
			StructureLocator.Result result = locator.getLastResult();
			if (result != null) {
				BeamRenderer.render(context, result.pos());
			}
		});
	}
}
'@
Write-Utf8NoBom -Path (Join-Path $baseDir "IncendiumFinderClient.java") -Content $clientMain

Write-Host "Fajlok kesz. Git commit es push..." -ForegroundColor Cyan

git add -A
git commit -m "fix: remove UTF-8 BOM from java files"
git push

Write-Host ""
Write-Host "KESZ! Nezd meg a GitHub repod Actions fulet." -ForegroundColor Green
