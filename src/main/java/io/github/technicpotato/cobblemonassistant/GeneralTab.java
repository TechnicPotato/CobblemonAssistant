package io.github.technicpotato.cobblemonassistant;

import java.util.Locale;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** The category switches and colours, and where the nearby list goes. */
class GeneralTab extends SettingsTab {
	private static final int TEXT_OK = 0xE0E0E0;
	private static final int TEXT_INVALID = 0xFF5555;
	private static final int ROW_HEIGHT = 22;

	private final Font font;

	GeneralTab(Font font, Config.FileContents draft) {
		super(Component.translatable("screen.cobblemonassistant.general"));
		this.font = font;
		for (Category category : Category.values()) {
			addCategoryRow(category.displayName(), draft.categories.get(category.name()), category.ordinal() * ROW_HEIGHT);
		}
		addHudRow(draft, Category.values().length * ROW_HEIGHT);
	}

	private void addCategoryRow(Component name, Config.FileCategory entry, int y) {
		add(0, y, new StringWidget(75, 20, name, font).alignLeft());
		add(80, y, CycleButton.onOffBuilder(entry.enabled)
				.displayOnlyValue()
				.create(0, 0, 40, 20, name, (button, enabled) -> entry.enabled = enabled));

		EditBox colorBox = new EditBox(font, 64, 18, Component.translatable("screen.cobblemonassistant.color"));
		colorBox.setMaxLength(7);
		colorBox.setResponder(text -> {
			entry.color = text;
			colorBox.setTextColor(Config.isColor(text) ? TEXT_OK : TEXT_INVALID);
		});
		// Setting the box's text runs the responder above.
		colorBox.setValue(entry.color);
		add(126, y + 1, colorBox);
		add(198, y + 1, new ColorSquare(entry));
		add(226, y + 1, new SwatchStrip(0, 0, rgb -> colorBox.setValue(Config.formatColor(rgb))));
	}

	private void addHudRow(Config.FileContents draft, int y) {
		Component name = Component.translatable("screen.cobblemonassistant.hud");
		add(0, y, new StringWidget(75, 20, name, font).alignLeft());
		add(80, y, CycleButton.<HudPosition>builder(position -> Component.translatable(
						"hud.cobblemonassistant." + position.name().toLowerCase(Locale.ROOT)))
				.withValues(HudPosition.values())
				.withInitialValue(draft.hud)
				.displayOnlyValue()
				.create(0, 0, 111, 20, name, (button, position) -> draft.hud = position));
	}

	/** Shows a category's current colour, or nothing while it's invalid. */
	private static class ColorSquare extends AbstractWidget {
		private final Config.FileCategory entry;

		ColorSquare(Config.FileCategory entry) {
			super(0, 0, 18, 18, Component.empty());
			this.entry = entry;
			active = false; // Not clickable, and skipped by Tab and the narrator.
		}

		@Override
		protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			if (!Config.isColor(entry.color)) return;
			graphics.fill(getX(), getY(), getRight(), getBottom(), 0xFF000000 | Config.parseColor(entry.color, 0));
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {}
	}
}
