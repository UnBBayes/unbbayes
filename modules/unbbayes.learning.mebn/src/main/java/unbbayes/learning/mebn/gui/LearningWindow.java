package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * The MEBN Learning window (#3017, docs/design/mebn-learning-0.3.md): a start page with two ways to learn, then one page for each step,
 * with the steps on the left. It keeps no state of its own: a run is its folder, so closing the window loses nothing. It knows UnBBayes only as a
 * {@link WindowHost}. Swing thread only.
 */
public final class LearningWindow extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The property that changes with the window's title. */
	public static final String TITLE = "learningWindowTitle";

	private final ResourceBundle words;
	private final WindowHost host;
	private final StartPage start;
	private final RunWords say;
	private RunModel model;
	private RunFolder folder;
	private Step step;
	private StepRail rail;
	private JPanel page;
	private JButton main;
	private String title;

	/**
	 * @param words the plug-in's strings
	 * @param host what the window needs from UnBBayes
	 * @param locator finds the learning program
	 * @param folders the runs there have been
	 */
	public LearningWindow(ResourceBundle words, WindowHost host, ProgramLocator locator, RunFolders folders) {
		this(words, host, locator, folders, new ProgramInstaller());
	}

	/** @param installer installs the learning program when the locator doesn't find it */
	LearningWindow(ResourceBundle words, WindowHost host, ProgramLocator locator, RunFolders folders, ProgramInstaller installer) {
		super(new BorderLayout());
		this.words = words;
		this.host = host;
		this.say = new RunWords(words, Locale.getDefault());
		setBackground(Ui.palette().canvas());
		start = new StartPage(words, Locale.getDefault(), host, locator, folders, installer, new StartPage.Choices() {
			public void ownData(File tables) {
				LearningWindow.this.open(new RunModel(LearningPaths.OWN_DATA, tables.getName()), null);
			}

			public void check(File mtheory) {
				LearningWindow.this.host.checkLearner(mtheory);
			}

			public void open(RunFolders.Run run, RunModel model) {
				LearningWindow.this.open(model, new RunFolder(run.getDir()));
			}
		});
		int shortcut = GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_MASK : Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
		for (int i = 0; i < 6; i++) {
			final int number = i;
			key(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, shortcut), "step" + (i + 1), new Runnable() {
				public void run() {
					if (model != null && number < model.getPath().steps().size()) {
						show(model.getPath().steps().get(number));
					}
				}
			});
		}
		key(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, shortcut), "mainButton", new Runnable() {
			public void run() {
				if (main != null && main.isEnabled()) {
					main.doClick(0);
				}
			}
		});
		showStart();
	}

	private void key(KeyStroke stroke, String name, final Runnable what) {
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(stroke, name);
		getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
	}

	/** Shows the start page, with the program looked for and the runs read again. */
	public void showStart() {
		model = null;
		folder = null;
		step = null;
		rail = null;
		main = null;
		boolean focused = Ui.focusedIn(this) != null;
		removeAll();
		add(start);
		start.refresh();
		if (focused) {
			start.focus("");
		}
		setTitle(words.getString("windowTitle"));
		shown();
	}

	/** Puts the runs and the program in the start page up to date, if it is open. */
	public void refresh() {
		if (model == null) {
			start.refresh();
		}
	}

	/**
	 * Opens a run on the page that fits its state.
	 *
	 * @param model the run
	 * @param folder its folder, or null for one that hasn't started
	 */
	public void open(final RunModel model, RunFolder folder) {
		this.model = model;
		this.folder = folder;
		boolean focused = Ui.focusedIn(this) != null;
		build(model.firstToShow());
		setTitle(MessageFormat.format(words.getString("windowTitleOf"), model.getSource()));
		if (focused) {
			focusPage();
		}
		model.addListener(new Runnable() {
			public void run() {
				if (LearningWindow.this.model == model) { // else the user went on to another run
					show(step);
				}
			}
		});
	}

	/** The theme changed: what is open is built again in its colours. The start page does its own. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (start == null) {
			return; // JPanel's constructor calls this
		}
		setBackground(Ui.palette().canvas());
		if (model != null) {
			SwingUtilities.updateComponentTreeUI(start); // it isn't in the window now
			String focused = Ui.focusedIn(this);
			build(step);
			if (focused != null) {
				Component again = Ui.named(this, focused);
				if (again == null) {
					focusPage();
				} else {
					again.requestFocusInWindow();
				}
			}
		}
	}

	/** Builds the pages of the open run, and shows one. */
	private void build(Step first) {
		removeAll();
		JButton back = Ui.button(words.getString("startPage")), help = Ui.button(words.getString("help"));
		back.setName("startPage");
		back.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				showStart();
			}
		});
		help.setName("help");
		help.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				host.browse(words.getString("helpUrl"));
			}
		});
		JPanel head = Ui.filled(new BorderLayout(), Ui.palette().nodeFill());
		head.add(Ui.row(10, back, Ui.text(words.getString(model.getPath().getId() + "Header"), Font.BOLD, Ui.TITLE, Ui.palette().text()),
				Ui.caption(model.getSource()), Ui.push(), help));
		add(Ui.edge(head, 0, 0, 1, 0, 9, 12), BorderLayout.NORTH);
		rail = new StepRail(model, words, new StepRail.Opener() {
			public void open(Step s) {
				show(s);
			}
		});
		add(rail, BorderLayout.WEST);
		page = null;
		show(first);
	}

	/** Opens a step, if it can be opened. */
	public void show(Step wanted) {
		if (!model.stateOf(wanted).isOpen()) {
			return;
		}
		step = wanted;
		rail.refresh(step);
		boolean focused = page != null && Ui.focusedIn(page) != null;
		if (page != null) {
			remove(page);
		}
		page = Ui.panel(new BorderLayout());
		page.add(Ui.pad(stepPage(), 16, 18, 14, 18));
		page.add(footer(), BorderLayout.SOUTH);
		add(page);
		shown();
		if (focused) {
			focusPage();
		}
	}

	/** The keyboard was on something that is gone; without this the window's shortcuts would stop working. */
	private void focusPage() {
		(main != null ? main : Ui.named(rail, step.titleKey())).requestFocusInWindow();
	}

	/** @return the step that is open, or null on the start page */
	public Step getStep() {
		return step;
	}

	/** @return the run that is open, or null on the start page */
	public RunModel getModel() {
		return model;
	}

	/** @return the title for the window around this one */
	public String getTitle() {
		return title;
	}

	private void setTitle(String title) {
		String old = this.title;
		this.title = title;
		firePropertyChange(TITLE, old, title);
	}

	private void shown() {
		revalidate();
		repaint();
	}

	/** The page of a step. The steps' real pages come with #3019 to #3024; until then this one says where the run is. */
	private JPanel stepPage() {
		boolean learn = step == model.getPath().learnStep();
		boolean ended = learn && model.stateOf(step) != StepState.AVAILABLE;
		JPanel p = Ui.panel(new BorderLayout(0, 12));
		p.add(Ui.column(Ui.text(words.getString(step.titleKey()), Font.BOLD, Ui.TITLE, Ui.palette().text()), Ui.gap(3),
				Ui.text(ended ? say.result(model) : words.getString(step.lineKey()), Font.PLAIN, Ui.BODY, Ui.palette().mutedText())), BorderLayout.NORTH);
		if (ended) {
			p.add(details());
		} else {
			JPanel card = Ui.card(false, Ui.body(words.getString("pageLater")));
			JPanel top = Ui.panel(new BorderLayout());
			top.add(card, BorderLayout.NORTH);
			p.add(top);
		}
		return p;
	}

	/** What the program did, as text. */
	private JComponent details() {
		StringBuilder text = new StringBuilder();
		for (String name : model.getPath().programSteps()) {
			RunModel.ProgramStep s = model.programStep(name);
			text.append(words.getString("program." + name)).append(": ").append(words.getString("programState." + s.getState().name().toLowerCase(Locale.ROOT)));
			if (s.getSeconds() >= 0) {
				text.append(String.format(Locale.getDefault(), ", %.2f s", s.getSeconds()));
			}
			text.append('\n');
		}
		List<String> lines = model.getLines();
		if (!lines.isEmpty()) {
			text.append('\n');
			for (String line : lines) {
				text.append(line).append('\n');
			}
		}
		JTextArea area = new JTextArea(text.toString());
		area.setName("details");
		area.setEditable(false);
		area.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		area.setBackground(Ui.palette().nodeFill());
		area.setForeground(Ui.palette().text());
		area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
		area.setCaretPosition(0);
		area.getAccessibleContext().setAccessibleName(words.getString("details"));
		JScrollPane scroll = new JScrollPane(area);
		scroll.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		return scroll;
	}

	private JPanel footer() {
		final List<Step> steps = model.getPath().steps();
		final int at = steps.indexOf(step);
		JLabel status = Ui.text(" ", Font.PLAIN, 12.5f, Ui.palette().mutedText());
		main = null;
		JButton back = null;
		if (at > 0 && model.stateOf(steps.get(at - 1)).isOpen()) {
			back = Ui.button(MessageFormat.format(words.getString("backTo"), words.getString(steps.get(at - 1).titleKey())));
			back.setName("back");
			back.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					show(steps.get(at - 1));
				}
			});
		}
		if (step == model.getPath().resultStep() && model.getPath() == LearningPaths.CHECK && folder != null) {
			main = Ui.primary(words.getString("showCheck"));
			main.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					host.showCheck(folder);
				}
			});
		} else if (at + 1 < steps.size() && (step != model.getPath().learnStep() || model.stateOf(steps.get(at + 1)).isOpen())) {
			main = Ui.primary(MessageFormat.format(words.getString("goOnTo"), words.getString(steps.get(at + 1).titleKey())));
			main.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					Step left = step;
					Step next = steps.get(at + 1);
					model.finish(left);
					show(next);
				}
			});
		}
		JPanel row = back == null && main == null ? Ui.row(8, status) : back == null ? Ui.row(8, status, Ui.push(), main)
				: main == null ? Ui.row(8, status, Ui.push(), back) : Ui.row(8, status, Ui.push(), back, main);
		if (main != null) {
			main.setName("main");
		}
		JPanel foot = Ui.filled(new BorderLayout(), Ui.palette().nodeFill());
		foot.add(row);
		foot.setMinimumSize(new Dimension(10, 44));
		return Ui.edge(foot, 1, 0, 0, 0, 9, 14);
	}
}
