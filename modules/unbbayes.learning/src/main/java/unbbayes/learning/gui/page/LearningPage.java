package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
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
	static final int NARROW = 820;

	private static final String START = "start", STEPS = "steps";

	private final ResourceBundle words;
	private final CardLayout pages = new CardLayout();
	private final JPanel body = new JPanel(pages);
	private final LearningStartPanel start;
	private final JPanel work = new JPanel(new BorderLayout());
	private final JPanel stepArea = new JPanel(new BorderLayout());
	private final StatusLine status = new StatusLine();
	private final JButton startPage = new JButton(), back = new JButton(), next = new JButton(), help = new JButton(),
			resume = new JButton();

	private List<LearningStep> steps = new ArrayList<LearningStep>();
	private StepRail rail;
	private int current;
	private boolean onStart = true;
	private String file;
	private String title;

	/**
	 * @param words the page's words, from {@code unbbayes.learning.gui.page.PageResources}
	 * @param tasks the cards of the start page: only what is ready
	 * @param onHelp what <i>Help</i> does
	 */
	public LearningPage(ResourceBundle words, List<StartTask> tasks, Runnable onHelp) {
		super(new BorderLayout());
		this.words = words;
		setName("learningPage");
		title = words.getString("title");
		start = new LearningStartPanel(words, tasks);
		JScrollPane scroll = new JScrollPane(start);
		scroll.setBorder(null);
		body.setOpaque(false);
		work.setOpaque(false);
		stepArea.setOpaque(false);
		body.add(scroll, START);
		body.add(work, STEPS);
		work.add(stepArea, BorderLayout.CENTER);
		add(body, BorderLayout.CENTER);

		button(startPage, "startPage", words.getString("startPage"));
		button(back, "back", words.getString("back"));
		button(next, "next", "");
		button(help, "help", words.getString("help"));
		button(resume, "resume", words.getString("resume"));
		startPage.addActionListener(e -> showStart());
		back.addActionListener(e -> open(current - 1));
		next.addActionListener(e -> open(current + 1));
		help.addActionListener(e -> onHelp.run());
		resume.addActionListener(e -> resume());

		JPanel left = row(FlowLayout.LEFT);
		left.add(startPage);
		left.add(help);
		JPanel right = row(FlowLayout.RIGHT);
		right.add(resume);
		right.add(back);
		right.add(next);
		JPanel buttons = new JPanel(new BorderLayout());
		left.setOpaque(false);
		right.setOpaque(false);
		buttons.setOpaque(false);
		buttons.add(left, BorderLayout.WEST);
		buttons.add(right, BorderLayout.EAST);
		JPanel bottom = new JPanel(new BorderLayout());
		bottom.setOpaque(false);
		bottom.add(buttons, BorderLayout.NORTH);
		bottom.add(status, BorderLayout.SOUTH);
		add(bottom, BorderLayout.SOUTH);
		refresh();
	}

	/**
	 * Starts a task at its first step. A task that was open before is left.
	 *
	 * @param taskSteps the steps, at least one
	 * @param fileName  the name of the file the task works on, for the tab, or null
	 */
	public void start(List<? extends LearningStep> taskSteps, String fileName) {
		steps = new ArrayList<LearningStep>(taskSteps);
		file = fileName;
		if (rail != null) {
			work.remove(rail);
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
		placeRail(isNarrow());
		open(0);
	}

	/** Shows a step: any one before the current, the next when the current one has no problem, or a done one. */
	public void open(int step) {
		if (step < 0 || step >= steps.size() || !canOpen(step)) {
			return;
		}
		if (step > current && !onStart) {
			rail.setDone(current, true);
		}
		current = step;
		onStart = false;
		stepArea.removeAll();
		stepArea.add(steps.get(step).component(), BorderLayout.CENTER);
		rail.setCurrent(step);
		pages.show(body, STEPS);
		stepArea.revalidate();
		stepArea.repaint();
		refresh();
		steps.get(step).component().transferFocus();
	}

	private boolean canOpen(int step) {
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
		return new NetworkPicture();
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
		}
	}

	/** @return what the tab says: <i>Learning</i>, or <i>Learning: {file}</i> */
	public String getTitle() {
		return title;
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
		title = file == null ? words.getString("title") : MessageFormat.format(words.getString("titleFile"), file);
		firePropertyChange(TITLE, before, title);
		boolean working = !onStart && !steps.isEmpty();
		startPage.setVisible(working);
		back.setVisible(working && current > 0);
		resume.setVisible(onStart && !steps.isEmpty());
		next.setVisible(working && current < steps.size() - 1);
		String message = words.getString("ready");
		if (rail != null) {
			for (int i = 0; i < steps.size(); i++) {
				rail.setLine(i, steps.get(i).line());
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
		setBackground(CanvasPalette.current().canvas());
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (words != null) { // not while JPanel's constructor runs
			setBackground(CanvasPalette.current().canvas());
		}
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
		rail.setCompact(narrow);
		String side = narrow ? BorderLayout.NORTH : BorderLayout.WEST;
		if (rail.getParent() != work) {
			work.add(rail, side);
		} else {
			// only the place changes: taking it out would lose the focus
			BorderLayout layout = (BorderLayout) work.getLayout();
			layout.removeLayoutComponent(rail);
			layout.addLayoutComponent(rail, side);
		}
		work.revalidate();
		work.repaint();
	}

	private static JPanel row(int align) {
		JPanel row = new JPanel(new FlowLayout(align, UIScale.scale(8), UIScale.scale(6)));
		row.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(4), 0, UIScale.scale(4)));
		return row;
	}

	private static void button(JButton button, String name, String text) {
		button.setName(name);
		button.setText(text);
	}
}
