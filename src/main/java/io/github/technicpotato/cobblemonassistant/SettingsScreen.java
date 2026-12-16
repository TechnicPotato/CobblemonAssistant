package io.github.technicpotato.cobblemonassistant;

import java.util.ArrayList;
import java.util.Locale;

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

	private static final int ROW_WIDTH = 220;
	private static final int ROWS_TOP = 30;
	private static final int ROW_HEIGHT = 22;
	private static final int SWATCH_SIZE = 18;

	// Made once, when the screen opens. init() runs again whenever the window is resized and
	// builds new widgets, so the edits have to be kept here and not in the widgets.
	private final Config.FileContents draft = Config.draft();
	private Button saveButton;
	private EditBox speciesBox;
	private SpeciesListWidget speciesList;
	private Component speciesError = Component.empty();

	public SettingsScreen() {
		super(Component.translatable("screen.cobblemonassistant.settings"));
		// The file may say "Vulpix". Work with full IDs here, so they're easy to compare.
		draft.customSpecies = new ArrayList<>(Config.toIds(draft.customSpecies));
	}

	@Override
	protected void init() {
		for (Category category : Category.values()) {
			addCategoryRow(category);
		}
		addSpeciesSection();

		int buttonsY = height - 28;
		saveButton = addRenderableWidget(Button.builder(Component.translatable("screen.cobblemonassistant.save"), button -> {
			Config.apply(draft);
			onClose();
		}).bounds(width / 2 - 104, buttonsY, 100, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
				.bounds(width / 2 + 4, buttonsY, 100, 20).build());
		updateSaveButton();
	}

	private void addCategoryRow(Category category) {
		Config.FileCategory entry = draft.categories.get(category.name());
		Component name = Component.translatable(
				"category.cobblemonassistant." + category.name().toLowerCase(Locale.ROOT));
		int left = rowLeft();
		int y = rowY(category);

		addRenderableOnly(new StringWidget(left, y, 75, 20, name, font).alignLeft());

		addRenderableWidget(CycleButton.onOffBuilder(entry.enabled)
				.displayOnlyValue()
				.create(left + 80, y, 40, 20, name, (button, enabled) -> entry.enabled = enabled));

		EditBox colorBox = new EditBox(font, left + 126, y + 1, 64, 18, Component.translatable("screen.cobblemonassistant.color"));
		colorBox.setMaxLength(7);  // # and 6 digits
		colorBox.setValue(entry.color);
		entry.color = colorBox.getValue();  // the box cuts off anything too long
		colorBox.setTextColor(Config.isColor(entry.color) ? TEXT_OK : TEXT_INVALID);
		// The responder runs every time the text changes.
		colorBox.setResponder(text -> {
			entry.color = text;
			colorBox.setTextColor(Config.isColor(text) ? TEXT_OK : TEXT_INVALID);
			updateSaveButton();
		});
		addRenderableWidget(colorBox);
	}

	private void addSpeciesSection() {
		int left = rowLeft();
		int y = ROWS_TOP + Category.values().length * ROW_HEIGHT + 4;

		String typed = speciesBox == null ? "" : speciesBox.getValue();  // not null after a resize
		Component hint = Component.translatable("screen.cobblemonassistant.species");
		speciesBox = new EditBox(font, left + 1, y + 1, 148, 18, hint);
		speciesBox.setHint(hint);
		speciesBox.setValue(typed);
		speciesBox.setResponder(text -> speciesError = Component.empty());
		addRenderableWidget(speciesBox);
		addRenderableWidget(Button.builder(Component.translatable("screen.cobblemonassistant.add"), button -> addSpecies())
				.bounds(left + 156, y, 60, 20).build());

		// Between the Add row (and its error message) and the buttons at the bottom.
		int listY = y + 36;
		speciesList = addRenderableWidget(new SpeciesListWidget(minecraft, width, height - 34 - listY, listY, id -> {
			draft.customSpecies.remove(id);
			speciesList.show(draft.customSpecies);
		}));
		speciesList.show(draft.customSpecies);
	}

	/** Adds what's typed in the box to the draft, or shows why it can't. */
	private void addSpecies() {
		String typed = speciesBox.getValue();
		if (typed.isBlank()) {
			return;
		}
		Species species = findSpecies(typed);
		if (species == null) {
			speciesError = Component.translatable("screen.cobblemonassistant.unknown_species", typed);
			return;
		}
		String id = species.getResourceIdentifier().toString();
		if (draft.customSpecies.contains(id)) {
			speciesError = Component.translatable("screen.cobblemonassistant.already_listed", species.getTranslatedName());
			return;
		}
		draft.customSpecies.add(id);
		speciesList.show(draft.customSpecies);
		speciesBox.setValue("");
	}

	/** Looks up a name or ID in Cobblemon's species, or null if there's no such Pokémon. */
	static Species findSpecies(String name) {
		// tryParse gives null for text that can't be an ID, such as one with capitals.
		ResourceLocation id = ResourceLocation.tryParse(Config.normaliseSpecies(name));
		return id == null ? null : PokemonSpecies.getByIdentifier(id);
	}

	// Enter in the species box does the same as the Add button.
	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		if (speciesBox.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
			addSpecies();
			return true;
		}
		return super.keyPressed(key, scanCode, modifiers);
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
		// ordinal() is the category's position in the enum: 0, 1, 2...
		return ROWS_TOP + category.ordinal() * ROW_HEIGHT;
	}

	// Called every frame. super draws the blurred background and the widgets, so our own
	// drawing comes after it to end up on top. width and height are the window's size.
	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(font, title, width / 2, 12, WHITE);
		graphics.drawCenteredString(font, speciesError, width / 2, speciesBox.getY() + 22, TEXT_INVALID);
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
		// fill expects 0xAARRGGBB, where AA is the opacity, so make it solid.
		int argb = 0xFF000000 | rgb;
		graphics.fill(x, y, x + SWATCH_SIZE, y + SWATCH_SIZE, argb);
	}

	// Don't pause single-player, so the game carries on behind the screen.
	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
