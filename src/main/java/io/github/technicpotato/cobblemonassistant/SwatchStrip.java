package io.github.technicpotato.cobblemonassistant;

import java.util.Arrays;
import java.util.function.IntConsumer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;

/**
 * Two rows of preset colours to click on: Minecraft's 16 chat colours.
 * AbstractWidget is the base of every vanilla button and box. It works out whether the mouse
 * is over us and plays the click sound, so we only draw and react.
 */
class SwatchStrip extends AbstractWidget {
	// ChatFormatting also has styles such as bold, which aren't colours.
	private static final int[] COLORS = Arrays.stream(ChatFormatting.values())
			.filter(ChatFormatting::isColor)
			.mapToInt(ChatFormatting::getColor)
			.toArray();

	private static final int COLUMNS = 8;
	private static final int CELL = 9;  // an 8 pixel square and a 1 pixel gap
	private static final int WHITE = 0xFFFFFFFF;

	private final IntConsumer onPick;

	/** @param onPick called with the colour that was clicked, as 0xRRGGBB */
	SwatchStrip(int x, int y, IntConsumer onPick) {
		super(x, y, COLUMNS * CELL, COLORS.length / COLUMNS * CELL, Component.translatable("screen.cobblemonassistant.presets"));
		this.onPick = onPick;
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int hovered = isHovered() ? indexAt(mouseX, mouseY) : -1;
		for (int i = 0; i < COLORS.length; i++) {
			// Counting along the rows, % gives the column and / gives the row.
			int x = getX() + i % COLUMNS * CELL;
			int y = getY() + i / COLUMNS * CELL;
			// A slightly bigger white square behind the hovered one makes an outline.
			if (i == hovered) graphics.fill(x - 1, y - 1, x + CELL, y + CELL, WHITE);
			graphics.fill(x, y, x + CELL - 1, y + CELL - 1, 0xFF000000 | COLORS[i]);
		}
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		onPick.accept(COLORS[indexAt(mouseX, mouseY)]);
	}

	/** The reverse of the sums in renderWidget. Only for positions inside the widget. */
	private int indexAt(double mouseX, double mouseY) {
		int column = (int) (mouseX - getX()) / CELL;
		int row = (int) (mouseY - getY()) / CELL;
		return row * COLUMNS + column;
	}

	// Skip this when moving around with Tab: from the keyboard, the colour box does the same job.
	@Override
	public ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
