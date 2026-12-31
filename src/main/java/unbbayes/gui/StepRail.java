package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The steps of a task, shown at the left of its page (#3133): for each one its number, or a tick when it is done, its name and
 * one line about it. A step is done, the one that is open (current), or not yet. A done step opens with a click, Enter or
 * Space; a step that is not yet done can't be opened. In a narrow window the page can ask for {@link #setCompact(boolean) one
 * line}, <i>Step 4 of 4: Review</i>, which opens the list.
 * <p>
 * The rail only shows and asks. The page decides which steps are done and which one is current, and hears through the
 * {@link IntConsumer} given to the constructor which step the person wants:
 *
 * <pre>
 * StepRail rail = new StepRail(Arrays.asList("Data", "Variables", "Learn", "Review"), i -&gt; page.show(i));
 * rail.setLine(0, "clinic.csv, 1200 rows");
 * rail.setDone(0, true);
 * rail.setCurrent(1);
 * </pre>
 *
 * Steps are counted from 0. Colours come from {@link CanvasPalette}, so they follow the theme, and the sizes follow the user's
 * font ({@link UIScale}). A page that needs the list's width asks {@link #getPreferredSize()}.
 *
 * @author Rommel Carvalho
 */
public class StepRail extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The width of the list of steps at the usual font size. */
	private static final int LIST_WIDTH = 196;

	/** Where a step stands. */
	public enum State {
		/** The person has finished it, and can go back to it. */
		DONE,
		/** The step that is open. */
		CURRENT,
		/** It can't be opened yet. */
		NOT_YET
	}

	private final IntConsumer opener;
	private final List<StepButton> steps = new ArrayList<StepButton>();
	private final JButton summary = new JButton();
	private int current;
	private boolean compact;

	/**
	 * @param names  the steps' names, in order and already in the user's language; at least one
	 * @param opener told the number of the step, from 0, that the person wants to open
	 */
	public StepRail(List<String> names, IntConsumer opener) {
		if (names == null || names.isEmpty()) {
			throw new IllegalArgumentException("At least one step is needed");
		}
		this.opener = opener;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		for (String name : names) {
			StepButton button = new StepButton(steps.size(), name);
			steps.add(button);
			add(button);
		}
		summary.setName("stepSummary");
		summary.setAlignmentX(LEFT_ALIGNMENT);
		summary.addActionListener(e -> menu().show(summary, 0, summary.getHeight()));
		openWithEnter(summary);
		summary.setVisible(false);
		add(summary);
		pad();
		refresh();
	}

	/** @return how many steps there are */
	public int getStepCount() {
		return steps.size();
	}

	/** @return the number of the step that is open, from 0 */
	public int getCurrent() {
		return current;
	}

	/** Marks a step as the open one. It doesn't call the opener. */
	public void setCurrent(int step) {
		steps.get(step); // fails for a step that doesn't exist
		current = step;
		refresh();
	}

	/** Says whether the person has finished a step. A finished step keeps its tick and can be opened from any other. */
	public void setDone(int step, boolean done) {
		steps.get(step).done = done;
		refresh();
	}

	/** Sets the line under a step's name, such as what was chosen there; {@code null} shows none. */
	public void setLine(int step, String line) {
		steps.get(step).line = line;
		refresh();
	}

	/** @return where a step stands: the open step is {@link State#CURRENT} even when it is done */
	public State getState(int step) {
		if (step == current) {
			return State.CURRENT;
		}
		return steps.get(step).done ? State.DONE : State.NOT_YET;
	}

	/** Gives the focus to the current step, or to the one line that stands for the list. */
	@Override
	public boolean requestFocusInWindow() {
		return (compact ? summary : steps.get(current)).requestFocusInWindow();
	}

	/**
	 * Shows the steps as one line, <i>Step 4 of 4: Review</i>, that opens the list, or as the list. For a window too narrow
	 * for the list; the design asks for it below 800 pixels.
	 */
	public void setCompact(boolean compact) {
		Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		boolean focused = owner != null && isAncestorOf(owner);
		this.compact = compact;
		for (StepButton button : steps) {
			button.setVisible(!compact);
		}
		summary.setVisible(compact);
		if (focused) { // what had it may be hidden now
			(compact ? summary : steps.get(current)).requestFocusInWindow();
		}
		pad();
		revalidate();
		repaint();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (summary != null) { // not while JPanel's constructor runs
			pad(); // the font, and so the scale, may have changed
		}
	}

	/** The room around the steps: above the list, and all round the one line. */
	private void pad() {
		setBorder(compact ? BorderFactory.createEmptyBorder(scaled(6), scaled(10), scaled(7), scaled(10))
				: BorderFactory.createEmptyBorder(scaled(10), 0, 0, 0));
	}

	/** @return whether the steps are shown as one line */
	public boolean isCompact() {
		return compact;
	}

	/** The list that the one line opens: every step, those that can't be opened switched off. */
	JPopupMenu menu() {
		JPopupMenu menu = new JPopupMenu();
		for (final StepButton step : steps) {
			JMenuItem item = new JMenuItem((step.number + 1) + ". " + step.name);
			item.setEnabled(getState(step.number) != State.NOT_YET);
			item.getAccessibleContext().setAccessibleName(step.getAccessibleContext().getAccessibleName());
			item.addActionListener(e -> opener.accept(step.number));
			menu.add(item);
		}
		return menu;
	}

	/** Brings what each step says, and whether it can be opened, up to date. */
	private void refresh() {
		for (StepButton button : steps) {
			State state = getState(button.number);
			button.setEnabled(state != State.NOT_YET);
			button.getAccessibleContext().setAccessibleName(MessageFormat.format(word("stepRailSpoken"), button.number + 1,
					steps.size(), button.name, word("stepRail." + state.name())));
			button.getAccessibleContext().setAccessibleDescription(button.line);
			button.setToolTipText(button.line);
		}
		summary.setText(MessageFormat.format(word("stepRailSummary"), current + 1, steps.size(), steps.get(current).name)
				+ " \u25be");
		repaint();
	}

	/** Enter opens what Space opens: Swing only does so for a window's default button. */
	private static void openWithEnter(final JButton button) {
		button.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
		button.getActionMap().put("open", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				button.doClick(0);
			}
		});
	}

	private static String word(String key) {
		return unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName(),
				Locale.getDefault(), StepRail.class.getClassLoader()).getString(key);
	}

	/** @return {@code pixels} at the usual font size, for the user's font */
	private static int scaled(int pixels) {
		return UIScale.scale(pixels);
	}

	/** The look and feel's label font in another size and style, so the steps follow the user's font. */
	private static Font font(int style, float larger) {
		Font base = UIManager.getFont("Label.font");
		if (base == null) {
			base = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		}
		return base.deriveFont(style, base.getSize2D() + larger);
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette p = CanvasPalette.current();
		g.setColor(p.nodeFill());
		g.fillRect(0, 0, getWidth(), getHeight());
		g.setColor(p.divider());
		if (compact) {
			g.fillRect(0, getHeight() - 1, getWidth(), 1);
		} else {
			g.fillRect(getWidth() - 1, 0, 1, getHeight());
		}
	}

	/** @return {@code text}, or as much of it as fits in {@code width} pixels, ending in an ellipsis */
	static String fitted(String text, FontMetrics metrics, int width) {
		if (metrics.stringWidth(text) <= width) {
			return text;
		}
		int end = text.length();
		while (end > 0 && metrics.stringWidth(text.substring(0, end) + "\u2026") > width) {
			end--;
		}
		return text.substring(0, end) + "\u2026";
	}

	/**
	 * @return {@code text} on at most two lines of {@code width} pixels, broken between words; what doesn't fit ends in an
	 *         ellipsis
	 */
	static List<String> wrapped(String text, FontMetrics metrics, int width) {
		List<String> lines = new ArrayList<String>();
		int end = text.length();
		if (metrics.stringWidth(text) > width) {
			for (int space = text.lastIndexOf(' '); space > 0; space = text.lastIndexOf(' ', space - 1)) {
				if (metrics.stringWidth(text.substring(0, space)) <= width) {
					end = space;
					break;
				}
			}
		}
		lines.add(fitted(text.substring(0, end), metrics, width));
		if (end < text.length()) {
			lines.add(fitted(text.substring(end + 1), metrics, width));
		}
		return lines;
	}

	/** One step of the list, drawn here: its mark, joined to its neighbours' by a line, its name and its line. */
	private final class StepButton extends JButton {
		private static final long serialVersionUID = 1L;
		private final int number;
		private final String name;
		private String line;
		private boolean done;

		StepButton(int number, String name) {
			this.number = number;
			this.name = name;
			setName("step" + number);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setAlignmentX(LEFT_ALIGNMENT);
			addActionListener(e -> opener.accept(number));
			openWithEnter(this);
		}

		@Override
		public Dimension getPreferredSize() {
			// room for the name and two lines
			int text = getFontMetrics(font(Font.BOLD, 0.5f)).getHeight() + 2 * getFontMetrics(font(Font.PLAIN, -2f)).getHeight();
			// 6 px above and below the text, inside the outline, which is 4 px in
			return new Dimension(scaled(LIST_WIDTH) - 1, Math.max(scaled(58), text + scaled(20)));
		}

		@Override
		public Dimension getMinimumSize() {
			return getPreferredSize();
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			CanvasPalette p = CanvasPalette.current();
			State state = StepRail.this.getState(number);
			int height = getHeight(), middle = height / 2;
			RoundRectangle2D area = new RoundRectangle2D.Double(scaled(8) + 0.5, scaled(4) + 0.5,
					getWidth() - 2 * scaled(8) - 1, height - 2 * scaled(4) - 1, scaled(14), scaled(14));
			if (state == State.CURRENT) {
				g.setColor(p.selectionFill());
				g.fill(area);
			}
			g.setColor(p.divider());
			if (number > 0) {
				g.fillRect(scaled(29), 0, scaled(2), middle - scaled(12));
			}
			if (number < steps.size() - 1) {
				g.fillRect(scaled(29), middle + scaled(12), scaled(2), height - middle - scaled(12));
			}
			mark(g, p, state, middle);
			Font nameFont = font(state == State.CURRENT ? Font.BOLD : Font.PLAIN, 0.5f);
			Font lineFont = font(Font.PLAIN, -2f);
			int left = scaled(52), room = getWidth() - left - scaled(16); // within the card, not at its edge
			g.setFont(nameFont);
			g.setColor(state == State.NOT_YET ? p.mutedText() : p.text());
			FontMetrics nameMetrics = g.getFontMetrics(), lineMetrics = g.getFontMetrics(lineFont);
			List<String> lines = line == null ? new ArrayList<String>() : wrapped(line, lineMetrics, room);
			int top = middle - (nameMetrics.getHeight() + lines.size() * lineMetrics.getHeight()) / 2;
			g.drawString(fitted(name, nameMetrics, room), left, top + nameMetrics.getAscent());
			g.setFont(lineFont);
			g.setColor(p.mutedText());
			int y = top + nameMetrics.getHeight() + lineMetrics.getAscent();
			for (String part : lines) {
				g.drawString(part, left, y);
				y += lineMetrics.getHeight();
			}
			if (isFocusOwner()) {
				g.setColor(p.accent());
				g.setStroke(new BasicStroke(UIScale.scale(2f)));
				g.draw(area);
			}
			g.dispose();
		}

		/** A tick on a done step, otherwise the step's number; the open step has a heavier ring. */
		private void mark(Graphics2D g, CanvasPalette p, State state, int middle) {
			int centre = scaled(30);
			boolean tick = done && state != State.CURRENT;
			Graphics2D shapes = (Graphics2D) g.create(); // drawn for the usual font size around the centre, then scaled
			shapes.translate(centre, middle);
			shapes.scale(UIScale.getUserScaleFactor(), UIScale.getUserScaleFactor());
			Ellipse2D ring = new Ellipse2D.Double(-12, -12, 24, 24);
			shapes.setColor(tick ? p.accent() : p.nodeFill());
			shapes.fill(ring);
			shapes.setColor(state == State.NOT_YET ? p.mutedText() : p.accent());
			shapes.setStroke(new BasicStroke(state == State.CURRENT ? 2.2f : 1.4f));
			shapes.draw(ring);
			if (tick) {
				shapes.setColor(p.nodeFill());
				shapes.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				shapes.draw(new Line2D.Double(-5, 0.5, -1.5, 4));
				shapes.draw(new Line2D.Double(-1.5, 4, 5.5, -4));
			}
			shapes.dispose();
			if (!tick) {
				g.setColor(state == State.NOT_YET ? p.mutedText() : p.accent());
				g.setFont(font(Font.BOLD, 0f)); // the font is the user's own size already
				String n = Integer.toString(number + 1);
				FontMetrics metrics = g.getFontMetrics();
				g.drawString(n, centre - metrics.stringWidth(n) / 2f, middle + metrics.getAscent() / 2f - 1);
			}
		}
	}
}
