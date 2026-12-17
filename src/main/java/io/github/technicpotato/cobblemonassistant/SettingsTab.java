package io.github.technicpotato.cobblemonassistant;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

/**
 * One tab of SettingsScreen. Minecraft's TabManager adds its widgets to the screen when it's
 * opened and removes them when another tab is, so anything a tab shows has to be a widget.
 */
abstract class SettingsTab implements Tab {
	static final int WIDTH = 298;

	private record Placed(AbstractWidget widget, int x, int y) {}

	private final Component title;
	private final List<Placed> placed = new ArrayList<>();

	SettingsTab(Component title) {
		this.title = title;
	}

	/** Adds a widget, with x and y measured from the tab's top left corner. */
	protected <T extends AbstractWidget> T add(int x, int y, T widget) {
		placed.add(new Placed(widget, x, y));
		return widget;
	}

	@Override
	public Component getTabTitle() {
		return title;
	}

	@Override
	public void visitChildren(Consumer<AbstractWidget> visitor) {
		placed.forEach(p -> visitor.accept(p.widget()));
	}

	/** Runs when the tab is opened and when the window is resized. */
	@Override
	public void doLayout(ScreenRectangle area) {
		int left = area.left() + (area.width() - WIDTH) / 2;
		placed.forEach(p -> p.widget().setPosition(left + p.x(), area.top() + p.y()));
	}
}
