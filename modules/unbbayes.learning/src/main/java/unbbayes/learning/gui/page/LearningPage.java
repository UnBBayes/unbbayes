package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.PartKeys;
import unbbayes.gui.StatusLine;
import unbbayes.gui.StepRail;

/**
 * The page of Learning 2.0 ({@code docs/design/learning-2.md}): a start page with the tasks that are ready, and one page for
 * each step of a task, with the steps at the left, the buttons at the bottom right and a status line. It is one component
 * that takes what it needs as arguments and never looks for the main window.
 * <p>
 * Going back loses nothing: a step's component lives as long as its task, and <i>Start page</i> keeps the task, which
 * {@link #resume()} opens again.
 * <p>
 * <b>Not yet public API:</b> it may change until Learning 2.0 ships.
 */
public class LearningPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The property of {@link #getTitle()}, for listeners. */
	public static final String TITLE = "learningTitle";

	/** Below this width, at the usual text size, the steps are one line above the page. */
	static final int NARROW = 800;

	/** The filled look of the one main button, as in Core's new window. */
	static final String MAIN_BUTTON = "background:$Button.default.background;foreground:$Button.default.foreground;"
			+ "borderColor:$Button.default.borderColor;hoverBackground:$Button.default.hoverBackground;"
			+ "pressedBackground:$Button.default.pressedBackground";

	private static final String START = "start", STEPS = "steps";

	/** The longest file name on the way back to a task; its tooltip has all of it. */
	private static final int LONGEST_NAME = 30;

	private final ResourceBundle words;
	private final CardLayout pages = new CardLayout();
	private final JPanel body = new JPanel(pages);
	private final LearningStartPanel start;
	private final JPanel work = new JPanel(new BorderLayout());
	private final JPanel stepArea = new JPanel(new BorderLayout());
	private final JPanel header = new Band(true);
	private final StatusLine status = new StatusLine();
	private final JButton startPage = new JButton(), back = new JButton(), next = new JButton(), help = new JButton(),
			startHelp = new JButton(), resume = new JButton(), act = new JButton();
	private final JLabel taskName = new JLabel(), fileName = new FileLabel();
	/** Made after the status line and the buttons, which it holds. */
	private final Footer footer = new Footer();

	private List<LearningStep> steps = new ArrayList<LearningStep>();
	private StepRail rail;
	private int current;
	private boolean onStart = true;
	private String task, file;
	private String title;

	/**
	 * @param words the page's words, from {@code unbbayes.learning.gui.page.PageResources}
	 * @param tasks the cards of the start page: only what is ready. The first has the main button.
	 * @param onHelp what <i>Help</i> does
	 */
	public LearningPage(ResourceBundle words, List<StartTask> tasks, Runnable onHelp) {
		super(new BorderLayout());
		this.words = words;
		setName("learningPage");
		title = words.getString("title");

		button(startPage, "startPage", words.getString("startPage"));
		button(back, "back", words.getString("back"));
		button(next, "next", "");
		next.putClientProperty("FlatLaf.style", MAIN_BUTTON);
		button(help, "help", words.getString("help"));
		button(startHelp, "startHelp", words.getString("help"));
		button(resume, "resume", "");
		startPage.addActionListener(e -> showStart());
		back.addActionListener(e -> {
			if (!steps.get(current).back()) {
				open(current - 1);
			}
		});
		next.addActionListener(e -> open(current + 1));
		button(act, "act", "");
		act.setMultiClickThreshhold(500); // Cancel takes its place, and a double click would cancel at once
		act.addActionListener(e -> {
			Action action = steps.get(current).mainAction();
			if (action != null) {
				action.actionPerformed(e);
			}
		});
		help.addActionListener(e -> onHelp.run());
		startHelp.addActionListener(e -> onHelp.run());
		resume.addActionListener(e -> resume());

		start = new LearningStartPanel(words, tasks, resume, startHelp);
		JScrollPane scroll = new JScrollPane(start);
		scroll.setBorder(null);
		body.setOpaque(false);
		work.setOpaque(false);
		stepArea.setOpaque(false);
		body.add(scroll, START);
		body.add(work, STEPS);

		taskName.setName("taskName");
		fileName.setName("fileName");
		JPanel left = row(FlowLayout.LEFT);
		left.add(startPage);
		left.add(taskName);
		header.add(left, BorderLayout.WEST);
		header.add(fileName, BorderLayout.CENTER);
		JPanel right = row(FlowLayout.RIGHT);
		right.add(help);
		header.add(right, BorderLayout.EAST);
		work.add(header, BorderLayout.NORTH);
		JPanel middle = new JPanel(new BorderLayout());
		middle.setOpaque(false);
		middle.setName("stepsAndPage");
		middle.add(stepArea, BorderLayout.CENTER);
		work.add(middle, BorderLayout.CENTER);
		add(body, BorderLayout.CENTER);
		add(footer, BorderLayout.SOUTH);

		// F6 goes through the parts of the page (#2981)
		PartKeys.install(this, () -> parts());
		style();
		refresh();
	}

