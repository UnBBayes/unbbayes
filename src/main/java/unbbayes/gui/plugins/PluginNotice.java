package unbbayes.gui.plugins;

import java.awt.Dimension;
import java.awt.Graphics;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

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
	/** stands before the other one */
	private final JButton second = PluginLook.button("");
	/** on a line of its own below the text */
	private final JButton link = PluginLook.link("");
	private final FlowText after = new FlowText();
	private final boolean large;
	private transient Notice notice;

	/** @param large whether the button goes below the text */
	PluginNotice(boolean large, Consumer<Action> press) {
		this.large = large;
		button.setName("noticeButton");
		button.addActionListener(e -> press.accept(notice.button.action));
		second.setName("noticeSecond");
		second.addActionListener(e -> press.accept(notice.second.action));
		link.setName("noticeLink");
		link.setMargin(new java.awt.Insets(0, 0, 0, 0));
		link.setHorizontalAlignment(JButton.LEADING);
		link.addActionListener(e -> press.accept(notice.link.action));
		add(text);
		add(link);
		add(after);
		add(second);
		add(button);
	}

	/** Shows what a button says; nothing if there is none. */
	private static void show(JButton button, PluginWords.Button next) {
		button.setVisible(next != null);
		if (next != null) {
			button.setText(next.text);
			button.getAccessibleContext().setAccessibleName(next.spoken);
			button.setEnabled(next.off == null);
			button.setToolTipText(next.off);
		}
	}

	/** @param next what to show; not null */
	void show(Notice next) {
		boolean isOther = notice == null || !(notice.title + notice.text).equals(next.title + next.text) && (next.title == null || !next.title.equals(notice.title));
		notice = next;
		text.clear();
		boolean isQuiet = next.kind == Notice.Kind.QUIET || next.kind == Notice.Kind.REASON;
		text.add(next.title, isQuiet ? 13 : 14, true, CanvasPalette::text, 0);
		if (next.title != null && !isQuiet) {
			text.newLine();
		}
		text.add(next.text, isQuiet ? 13 : 12.5f, false, CanvasPalette::text, 0);
		after.clear();
		after.add(next.after, 12.5f, false, CanvasPalette::text, 0);
		show(link, next.link);
		show(second, next.second);
		show(button, next.button);
		if (next.button != null) {
			if (next.button.action == Action.UPDATE_ALL || next.button.action == Action.RESTART || next.button.action == Action.PUT_ASIDE) {
				PluginLook.main(button);
			} else {
				PluginLook.plain(button);
			}
		}
		if (isOther) { // a screen reader hears a new box, but not each download that is ready
			getAccessibleContext().firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, null, getAllText());
		}
		getAccessibleContext().setAccessibleName(getAllText());
	}

	/** @return the text with the path or link in it, as it is read */
	private String getAllText() {
		return (text.getText() + (link.isVisible() ? " " + notice.link.text : "") + (after.isEmpty() ? "" : " " + after.getText())).trim();
	}

	JButton getButton() {
		return button;
	}

	/** @return the room of the buttons, with the gap between them */
	private int getButtonsWidth() {
		return (button.isVisible() ? button.getPreferredSize().width : 0) + (second.isVisible() ? second.getPreferredSize().width + PluginSizes.px(8) : 0);
	}

	private int getTextWidth(int width) {
		int inner = width - 2 * PluginSizes.px(16);
		return Math.min(PluginSizes.px(790), large || !button.isVisible() ? inner : inner - getButtonsWidth() - PluginSizes.px(16));
	}

	/** Puts the text, the link and what comes after it below each other. @return their height */
	private int place(int x, int y, int width, boolean apply) {
		int gap = PluginSizes.px(3);
		int height = text.getHeightFor(width);
		if (apply) {
			text.setBounds(x, y, width, height);
		}
		if (link.isVisible()) {
			if (apply) { // a long path loses its middle, and its tooltip has all of it
				String whole = notice.link.text;
				String fitting = notice.link.action != Action.DOWNLOAD_PAGE ? shorten(whole, link.getFontMetrics(link.getFont())::stringWidth, width) : whole;
				if (!fitting.equals(link.getText())) {
					link.setText(fitting);
				}
				if (link.isEnabled()) {
					link.setToolTipText(fitting.equals(whole) ? null : whole);
				}
			}
			Dimension size = link.getPreferredSize();
			if (apply) {
				int edge = link.getInsets().left; // its letters stand below those of the text
				link.setBounds(x - edge, y + height + gap, Math.min(size.width, width + 2 * edge), size.height);
			}
			height += gap + size.height;
		}
		if (!after.isEmpty()) {
			int more = after.getHeightFor(width);
			if (apply) {
				after.setBounds(x, y + height + gap, width, more);
			}
			height += gap + more;
		} else if (apply) {
			after.setBounds(x, y, 0, 0);
		}
		return height;
	}

	/**
	 * Leaves out folders in the middle of a path, as in <code>/Users/ana/\u2026/5/plugins</code>: the end says which folder it is.
	 * @param width measures a text
	 * @return the path if there is room for it
	 */
	static String shorten(String path, ToIntFunction<String> width, int room) {
		if (width.applyAsInt(path) <= room) {
			return path;
		}
		char slash = path.indexOf('/') < 0 ? '\\' : '/';
		String[] parts = path.split(slash == '/' ? "/" : "\\\\");
		String shorter = path;
		for (int last = Math.min(2, parts.length - 1); last > 0; last--) {
			String end = String.join(String.valueOf(slash), Arrays.asList(parts).subList(parts.length - last, parts.length));
			for (int first = parts.length - last - 1; first >= 0; first--) {
				String start = first == 0 ? "" : String.join(String.valueOf(slash), Arrays.asList(parts).subList(0, first)) + slash;
				shorter = start + "\u2026" + slash + end;
				if (width.applyAsInt(shorter) <= room) {
					return shorter;
				}
			}
		}
		return shorter;
	}

	@Override
	public int getHeightFor(int width) {
		int height = place(0, 0, getTextWidth(width), false) + 2 * PluginSizes.px(11);
		return large && button.isVisible() ? height + PluginSizes.px(8) + button.getPreferredSize().height
				: Math.max(height, button.isVisible() ? button.getPreferredSize().height + PluginSizes.px(16) : 0);
	}

	@Override
	public void doLayout() {
		int pad = PluginSizes.px(16);
		int width = getTextWidth(getWidth());
		int height = place(0, 0, width, false);
		int top = large ? PluginSizes.px(11) : (getHeight() - height) / 2;
		place(pad, top, width, true);
		if (large) {
			int x = pad;
			for (JButton each : new JButton[] { second, button }) {
				if (each.isVisible()) {
					Dimension size = each.getPreferredSize();
					each.setBounds(x, top + height + PluginSizes.px(8), size.width, size.height);
					x += size.width + PluginSizes.px(8);
				}
			}
		} else {
			PluginLook.placeRight(button, getWidth() - PluginSizes.px(14), getHeight() / 2);
			PluginLook.placeRight(second, button.getX() - PluginSizes.px(8), getHeight() / 2);
		}
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette palette = CanvasPalette.current();
		if (notice.kind == Notice.Kind.NEWS) {
			PluginLook.box(g, this, PluginLook.news(), palette.accent(), 10);
		} else if (notice.kind == Notice.Kind.PROBLEM || notice.kind == Notice.Kind.REASON) {
			PluginLook.box(g, this, palette.warningFill(), palette.warning(), 10);
		} else {
			PluginLook.box(g, this, palette.canvas(), palette.nodeBorder(), 8);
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
