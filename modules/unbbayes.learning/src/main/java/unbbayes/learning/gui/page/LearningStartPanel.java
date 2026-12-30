package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The start page: the question, and one card for each task that is ready. Two cards stand side by side where there is room.
 */
class LearningStartPanel extends JPanel implements Scrollable {

	private static final long serialVersionUID = 1L;

	private final JPanel cards = new JPanel(new GridLayout(0, 2, UIScale.scale(16), UIScale.scale(16)));
	private final List<JButton> buttons = new ArrayList<JButton>();
	private final JLabel heading;

	/**
	 * @param resume the way back to an open task, on the question's line; the page shows and names it
	 * @param help   <i>Help</i>, at the end of that line
	 */
	/** Puts the focus on the main button, the first task's. */
	void focusFirst() {
		if (!buttons.isEmpty()) {
			buttons.get(0).requestFocusInWindow();
		}
	}

	LearningStartPanel(ResourceBundle words, List<StartTask> tasks, JButton resume, JButton help) {
		super(new BorderLayout(0, UIScale.scale(18)));
		setName("learningStart");
		int edge = UIScale.scale(32);
		setBorder(BorderFactory.createEmptyBorder(edge, edge, edge, edge));
		heading = new JLabel(words.getString("startQuestion"));
		JPanel ways = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIScale.scale(8), 0));
		ways.setOpaque(false);
		ways.add(resume);
		ways.add(help);
		add(new QuestionLine(heading, ways), BorderLayout.NORTH);
		cards.setOpaque(false);
		for (StartTask task : tasks) {
			cards.add(new Card(task));
		}
		JPanel top = new JPanel(new BorderLayout());
		top.setOpaque(false);
		top.add(cards, BorderLayout.NORTH);
		add(top, BorderLayout.CENTER);
		style();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (heading != null) { // not while JPanel's constructor runs
			style();
		}
	}

	private void style() {
		CanvasPalette p = CanvasPalette.current();
		setBackground(p.canvas());
		heading.setFont(font(Font.BOLD, 10f));
		heading.setForeground(p.text());
	}

	@Override
	public void doLayout() {
		GridLayout grid = (GridLayout) cards.getLayout();
		int columns = getWidth() >= UIScale.scale(720) ? 2 : 1;
		if (grid.getColumns() != columns) {
			grid.setColumns(columns);
			cards.revalidate();
		}
		super.doLayout();
	}

	/** The question with its buttons beside it, or on a line below it, at the left, when both don't fit. */
	private static final class QuestionLine extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JComponent question, ways;

		QuestionLine(JComponent question, JPanel ways) {
			super(null);
			setOpaque(false);
			this.question = question;
			this.ways = ways;
			add(question);
			add(ways);
		}

		private boolean fits() {
			return getWidth() == 0 || question.getPreferredSize().width + UIScale.scale(12) + ways.getPreferredSize().width <= getWidth();
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension q = question.getPreferredSize(), w = ways.getPreferredSize();
			return fits() ? new Dimension(q.width + UIScale.scale(12) + w.width, Math.max(q.height, w.height))
					: new Dimension(Math.max(q.width, w.width), q.height + UIScale.scale(8) + w.height);
		}

		@Override
		public void doLayout() {
			Dimension q = question.getPreferredSize(), w = ways.getPreferredSize();
			if (fits()) {
				question.setBounds(0, (getHeight() - q.height) / 2, q.width, q.height);
				ways.setBounds(getWidth() - w.width, (getHeight() - w.height) / 2, w.width, w.height);
			} else {
				question.setBounds(0, 0, q.width, q.height);
				// the buttons' row starts with a gap, which would indent them
				ways.setBounds(-((FlowLayout) ways.getLayout()).getHgap(), q.height + UIScale.scale(8), w.width, w.height);
			}
			if (getHeight() != getPreferredSize().height) {
				revalidate(); // the width has just changed what the line needs
			}
		}
	}

	private static Font font(int style, float larger) {
		Font base = UIManager.getFont("Label.font");
		if (base == null) {
			base = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		}
		return base.deriveFont(style, base.getSize2D() + larger);
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
		return UIScale.scale(20);
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
		return visible.height;
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		// fills the tab when there is room, so the page has one colour
		return getParent() != null && getParent().getHeight() > getPreferredSize().height;
	}

	/** A task: its name, what it does, a drawing and the button that starts it. */
	private final class Card extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JLabel title;
		private final JTextArea text;
		private final JButton button;

		Card(StartTask task) {
			super(new BorderLayout(0, UIScale.scale(10)));
			setName("card." + task.getName());
			setOpaque(false);
			int edge = UIScale.scale(20);
			setBorder(BorderFactory.createEmptyBorder(edge, edge, edge, edge));
			title = new JLabel(task.getTitle());
			text = new JTextArea(task.getText());
			text.setEditable(false);
			text.setFocusable(false);
			text.setOpaque(false);
			text.setLineWrap(true);
			text.setWrapStyleWord(true);
			text.setBorder(null);
			JPanel top = new JPanel(new BorderLayout(0, UIScale.scale(6)));
			top.setOpaque(false);
			top.add(title, BorderLayout.NORTH);
			top.add(text, BorderLayout.CENTER);
			add(top, BorderLayout.NORTH);
			if (task.getPicture() != null) {
				JPanel picture = new JPanel(new BorderLayout());
				picture.setOpaque(false);
				picture.add(task.getPicture(), BorderLayout.WEST);
				add(picture, BorderLayout.CENTER);
			}
			button = new JButton(task.getButton());
			button.setName("start." + task.getName());
			button.getAccessibleContext().setAccessibleDescription(task.getTitle() + ". " + task.getText());
			button.addActionListener(e -> task.getAction().run());
			if (buttons.isEmpty()) {
				button.putClientProperty("FlatLaf.style", LearningPage.MAIN_BUTTON);
			}
			buttons.add(button);
			JPanel bottom = new JPanel(new BorderLayout());
			bottom.setOpaque(false);
			bottom.add(button, BorderLayout.WEST);
			add(bottom, BorderLayout.SOUTH);
			paintWords();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (button != null) {
				paintWords();
			}
		}

		private void paintWords() {
			CanvasPalette p = CanvasPalette.current();
			title.setFont(font(Font.BOLD, 3f));
			title.setForeground(p.text());
			text.setFont(font(Font.PLAIN, 0f));
			text.setForeground(p.text());
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			CanvasPalette p = CanvasPalette.current();
			RoundRectangle2D area = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1,
					UIScale.scale(16), UIScale.scale(16));
			Color fill = p.nodeFill();
			g.setColor(fill);
			g.fill(area);
			g.setColor(p.outline());
			g.draw(area);
			g.dispose();
		}
	}
}
