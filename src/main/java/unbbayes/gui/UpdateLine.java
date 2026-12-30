package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridBagLayout;
import java.awt.Font;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.GridBagConstraints;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

import unbbayes.gui.util.Shortcuts;

/**
 * The line above the cards of <i>Beliefs</i> that says what an update does, when it changes the network for good, with <i>Update a copy</i>
 * and <i>Update here</i> (#2989, #3001; "An update that changes the network for good" in {@code docs/design/core-5.md}). <i>Update here</i>
 * isn't the default one and has no key.
 */
final class UpdateLine extends JPanel {

	private static final long serialVersionUID = 1L;

	private final WrappedText text = new WrappedText(false);

	private final JButton button = new JButton();
	/** <i>Update a copy</i>, the safe way for an update that changes the network. */
	private final JButton copy = new JButton();
	private final Runnable updateCopy;
	/** The buttons and the keys. The keys stand before the blue button, which is at the right end. */
	private final JPanel middle;
	/** The keys of <i>Update now</i>, in the muted colour. */
	private final JLabel keys = new JLabel(Shortcuts.isMac() ? "\u2318\u21a9" : "Ctrl+Enter") {
		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			size.width += NodeValueList.sharpExtra(this, getText());
			return size;
		}

		@Override
		public Color getForeground() {
			return CanvasPalette.current().mutedText();
		}
	};
	/** Whether the button was used, so that the keyboard has to go somewhere else when the line goes. */
	private boolean used;

	/** the &times; after the button, or null on a line that can't be taken away */
	private final JButton away;

	/**
	 * The line of <i>Beliefs</i>.
	 *
	 * @param update     what the button does
	 * @param updateCopy what <i>Update a copy</i> does
	 */
	UpdateLine(ResourceBundle words, Runnable update, Runnable updateCopy) {
		this(words, update, updateCopy, null);
	}

	/**
	 * A line that can be taken away, with a &times; after its button and no <i>Update a copy</i>: the one above the canvas of
	 * <i>Model</i> (#2987).
	 *
	 * @param action what the button does
	 * @param close  what the &times; does
	 */
	static UpdateLine closable(ResourceBundle words, Runnable action, Runnable close) {
		return new UpdateLine(words, action, null, close);
	}

	private UpdateLine(ResourceBundle words, Runnable update, Runnable updateCopy, Runnable close) {
		super(new BorderLayout(UIScale.scale(12), 0));
		setName("updateLine");
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(16), UIScale.scale(8), UIScale.scale(16)));
		JPanel place = new JPanel(new BorderLayout()) { // the text wraps at its width, and one line stands level with the button
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				text.setSize(getWidth(), text.getHeight());
				int high = Math.min(getHeight(), text.getPreferredSize().height);
				text.setBounds(0, (getHeight() - high) / 2, getWidth(), high);
			}
		};
		place.setOpaque(false);
		text.setName("updateLineText");
		place.add(text);
		button.setName("updateHere");
		button.addActionListener(e -> {
			used = true;
			update.run();
		});
		this.updateCopy = updateCopy;
		copy.setName("updateCopy");
		copy.setText(words.getString("updateCopy"));
		copy.addActionListener(e -> {
			this.updateCopy.run(); // the line stays, so its button isn't remembered as used
		});
		copy.setVisible(false);
		keys.setName("updateKeys");
		middle = new JPanel(new GridBagLayout()); // the button keeps its height beside a text of three lines
		middle.setOpaque(false);
		GridBagConstraints beside = new GridBagConstraints();
		beside.insets = new Insets(0, UIScale.scale(12), 0, 0);
		if (close == null) { // the other line has neither the keys nor Update a copy, also not hidden ones
			middle.add(keys, beside);
		}
		middle.add(button, beside);
		if (close == null) {
			middle.add(copy, beside);
		}
		away = close == null ? null : new JButton("\u00d7");
		if (away != null) {
			// this one stands in one column with the &times; of the table under the canvas, which is this far from the edge
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(16), UIScale.scale(8), UIScale.scale(8)));
			away.getAccessibleContext().setAccessibleName(words.getString("modelRefusalClose"));
			away.setToolTipText(words.getString("modelRefusalClose"));
			away.putClientProperty("JButton.buttonType", "toolBarButton");
			away.addActionListener(e -> close.run());
			GridBagConstraints last = new GridBagConstraints();
			middle.add(away, last);
		}
		JLabel mark = new JLabel("!"); // so that the colour isn't the only sign
		mark.setName(close == null ? "updateMark" : "modelRefusalMark");
		mark.setFont(mark.getFont().deriveFont(Font.BOLD));
		mark.setVerticalAlignment(SwingConstants.CENTER);
		mark.getAccessibleContext().setAccessibleName("");
		add(mark, BorderLayout.WEST);
		add(place, BorderLayout.CENTER);
		add(middle, BorderLayout.EAST);
		setVisible(false);
	}

	/** The line has its own gap before the first of them: a second one would cost the text room. */
	private void firstWithoutGap(java.awt.Component first) {
		GridBagLayout layout = (GridBagLayout) middle.getLayout();
		for (java.awt.Component part : middle.getComponents()) {
			GridBagConstraints beside = layout.getConstraints(part);
			beside.insets = new Insets(0, part == first ? 0 : UIScale.scale(12), 0, 0);
			layout.setConstraints(part, beside);
		}
		middle.revalidate();
	}

	/**
	 * @param what  in bold, what is the case now
	 * @param then  what an update does, or an empty text
	 * @param name  what the button says
	 * @param byKey whether the key of <i>Update now</i> does what the button does
	 */
	void setText(String what, String then, String name, boolean byKey) {
		String rest = then.isEmpty() ? "" : " " + then;
		text.setWords("", what, rest);
		getAccessibleContext().setAccessibleName(what + rest);
		button.setText(name);
		keys.setVisible(byKey);
		firstWithoutGap(byKey ? keys : button);
		copy.setVisible(false);
		middle.setComponentZOrder(keys, 0);
		button.putClientProperty("FlatLaf.style", byKey ? ModelHeader.MAIN_CHOICE : null); // the other one changes the network for good
	}

	/**
	 * Says one sentence, all of it in the normal weight.
	 *
	 * @param name what the button says, or null for no button
	 * @param does what the button does, for its tooltip
	 */
	void setSentence(String sentence, String name, String does) {
		text.setWords(sentence, "", "");
		text.setToolTipText(null);
		getAccessibleContext().setAccessibleName(sentence);
		button.setText(name);
		button.setToolTipText(does);
		button.setVisible(name != null);
		button.setDefaultCapable(false); // it changes numbers that the user typed
		keys.setVisible(false);
		copy.setVisible(false);
	}

	/** @param tip what the pointer over the sentence shows, when the sentence doesn't say all; it goes with the next sentence */
	void setTip(String tip) {
		text.setToolTipText(tip);
	}

	/** Gives the line and its parts the names by which they are found. */
	void setNames(String line) {
		setName(line);
		text.setName(line + "Text");
		button.setName(line + "Button");
		if (away != null) {
			away.setName(line + "Close");
		}
	}

	/**
	 * Offers <i>Update a copy</i> before the other button, after {@link #setText}. It is the blue one, with the keys, when it can be done.
	 *
	 * @param not why it can't, or null
	 */
	void offerCopy(String not) {
		copy.setVisible(true);
		copy.setEnabled(not == null);
		copy.setToolTipText(not);
		copy.putClientProperty("FlatLaf.style", not == null ? ModelHeader.MAIN_CHOICE : null);
		keys.setVisible(not == null);
		middle.setComponentZOrder(button, 0); // Update here, which can't be undone, isn't where the blue button usually is
		firstWithoutGap(button);
	}

	/** Remembers that the keyboard is on the button, before something else takes it. */
	void keepKeyboard() {
		used |= button.isFocusOwner() || copy.isFocusOwner();
	}

	/** @return whether the keyboard is on the button or the button was used since the last call */
	boolean takeUsed() {
		boolean was = used || button.isFocusOwner() || copy.isFocusOwner();
		used = false;
		return was;
	}

	/** Follows the theme. */
	@Override
	public Color getBackground() {
		return CanvasPalette.current().warningFill();
	}

	/** @return a panel with this line above the canvas, as high as its text needs at that width */
	JPanel above(Component canvas) {
		JPanel both = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				if (UpdateLine.this.isVisible()) {
					UpdateLine.this.setSize(getWidth(), UpdateLine.this.getHeight());
					UpdateLine.this.doLayout(); // the text's place gets its width, on which the height depends
				}
				super.doLayout();
			}
		};
		both.setOpaque(false);
		both.add(this, BorderLayout.NORTH);
		both.add(canvas, BorderLayout.CENTER);
		return both;
	}
}
