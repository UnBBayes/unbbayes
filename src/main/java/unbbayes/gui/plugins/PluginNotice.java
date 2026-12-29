package unbbayes.gui.plugins;

import java.awt.Dimension;
import java.awt.Graphics;
import java.util.function.Consumer;

import javax.accessibility.AccessibleContext;
import javax.swing.JButton;
import javax.swing.JComponent;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.plugins.PluginWords.Action;
import unbbayes.gui.plugins.PluginWords.Notice;

/** A box over the whole width: the one on top of the list, or what is said about all plug-ins of a view. */
final class PluginNotice extends JComponent implements PluginLook.Flowing {

	private static final long serialVersionUID = 1L;

	private final FlowText text = new FlowText();
	/** the same one for every text, so that it keeps the focus when <i>Update all</i> becomes <i>Cancel</i> */
	private final JButton button = PluginLook.button("");
	private final boolean large;
	private transient Notice notice;

	/** @param large whether the button goes below the text */
	PluginNotice(boolean large, Consumer<Action> press) {
		this.large = large;
		button.setName("noticeButton");
		button.addActionListener(e -> press.accept(notice.button.action));
		add(text);
		add(button);
	}

	/** @param next what to show; not null */
	void show(Notice next) {
		boolean isOther = notice == null || notice.title == null || !notice.title.equals(next.title);
		notice = next;
		text.clear();
		boolean isQuiet = next.kind == Notice.Kind.QUIET;
		text.add(next.title, isQuiet ? 13 : 14, true, CanvasPalette::text, 0);
		if (next.title != null && !isQuiet) {
			text.newLine();
		}
		text.add(next.text, isQuiet ? 13 : 12.5f, false, CanvasPalette::text, 0);
		button.setVisible(next.button != null);
		if (next.button != null) {
			button.setText(next.button.text);
			button.getAccessibleContext().setAccessibleName(next.button.spoken);
			if (next.button.action == Action.UPDATE_ALL) {
				PluginLook.main(button);
			} else {
				PluginLook.plain(button);
			}
		}
		if (isOther) { // a screen reader hears a new box, but not each download that is ready
			getAccessibleContext().firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, null, text.getText());
		}
		getAccessibleContext().setAccessibleName(text.getText());
	}

	JButton getButton() {
		return button;
	}

	private int getTextWidth(int width) {
		int inner = width - 2 * PluginSizes.px(16);
		// lines longer than in the pictures are hard to read
		return Math.min(PluginSizes.px(790), large || !button.isVisible() ? inner : Math.min(PluginSizes.px(500), inner - button.getPreferredSize().width - PluginSizes.px(16)));
	}

	@Override
	public int getHeightFor(int width) {
		int height = text.getHeightFor(getTextWidth(width)) + 2 * PluginSizes.px(11);
		return large && button.isVisible() ? height + PluginSizes.px(8) + button.getPreferredSize().height
				: Math.max(height, button.isVisible() ? button.getPreferredSize().height + PluginSizes.px(16) : 0);
	}

	@Override
	public void doLayout() {
		int pad = PluginSizes.px(16);
		int width = getTextWidth(getWidth());
		int height = text.getHeightFor(width);
		text.setBounds(pad, large ? PluginSizes.px(11) : (getHeight() - height) / 2, width, height);
		if (large) {
			Dimension size = button.getPreferredSize();
			button.setBounds(pad, text.getY() + height + PluginSizes.px(8), size.width, size.height);
		} else {
			PluginLook.placeRight(button, getWidth() - PluginSizes.px(14), getHeight() / 2);
		}
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette palette = CanvasPalette.current();
		if (notice.kind == Notice.Kind.NEWS) {
			PluginLook.box(g, this, PluginLook.news(), palette.accent(), 10);
		} else if (notice.kind == Notice.Kind.PROBLEM) {
			PluginLook.box(g, this, palette.warningFill(), palette.warning(), 10);
		} else {
			PluginLook.box(g, this, null, palette.nodeBorder(), 8);
		}
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJComponent() {
				private static final long serialVersionUID = 1L;

				@Override
				public javax.accessibility.AccessibleRole getAccessibleRole() {
					return javax.accessibility.AccessibleRole.PANEL;
				}
			};
		}
		return accessibleContext;
	}
}
