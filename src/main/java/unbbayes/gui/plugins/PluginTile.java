package unbbayes.gui.plugins;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;

import javax.accessibility.AccessibleAction;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JProgressBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.plugins.PluginWords.Action;
import unbbayes.gui.plugins.PluginWords.Line;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf;

/**
 * One plug-in in the list: its picture, its name and version, a sentence, and one button at most. It is a row, or a card under <i>Need
 * your attention</i>. The same component stays for the plug-in while the window is open, so the focus stays where it is.
 */
final class PluginTile extends JComponent implements PluginLook.Flowing {

	private static final long serialVersionUID = 1L;

	private static final double LARGER = 1.2;

	private final transient PluginEntry entry;
	private final boolean card;
	/** whether the button and the bar go below the text */
	private final boolean large;
	private final transient PluginPicture picture;
	private final FlowText title = new FlowText();
	private final FlowText text = new FlowText();
	private final JButton button = PluginLook.button("");
	private final JProgressBar bar = new JProgressBar(0, 1000);
	private transient Action action;
	private State shown;
	/** whether the button had the focus when it went away, so that the next one gets it */
	private boolean wasOnButton;

	PluginTile(PluginEntry entry, boolean card, boolean large, BiConsumer<Action, PluginEntry> press) {
		this.entry = entry;
		this.card = card;
		this.large = large;
		this.picture = new PluginPicture(entry.getId(), card ? LARGER : 1);
		setName((card ? "card." : "row.") + entry.getId());
		button.setName("button." + entry.getId());
		button.addActionListener(e -> press.accept(action, this.entry));
		bar.putClientProperty("JProgressBar.largeHeight", false);
		bar.setFocusable(false);
		add(title);
		add(text);
		add(button);
		add(bar);
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.setCursor(Cursor.getDefaultCursor());
		addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (SwingUtilities.isLeftMouseButton(e)) {
					press.accept(Action.DETAILS, PluginTile.this.entry);
				}
			}
		});
		getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "open");
		getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "open");
		getActionMap().put("open", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				press.accept(Action.DETAILS, PluginTile.this.entry);
			}
		});
		addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(FocusEvent e) {
				repaint();
			}

			@Override
			public void focusLost(FocusEvent e) {
				wasOnButton &= e.isTemporary();
				repaint();
			}
		});
	}

	PluginEntry getEntry() {
		return entry;
	}

	JButton getButton() {
		return button;
	}

	/** @return whether the button is there and can be used */
	boolean canPress() {
		return button.isVisible() && button.isEnabled();
	}

	/** Says what is so now. @param withExperimental whether an experimental one says so */
	void update(PluginWords words, PluginShelf shelf, boolean withExperimental) {
		title.clear();
		title.add(entry.getName(words.getLanguage()), 13, true, CanvasPalette::text, 0);
		String version = entry.isInstalled() ? entry.getVersion() : entry.getNewVersion() != null ? entry.getNewVersion() : entry.getForNewer();
		if (!card) {
			addVersion(title, version, 10, CanvasPalette::mutedText);
		}
		title.add(words.label(entry, withExperimental), 12, false, card ? CanvasPalette::text : CanvasPalette::mutedText, 12);
		if (card) {
			title.newLine();
			title.add(words.describe(entry), 12, false, CanvasPalette::text, 0);
			title.newLine();
			addVersion(title, version, 0, CanvasPalette::text);
		}
		Line line = card ? words.card(entry, shelf) : words.row(entry, shelf);
		text.clear();
		float size = card ? 12.5f : 12;
		text.add(line.bold, size, true, CanvasPalette::text, 0);
		text.add(line.text, size, false, card ? CanvasPalette::text : CanvasPalette::mutedText, 0);
		if (line.note != null) {
			text.newLine();
			text.add(line.note, size, entry.getState() != State.NEEDS_NEWER_UNBBAYES, card ? CanvasPalette::text : CanvasPalette::mutedText, 0);
		}
		bar.setBackground(CanvasPalette.current().nodeBorder());
		bar.setVisible(entry.getState() == State.DOWNLOADING);
		bar.setValue(entry.getSize() <= 0 ? 0 : (int) (1000 * entry.getDone() / entry.getSize()));
		update(line.button);
		String spoken = title.getText() + ". " + text.getText();
		getAccessibleContext().setAccessibleDescription(null);
		if (shown != null && shown != entry.getState()) { // once for each change, not for each megabyte
			getAccessibleContext().firePropertyChange(AccessibleContext.ACCESSIBLE_NAME_PROPERTY, null, spoken);
		}
		shown = entry.getState();
		repaint();
	}

	private void addVersion(FlowText to, String version, int gap, java.util.function.Function<CanvasPalette, java.awt.Color> color) {
		boolean isNew = PluginWords.hasNewVersion(entry);
		to.add(isNew ? version + " \u2192" : version, 12, false, color, gap);
		if (isNew) {
			to.add(entry.getNewVersion(), 12, true, CanvasPalette::accent, 12);
		}
	}

	private void update(PluginWords.Button next) {
		boolean canPress = next != null && next.off == null;
		action = next == null ? null : next.action;
		if (!canPress && button.isFocusOwner()) {
			setFocusable(true);
			wasOnButton = requestFocusInWindow();
		}
		button.setVisible(next != null);
		button.setEnabled(canPress);
		if (next == null) {
			return;
		}
		button.setToolTipText(next.off);
		button.setText(next.text);
		PluginLook.asLink(button, next.action == Action.DOWNLOAD_PAGE); // it changes nothing here
		button.getAccessibleContext().setAccessibleName(next.spoken);
		if (!canPress) {
			return;
		}
		if (wasOnButton) { // also when the focus is still on its way to this row, because the download was that quick
			button.setFocusable(true);
			button.requestFocusInWindow();
		}
		wasOnButton = false;
	}

	private int left() {
		return PluginSizes.px(card ? 72 : 51);
	}

	/** @return the room beside the text */
	private int right() {
		if (large) {
			return 0;
		}
		return button.isVisible() && !card ? button.getPreferredSize().width + PluginSizes.px(28)
				: bar.isVisible() ? PluginSizes.px(card ? 14 : 170) : 0;
	}

	@Override
	public int getHeightFor(int width) {
		return place(width, 0, false);
	}

	/** @return the height for this width */
	private int place(int width, int height, boolean apply) {
		int pad = PluginSizes.px(card ? 14 : 0);
		int inner = width - left() - pad;
		int titleHeight = title.getHeightFor(inner - (card ? 0 : right()));
		int top = card ? pad : 0;
		int y = top + titleHeight;
		int textLeft = card ? pad : left();
		int textWidth = card ? width - 2 * pad : inner - right();
		int textTop = card ? Math.max(y, top + picture.getIconHeight()) + PluginSizes.px(8) : y + PluginSizes.px(1);
		int textHeight = text.getHeightFor(textWidth);
		int bottom = textTop + textHeight;
		Dimension size = button.getPreferredSize();
		if (apply) {
			title.setBounds(left(), top, inner - (card ? 0 : right()), titleHeight);
			text.setBounds(textLeft, textTop, textWidth, textHeight);
		}
		if (card || large) { // below the text
			int gap = PluginSizes.px(card ? 10 : 6);
			int barHeight = PluginSizes.px(8);
			if (apply) {
				int buttonTop = card ? height - pad - size.height : bottom + gap;
				button.setBounds(card && !large ? width - pad - size.width : textLeft, buttonTop, size.width, size.height);
				bar.setBounds(textLeft, card ? height - pad - barHeight : bottom + gap, Math.min(textWidth, PluginSizes.px(150)), barHeight);
			}
			// a card has room for its button from the start, so nothing moves when it comes and goes
			bottom += card || button.isVisible() ? gap + size.height : bar.isVisible() ? gap + barHeight : 0;
			return Math.max(bottom, picture.getIconHeight()) + pad;
		}
		int all = Math.max(bottom, picture.getIconHeight());
		if (apply) {
			PluginLook.placeRight(button, width, Math.min(height, all) / 2);
			int barHeight = PluginSizes.px(8);
			bar.setBounds(width - PluginSizes.px(150), (Math.min(height, all) - barHeight) / 2, PluginSizes.px(150), barHeight);
		}
		return all;
	}

	@Override
	public void doLayout() {
		place(getWidth(), getHeight(), true);
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette palette = CanvasPalette.current();
		int pad = PluginSizes.px(card ? 14 : 0);
		if (card) {
			boolean isCalm = entry.getState() == State.UPDATED || entry.getState() == State.REMOVED;
			PluginLook.box(g, this, isCalm ? palette.nodeFill() : palette.warningFill(), isCalm ? palette.outline() : palette.warning(), 10);
		}
		picture.paintIcon(this, g, pad, pad);
		if (isFocusOwner()) {
			PluginLook.box(g, this, null, palette.accent(), 6);
		}
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new Spoken();
		}
		return accessibleContext;
	}

	/** What a screen reader knows about it: it can open the page too. */
	private final class Spoken extends AccessibleJComponent implements AccessibleAction {

		private static final long serialVersionUID = 1L;

		@Override
		public AccessibleRole getAccessibleRole() {
			return AccessibleRole.LIST_ITEM;
		}

		@Override
		public String getAccessibleName() {
			return title.getText() + ". " + text.getText();
		}

		@Override
		public AccessibleAction getAccessibleAction() {
			return this;
		}

		@Override
		public int getAccessibleActionCount() {
			return 1;
		}

		@Override
		public String getAccessibleActionDescription(int i) {
			return i == 0 ? AccessibleAction.CLICK : null;
		}

		@Override
		public boolean doAccessibleAction(int i) {
			if (i == 0) {
				getActionMap().get("open").actionPerformed(new ActionEvent(PluginTile.this, ActionEvent.ACTION_PERFORMED, "open"));
			}
			return i == 0;
		}
	}
}