	private JComponent[] parts() {
		if (onStart) {
			return new JComponent[] { start };
		}
		return new JComponent[] { header, rail, stepArea, footer };
	}

	/**
	 * Starts a task at its first step. A task that was open before is left.
	 *
	 * @param name      what the task is called, over the steps
	 * @param taskSteps the steps, at least one
	 * @param path      the name of the file the task works on, or null
	 */
	public void start(String name, List<? extends LearningStep> taskSteps, String path) {
		close();
		steps = new ArrayList<LearningStep>(taskSteps);
		task = name;
		file = path;
		current = 0;
		JPanel middle = (JPanel) stepArea.getParent();
		if (rail != null) {
			middle.remove(rail);
		}
		List<String> names = new ArrayList<String>();
		for (LearningStep step : steps) {
			names.add(step.name());
		}
		rail = new StepRail(names, this::open);
		rail.setName("stepRail");
		for (LearningStep step : steps) {
			step.onChange(this::refresh);
		}
		onStart = false;
		placeRail(isNarrow());
		open(0);
	}

	/** Shows a step: any one before the current, the next when the current one has no problem, or a done one. */
	public void open(int step) {
		if (step < 0 || step >= steps.size() || !canOpen(step)) {
			return;
		}
		if (step > current) {
			rail.setDone(current, true);
		}
		current = step;
		onStart = false;
		steps.get(step).shown();
		stepArea.removeAll();
		stepArea.add(steps.get(step).component(), BorderLayout.CENTER);
		rail.setCurrent(step);
		pages.show(body, STEPS);
		stepArea.revalidate();
		stepArea.repaint();
		refresh();
		steps.get(step).component().transferFocus();
	}

	/** Stops what the steps of the task are doing, before the page goes away. */
	public void close() {
		steps.forEach(LearningStep::close);
	}

	private boolean canOpen(int step) {
		if (steps.get(current).busy()) {
			return step == current;
		}
		if (step <= current) {
			return true;
		}
		for (int before = current; before < step; before++) {
			if (steps.get(before).problem() != null) {
				return false;
			}
		}
		// further than the next one only when it was done before
		return step == current + 1 || rail.getState(step - 1) == StepRail.State.DONE;
	}

	/** @return the drawing for the card <i>Learn a network</i> */
	public static JComponent networkPicture() {
		return new NetworkPicture(false);
	}

	/** @return the picture of <i>Learn a classifier</i>: a table whose last column is predicted, and its shape */
	public static JComponent classifierPicture() {
		return new NetworkPicture(true);
	}

	/** Goes to the start page; the task stays. */
	public void showStart() {
		onStart = true;
		pages.show(body, START);
		refresh();
		if (resume.isVisible()) {
			resume.requestFocusInWindow();
		}
	}

	/** Goes back to the task that <i>Start page</i> left. */
	public void resume() {
		if (!steps.isEmpty()) {
			onStart = false;
			pages.show(body, STEPS);
			refresh();
			rail.requestFocusInWindow();
		}
	}

	/** @return what the tab says: <i>Learning</i>, or <i>Learning: {file}</i> */
	public String getTitle() {
		return title;
	}

