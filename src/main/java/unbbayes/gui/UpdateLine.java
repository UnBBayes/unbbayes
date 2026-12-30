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
 * The line above the cards of <i>Beliefs</i> that says what an update does, when it changes the network for good, with <i>Update here</i>
 * (#2989; "An update that changes the network for good" in {@code docs/design/core-5.md}). The button isn't the default one and has no key.
 */
final class UpdateLine extends JPanel {

	private static final long serialVersionUID = 1L;

	private final WrappedText text = new WrappedText(false);

	private final JButton button = new JButton();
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

	/** @param update what the button does */
	UpdateLine(ResourceBundle words, Runnable update) {
		this(words, update, null);
	}

	/**
	 * @param update what the button does
	 * @param close  what a &times; after the button does, or null for a line without one
	 */
	UpdateLine(ResourceBundle words, Runnable update, Runnable close) {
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
		keys.setName("updateKeys");
		JPanel middle = new JPanel(new GridBagLayout()); // the button keeps its height beside a text of three lines
		middle.setOpaque(false);
		GridBagConstraints beside = new GridBagConstraints();
		beside.insets = new Insets(0, 0, 0, UIScale.scale(12));
		middle.add(keys, beside);
		middle.add(button);
		away = close == null ? null : new JButton("\u00d7");
		if (away != null) {
			away.getAccessibleContext().setAccessibleName(words.getString("modelRefusalClose"));
			away.setToolTipText(words.getString("modelRefusalClose"));
			away.putClientProperty("JButton.buttonType", "toolBarButton");
			away.addActionListener(e -> close.run());
			middle.add(away, beside);
		}
		JLabel mark = new JLabel("!"); // so that the colour isn't the only sign
		mark.setName("updateMark");
		mark.setFont(mark.getFont().deriveFont(Font.BOLD));
		mark.setVerticalAlignment(SwingConstants.CENTER);
		mark.getAccessibleContext().setAccessibleName("");
		add(mark, BorderLayout.WEST);
		add(place, BorderLayout.CENTER);
		add(middle, BorderLayout.EAST);
		setVisible(false);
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
		getAccessibleContext().setAccessibleName(sentence);
		button.setText(name);
		button.setToolTipText(does);
		button.setVisible(name != null);
		button.setDefaultCapable(false); // it changes numbers that the user typed
		keys.setVisible(false);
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

	/** Remembers that the keyboard is on the button, before something else takes it. */
	void keepKeyboard() {
		used |= button.isFocusOwner();
	}

	/** @return whether the keyboard is on the button or the button was used since the last call */
	boolean takeUsed() {
		boolean was = used || button.isFocusOwner();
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
