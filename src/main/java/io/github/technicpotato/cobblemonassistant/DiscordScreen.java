package io.github.technicpotato.cobblemonassistant;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Discord settings, opened from SettingsScreen. It edits the same draft, so nothing is
 * kept until Save is pressed there.
 */
class DiscordScreen extends Screen {
	private static final int WHITE = 0xFFFFFF;
	private static final int TEXT_OK = 0xE0E0E0;
	private static final int TEXT_INVALID = 0xFF5555;

	private static final int ROW_WIDTH = 298;
	private static final int ROW_HEIGHT = 22;
	private static final int BOX_Y = 30;
	private static final int TEST_Y = 54;
	private static final int TEST_WIDTH = 110;
	private static final int NOTIFY_Y = 80;
	private static final int ROWS_TOP = 92;
	// Addresses are about 120 characters, but text boxes stop at 32 by default.
	private static final int MAX_URL_LENGTH = 256;

	private final Screen parent;
	private final Config.FileContents draft;
	private final DiscordNotifier notifier;
	private final String originalUrl;

	private Button testButton;
	private Button doneButton;
	private boolean sending = false;
	private Component status = Component.empty();
	private int statusColor = TEXT_OK;

	DiscordScreen(Screen parent, Config.FileContents draft, DiscordNotifier notifier) {
		super(Component.translatable("screen.cobblemonassistant.discord.title"));
		this.parent = parent;
		this.draft = draft;
		this.notifier = notifier;
		draft.webhookUrl = draft.webhookUrl.strip();
		originalUrl = draft.webhookUrl;
		checkUrl();
	}

	@Override
	protected void init() {
		int left = rowLeft();
		addWebhookBox(left);

		testButton = addRenderableWidget(Button.builder(
						Component.translatable("screen.cobblemonassistant.discord.test"), button -> sendTest())
				.bounds(left, TEST_Y, TEST_WIDTH, 20).build());

		addRenderableOnly(new StringWidget(left, NOTIFY_Y, ROW_WIDTH, 10,
				Component.translatable("screen.cobblemonassistant.discord.notify"), font).alignLeft());
		for (Category category : Category.values()) {
			addNotifyRow(category, left);
		}

		doneButton = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(width / 2 - 50, height - 28, 100, 20).build());
		updateButtons();
	}

	private void addWebhookBox(int left) {
		Component hint = Component.translatable("screen.cobblemonassistant.discord.webhook");
		EditBox box = new EditBox(font, left + 1, BOX_Y, ROW_WIDTH - 2, 18, hint) {
			// The narrator would otherwise read the address aloud.
			@Override
			protected MutableComponent createNarrationMessage() {
				return Component.translatable("gui.narrate.editBox", getMessage(), "");
			}
		};
		box.setHint(hint);
		box.setMaxLength(MAX_URL_LENGTH);
		// Only changes what's drawn, so the address can't be read from a screenshot or stream.
		box.setFormatter((visible, start) ->
				FormattedCharSequence.forward("*".repeat(visible.length()), Style.EMPTY));
		box.setValue(draft.webhookUrl);
		box.setResponder(text -> {
			draft.webhookUrl = text.strip();
			checkUrl();
			updateButtons();
		});
		addRenderableWidget(box);
	}

	private void addNotifyRow(Category category, int left) {
		Config.FileCategory entry = draft.categories.get(category.name());
		int y = ROWS_TOP + category.ordinal() * ROW_HEIGHT;
		Component name = category.displayName();

		addRenderableOnly(new StringWidget(left, y, 75, 20, name, font).alignLeft());
		CycleButton<Boolean> toggle = addRenderableWidget(CycleButton.onOffBuilder(entry.notify)
				.displayOnlyValue()
				.create(left + 80, y, 40, 20, name, (button, notify) -> entry.notify = notify));
		// A category that's off is never reported, whatever this says.
		toggle.active = entry.enabled;
	}

	private void sendTest() {
		sending = true;
		setStatus(Component.translatable("screen.cobblemonassistant.discord.sending"), true);
		updateButtons();
		// The answer arrives on the background thread, and only the game thread may touch the screen.
		notifier.sendTest(draft.webhookUrl, code -> minecraft.execute(() -> {
			sending = false;
			setStatus(testResult(code), code / 100 == 2);
			updateButtons();
		}));
	}

	/** What to tell the player about a test message, given the status from DiscordNotifier. */
	private static Component testResult(int code) {
		return switch (code) {
			case 200, 204 -> Component.translatable("screen.cobblemonassistant.discord.sent");
			case 401, 404 -> Component.translatable("screen.cobblemonassistant.discord.not_found");
			case DiscordNotifier.UNREACHABLE -> Component.translatable("screen.cobblemonassistant.discord.unreachable");
			default -> Component.translatable("screen.cobblemonassistant.discord.refused", code);
		};
	}

	private void checkUrl() {
		boolean valid = urlIsUsable();
		setStatus(valid ? Component.empty() : Component.translatable("screen.cobblemonassistant.discord.invalid"), valid);
	}

	private void setStatus(Component text, boolean ok) {
		status = text;
		statusColor = ok ? TEXT_OK : TEXT_INVALID;
	}

	private void updateButtons() {
		testButton.active = !sending && Config.isWebhook(draft.webhookUrl);
		doneButton.active = urlIsUsable();
	}

	/** Empty is fine: it turns notifications off. */
	private boolean urlIsUsable() {
		return draft.webhookUrl.isEmpty() || Config.isWebhook(draft.webhookUrl);
	}

	private int rowLeft() {
		return (width - ROW_WIDTH) / 2;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(font, title, width / 2, 12, WHITE);
		graphics.drawWordWrap(font, status, rowLeft() + TEST_WIDTH + 8, TEST_Y + 6, ROW_WIDTH - TEST_WIDTH - 8, statusColor);
		graphics.drawWordWrap(font, Component.translatable("screen.cobblemonassistant.discord.coordinates"),
				rowLeft(), ROWS_TOP + Category.values().length * ROW_HEIGHT + 4, ROW_WIDTH, TEXT_OK);
	}

	@Override
	public void onClose() {
		// Done is disabled while the address is wrong, but Esc still gets here.
		if (!urlIsUsable()) draft.webhookUrl = originalUrl;
		minecraft.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
