package io.github.technicpotato.cobblemonassistant;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/**
 * The in-game settings, opened with a key. Every edit goes into a draft, and only Save
 * hands that to Config, so Cancel and Esc just close the screen.
 */
public class SettingsScreen extends Screen {
	private static final int WHITE = 0xFFFFFF;
	private static final int TEXT_OK = 0xE0E0E0;
	private static final int TEXT_INVALID = 0xFF5555;

	private static final int ROW_WIDTH = 298;
	private static final int ROWS_TOP = 30;
	private static final int ROW_HEIGHT = 22;
	private static final int SWATCH_SIZE = 18;
	private static final int COLUMN_WIDTH = 145;
	private static final int BUTTON_WIDTH = 94;
	private static final int MAX_SUGGESTIONS = 8;

	// Keep edits here because init() rebuilds widgets after a resize.
	private final Config.FileContents draft = Config.draft();
	private final SpeciesSearch search = buildSearch();
	private final DiscordNotifier notifier;
	private Button saveButton;
	private EditBox speciesBox;
	private SuggestionList suggestions;
	private int maxSuggestions;
	private SpeciesListWidget speciesList;
	private Component speciesError = Component.empty();
	private Component saveError = Component.empty();

	SettingsScreen(DiscordNotifier notifier) {
		super(Component.translatable("screen.cobblemonassistant.settings"));
		this.notifier = notifier;
		draft.customSpecies = new ArrayList<>(Config.toIds(draft.customSpecies));
	}

