package io.github.technicpotato.cobblemonassistant;

import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The on-screen list of the nearest tracked Pokémon. */
class HudList implements HudRenderCallback {
	private static final int MAX_LINES = 5;
	private static final int MARGIN = 4;
	private static final int LINE_HEIGHT = 11;
	private static final int ARROW_SIZE = 7;
	private static final int WHITE = 0xFFFFFF;
	private static final int SHADOW = 0x3F3F3F;

	private record Line(int entityId, String label, Category category) {}

	private List<Line> lines = List.of();

	void update(List<PokemonScanner.Match> inRange, Vec3 playerPos) {
		lines = nearest(inRange, playerPos).stream()
				.map(match -> new Line(match.sighting().entityId(), label(match.sighting()), match.category()))
				.toList();
	}

	void clear() {
		lines = List.of();
	}

	private static List<PokemonScanner.Match> nearest(List<PokemonScanner.Match> matches, Vec3 playerPos) {
		return matches.stream()
				.sorted(Comparator.comparingDouble(match -> match.sighting().pos().distToCenterSqr(playerPos)))
				.limit(MAX_LINES)
				.toList();
	}

	// Shows every trait, since the colour only shows the highest-priority category.
	private static String label(PokemonScanner.Sighting sighting) {
		String icons = (sighting.shiny() ? "★" : "")
				+ (sighting.legendary() ? "◆" : "")
				+ (sighting.alpha() ? "α" : "");
		String name = SettingsScreen.displayName(sighting.species());
		return icons.isEmpty() ? name : icons + " " + name;
	}

	@Override
	public void onHudRender(GuiGraphics graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		HudPosition position = Config.hudPosition();
		if (position == HudPosition.OFF) return;
		if (client.level == null || client.player == null) return;
		if (client.options.hideGui || client.getDebugOverlay().showDebugScreen()) return;

		Font font = client.font;
		float yaw = client.player.getYRot();
		int y = position.bottom ? graphics.guiHeight() - MARGIN - lines.size() * LINE_HEIGHT : MARGIN;
		for (Line line : lines) {
			// Looked up every frame, so the distance and arrow don't lag behind the scan.
			Entity entity = client.level.getEntity(line.entityId());
			if (entity == null) continue;

			Vec3 offset = entity.position().subtract(client.player.position());
			String details = " · " + Math.round(offset.length()) + "m ";
			int width = font.width(line.label()) + font.width(details) + ARROW_SIZE;
			int x = position.right ? graphics.guiWidth() - MARGIN - width : MARGIN;

			x = graphics.drawString(font, line.label(), x, y, Config.color(line.category()));
			x = graphics.drawString(font, details, x, y, WHITE);
			int turn = Compass.turnTowards(offset.x, offset.z, yaw);
			drawArrow(graphics, font, x + 1, y + 1, turn, SHADOW);
			drawArrow(graphics, font, x, y, turn, WHITE);
			y += LINE_HEIGHT;
		}
	}

	// Rotates one character, because the font's diagonal arrows are smaller than its straight ones.
	private static void drawArrow(GuiGraphics graphics, Font font, int x, int y, int degrees, int color) {
		PoseStack pose = graphics.pose();
		pose.pushPose();
		// The arrow is 5 by 7 pixels, so this turns it around its centre, in a 7 pixel square.
		pose.translate(x + ARROW_SIZE / 2f, y + ARROW_SIZE / 2f, 0);
		pose.mulPose(Axis.ZP.rotationDegrees(degrees));
		pose.translate(-2.5f, -3.5f, 0);
		graphics.drawString(font, "↑", 0, 0, color, false);
		pose.popPose();
	}
}
