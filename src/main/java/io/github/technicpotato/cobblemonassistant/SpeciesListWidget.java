package io.github.technicpotato.cobblemonassistant;

import java.util.List;
import java.util.function.Consumer;

import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

/**
 * The scrolling list of custom species in SettingsScreen, with a Remove button on each row.
 * Minecraft's ContainerObjectSelectionList does the scrolling, and we describe one row.
 */
class SpeciesListWidget extends ContainerObjectSelectionList<SpeciesListWidget.Row> {
	private static final int ROW_HEIGHT = 22;
	private static final int WHITE = 0xFFFFFF;
	private static final int UNKNOWN = 0xFF5555;

	private final Consumer<String> onRemove;

	/** @param onRemove called with the species ID when its Remove button is clicked */
	SpeciesListWidget(Minecraft minecraft, int width, int height, int y, Consumer<String> onRemove) {
		super(minecraft, width, height, y, ROW_HEIGHT);
		this.onRemove = onRemove;
	}

	void show(List<String> speciesIds) {
		replaceEntries(speciesIds.stream().map(Row::new).toList());
		clampScrollAmount();  // the list may be shorter than where we'd scrolled to
	}

	@Override
	public int getRowWidth() {
		return 220;
	}

	class Row extends ContainerObjectSelectionList.Entry<Row> {
		private final Component name;
		private final int nameColor;
		private final Button removeButton;

		Row(String speciesId) {
			// A misspelt name can still come from the config file. Show it in red.
			Species species = SettingsScreen.findSpecies(speciesId);
			name = species == null ? Component.literal(speciesId) : species.getTranslatedName();
			nameColor = species == null ? UNKNOWN : WHITE;
			removeButton = Button.builder(Component.translatable("screen.cobblemonassistant.remove"),
					button -> onRemove.accept(speciesId)).size(60, 18).build();
		}

		// The row moves as the list scrolls, so the button is put in place every frame.
		@Override
		public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
				int mouseX, int mouseY, boolean hovering, float partialTick) {
			graphics.drawString(minecraft.font, name, left, top + 5, nameColor);
			removeButton.setPosition(left + width - 64, top);
			removeButton.render(graphics, mouseX, mouseY, partialTick);
		}

		// What can be clicked in this row, and what the narrator can read out.
		@Override
		public List<? extends GuiEventListener> children() {
			return List.of(removeButton);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of(removeButton);
		}
	}
}
