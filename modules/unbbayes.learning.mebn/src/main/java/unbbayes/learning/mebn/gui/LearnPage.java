package unbbayes.learning.mebn.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Timer;
import javax.swing.text.DefaultCaret;

import unbbayes.draw.CanvasPalette;

/**
 * The page that learns, for both ways (#3020; pictures 06 and 07 of docs/design/mebn-learning-0.3.md): four steps, what went wrong and how to put it
 * right, and the program's own output. It follows the run in place, so that the keyboard and an open <i>Details</i> stay where they are.
 */
final class LearnPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What only the window can do. */
	interface Actions {
		void openFolder();

		void startPage();
	}

	/** How wide a wrapped text is, in Swing's HTML pixels. */
	private static final int TEXT_WIDTH = 520;

	private final ResourceBundle words;
	private final RunWords say;
	private final RunModel model;
	/** The run, or null for one from the list whose files UnBBayes doesn't know. */
	private final LearnRun run;
	private final File dir;
	private final Actions actions;
	private final JLabel title, line;
	private final List<PhaseRow> rows = new ArrayList<PhaseRow>();
	/** What follows the steps: what went wrong, or something to read while waiting. */
	private final JPanel below = Ui.panel(new BorderLayout());
	private final JButton toggle, folder;
	private final JTextArea details = new JTextArea();
	private final JScrollPane scroll = new JScrollPane(details);
	/** What {@link #below} shows. */
	private String shown;
	/** The file the user chose isn't a Java that can be started. */
	private boolean refused;
	StartPage.Asker asker = StartPage.FILES;

	/** @param dir the run's folder, or null when it isn't known yet */
	LearnPage(ResourceBundle words, RunWords say, RunModel model, LearnRun run, File dir, Actions actions, boolean open) {
		super(new BorderLayout());
		this.words = words;
		this.say = say;
		this.model = model;
		this.run = run;
		this.dir = dir;
		this.actions = actions;
		setOpaque(false);
		setName("learnPage");
		CanvasPalette p = Ui.palette();
		title = Ui.text(" ", Font.BOLD, Ui.TITLE, p.text());
		title.setName("learnTitle");
		line = Ui.text(" ", Font.PLAIN, Ui.BODY, p.mutedText());
		line.setName("learnLine");
		JPanel steps = Ui.column();
		for (LearningPath.Phase phase : model.getPath().phases()) {
			PhaseRow row = new PhaseRow(phase);
			row.setAlignmentX(0);
			rows.add(row);
			steps.add(row);
		}
		steps.setAlignmentX(0);
		toggle = Ui.link(words.getString("details"));
		toggle.setName("detailsToggle");
		toggle.setForeground(p.text());
		toggle.setFont(Ui.font(Font.BOLD, Ui.BODY));
		toggle.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				open(!scroll.isVisible());
			}
		});
		folder = Ui.link(words.getString("openRunFolder"));
		act(folder, "openRunFolderLink", new Runnable() {
			public void run() {
				LearnPage.this.actions.openFolder();
			}
		});
		details.setName("details");
		details.setEditable(false);
		((DefaultCaret) details.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE); // new lines must not move what the user reads
		details.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
		details.setBackground(p.nodeFill());
		details.setForeground(p.text());
		details.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
		details.getAccessibleContext().setAccessibleName(words.getString("details"));
		scroll.setBorder(BorderFactory.createLineBorder(p.nodeBorder()));
		scroll.setPreferredSize(new Dimension(10, 190));

		JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
		JPanel rest = Ui.panel(new BorderLayout(0, 12));
		rest.add(Ui.card(false, steps), BorderLayout.NORTH);
		rest.add(below);
		sheet.add(Ui.column(title, Ui.gap(3), line), BorderLayout.NORTH);
		JPanel middle = Ui.panel(new BorderLayout(0, 10));
		middle.add(rest, BorderLayout.NORTH);
		JPanel output = Ui.panel(new BorderLayout(0, 6));
		output.add(Ui.row(8, toggle, Ui.push(), folder), BorderLayout.NORTH);
		output.add(scroll);
		middle.add(output);
		sheet.add(middle);
		JScrollPane page = new JScrollPane(sheet);
		page.setBorder(BorderFactory.createEmptyBorder());
		page.getVerticalScrollBar().setUnitIncrement(16);
		add(page);
		open(open);
		refresh();
	}

	boolean isDetailsOpen() {
		return scroll.isVisible();
	}

	private void open(boolean open) {
		scroll.setVisible(open);
		toggle.setIcon(new Chevron(open));
		toggle.getAccessibleContext().setAccessibleDescription(words.getString(open ? "detailsOpen" : "detailsClosed"));
		tell();
		revalidate();
	}

	/** Shows where the run is now. */
	void refresh() {
		StepState state = model.getRun();
		int finished = 0;
		for (PhaseRow row : rows) {
			row.refresh();
			finished += model.stateOf(row.phase) == StepState.DONE ? 1 : 0;
		}
		boolean own = model.getPath() == LearningPaths.OWN_DATA;
		title.setText(words.getString(state == StepState.RUNNING ? own ? "learningOwn" : "learningCheck" : state == StepState.DONE ? own ? "learningDone" : "checkDone" : own ? "learningStopped" : "checkStopped"));
		line.setText(state == StepState.RUNNING ? words.getString("whileRuns") : state == StepState.DONE ? say.result(model)
				: finished == 0 ? words.getString("firstStepReached") : MessageFormat.format(words.getString("stepsFinished"), finished, rows.size()));
		folder.setVisible(dir != null && dir.isDirectory() && (state == StepState.RUNNING || state == StepState.DONE)); // the card has it too
		String now = state + "|" + model.getReason() + "|" + refused + "|" + (run == null ? null : run.getJava());
		if (!now.equals(shown)) {
			shown = now;
			String focused = Ui.focusedIn(below);
			below.removeAll();
			if (state != StepState.DONE) {
				below.add(state == StepState.RUNNING ? waiting(own) : stopped(state));
			}
			Component again = focused == null || focused.isEmpty() ? null : Ui.named(below, focused);
			if (again != null) {
				again.requestFocusInWindow();
			}
			tell();
		} else if (scroll.isVisible()) {
			tell();
		}
		revalidate();
		repaint();
	}

	/** While the run goes on: what becomes of it when the tab or UnBBayes closes (#4872), and what it does. */
	private JComponent waiting(boolean own) {
		JComponent tab = Ui.wrapped(words.getString("closingTab"), TEXT_WIDTH, Ui.BODY, Ui.palette().mutedText()), quit = Ui.wrapped(
				words.getString("closingQuit"), TEXT_WIDTH, Ui.BODY, Ui.palette().mutedText());
		tab.setName("closingTab");
		quit.setName("closingQuit");
		return Ui.column(tab, quit, Ui.gap(10), Ui.card(false, Ui.text(words.getString("waitTitle"), Font.BOLD, Ui.SECTION, Ui.palette().text()),
				Ui.gap(4), Ui.wrapped(words.getString(own ? "waitOwn" : "waitCheck"), TEXT_WIDTH, Ui.BODY, Ui.palette().text())));
	}

	/** Whether <i>Run again</i> can do something: not when the program would refuse, or when nobody knows what to run. */
	static boolean canRunAgain(RunModel model, LearnRun run) {
		return run != null && run.canGoOn() && !RunModel.OTHER_VERSION.equals(model.getReason());
	}

	// ---- what went wrong

	private JPanel stopped(StepState state) {
		boolean cancelled = state == StepState.CANCELLED;
		String why = model.getReason();
		LearningPath.Phase next = model.goesOnWith();
		boolean again = canRunAgain(model, run), java = "java-not-found".equals(why), nothingDone = next == model.getPath().phases().get(0);
		String head, text;
		if (run != null && !again) {
			head = words.getString("why.other-version");
			text = words.getString("why.other-version.text");
		} else if (cancelled) {
			head = words.getString("youStopped");
			text = "";
		} else if (java && next != null && "write".equals(next.getId())) {
			head = words.getString("whyJavaToWrite");
			text = run == null || run.getJava() == null ? words.getString("whyJavaToWriteText") : "";
		} else {
			head = optional("why." + why, "whyUnknown");
			text = optional("why." + why + ".text", "whyUnknownText");
		}
		if (run == null) {
			text = (cancelled ? "" : text + " ") + words.getString("inputsUnknown");
		} else if (again && next != null && !text.equals(words.getString("whyJavaToWriteText")) && !"cannot-continue".equals(why)) {
			text = (text + " " + (nothingDone ? words.getString("startsAnew") : MessageFormat.format(words.getString("goesOnWith"), words.getString(next.titleKey())))).trim();
		}
		List<JComponent> parts = new ArrayList<JComponent>();
		JLabel title = Ui.text(head, Font.BOLD, Ui.SECTION, Ui.palette().text());
		title.setName("why");
		JLabel body = Ui.wrapped(text, TEXT_WIDTH, Ui.BODY, Ui.palette().text());
		body.setName("whyText");
		parts.add(title);
		parts.add(Ui.gap(4));
		parts.add(body);
		if ("cannot-write".equals(why) && dir != null) {
			JLabel folder = Ui.flowing("", Font.PLAIN, Ui.BODY, Ui.palette().text());
			folder.setName("whyFolder");
			Ui.path(folder, dir.getPath());
			parts.add(Ui.gap(6));
			parts.add(Ui.body(words.getString("folderAddress")));
			parts.add(folder);
		}
		if (java && run != null && (refused || run.getJava() != null)) {
			JLabel chosen = Ui.wrapped(refused ? words.getString("notJava") : MessageFormat.format(words.getString("javaChosen"), run.getJava().getPath()), TEXT_WIDTH, Ui.BODY,
					refused ? Ui.palette().warning() : Ui.palette().mutedText());
			chosen.setName("javaChosen");
			parts.add(Ui.gap(6));
			parts.add(chosen);
		}
		List<JComponent> buttons = new ArrayList<JComponent>();
		if (java && run != null) {
			buttons.add(act(Ui.button(words.getString("chooseJava")), "chooseJava", new Runnable() {
				public void run() {
					chooseJava();
				}
			}));
		}
		if ("java-side-missing".equals(why) || RunModel.CANNOT_START.equals(why) || RunModel.TOO_OLD.equals(why) || RunModel.TOO_OLD_FOR_PRIOR.equals(why)) {
			buttons.add(act(Ui.button(words.getString("startPage")), "toStartPage", new Runnable() {
				public void run() {
					actions.startPage();
				}
			}));
		}
		if (!cancelled) {
			buttons.add(act(Ui.button(words.getString("copyError")), "copyError", new Runnable() {
				public void run() {
					Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(error()), null);
				}
			}));
		}
		if (dir != null && dir.isDirectory()) {
			buttons.add(act(Ui.button(words.getString("openRunFolder")), "openRunFolder", new Runnable() {
				public void run() {
					actions.openFolder();
				}
			}));
		}
		if (!buttons.isEmpty()) {
			parts.add(Ui.gap(10));
			parts.add(Ui.row(8, buttons.toArray(new JComponent[0])));
		}
		return Ui.card(!cancelled, parts.toArray(new JComponent[0]));
	}

	private void chooseJava() {
		File file = asker.ask(this, words.getString("chooseJava"), run.getJava(), null);
		if (file != null) {
			refused = !run.setJava(file);
			refresh();
		}
	}

	/** A later mebn-learning may have reasons this window has no words for. */
	private String optional(String key, String otherwise) {
		try {
			return words.getString(key);
		} catch (MissingResourceException e) {
			return words.getString(otherwise);
		}
	}

	private static JButton act(JButton b, String name, final Runnable what) {
		b.setName(name);
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
		return b;
	}

	/** What is copied for someone who can help. */
	String error() {
		return "mebn-learning: step=" + model.getStoppedIn() + " reason=" + model.getReason() + "\n\n" + output();
	}

	// ---- Details

	private void tell() {
		String text = output();
		if (!text.equals(details.getText())) {
			final JScrollBar bar = scroll.getVerticalScrollBar();
			boolean atEnd = bar.getValue() > 0 && bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum();
			details.setText(text);
			if (atEnd) { // who reads the last lines sees the new ones
				scroll.validate();
				bar.setValue(bar.getMaximum());
			}
		}
	}

	/** Each step of the program, then what it printed. */
	private String output() {
		StringBuilder text = new StringBuilder();
		for (String name : model.getPath().programSteps()) {
			RunModel.ProgramStep s = model.programStep(name);
			text.append(words.getString("program." + name)).append(": ").append(words.getString("programState." + s.getState().name().toLowerCase(Locale.ROOT)));
			if (s.getSeconds() >= 0) {
				text.append(", ").append(say.took(s.getSeconds()));
			}
			text.append('\n');
		}
		if (!model.getLines().isEmpty()) {
			text.append('\n');
			for (String l : model.getLines()) {
				text.append(l).append('\n');
			}
		}
		return text.toString();
	}

	// ---- the four steps

	private final class PhaseRow extends JPanel {
		private static final long serialVersionUID = 1L;
		private final LearningPath.Phase phase;
		private final JLabel name, about, time = Ui.text(" ", Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
		private final Mark mark = new Mark();

		PhaseRow(LearningPath.Phase phase) {
			super(new BorderLayout(14, 0));
			this.phase = phase;
			setOpaque(false);
			setName("phase." + phase.getId());
			Ui.pad(this, 7, 2, 7, 2);
			name = Ui.text(words.getString(phase.titleKey()), Font.PLAIN, 13.5f, Ui.palette().text());
			about = Ui.text(" ", Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
			about.setName("about." + phase.getId());
			time.setName("time." + phase.getId());
			add(mark, BorderLayout.WEST);
			add(Ui.column(name, Ui.gap(2), about));
			add(time, BorderLayout.EAST);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		void refresh() {
			StepState state = model.stateOf(phase);
			boolean now = state == StepState.RUNNING || state == StepState.FAILED || state == StepState.CANCELLED;
			name.setFont(Ui.font(now ? Font.BOLD : Font.PLAIN, 13.5f));
			name.setForeground(state == StepState.LOCKED ? Ui.palette().mutedText() : Ui.palette().text());
			about.setText(say.about(model, phase));
			about.setForeground(state == StepState.FAILED ? Ui.palette().warning() : Ui.palette().mutedText());
			time.setText(state == StepState.DONE ? say.took(model.secondsOf(phase)) : "");
			mark.show(state);
			getAccessibleContext().setAccessibleName(name.getText() + ", " + words.getString("programState." + state.name().toLowerCase(Locale.ROOT)) + ", " + about.getText());
		}
	}

	/** A tick, a cross, a bar for a run the user stopped, an empty ring, or a part of a ring that turns while the step runs. */
	private static final class Mark extends JComponent {
		private static final long serialVersionUID = 1L;
		private static final int SIZE = 24;
		private StepState state = StepState.LOCKED;
		private int angle;
		private final Timer turn = new Timer(60, new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				angle = (angle + 12) % 360;
				repaint();
			}
		});

		Mark() {
			setPreferredSize(new Dimension(SIZE, SIZE));
		}

		void show(StepState state) {
			this.state = state;
			turnIfNeeded();
			repaint();
		}

		private void turnIfNeeded() {
			if (state == StepState.RUNNING && isDisplayable()) {
				turn.start();
			} else {
				turn.stop();
			}
		}

		@Override
		public void addNotify() {
			super.addNotify();
			turnIfNeeded();
		}

		@Override
		public void removeNotify() {
			turn.stop();
			super.removeNotify();
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = Ui.smooth(g0);
			CanvasPalette p = Ui.palette();
			g.translate(1.5, (getHeight() - SIZE) / 2.0 + 1.5);
			Ellipse2D ring = new Ellipse2D.Double(0, 0, 21, 21);
			g.setStroke(new BasicStroke(2f));
			if (state == StepState.DONE) {
				g.setColor(p.accent());
				g.fill(ring);
				g.setColor(p.nodeFill());
				g.setStroke(Ui.line(2.2f));
				g.draw(new Line2D.Double(6, 11, 9.2, 14.2));
				g.draw(new Line2D.Double(9.2, 14.2, 15.3, 7));
			} else if (state == StepState.FAILED) {
				g.setColor(p.warning());
				g.draw(ring);
				g.draw(new Line2D.Double(7, 7, 14, 14));
				g.draw(new Line2D.Double(14, 7, 7, 14));
			} else if (state == StepState.CANCELLED) {
				g.setColor(p.mutedText());
				g.draw(ring);
				g.draw(new Line2D.Double(6.5, 10.5, 14.5, 10.5));
			} else {
				g.setColor(p.divider());
				g.draw(ring);
				if (state == StepState.RUNNING) {
					g.setColor(p.accent());
					g.setStroke(Ui.line(2.6f));
					g.draw(new Arc2D.Double(0, 0, 21, 21, 90 - angle, -200, Arc2D.OPEN));
				}
			}
			g.dispose();
		}
	}

	private static final class Chevron implements javax.swing.Icon {
		private final boolean open;

		Chevron(boolean open) {
			this.open = open;
		}

		public int getIconWidth() {
			return 12;
		}

		public int getIconHeight() {
			return 12;
		}

		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = Ui.smooth(g0);
			g.translate(x, y);
			g.setColor(Ui.palette().mutedText());
			g.setStroke(Ui.line(1.8f));
			if (open) {
				g.draw(new Line2D.Double(2, 4, 6, 8));
				g.draw(new Line2D.Double(6, 8, 10, 4));
			} else {
				g.draw(new Line2D.Double(4, 2, 8, 6));
				g.draw(new Line2D.Double(8, 6, 4, 10));
			}
			g.dispose();
		}
	}
}
