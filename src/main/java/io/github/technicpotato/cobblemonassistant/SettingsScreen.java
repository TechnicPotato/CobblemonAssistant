package io.github.technicpotato.cobblemonassistant;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The in-game settings, opened with a key. Every tab edits the same draft, and only Save
 * hands that to Config, so Cancel and Esc just close the screen.
 */
public class SettingsScreen extends Screen {
	private static final int ERROR_COLOR = 0xFF5555;
	private static final int BUTTON_WIDTH = 100;
	private static final int BUTTON_GAP = 8;
	private static final int TAB_PADDING = 8;
	private static final int FOOTER_HEIGHT = 42;

	// Static, so the next screen reopens on the tab you used last.
	private static int lastTab = 0;

	private final Config.FileContents draft = Config.draft();
	private final DiscordNotifier notifier;
	private final TabManager tabManager = new TabManager(this::addRenderableWidget, this::removeWidget);

	private List<Tab> tabs = List.of();
	private SpeciesTab speciesTab;
	private TabNavigationBar tabBar;
	private Button saveButton;
	private Button cancelButton;
	private Component problem = Component.empty();
	private Component saveError = Component.empty();

	SettingsScreen(DiscordNotifier notifier) {
		super(Component.translatable("screen.cobblemonassistant.settings"));
		this.notifier = notifier;
		draft.customSpecies = new ArrayList<>(Config.toIds(draft.customSpecies));
	}

	// Runs once. After a resize, Minecraft only calls repositionElements, so the tabs keep their state.
	@Override
	protected void init() {
		speciesTab = new SpeciesTab(minecraft, font, draft.customSpecies);
		tabs = List.of(new GeneralTab(font, draft), speciesTab, new DiscordTab(minecraft, font, draft, notifier));
		tabBar = addRenderableWidget(TabNavigationBar.builder(tabManager, width).addTabs(tabs.toArray(Tab[]::new)).build());

		saveButton = addFooterButton(Component.translatable("screen.cobblemonassistant.save"), this::save);
		cancelButton = addFooterButton(CommonComponents.GUI_CANCEL, this::onClose);

		tabBar.selectTab(lastTab, false);
		repositionElements();
		updateProblem();
	}

	private Button addFooterButton(Component label, Runnable onPress) {
		Button button = Button.builder(label, b -> onPress.run()).size(BUTTON_WIDTH, 20).build();
		// The Tab key reaches these after the open tab's widgets, which are added later.
		button.setTabOrderGroup(1);
		return addRenderableWidget(button);
	}

	@Override
	protected void repositionElements() {
		tabBar.setWidth(width);
		tabBar.arrangeElements();
		int top = tabBar.getRectangle().bottom() + TAB_PADDING;
		tabManager.setTabArea(new ScreenRectangle(0, top, width, Math.max(0, height - FOOTER_HEIGHT - top)));

		int y = height - 26;
		saveButton.setPosition(width / 2 - BUTTON_GAP / 2 - BUTTON_WIDTH, y);
		cancelButton.setPosition(width / 2 + BUTTON_GAP / 2, y);
	}

	@Override
	public void tick() {
		updateProblem();
	}

	private void updateProblem() {
		problem = problem();
		saveButton.active = problem.getString().isEmpty();
	}

	/** The first mistake that stops the draft from being saved, or empty text if there isn't one. */
	private Component problem() {
		for (Category category : Category.values()) {
			Config.FileCategory entry = draft.categories.get(category.name());
			if (!Config.isColor(entry.color)) {
				return Component.translatable("screen.cobblemonassistant.fix_color", category.displayName());
			}
		}
		if (!draft.webhookUrl.isEmpty() && !Config.isWebhook(draft.webhookUrl)) {
			return Component.translatable("screen.cobblemonassistant.fix_webhook");
		}
		return Component.empty();
	}

	private void save() {
		if (Config.apply(draft)) {
			onClose();
		} else {
			saveError = Component.translatable("screen.cobblemonassistant.save_failed");
		}
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		// Ctrl+Tab, or Ctrl and a number.
		if (tabBar.keyPressed(key)) {
			// Otherwise a text box on the tab you just left would still get your typing.
			if (getFocused() != tabBar) setFocused(null);
			return true;
		}
		return super.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		boolean handled = super.mouseClicked(mouseX, mouseY, button);
		speciesTab.keepTyping(this);
		return handled;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		Component message = saveButton.active ? saveError : problem;
		graphics.drawCenteredString(font, message, width / 2, height - 38, ERROR_COLOR);
	}

	@Override
	public void removed() {
		lastTab = tabs.indexOf(tabManager.getCurrentTab());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
