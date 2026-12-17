package io.github.technicpotato.cobblemonassistant;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The species suggestions under the box in SettingsScreen. One is always highlighted, starting
 * with the best match. The screen handles the keys, because the box has the keyboard focus.
 */
class SuggestionList extends AbstractWidget {
	static final int ROW_HEIGHT = 12;
	private static final int TEXT = 0xFFFFFF;
	private static final int HIGHLIGHTED = 0x80FFFFFF;  // half see-through white
	private static final int HOVERED = 0x40FFFFFF;

	private final Runnable onPick;
	private List<SpeciesSearch.Entry> entries = List.of();
	private int highlighted = 0;

	/** @param onPick called after a click, with the clicked suggestion now highlighted */
	SuggestionList(int x, int y, int width, Runnable onPick) {
		super(x, y, width, 0, Component.translatable("screen.cobblemonassistant.suggestions"));
		this.onPick = onPick;
	}

	void show(List<SpeciesSearch.Entry> newEntries) {
		entries = newEntries;
		highlighted = 0;
		// Only as tall as the rows, so clicks on the empty space below don't count.
		setHeight(entries.size() * ROW_HEIGHT);
	}

	/** The highlighted suggestion, or null if there are none. */
	SpeciesSearch.Entry highlighted() {
		return entries.isEmpty() ? null : entries.get(highlighted);
	}

	/** Moves the highlight down, or up if rows is negative, stopping at the ends. */
	void moveHighlight(int rows) {
		highlighted = Mth.clamp(highlighted + rows, 0, Math.max(0, entries.size() - 1));
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int hovered = isHovered() ? (mouseY - getY()) / ROW_HEIGHT : -1;
		for (int i = 0; i < entries.size(); i++) {
			int y = getY() + i * ROW_HEIGHT;
			if (i == highlighted) graphics.fill(getX(), y, getRight(), y + ROW_HEIGHT, HIGHLIGHTED);
			else if (i == hovered) graphics.fill(getX(), y, getRight(), y + ROW_HEIGHT, HOVERED);
			graphics.drawString(Minecraft.getInstance().font, entries.get(i).name(), getX() + 4, y + 2, TEXT);
		}
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		highlighted = (int) (mouseY - getY()) / ROW_HEIGHT;
		onPick.run();
	}

	// Tab shouldn't stop here: the arrow keys already choose a suggestion from the box.
	@Override
	public ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
