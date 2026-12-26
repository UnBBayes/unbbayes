package unbbayes.evaluation.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.text.MessageFormat;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

/**
 * A line of the evaluation dialog that names some states of the target, with an icon before it (#3846). There is no line and no
 * empty space without states.
 * <p>
 * The text wraps at the width of the dialog, and the line is always as high as its text: a label would be cut off, and the
 * {@link javax.swing.BoxLayout} of the dialog would give a text area more or less than it needs. Tab reaches the line, so a screen
 * reader can read it, with the tooltip as its description.
 */
class StatesNote extends JPanel {

	private static final long serialVersionUID = 1L;

	/** More states than this are only counted: a numeric target can have dozens. */
	static final int MOST_NAMES = 5;

	/** The width to plan with before the dialog has one: that of its tables. */
	private static final int USUAL_WIDTH = 500;

	private final String pattern;
	private final String andMore;
	private final JTextArea text = new JTextArea() {
		private static final long serialVersionUID = 1L;

		@Override
		public void updateUI() { // also when the theme changes
			super.updateUI();
			setFont(UIManager.getFont("Label.font"));
			setForeground(UIManager.getColor("Label.foreground"));
			setOpaque(false);
			showFocus();
		}

		/** A text that can't be edited shows no caret, so a border says that it has the focus. */
		private void showFocus() {
			Color color = UIManager.getColor("Component.focusedBorderColor");
			setBorder(isFocusOwner() ? BorderFactory.createLineBorder(color == null ? getForeground() : color)
					: BorderFactory.createEmptyBorder(1, 1, 1, 1));
		}

		@Override
		protected void processFocusEvent(FocusEvent e) {
			super.processFocusEvent(e);
			showFocus();
		}
	};

	/**
	 * @param icon    before the text
	 * @param pattern the text, with {0} for the names
	 * @param andMore the names when there are too many: {0} for the first ones, {1} for the number of others
	 * @param toolTip what the line means
	 */
	StatesNote(Icon icon, String pattern, String andMore, String toolTip) {
		super(new BorderLayout(6, 0));
		this.pattern = pattern;
		this.andMore = andMore;
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(2, 5, 3, 5)); // the 5 pixels of the rows above and below it
		JLabel iconLabel = new JLabel(icon);
		iconLabel.setVerticalAlignment(SwingConstants.TOP);
		iconLabel.setBorder(BorderFactory.createEmptyBorder(1, 0, 0, 0));
		iconLabel.setToolTipText(toolTip);
		text.setEditable(false);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null); // Tab leaves it again
		text.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		text.setToolTipText(toolTip);
		text.getAccessibleContext().setAccessibleDescription(toolTip);
		add(iconLabel, BorderLayout.LINE_START);
		add(text, BorderLayout.CENTER);
		setVisible(false);
	}

	/** @param states the names, in the order of the target's states; none or null hides the line */
	void setStates(List<String> states) {
		boolean isShown = states != null && !states.isEmpty();
		String line = "";
		if (isShown) {
			String names = String.join(", ", states.subList(0, Math.min(MOST_NAMES, states.size())));
			if (states.size() > MOST_NAMES) {
				names = MessageFormat.format(andMore, names, String.valueOf(states.size() - MOST_NAMES));
			}
			line = MessageFormat.format(pattern, names);
		}
		text.setText(line);
		text.getAccessibleContext().setAccessibleName(line);
		setVisible(isShown);
		revalidate();
	}

	/** @return the text shown; empty if the line is hidden */
	String getText() {
		return isVisible() ? text.getText() : "";
	}

	/** As high as the text at the width that the line gets. */
	@Override
	public Dimension getPreferredSize() {
		int width = getParent() == null || getParent().getWidth() <= 0 ? USUAL_WIDTH
				: getParent().getWidth() - getParent().getInsets().left - getParent().getInsets().right;
		Insets insets = getInsets();
		BorderLayout layout = (BorderLayout) getLayout();
		Dimension icon = layout.getLayoutComponent(BorderLayout.LINE_START).getPreferredSize();
		// measured on a copy: a new size of the text shown would ask for another layout during this one
		JTextArea copy = new JTextArea(text.getText());
		copy.setFont(text.getFont());
		copy.setBorder(text.getBorder());
		copy.setLineWrap(true);
		copy.setWrapStyleWord(true);
		copy.setSize(Math.max(1, width - insets.left - insets.right - icon.width - layout.getHgap()), Short.MAX_VALUE);
		return new Dimension(width, Math.max(icon.height, copy.getPreferredSize().height) + insets.top + insets.bottom);
	}

	/** Never lower than the text, and narrow, so that the dialog can shrink. */
	@Override
	public Dimension getMinimumSize() {
		return new Dimension(1, getPreferredSize().height);
	}

	/** Never higher than the text either. */
	@Override
	public Dimension getMaximumSize() {
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
