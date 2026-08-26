package com.incendiumfinder;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;

public final class BeamRenderer {

	private BeamRenderer() {
	}

	private static final int MIN_Y = -64;
	private static final int MAX_Y = 320;
	private static final double HALF_WIDTH = 0.5;

	public static void render(DrawContext drawContext, BlockPos target) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.getCameraEntity() == null) {
			return;
		}

		Vec3d cameraPos = client.getCameraEntity().getEyePos();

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

		Matrix4f matrix = new Matrix4f();

		float r = 1.0f, g = 0.55f, b = 0.0f, a = 0.9f;

		line(buffer, matrix, x - HALF_WIDTH, yMin, z - HALF_WIDTH, x - HALF_WIDTH, yMax, z - HALF_WIDTH, r, g, b, a);
		line(buffer, matrix, x + HALF_WIDTH, yMin, z - HALF_WIDTH, x + HALF_WIDTH, yMax, z - HALF_WIDTH, r, g, b, a);
		line(buffer, matrix, x + HALF_WIDTH, yMin, z + HALF_WIDTH, x + HALF_WIDTH, yMax, z + HALF_WIDTH, r, g, b, a);
		line(buffer, matrix, x - HALF_WIDTH, yMin, z + HALF_WIDTH, x - HALF_WIDTH, yMax, z + HALF_WIDTH, r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.end());

		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}

	private static void line(BufferBuilder buffer, Matrix4f matrix,
							  double x1, double y1, double z1, double x2, double y2, double z2,
							  float r, float g, float b, float a) {
		buffer.vertex(matrix, (float) x1, (float) y1, (float) z1).color(r, g, b, a);
		buffer.vertex(matrix, (float) x2, (float) y2, (float) z2).color(r, g, b, a);
	}
}
