package io.github.technicpotato.cobblemonassistant;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** The species search, and the list of species you track. */
class SpeciesTab extends SettingsTab {
	private static final int COLUMN_WIDTH = 145;
	private static final int RIGHT_COLUMN = COLUMN_WIDTH + 8;
	private static final int SUGGESTIONS_Y = 24;
	private static final int LIST_Y = 12;
	private static final int MAX_SUGGESTIONS = 8;
	private static final int ERROR_COLOR = 0xFF5555;
	// Text boxes stop at 32 by default, which is too short for some addon IDs.
	private static final int MAX_NAME_LENGTH = 100;

	private final List<String> tracked;
	private final SpeciesSearch search = buildSearch();
	private final EditBox box;
	private final SuggestionList suggestions;
	private final MultiLineTextWidget error;
	private final SpeciesListWidget list;
	private int maxSuggestions = MAX_SUGGESTIONS;

	/** @param tracked the draft's species IDs, which this tab adds to and removes from */
	SpeciesTab(Minecraft minecraft, Font font, List<String> tracked) {
		super(Component.translatable("screen.cobblemonassistant.species_tab"));
		this.tracked = tracked;

		Component hint = Component.translatable("screen.cobblemonassistant.species");
		box = add(1, 1, new EditBox(font, COLUMN_WIDTH - 44, 18, hint) {
			@Override
			public boolean keyPressed(int key, int scanCode, int modifiers) {
				return onBoxKey(key) || super.keyPressed(key, scanCode, modifiers);
			}
		});
		box.setHint(hint);
		box.setMaxLength(MAX_NAME_LENGTH);
		box.setResponder(text -> refresh());
		add(COLUMN_WIDTH - 38, 0, Button.builder(Component.translatable("screen.cobblemonassistant.add"), button -> addSpecies())
				.size(38, 20).build());

		suggestions = add(0, SUGGESTIONS_Y, new SuggestionList(0, 0, COLUMN_WIDTH, this::addSpecies));
		error = add(0, SUGGESTIONS_Y, new MultiLineTextWidget(Component.empty(), font)
				.setMaxWidth(COLUMN_WIDTH).setColor(ERROR_COLOR));

		add(RIGHT_COLUMN, 0, new StringWidget(COLUMN_WIDTH, 10,
				Component.translatable("screen.cobblemonassistant.tracking"), font).alignLeft());
		list = add(RIGHT_COLUMN, LIST_Y, new SpeciesListWidget(minecraft, 0, 0, COLUMN_WIDTH, 0, id -> {
			tracked.remove(id);
			showTracked();
		}));
	}

	@Override
	public void doLayout(ScreenRectangle area) {
		super.doLayout(area);
		list.setHeight(Math.max(0, area.height() - LIST_Y));
		maxSuggestions = Math.clamp((area.height() - SUGGESTIONS_Y) / SuggestionList.ROW_HEIGHT, 0, MAX_SUGGESTIONS);
		refresh();
	}

	/** Clicking a suggestion takes the focus, so this gives it back to the box for more typing. */
	void keepTyping(Screen screen) {
		if (screen.getFocused() == suggestions) screen.setFocused(box);
	}

	private void refresh() {
		setError(Component.empty());
		suggestions.show(search.find(box.getValue(), maxSuggestions));
		showTracked();
	}

	private void showTracked() {
		list.show(tracked.stream()
				.filter(id -> SpeciesSearch.matches(SpeciesNames.display(id), box.getValue()))
				.toList());
	}

	// Errors are drawn where the suggestions go, so only one shows at a time.
	private void setError(Component text) {
		error.setMessage(text);
		suggestions.visible = text.getString().isEmpty();
	}

	private void addSpecies() {
		String typed = box.getValue();
		if (typed.isBlank()) return;

		// With no suggestions, the text may still be a full ID, such as addon:species.
		SpeciesSearch.Entry match = suggestions.highlighted();
		Species species = SpeciesNames.find(match == null ? typed : match.id());
		if (species == null) {
			setError(Component.translatable("screen.cobblemonassistant.unknown_species", typed));
			return;
		}
		String id = species.getResourceIdentifier().toString();
		if (tracked.contains(id)) {
			setError(Component.translatable("screen.cobblemonassistant.already_listed", species.getTranslatedName()));
			return;
		}
		tracked.add(id);
		box.setValue(""); // Also refreshes the list, through the responder.
	}

	/** The box's own keys. Returning true stops Tab and the arrows from moving the focus. */
	private boolean onBoxKey(int key) {
		switch (key) {
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				addSpecies();
				return true;
			}
			case GLFW.GLFW_KEY_UP -> {
				suggestions.moveHighlight(-1);
				return true;
			}
			case GLFW.GLFW_KEY_DOWN -> {
				suggestions.moveHighlight(1);
				return true;
			}
			case GLFW.GLFW_KEY_TAB -> {
				SpeciesSearch.Entry match = suggestions.highlighted();
				// Once the name is complete, let Tab move on.
				if (match == null || Screen.hasShiftDown() || match.name().equals(box.getValue())) return false;
				box.setValue(match.name());
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	private static SpeciesSearch buildSearch() {
		Map<String, String> namesById = new HashMap<>();
		for (Species species : PokemonSpecies.getImplemented()) {
			namesById.put(species.getResourceIdentifier().toString(), species.getTranslatedName().getString());
		}
		return new SpeciesSearch(namesById);
	}
}
