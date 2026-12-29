package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.GridBagConstraints;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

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
	private final JLabel keys = new JLabel(Shortcuts.isMac() ? "\u2318\u21a9" : "Ctrl+Enter");

	/** @param update what the button does */
	UpdateLine(ResourceBundle words, Runnable update) {
		super(new BorderLayout(UIScale.scale(12), 0));
		setName("updateLine");
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(16), UIScale.scale(8), UIScale.scale(16)));
		JPanel place = new JPanel(new BorderLayout()); // the text wraps at its width
		place.setOpaque(false);
		text.setName("updateLineText");
		place.add(text);
		button.setName("updateHere");
		button.addActionListener(e -> update.run());
		keys.setName("updateKeys");
		JPanel middle = new JPanel(new GridBagLayout()); // the button keeps its height beside a text of three lines
		middle.setOpaque(false);
		GridBagConstraints beside = new GridBagConstraints();
		beside.insets = new Insets(0, 0, 0, UIScale.scale(12));
		middle.add(keys, beside);
		middle.add(button);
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
