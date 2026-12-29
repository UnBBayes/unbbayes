package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridBagLayout;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The line above the cards of <i>Beliefs</i> that says what an update does, when it changes the network for good, with <i>Update here</i>
 * (#2989; "An update that changes the network for good" in {@code docs/design/core-5.md}). The button isn't the default one and has no key.
 */
final class UpdateLine extends JPanel {

	private static final long serialVersionUID = 1L;

	private final WrappedText text = new WrappedText(false);

	/** @param update what <i>Update here</i> does */
	UpdateLine(ResourceBundle words, Runnable update) {
		super(new BorderLayout(UIScale.scale(12), 0));
		setName("updateLine");
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(16), UIScale.scale(8), UIScale.scale(16)));
		JPanel place = new JPanel(new BorderLayout()); // the text wraps at its width
		place.setOpaque(false);
		text.setName("updateLineText");
		place.add(text);
		JButton here = new JButton(words.getString("updateHere"));
		here.setName("updateHere");
		here.addActionListener(e -> update.run());
		JPanel middle = new JPanel(new GridBagLayout()); // the button keeps its height beside a text of three lines
		middle.setOpaque(false);
		middle.add(here);
		add(place, BorderLayout.CENTER);
		add(middle, BorderLayout.EAST);
		setVisible(false);
	}

	/** @param what in bold, what is the case now. @param then what an update does */
	void setText(String what, String then) {
		text.setWords("", what, " " + then);
		getAccessibleContext().setAccessibleName(what + " " + then);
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
