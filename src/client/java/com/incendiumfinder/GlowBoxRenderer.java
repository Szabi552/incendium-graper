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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Kirajzol egy áttetsző (fal mögött is látható) drótváz-dobozt a struktúra
 * bounding box-a köré. A depth-test kikapcsolásával "átvilágít" a blokkokon,
 * ez adja a kért "fólia" / glow hatást.
 */
public final class GlowBoxRenderer {

	private GlowBoxRenderer() {
	}

	public static void render(WorldRenderContext context, Box box) {
		Vec3d cameraPos = context.camera().getPos();
		MatrixStack matrices = context.matrixStack();
		if (matrices == null) {
			return;
		}

		Box relative = box.offset(-cameraPos.x, -cameraPos.y, -cameraPos.z);

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest(); // ez adja a "falon át is látszik" hatást
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		RenderSystem.lineWidth(3.0f);

		Tessellator tessellator = Tessellator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

		matrices.push();
		var matrix = matrices.peek().getPositionMatrix();

		// Narancssárga, félig átlátszó glow szín.
		float r = 1.0f, g = 0.55f, b = 0.0f, a = 0.9f;

		drawBoxLines(buffer, matrix, relative, r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.end());

		matrices.pop();

		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}

	private static void drawBoxLines(BufferBuilder buffer, org.joml.Matrix4f matrix, Box box,
									  float r, float g, float b, float a) {
		float minX = (float) box.minX, minY = (float) box.minY, minZ = (float) box.minZ;
		float maxX = (float) box.maxX, maxY = (float) box.maxY, maxZ = (float) box.maxZ;

		// Alsó lap
		line(buffer, matrix, minX, minY, minZ, maxX, minY, minZ, r, g, b, a);
		line(buffer, matrix, maxX, minY, minZ, maxX, minY, maxZ, r, g, b, a);
		line(buffer, matrix, maxX, minY, maxZ, minX, minY, maxZ, r, g, b, a);
		line(buffer, matrix, minX, minY, maxZ, minX, minY, minZ, r, g, b, a);

		// Felső lap
		line(buffer, matrix, minX, maxY, minZ, maxX, maxY, minZ, r, g, b, a);
		line(buffer, matrix, maxX, maxY, minZ, maxX, maxY, maxZ, r, g, b, a);
		line(buffer, matrix, maxX, maxY, maxZ, minX, maxY, maxZ, r, g, b, a);
		line(buffer, matrix, minX, maxY, maxZ, minX, maxY, minZ, r, g, b, a);

		// Függőleges élek
		line(buffer, matrix, minX, minY, minZ, minX, maxY, minZ, r, g, b, a);
		line(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ, r, g, b, a);
		line(buffer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, r, g, b, a);
		line(buffer, matrix, minX, minY, maxZ, minX, maxY, maxZ, r, g, b, a);
	}

	private static void line(BufferBuilder buffer, org.joml.Matrix4f matrix,
							  float x1, float y1, float z1, float x2, float y2, float z2,
							  float r, float g, float b, float a) {
		buffer.vertex(matrix, x1, y1, z1).color(r, g, b, a);
		buffer.vertex(matrix, x2, y2, z2).color(r, g, b, a);
	}
}
