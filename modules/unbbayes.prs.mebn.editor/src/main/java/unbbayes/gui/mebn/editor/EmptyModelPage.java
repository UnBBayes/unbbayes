package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** What stands in place of the canvas while the model has no MFrag: what an MFrag is, and two ways to begin. */
class EmptyModelPage extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int TEXT_WIDTH = 430;

	private final JLabel title;
	private final JTextArea text;
	private final JPanel card = new Card();
	final JButton add;
	final JButton example;

	/** @param openExample shows the examples; null when there is no main window to show them */
	EmptyModelPage(Words words, Runnable addMFrag, Runnable openExample) {
		super(new BorderLayout()); // the editor puts a plug-in's note at the top
		setName("emptyModel");
		title = new JLabel(words.get("emptyTitle"));
		text = Look.wrapped(words.get("emptyText"));
		add = Look.button("addFirstMFrag", words.get("emptyAdd"), null);
		Look.primary(add);
		add.addActionListener(e -> addMFrag.run());
		example = Look.button("openExample", words.get("emptyExample"), null);
		example.setVisible(openExample != null);
		example.addActionListener(e -> openExample.run());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		buttons.setOpaque(false);
		buttons.add(add);
		buttons.add(Box.createHorizontalStrut(UIScale.scale(10)));
		buttons.add(example);
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		for (JComponent part : new JComponent[] {title, text, buttons}) {
			part.setAlignmentX(LEFT_ALIGNMENT);
		}
		card.add(title);
		card.add(Box.createVerticalStrut(UIScale.scale(6)));
		card.add(text);
		card.add(Box.createVerticalStrut(UIScale.scale(18)));
		card.add(buttons);
		JPanel middle = new JPanel(new GridBagLayout()); // it keeps the card in the middle
		middle.setOpaque(false);
		middle.add(card);
		add(middle, BorderLayout.CENTER);
		applyTheme();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (example != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		setBackground(CanvasPalette.current().canvas());
		card.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(24), UIScale.scale(26), UIScale.scale(24),
				UIScale.scale(26)));
		Look.theme(title, Font.BOLD, 4, false);
		Look.theme(text, Font.PLAIN, 0, true);
		// how high the text is depends on its width
		int width = UIScale.scale(TEXT_WIDTH);
		text.setPreferredSize(null);
		text.setSize(width, Short.MAX_VALUE);
		text.setPreferredSize(new Dimension(width, text.getPreferredSize().height));
		text.setMaximumSize(new Dimension(Short.MAX_VALUE, text.getPreferredSize().height));
	}

	/** A surface with a thin outline and round corners. */
	private static class Card extends JPanel {

		private static final long serialVersionUID = 1L;

		Card() {
			setOpaque(false);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			float arc = UIScale.scale(14f), line = UIScale.scale(1f);
			RoundRectangle2D shape = new RoundRectangle2D.Float(line / 2, line / 2, getWidth() - line,
					getHeight() - line, arc, arc);
			g.setColor(CanvasPalette.current().nodeFill());
			g.fill(shape);
			g.setColor(CanvasPalette.current().nodeBorder());
			g.setStroke(new BasicStroke(line));
			g.draw(shape);
			g.dispose();
		}
	}
}
