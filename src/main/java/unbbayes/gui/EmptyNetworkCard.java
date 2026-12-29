package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * Says how to start, in the middle of the canvas of a network without nodes (Core 5.0, #2985). It lies on the canvas, and its
 * text says "click here", so a click on it is a click on the canvas.
 */
final class EmptyNetworkCard extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The width of the text and the room around it, in pixels at 100%. */
	private static final int TEXT_WIDTH = 380;
	private static final int INSIDE = 21;

	/**
	 * @param canvas      gets the clicks
	 * @param addNode     makes the tool <i>Chance</i> ready
	 * @param openExample shows File &gt; Open Example
	 */
	EmptyNetworkCard(Component canvas, ResourceBundle words, Runnable addNode, Runnable openExample) {
		super(new BorderLayout());
		setName("emptyNetworkCard");
		setOpaque(false);
		int inside = UIScale.scale(INSIDE);
		setBorder(BorderFactory.createEmptyBorder(inside, inside, inside, inside));

		JPanel texts = new JPanel();
		texts.setOpaque(false);
		texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
		JLabel heading = OpenExampleDialog.strong(new JLabel(words.getString("firstNodeHeading")));
		heading.setFont(heading.getFont().deriveFont(heading.getFont().getSize2D() * 1.2f));
		texts.add(heading);
		texts.add(Box.createVerticalStrut(UIScale.scale(8)));
		texts.add(new Text(words.getString("firstNodeText")));
		texts.add(Box.createVerticalStrut(UIScale.scale(8)));
		texts.add(new Text(words.getString("firstNodeThen")));
		add(texts);

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		buttons.setOpaque(false);
		buttons.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(16), 0, 0, 0));
		JButton add = button("firstNodeAdd", words, addNode);
		// the look of a default button, for the main choice; not made the real one, which would take Enter from the window
		add.putClientProperty("FlatLaf.style", "background:$Button.default.background;"
				+ "foreground:$Button.default.foreground;borderColor:$Button.default.borderColor");
		buttons.add(add);
		buttons.add(Box.createHorizontalStrut(UIScale.scale(10)));
		buttons.add(button("firstNodeExample", words, openExample));
		add(buttons, BorderLayout.SOUTH);

		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				pass(e);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				pass(e);
			}

			@Override
			public void mouseClicked(MouseEvent e) {
				pass(e);
			}

			private void pass(MouseEvent e) {
				canvas.dispatchEvent(SwingUtilities.convertMouseEvent(EmptyNetworkCard.this, e, canvas));
			}
		});
	}

	private static JButton button(String key, ResourceBundle words, Runnable action) {
		JButton button = new JButton(words.getString(key));
		button.setName(key);
		button.addActionListener(e -> action.run());
		return button;
	}

	@Override
	protected void paintComponent(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		float arc = UIScale.scale(20f);
		RoundRectangle2D box = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc);
		g.setColor(CanvasPalette.current().nodeFill());
		g.fill(box);
		g.setColor(CanvasPalette.current().outline());
		g.draw(box);
		g.dispose();
	}

	/** A label that wraps at the card's width; Swing's own asks for one long line. */
	private static final class Text extends JLabel {

		private static final long serialVersionUID = 1L;

		Text(String words) {
			super("<html>" + words + "</html>");
			getAccessibleContext().setAccessibleName(words.replaceAll("<[^>]*>", ""));
		}

		@Override
		public Dimension getPreferredSize() {
			View view = (View) getClientProperty(BasicHTML.propertyKey);
			if (view == null) {
				return super.getPreferredSize();
			}
			int width = UIScale.scale(TEXT_WIDTH);
			view.setSize(width, 0);
			return new Dimension(width, (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS)));
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}
	}
}
