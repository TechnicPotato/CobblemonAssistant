package io.github.technicpotato.cobblemonassistant;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** The Discord webhook, and which categories are sent to it. */
class DiscordTab extends SettingsTab {
	private static final int TEXT_OK = 0xE0E0E0;
	private static final int TEXT_INVALID = 0xFF5555;

	private static final int ROW_HEIGHT = 22;
	private static final int TEST_Y = 24;
	private static final int TEST_WIDTH = 110;
	private static final int NOTIFY_Y = 50;
	private static final int ROWS_Y = 62;
	// Addresses are about 120 characters, but text boxes stop at 32 by default.
	private static final int MAX_URL_LENGTH = 256;

	private final Minecraft minecraft;
	private final Font font;
	private final Config.FileContents draft;
	private final DiscordNotifier notifier;

	private final Button testButton;
	private final MultiLineTextWidget status;
	private final Map<Category, AbstractWidget> toggles = new EnumMap<>(Category.class);
	private boolean sending = false;

	DiscordTab(Minecraft minecraft, Font font, Config.FileContents draft, DiscordNotifier notifier) {
		super(Component.translatable("screen.cobblemonassistant.discord"));
		this.minecraft = minecraft;
		this.font = font;
		this.draft = draft;
		this.notifier = notifier;

		EditBox webhookBox = add(1, 1, new WebhookBox(font));
		testButton = add(0, TEST_Y, Button.builder(
				Component.translatable("screen.cobblemonassistant.discord.test"), button -> sendTest())
				.size(TEST_WIDTH, 20).build());
		status = add(TEST_WIDTH + 8, TEST_Y + 6, new MultiLineTextWidget(Component.empty(), font)
				.setMaxWidth(WIDTH - TEST_WIDTH - 8));

		add(0, NOTIFY_Y, new StringWidget(WIDTH, 10,
				Component.translatable("screen.cobblemonassistant.discord.notify"), font).alignLeft());
		for (Category category : Category.values()) {
			addNotifyRow(category);
		}
		add(0, ROWS_Y + Category.values().length * ROW_HEIGHT + 2, new MultiLineTextWidget(
				Component.translatable("screen.cobblemonassistant.discord.coordinates"), font)
				.setMaxWidth(WIDTH).setColor(TEXT_OK));

		webhookBox.setResponder(text -> {
			draft.webhookUrl = text.strip();
			boolean valid = draft.webhookUrl.isEmpty() || Config.isWebhook(draft.webhookUrl);
			webhookBox.setTextColor(valid ? TEXT_OK : TEXT_INVALID);
			setStatus(Component.empty(), true);
			updateTestButton();
		});
		// Setting the box's text runs the responder above.
		webhookBox.setValue(draft.webhookUrl);
	}

	private void addNotifyRow(Category category) {
		Config.FileCategory entry = draft.categories.get(category.name());
		int y = ROWS_Y + category.ordinal() * ROW_HEIGHT;
		Component name = category.displayName();

		add(0, y, new StringWidget(75, 20, name, font).alignLeft());
		toggles.put(category, add(80, y, CycleButton.onOffBuilder(entry.notify)
				.displayOnlyValue()
				.create(0, 0, 40, 20, name, (button, notify) -> entry.notify = notify)));
	}

	@Override
	public void doLayout(ScreenRectangle area) {
		super.doLayout(area);
		// A category that's off in General is never reported. It may have changed since this tab was last open.
		toggles.forEach((category, toggle) -> toggle.active = draft.categories.get(category.name()).enabled);
	}

	private void sendTest() {
		sending = true;
		setStatus(Component.translatable("screen.cobblemonassistant.discord.sending"), true);
		updateTestButton();
		// The answer arrives on the background thread, and only the game thread may touch the screen.
		notifier.sendTest(draft.webhookUrl, code -> minecraft.execute(() -> {
			sending = false;
			setStatus(testResult(code), code / 100 == 2);
			updateTestButton();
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

	private void setStatus(Component text, boolean ok) {
		status.setMessage(text);
		status.setColor(ok ? TEXT_OK : TEXT_INVALID);
	}

	private void updateTestButton() {
		testButton.active = !sending && Config.isWebhook(draft.webhookUrl);
	}

	/** A text box that keeps its contents off the screen and away from the narrator. */
	private static class WebhookBox extends EditBox {
		WebhookBox(Font font) {
			super(font, WIDTH - 2, 18, Component.translatable("screen.cobblemonassistant.discord.webhook"));
			setHint(getMessage());
			setMaxLength(MAX_URL_LENGTH);
			// Only changes what's drawn, so the address can't be read from a screenshot or stream.
			setFormatter((visible, start) ->
					FormattedCharSequence.forward("*".repeat(visible.length()), Style.EMPTY));
		}

		@Override
		protected MutableComponent createNarrationMessage() {
			return Component.translatable("gui.narrate.editBox", getMessage(), "");
		}
	}
}