	@Override
	protected void init() {
		for (Category category : Category.values()) {
			addCategoryRow(category);
		}
		addHudRow();
		addSpeciesSection();

		int buttonsY = height - 28;
		addRenderableWidget(Button.builder(Component.translatable("screen.cobblemonassistant.discord"),
						button -> minecraft.setScreen(new DiscordScreen(this, draft, notifier)))
				.bounds(rowLeft(), buttonsY, BUTTON_WIDTH, 20).build());
		saveButton = addRenderableWidget(Button.builder(Component.translatable("screen.cobblemonassistant.save"), button -> {
			if (Config.apply(draft)) {
				onClose();
			} else {
				saveError = Component.translatable("screen.cobblemonassistant.save_failed");
			}
		}).bounds(rowLeft() + BUTTON_WIDTH + 8, buttonsY, BUTTON_WIDTH, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
				.bounds(rowLeft() + 2 * (BUTTON_WIDTH + 8), buttonsY, BUTTON_WIDTH, 20).build());
		updateSaveButton();
	}

	private void addCategoryRow(Category category) {
		Config.FileCategory entry = draft.categories.get(category.name());
		Component name = category.displayName();
		int left = rowLeft();
		int y = rowY(category);

		addRenderableOnly(new StringWidget(left, y, 75, 20, name, font).alignLeft());

		addRenderableWidget(CycleButton.onOffBuilder(entry.enabled)
				.displayOnlyValue()
				.create(left + 80, y, 40, 20, name, (button, enabled) -> entry.enabled = enabled));

		EditBox colorBox = new EditBox(font, left + 126, y + 1, 64, 18, Component.translatable("screen.cobblemonassistant.color"));
		colorBox.setMaxLength(7);
		colorBox.setValue(entry.color);
		entry.color = colorBox.getValue();
		colorBox.setTextColor(Config.isColor(entry.color) ? TEXT_OK : TEXT_INVALID);
		colorBox.setResponder(text -> {
			entry.color = text;
			colorBox.setTextColor(Config.isColor(text) ? TEXT_OK : TEXT_INVALID);
			updateSaveButton();
		});
		addRenderableWidget(colorBox);

		// Setting the box's text runs the responder above.
		addRenderableWidget(new SwatchStrip(left + 226, y + 1, rgb -> colorBox.setValue(Config.formatColor(rgb))));
	}

	private void addHudRow() {
		int left = rowLeft();
		int y = ROWS_TOP + Category.values().length * ROW_HEIGHT;
		Component name = Component.translatable("screen.cobblemonassistant.hud");

		addRenderableOnly(new StringWidget(left, y, 75, 20, name, font).alignLeft());
		addRenderableWidget(CycleButton.<HudPosition>builder(position -> Component.translatable(
						"hud.cobblemonassistant." + position.name().toLowerCase(Locale.ROOT)))
				.withValues(HudPosition.values())
				.withInitialValue(draft.hud)
				.displayOnlyValue()
				.create(left + 80, y, 111, 20, name, (button, position) -> draft.hud = position));
	}

	private void addSpeciesSection() {
		int left = rowLeft();
		int right = left + COLUMN_WIDTH + 8;
		int y = ROWS_TOP + (Category.values().length + 1) * ROW_HEIGHT + 4;
		int bottom = height - 34;

		String typed = speciesBox == null ? "" : speciesBox.getValue();
		Component hint = Component.translatable("screen.cobblemonassistant.species");
		speciesBox = new EditBox(font, left + 1, y + 1, COLUMN_WIDTH - 44, 18, hint);
		speciesBox.setHint(hint);
		speciesBox.setValue(typed);
		speciesBox.setResponder(this::onSpeciesTyped);
		addRenderableWidget(speciesBox);
		addRenderableWidget(Button.builder(Component.translatable("screen.cobblemonassistant.add"), button -> addSpecies())
				.bounds(left + COLUMN_WIDTH - 38, y, 38, 20).build());

		int suggestionsY = y + 24;
		maxSuggestions = Math.clamp((bottom - suggestionsY) / SuggestionList.ROW_HEIGHT, 0, MAX_SUGGESTIONS);
		suggestions = addRenderableWidget(new SuggestionList(left, suggestionsY, COLUMN_WIDTH, this::addSpecies));

		addRenderableOnly(new StringWidget(right, y, COLUMN_WIDTH, 10,
				Component.translatable("screen.cobblemonassistant.tracking"), font).alignLeft());
		int listY = y + 12;
		speciesList = addRenderableWidget(new SpeciesListWidget(
				minecraft, right, listY, COLUMN_WIDTH, Math.max(0, bottom - listY), id -> {
					draft.customSpecies.remove(id);
					showTracked();
				}));

		onSpeciesTyped(typed);
	}

	private void onSpeciesTyped(String text) {
		setSpeciesError(Component.empty());
		suggestions.show(search.find(text, maxSuggestions));
		showTracked();
	}

	private void showTracked() {
		speciesList.show(draft.customSpecies.stream()
				.filter(id -> SpeciesSearch.matches(displayName(id), speciesBox.getValue()))
				.toList());
	}

	// Errors are drawn where the suggestions go, so only one shows at a time.
	private void setSpeciesError(Component error) {
		speciesError = error;
		suggestions.visible = error.getString().isEmpty();
	}

	private void addSpecies() {
		String typed = speciesBox.getValue();
		if (typed.isBlank()) {
			return;
		}
		// With no suggestions, the text may still be a full ID, such as addon:species.
		SpeciesSearch.Entry match = suggestions.highlighted();
		Species species = findSpecies(match == null ? typed : match.id());
		if (species == null) {
			setSpeciesError(Component.translatable("screen.cobblemonassistant.unknown_species", typed));
			return;
		}
		String id = species.getResourceIdentifier().toString();
		if (draft.customSpecies.contains(id)) {
			setSpeciesError(Component.translatable("screen.cobblemonassistant.already_listed", species.getTranslatedName()));
			return;
		}
		draft.customSpecies.add(id);
		speciesBox.setValue(""); // Also refreshes the list, through onSpeciesTyped.
	}

	private static SpeciesSearch buildSearch() {
		Map<String, String> namesById = new HashMap<>();
		for (Species species : PokemonSpecies.getImplemented()) {
			namesById.put(species.getResourceIdentifier().toString(), species.getTranslatedName().getString());
		}
		return new SpeciesSearch(namesById);
	}

	static String displayName(String speciesId) {
		Species species = findSpecies(speciesId);
		return species == null ? speciesId : species.getTranslatedName().getString();
	}

	/** Returns the matching species, or null when the name or ID is unknown. */
	static Species findSpecies(String name) {
		ResourceLocation id = ResourceLocation.tryParse(Config.normaliseSpecies(name));
		return id == null ? null : PokemonSpecies.getByIdentifier(id);
	}

	// Handle these before Screen uses Tab and the arrows to move focus.
	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		if (speciesBox.isFocused()) {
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
					if (match != null && !hasShiftDown() && !match.name().equals(speciesBox.getValue())) {
						speciesBox.setValue(match.name());
						return true;
					}
				}
			}
		}
		return super.keyPressed(key, scanCode, modifiers);
	}

	// Clicking a suggestion takes the focus, so give it back to the box for more typing.
	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		boolean handled = super.mouseClicked(mouseX, mouseY, button);
		if (getFocused() == suggestions) setFocused(speciesBox);
		return handled;
	}

	/** Save only works while every colour is valid. */
	private void updateSaveButton() {
		saveButton.active = true;
		for (Category category : Category.values()) {
			if (!Config.isColor(draft.categories.get(category.name()).color)) saveButton.active = false;
		}
	}

	private int rowLeft() {
		return (width - ROW_WIDTH) / 2;
	}

	private static int rowY(Category category) {
		return ROWS_TOP + category.ordinal() * ROW_HEIGHT;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(font, title, width / 2, 12, WHITE);
		graphics.drawWordWrap(font, saveError, rowLeft(), 21, ROW_WIDTH, TEXT_INVALID);
		graphics.drawWordWrap(font, speciesError, rowLeft(), suggestions.getY(), COLUMN_WIDTH, TEXT_INVALID);
		for (Category category : Category.values()) {
			String color = draft.categories.get(category.name()).color;
			drawSwatch(graphics, rowLeft() + 198, rowY(category) + 1, color);
		}
	}

	/** A filled square showing the colour, with its top left corner at x, y. */
	private static void drawSwatch(GuiGraphics graphics, int x, int y, String color) {
		if (!Config.isColor(color)) {
			return;
		}
		int rgb = Config.parseColor(color, 0);
		int argb = 0xFF000000 | rgb;
		graphics.fill(x, y, x + SWATCH_SIZE, y + SWATCH_SIZE, argb);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