	/** @return whether closing the page or starting another task would lose something the person did */
	public boolean hasChanges() {
		return steps.stream().anyMatch(LearningStep::hasChanges);
	}

	/** The choices as they are now made a network that the person has: leaving them loses nothing until one changes. */
	public void kept() {
		steps.forEach(LearningStep::kept);
	}

	/** The network that was opened was closed without being saved. */
	public void lost() {
		steps.forEach(LearningStep::lost);
	}

	/** Puts the focus on the start page's main button. */
	public void focusStart() {
		start.focusFirst();
	}

	public boolean isOnStart() {
		return onStart;
	}

	/** @return the step that shows, or that shows again after the start page; -1 without a task */
	public int getStep() {
		return steps.isEmpty() ? -1 : current;
	}

	private void refresh() {
		String before = title;
		title = file == null ? words.getString("title")
				: MessageFormat.format(words.getString("titleFile"), withoutEnding(file));
		firePropertyChange(TITLE, before, title);
		boolean working = !onStart && !steps.isEmpty();
		taskName.setText(task);
		fileName.setText(file);
		resume.setVisible(onStart && !steps.isEmpty());
		if (resume.isVisible()) {
			String what = file == null ? task : file;
			String shortened = what.length() <= LONGEST_NAME ? what : what.substring(0, LONGEST_NAME) + "\u2026";
			resume.setText(MessageFormat.format(words.getString("backTo"), shortened));
			resume.setToolTipText(shortened.equals(what) ? null : what);
		}
		boolean busy = working && steps.get(current).busy();
		Action action = working ? steps.get(current).mainAction() : null;
		back.setVisible(working && current > 0 && !busy);
		next.setVisible(working && current < steps.size() - 1 && !busy && steps.get(current).offersNext());
		act.setVisible(action != null);
		if (action != null) {
			act.setText((String) action.getValue(Action.NAME));
			act.setToolTipText((String) action.getValue(Action.SHORT_DESCRIPTION));
			act.setEnabled(action.isEnabled());
			act.putClientProperty("FlatLaf.style", busy ? null : MAIN_BUTTON);
		}
		footer.setBand(working);
		String message = working && steps.get(current).status() != null ? steps.get(current).status()
				: words.getString("ready");
		if (rail != null) {
			for (int i = 0; i < steps.size(); i++) {
				rail.setLine(i, steps.get(i).line());
				if (steps.get(i).problem() != null) {
					rail.setDone(i, false); // a change in an earlier step, so it no longer fits
				}
			}
		}
		if (working) {
			String problem = steps.get(current).problem();
			if (next.isVisible()) {
				next.setText(MessageFormat.format(words.getString("continueTo"), steps.get(current + 1).name()));
				next.setEnabled(problem == null);
			}
			if (problem != null) {
				message = problem;
			}
		}
		if (!message.equals(status.getText())) {
			status.setText(message);
		}
		footer.revalidate();
		footer.repaint();
	}

	private static String withoutEnding(String name) {
		int dot = name.lastIndexOf('.');
		return dot > 0 ? name.substring(0, dot) : name;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (words != null) { // not while JPanel's constructor runs
			style();
		}
	}

