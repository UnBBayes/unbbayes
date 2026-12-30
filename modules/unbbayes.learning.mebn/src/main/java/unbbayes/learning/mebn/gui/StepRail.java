package unbbayes.learning.mebn.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;

import unbbayes.draw.CanvasPalette;

/** The steps on the left of the window (#3017): one button each, with its number or mark, its name and a line about it. */
final class StepRail extends JPanel {

	private static final long serialVersionUID = 1L;
	static final int RAIL_WIDTH = 196; // not WIDTH: in a button that is ImageObserver.WIDTH, 1
	/** As wide as the numbers alone, in a narrow window (#3317). */
	static final int NARROW_WIDTH = 60;
	private static final int STEP_HEIGHT = 58;

	/** Opens a step. */
	interface Opener {
		void open(Step step);
	}

	private final RunModel run;
	private final ResourceBundle words;
	private final List<StepButton> buttons = new ArrayList<StepButton>();
	private Step current;
	private boolean narrow;

	StepRail(RunModel run, ResourceBundle words, final Opener opener) {
		this.run = run;
		this.words = words;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(Ui.palette().nodeFill());
		setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Ui.palette().divider()),
				BorderFactory.createEmptyBorder(10, 0, 0, 0)));
		for (final Step step : run.getPath().steps()) {
			StepButton b = new StepButton(step, buttons.size());
			b.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					opener.open(step);
				}
			});
			buttons.add(b);
			add(b);
		}
	}

	/** In a narrow window the steps show only their numbers, with their names as tooltips; a screen reader hears the same. */
	void setNarrow(boolean wanted) {
		if (narrow == wanted) {
			return;
		}
		narrow = wanted;
		for (StepButton b : buttons) {
			b.resize();
		}
		invalidate();
	}

	/** Shows where each step is now, and which one is open. */
	void refresh(Step open) {
		current = open;
		for (StepButton b : buttons) {
			StepState state = run.stateOf(b.step);
			b.setEnabled(state.isOpen());
			b.getAccessibleContext().setAccessibleName(MessageFormat.format(words.getString("stepSpoken"), b.number + 1,
					words.getString(b.step.titleKey()), words.getString("state." + state.name().toLowerCase(Locale.ROOT))));
		}
		repaint();
	}

	private final class StepButton extends JButton {
		private static final long serialVersionUID = 1L;
		private final Step step;
		private final int number;

		StepButton(Step step, int number) {
			this.step = step;
			this.number = number;
			setName(step.titleKey());
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setAlignmentX(0);
			resize();
			javax.swing.ToolTipManager.sharedInstance().registerComponent(this);
		}

		private void resize() {
			Dimension d = new Dimension((narrow ? NARROW_WIDTH : RAIL_WIDTH) - 1, STEP_HEIGHT);
			setPreferredSize(d);
			setMinimumSize(d);
			setMaximumSize(d);
			invalidate();
		}

		private String line() {
			String said = run.saidOf(step);
			return said == null ? words.getString(step.lineKey()) : said;
		}

		@Override
		public String getToolTipText(java.awt.event.MouseEvent e) {
			return narrow ? "<html>" + Ui.escaped(words.getString(step.titleKey())) + "<br>" + Ui.escaped(line()) + "</html>" : null;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = Ui.smooth(g0);
			CanvasPalette p = Ui.palette();
			StepState state = run.stateOf(step);
			boolean open = step == current;
			RoundRectangle2D area = new RoundRectangle2D.Double(8.5, 4.5, getWidth() - 17, STEP_HEIGHT - 9, 14, 14);
			if (open) {
				g.setColor(p.selectionFill());
				g.fill(area);
			}
			g.setColor(p.divider());
			if (number > 0) {
				g.fillRect(29, 0, 2, 17);
			}
			if (number < buttons.size() - 1) {
				g.fillRect(29, 41, 2, STEP_HEIGHT - 41);
			}
			mark(g, p, state, open);
			if (!narrow) {
				g.setFont(Ui.font(open ? Font.BOLD : Font.PLAIN, 13.5f));
				g.setColor(state.isOpen() ? p.text() : p.mutedText());
				g.drawString(words.getString(step.titleKey()), 52, 26);
				g.setFont(Ui.font(Font.PLAIN, 11f));
				g.setColor(p.mutedText());
				g.drawString(line(), 52, 42);
			}
			if (isFocusOwner()) {
				g.setColor(p.accent());
				g.setStroke(Ui.line(2f));
				g.draw(area);
			}
			g.dispose();
		}

		/** The number, or what happened: a tick, a cross, a bar for a run the user stopped, a part of a ring while it runs. */
		private void mark(Graphics2D g, CanvasPalette p, StepState state, boolean open) {
			Shape ring = new Ellipse2D.Double(18, 17, 24, 24);
			boolean bad = state == StepState.FAILED, tick = state == StepState.DONE;
			Color line = bad ? p.warning() : state.isOpen() && state != StepState.CANCELLED ? p.accent() : p.mutedText();
			g.setColor(tick ? p.accent() : p.nodeFill());
			g.fill(ring);
			g.setStroke(Ui.line(open || bad ? 2.2f : 1.4f));
			if (state == StepState.RUNNING) {
				g.setColor(p.divider());
				g.draw(ring);
				g.setStroke(Ui.line(3f));
				g.setColor(p.accent());
				g.draw(new Arc2D.Double(18, 17, 24, 24, 90, -200, Arc2D.OPEN));
			} else {
				g.setColor(line);
				g.draw(ring);
			}
			g.setStroke(Ui.line(2.2f));
			if (tick) {
				g.setColor(p.nodeFill());
				g.draw(new Line2D.Double(25, 29.5, 28.5, 33));
				g.draw(new Line2D.Double(28.5, 33, 35.5, 25));
			} else if (bad) {
				g.draw(new Line2D.Double(26, 25, 34, 33));
				g.draw(new Line2D.Double(34, 25, 26, 33));
			} else if (state == StepState.CANCELLED) {
				g.draw(new Line2D.Double(25, 29, 35, 29));
			} else {
				g.setColor(line);
				g.setFont(Ui.font(Font.BOLD, 12f));
				String n = Integer.toString(number + 1);
				g.drawString(n, 30 - g.getFontMetrics().stringWidth(n) / 2f, 33.5f);
			}
		}
	}
}
