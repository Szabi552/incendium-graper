package com.incendiumfinder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/** Egyszerű, képernyő tetején megjelenő nyíl + szöveg, ami a struktúra irányát mutatja. */
public final class HudCompassRenderer {

	private HudCompassRenderer() {
	}

	public static void render(DrawContext context, MinecraftClient client, StructureLocator.Result result) {
		int screenWidth = client.getWindow().getScaledWidth();

		if (result == null) {
			context.drawTextWithShadow(
					client.textRenderer,
					Text.literal("Incendium struktúra: nincs adat (singleplayer szükséges)"),
					8, 8, 0xAAAAAA
			);
			return;
		}

		BlockPos playerPos = client.player.getBlockPos();
		BlockPos targetPos = result.pos();

		double dx = targetPos.getX() - playerPos.getX();
		double dz = targetPos.getZ() - playerPos.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);

		// Cél iránya fokban (0 = észak, +Z felé nő vanilla koordinátákban).
		double targetAngleDeg = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
		double playerYaw = MathHelper.wrapDegrees(client.player.getYaw());
		double relativeAngle = MathHelper.wrapDegrees(targetAngleDeg - playerYaw);

		int centerX = screenWidth / 2;
		int y = 20;

		MatrixStack matrices = context.getMatrices();
		matrices.push();
		matrices.translate(centerX, y, 0);
		matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees((float) relativeAngle));

		// Egyszerű nyíl "V" alakban, két vonallal kirajzolva.
		int size = 10;
		context.drawHorizontalLine(-1, 1, -size, 0xFFFF8800);
		context.fill(-1, -size, 1, size, 0xFFFF8800);

		matrices.pop();

		String label = result.structureId() + "  (" + Math.round(distance) + " m)";
		int textWidth = client.textRenderer.getWidth(label);
		context.drawTextWithShadow(client.textRenderer, Text.literal(label), centerX - textWidth / 2, y + size + 4, 0xFFFF8800);
	}
}