	private void style() {
		CanvasPalette p = CanvasPalette.current();
		setBackground(p.canvas());
		Font base = UIManager.getFont("Label.font");
		if (base == null) {
			base = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		}
		taskName.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 3f));
		taskName.setForeground(p.text());
		fileName.setFont(base.deriveFont(base.getSize2D() - 1f));
		fileName.setForeground(p.mutedText());
	}

	@Override
	public void doLayout() {
		if (rail != null && rail.isCompact() != isNarrow()) {
			placeRail(isNarrow());
		}
		super.doLayout();
	}

	private boolean isNarrow() {
		// the width grows with the user's text size, so the list never takes too much of the page
		return getWidth() > 0 && getWidth() < UIScale.scale(NARROW);
	}

	private void placeRail(boolean narrow) {
		JPanel middle = (JPanel) stepArea.getParent();
		rail.setCompact(narrow);
		String side = narrow ? BorderLayout.NORTH : BorderLayout.WEST;
		if (rail.getParent() != middle) {
			middle.add(rail, side);
		} else {
			// only the place changes: taking it out would lose the focus
			BorderLayout layout = (BorderLayout) middle.getLayout();
			layout.removeLayoutComponent(rail);
			layout.addLayoutComponent(rail, side);
		}
		middle.revalidate();
		middle.repaint();
	}

	private static JPanel row(int align) {
		JPanel row = new JPanel(new FlowLayout(align, UIScale.scale(8), UIScale.scale(8)));
		row.setOpaque(false);
		return row;
	}

	private static void button(JButton button, String name, String text) {
		button.setName(name);
		button.setText(text);
	}

	/** A band across the page in the colour of the steps' column, with a line toward the page. */
	private static class Band extends JPanel {
		private static final long serialVersionUID = 1L;
		private final boolean top;
		boolean painted = true;

		Band(boolean top) {
			super(new BorderLayout());
			this.top = top;
			setOpaque(false);
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (painted) {
				CanvasPalette p = CanvasPalette.current();
				g.setColor(p.nodeFill());
				g.fillRect(0, 0, getWidth(), getHeight());
				g.setColor(p.divider());
				g.fillRect(0, top ? getHeight() - 1 : 0, getWidth(), 1);
			}
		}
	}

	/**
	 * The status sentence at the left and, in a task, <i>Back</i> and <i>Continue</i> at the right. The sentence takes a
	 * line of its own when the page is narrow or it doesn't fit beside the buttons. On the start page only the sentence
	 * is here.
	 */
	private final class Footer extends Band {
		private static final long serialVersionUID = 1L;
		private final JPanel buttons = row(FlowLayout.RIGHT);
		private CompoundBorder withLine;

		Footer() {
			super(false);
			setName("footer");
			setLayout(null);
			status.setOpaque(false);
			buttons.add(back);
			buttons.add(next);
			buttons.add(act);
			add(status);
			add(buttons);
		}

		void setBand(boolean band) {
			painted = band;
			buttons.setVisible(band);
		}

		/** The status line's line separates it from the buttons above it; beside them, the band's line is enough. */
		private void ownLine(boolean wanted) {
			Border border = status.getBorder();
			if (!wanted && border instanceof CompoundBorder) {
				withLine = (CompoundBorder) border;
				status.setBorder(withLine.getInsideBorder());
			} else if (wanted && withLine != null && border == withLine.getInsideBorder()) {
				status.setBorder(withLine);
			}
		}

		private boolean oneLine() {
			return buttons.isVisible() && !isNarrow()
					&& status.getPreferredSize().width + buttons.getPreferredSize().width <= LearningPage.this.getWidth();
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension sentence = status.getPreferredSize();
			if (!buttons.isVisible()) {
				return sentence;
			}
			Dimension b = buttons.getPreferredSize();
			return oneLine() ? new Dimension(sentence.width + b.width, Math.max(sentence.height, b.height))
					: new Dimension(Math.max(sentence.width, b.width), sentence.height + b.height);
		}

		@Override
		public void doLayout() {
			int width = getWidth(), height = getHeight();
			Dimension sentence = status.getPreferredSize();
			if (!buttons.isVisible()) {
				status.setBounds(0, 0, width, height);
				return;
			}
			Dimension b = buttons.getPreferredSize();
			ownLine(!oneLine());
			if (oneLine()) {
				buttons.setBounds(width - b.width, (height - b.height) / 2, b.width, b.height);
				status.setBounds(0, (height - sentence.height) / 2, width - b.width, sentence.height);
			} else {
				buttons.setBounds(0, 0, width, b.height);
				status.setBounds(0, b.height, width, sentence.height);
			}
		}
	}

	/** The file's name over the steps: cut with an ellipsis, and gone when there is room for nothing else. */
	private static final class FileLabel extends JLabel {
		private static final long serialVersionUID = 1L;

		@Override
		protected void paintComponent(Graphics g) {
			if (getText() != null && getWidth() >= Math.min(getPreferredSize().width, getFontMetrics(getFont()).stringWidth("abcd\u2026"))) {
				super.paintComponent(g);
			}
		}
	}
}
