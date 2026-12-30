package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutionException;

import javax.swing.UIManager;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The MEBN Learning window (#3017, docs/design/mebn-learning-0.3.md): a start page with two ways to learn, then one page for each step,
 * with the steps on the left. It keeps no state of its own: a run is its folder, so closing the window loses nothing. It knows UnBBayes only as a
 * {@link WindowHost}. Swing thread only.
 */
public final class LearningWindow extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Below this width, at the usual size of the letters, the steps show only their numbers (#3317). */
	private static final int NARROW_BELOW = 1100;

	/** The property that changes with the window's title. */
	public static final String TITLE = "learningWindowTitle";

	interface Clip {
		/** @throws IllegalStateException when another program is using the clipboard */
		void put(String text);
	}

	/** Where a column's whole table is shown. */
	interface RowsWindow {
		void show(RowsPanel rows, String title);
	}

	private final ResourceBundle words;
	private final WindowHost host;
	private final StartPage start;
	private final RunWords say;
	private RunModel model;
	private RunFolder folder;
	/** What starts, stops and starts the open run again, or null when it can't be. */
	private LearnRun run;
	private LearnPage learning;
	/** What the open run's Quality page says, or null when it isn't open or its report can't be read. */
	private QualityWords quality;
	private QualityPage.Open qualityOpen = new QualityPage.Open();
	/** What the page Compare says, or null when it isn't open or its report can't be read. */
	private CompareWords compare;
	/** What the open run's Review page says, or null when it isn't open or its model can't be read; and what the user has open there. */
	private ReviewWords review;
	private ReviewPage.Open reviewOpen = new ReviewPage.Open();
	private CheckReviewPage.Open checkReviewOpen = new CheckReviewPage.Open();
	/** Asks where to save the model. */
	ModelSaver modelSaver = ModelSaver.FILES;
	/** What saves the rows, or null for the program itself. */
	DataProgram dataProgram;
	/** Shows a column's whole table. */
	RowsWindow rowsWindow = new RowsWindow() {
		public void show(RowsPanel rows, String title) {
			final JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(LearningWindow.this), title);
			dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
			ActionListener close = new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					dialog.dispose();
				}
			};
			rows.close.addActionListener(close);
			dialog.getRootPane().registerKeyboardAction(close, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), WHEN_IN_FOCUSED_WINDOW);
			dialog.setContentPane(rows);
			dialog.pack();
			dialog.setLocationRelativeTo(LearningWindow.this);
			dialog.setVisible(true);
		}
	};
	/** Asks where to save the report. */
	QualitySaver saver = QualitySaver.FILES;
	/** The open run's question, or null before its Ask page was opened; and why it can't be asked, or null. */
	private AskModel question;
	private String noQuestion;
	/** Goes up when the open run changes, so that tables that are still being read for another one are dropped. */
	private int asking;
	/** The Ask page, or null when it isn't open. */
	private AskPage askPage;
	/** A test's fake of {@link AskCommand}, or null. */
	AskProgram asker;
	/** The questions to both models of the open check, or null before its page <i>Ask</i> or <i>Review</i> was opened; and the page, or null when it isn't open. */
	private AskBothModel bothModels;
	private AskBothPage askBothPage;
	/** A test's fake of {@link AskCommand} for a check, or null. */
	AskBothProgram bothAsker;
	/** Puts an answer in the clipboard. */
	Clip clip = new Clip() {
		public void put(String text) {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
		}
	};
	private JPanel foot;
	private JLabel status;
	/** How the open run was when the window last looked. */
	private StepState seen;
	/** What a check of the learner starts from, while its page <i>Set up</i> was opened; else null. */
	private CheckSetup setup;
	private SetupPage setupPage;
	/** The reading of the earlier runs that counts: the last one. */
	private SwingWorker<EarlierRuns, Void> earlier;
	/** The user's tables, when the open run learns from them; else null. */
	private TablesCheck tables;
	private DataPage data;
	/** <i>Edit keys…</i>, while it is open in place of {@link #data}. */
	private KeysPage keys;
	private ColumnsPage columns;
	/** <i>Learning settings…</i> or the question before a long run, while it stands in place of {@link #columns}. */
	private ColumnsCard card;
	/** The change to the model that {@link #card} asks about on the page Review, or null. */
	private Change change;
	private TimeCheck time;
	/** Whether the user pressed Learn before the time was known. */
	private boolean learnWhenTimed;
	/** What the next step was opened with; other tables or choices close it again. */
	private TablesCheck.Reading agreed;
	/** The runs this window follows: one it opens again isn't followed twice. */
	private final Set<RunModel> followed = Collections.newSetFromMap(new WeakHashMap<RunModel, Boolean>());
	private final RunFolders folders;
	private final ProgramLocator locator;
	private final ProgramInstaller installer;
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
		this.folders = folders;
		this.locator = locator;
		this.installer = installer;
		this.say = new RunWords(words, Locale.getDefault());
		setBackground(Ui.palette().canvas());
		start = new StartPage(words, Locale.getDefault(), host, locator, folders, installer, new StartPage.Choices() {
			public void ownData(File tables) {
				ownTables(tables);
			}

			public void check(File mtheory) {
				if (start.isOlder()) { // it can't describe a model or report its progress
					LearningWindow.this.host.checkLearner(mtheory);
				} else {
					setUp(new CheckSetup(mtheory, program()));
				}
			}

			public void open(RunFolders.Run run, RunModel model, LearnRun live) {
				RunRequest request = run.getRequest();
				LearningWindow.this.open(model, new RunFolder(run.getDir()), live != null || request == null ? live : learnRun(model, request));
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

	/** Opens the user's own tables: reads them, and shows what was found. */
	private void ownTables(File source) {
		closeTables();
		follow(new TablesCheck(source, places(), program()));
		open(new RunModel(LearningPaths.OWN_DATA, source.getName()), null, null);
	}

	/** Opens a check that hasn't run. */
	private void setUp(CheckSetup check) {
		open(new RunModel(LearningPaths.CHECK, check.getName()), null, null);
		describe(check);
		show(step);
	}

	private void describe(final CheckSetup check) {
		closeSetup();
		setup = check;
		check.setListener(new Runnable() {
			public void run() {
				if (setup == check && setupPage != null) {
					setupPage.refresh();
					refreshFoot();
				}
			}
		});
		check.ask();
	}

	/** Reads what the finished runs on this model gave: each time the page is shown and when a run ends, since a run may have ended meanwhile. */
	private void readEarlier(final CheckSetup check) {
		earlier = new SwingWorker<EarlierRuns, Void>() {
			@Override
			protected EarlierRuns doInBackground() {
				return new EarlierRuns(check.getModel(), folders.list());
			}

			@Override
			protected void done() {
				if (earlier != this) {
					return; // a later reading knows more
				}
				try {
					check.setEarlier(get());
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (ExecutionException e) { // the page is complete without them
					System.err.println("MEBN Learning: could not read the earlier runs: " + e.getCause());
				}
			}
		};
		earlier.execute();
	}

	private void closeSetup() {
		if (setup != null) {
			setup.close();
		}
		setup = null;
		setupPage = null;
	}

	/** <i>Set up</i> of a check, or null when nobody knows what an earlier one started from. */
	private JPanel setupPage() {
		if (setup == null && run != null && run.getRequest() instanceof E2eRequest) {
			describe(new CheckSetup((E2eRequest) run.getRequest(), program()));
		}
		if (setup == null) {
			return null;
		}
		final CheckSetup check = setup;
		setupPage = new SetupPage(say.data(), check, new SetupPage.Actions() {
			public void changeModel() {
				File f = start.asker.ask(LearningWindow.this, words.getString("chooseMTheory"), check.getModel(), words.getString("ubfFilter"), "ubf");
				if (f != null) {
					setUp(new CheckSetup(f, program()));
				}
			}

			public void changePopulation() {
				File before = check.getPopulation();
				File f = start.asker.ask(LearningWindow.this, words.getString("setup.choosePopulation"), before != null ? before : new File(check.getModel().getAbsoluteFile().getParentFile(), "population.json"),
						words.getString("jsonFilter"), "json");
				if (f != null) {
					check.setPopulation(f);
					setupChanged();
				}
			}

			public void changeFolder() {
				File f = start.asker.ask(LearningWindow.this, words.getString("setup.changeFolder"), check.getFolder().getAbsoluteFile().getParentFile(), null, (String[]) null);
				if (f != null) {
					check.setFolder(f);
					setupChanged();
				}
			}

			public void tryAgain() {
				check.ask();
				setupChanged();
			}

			public void seedChanged() {
				refreshFoot();
			}

			private void setupChanged() {
				setupPage.refresh();
				refreshFoot();
			}
		});
		readEarlier(check);
		return setupPage;
	}

	/** <b>Draw data and learn</b>. What the files are now decides, not what they were when the page was opened. */
	private void startCheck() {
		String problem = !setupPage.commit() ? "problemNumber" : !setupPage.canStart() ? "" : null;
		if (problem != null) {
			setupPage.refresh();
			refreshFoot();
			if (!problem.isEmpty()) {
				status.setText(words.getString(problem));
			}
			status.setForeground(Ui.palette().warning());
			return;
		}
		learn(LearningPaths.CHECK, setup.request(), setup.getName());
	}

	private File places() {
		return places == null ? TablesCheck.places() : places;
	}

	private List<String> program() {
		File program = fake != null ? null : locator.locate();
		return fake != null ? fake : program == null ? null : Collections.singletonList(program.getPath());
	}

	/** Data or Columns of an earlier run was opened: its tables are read again, with what the user chose then. */
	private void tablesOfRun() {
		if (tables == null && run != null && run.getRequest() instanceof OwnDataRequest && ((OwnDataRequest) run.getRequest()).getSource().exists()) {
			follow(new TablesCheck((OwnDataRequest) run.getRequest(), places(), program()));
		}
	}

	/** Reads the tables, and shows what is found. */
	private void follow(final TablesCheck check) {
		tables = check;
		time = new TimeCheck(check.getSource(), program(), new Runnable() {
			public void run() {
				if (tables == check) {
					timeChanged();
				}
			}
		});
		check.read();
		check.addListener(new Runnable() {
			public void run() {
				if (tables == check) {
					tablesChanged();
				}
			}
		});
	}

	/** Where a test keeps the choices; null is the user's own place. */
	File places;

	private void closeTables() {
		if (tables != null) {
			tables.close();
			time.close();
		}
		tables = null;
		change = null;
		time = null;
		columns = null;
		card = null;
		learnWhenTimed = false;
		data = null;
		keys = null;
		agreed = null;
		askedForKeys = false;
		deciding = null;
	}

	/** The window is gone: stops what only it waits for. A run that learns goes on. */
	void close() {
		closeQuestion();
		closeTables();
		closeSetup();
	}

	/** @return the first step of the open run, when it is about the user's tables */
	private Step dataStep() {
		return tables == null ? null : model.getPath().steps().get(0);
	}

	private Step columnsStep() {
		return tables == null ? null : model.getPath().steps().get(1);
	}

	/** The program started to read the user's tables, went on, or ended. */
	private void tablesChanged() {
		if (model == null || dataStep() == null) {
			return; // it isn't open yet
		}
		TablesCheck.Reading reading = tables.getReading();
		if (!tables.isBusy()) {
			if (reading == null || !reading.isReady() || agreed != null && !reading.hasTheRowsOf(agreed)) {
				agreed = null;
				model.reopen(dataStep());
			}
			model.say(dataStep(), reading == null || reading.list("tables").isEmpty() ? null : say.data().size(reading));
			model.say(columnsStep(), reading == null || !reading.isReady() ? null : say.data().format("toLearn", reading.learned().size()));
			if (!stateOpen(step) || step == columnsStep() && (reading == null || !reading.isReady())) {
				show(dataStep());
			}
		}
		if (step == columnsStep()) {
			columnsChanged();
		}
		if (change != null) {
			change.changed();
		}
		rail.refresh(step);
		if (step != dataStep()) {
			return;
		}
		if (keys == null) {
			if (!tables.isBusy() && reading != null && !reading.withoutKey().isEmpty() && !askedForKeys) {
				askedForKeys = true;
				editKeys(reading.withoutKey().get(0));
				return;
			}
			if (!tables.isBusy() && nextLink()) {
				return;
			}
			data.refresh();
			refreshFoot();
		}
	}

	/** What is learned, or how, is another: the page shows it, and the time is asked for again. */
	private void columnsChanged() {
		learnWhenTimed = false;
		columns.refresh(); // first: whether learning can start is read off its rows
		askTime();
		rail.refresh(step);
		refreshFoot();
	}

	private void askTime() {
		if (columns.canLearn()) {
			time.askFor(tables.getReading(), tables.toLearn(), tables.getSettings());
		} else {
			time.stop();
		}
	}

	/** The program said how long learning takes, or couldn't. */
	private void timeChanged() {
		if (change != null) {
			change.refresh();
			return;
		}
		if (step == null || step != columnsStep()) {
			return;
		}
		if (card == null) {
			askTime(); // the number of parents may have changed meanwhile
		} else {
			card.refresh(); // the settings on it aren't used yet, and may be what the time is for
		}
		if (time.isBusy()) {
			refreshFoot();
			return;
		}
		boolean learn = learnWhenTimed;
		learnWhenTimed = false;
		refreshFoot();
		if (learn) {
			learnTables();
		}
	}

	private ColumnWords columnWords() {
		return new ColumnWords(say.data(), Locale.getDefault());
	}

	private JPanel columnsPage() {
		if (columns == null) {
			columns = new ColumnsPage(say.data(), columnWords(), tables, time, new ColumnsPage.Actions() {
				public void openSettings() {
					openCard(settingsCard(tables.getSettings()));
				}

				public void use(LearnSettings settings) {
					tables.setSettings(settings);
					columnsChanged();
				}
			});
		} else {
			columns.refresh();
		}
		askTime();
		return card != null ? card : columns;
	}

	private void openCard(ColumnsCard opened) {
		card = opened;
		show(step);
		card.first().requestFocusInWindow();
	}

	private void closeCard() {
		card = null;
		if (step == columnsStep()) {
			show(step);
		}
	}

	/**
	 * A change to the model that the user asked for on the page Review (#3022). It is a new run, so a card first says what that means and how long it takes.
	 * Then the change is one of the choices, the page Columns opens, which shows it with a way back, and it learns as <b>Learn</b> does there: a run
	 * over a limit asks first.
	 */
	private abstract class Change implements ColumnsCard.Again.Actions {
		/** The program is looking at the change, and learning starts when it agrees. */
		private boolean started;
		/** Why the program refused the change, or null. */
		private String refused;

		/** @return why it can't be made with what the tables have now, or null */
		abstract String hindered();

		/** @return the choices with it */
		abstract JSONObject choices();

		/** Makes it one of the choices in force. */
		abstract void make();

		private boolean isRead() {
			return !tables.isBusy() && !tables.isTrying() && tables.getReading() != null && tables.getReading().isReady();
		}

		public String problem() {
			if (refused != null) {
				return refused;
			}
			if (tables.isBusy() || tables.isTrying()) {
				return null;
			}
			return tables.getReading() == null ? say.data().format("again.failed", tables.getFailure() == null || tables.getFailure().isEmpty() ? say.data().get("checkFailedText") : tables.getFailure())
					: mustDecide() ? say.data().get("again.decide") : hindered();
		}

		public boolean mustDecide() {
			return refused == null && !tables.isBusy() && !tables.isTrying() && tables.getReading() != null && !tables.getReading().isReady();
		}

		public String time() {
			return isRead() ? columnWords().takes(time, tables.getSettings().getParents()) : say.data().get("readingTables");
		}

		public boolean canLearn() {
			return !started && isRead() && problem() == null;
		}

		/** The tables were read, or the program looked at the change. */
		void changed() {
			if (started && !tables.isTrying() && refused == null) {
				go();
				return;
			}
			if (canLearn()) {
				time.askFor(tables.getReading(), tables.toLearn(choices()), tables.getSettings());
			} else if (!started) {
				time.stop();
			}
			refresh();
		}

		void refresh() {
			card.refresh();
			refreshFoot();
		}

		public void learn() {
			started = true;
			make();
		}

		/** The program said no. */
		void refuse(String why) {
			started = false;
			refused = say.data().format("again.failed", why == null || why.isEmpty() ? say.data().get("checkFailedText") : why);
		}

		private void go() {
			change = null;
			card = null;
			time.readAs(tables.getReading()); // the time that was asked for is the one with the change
			show(columnsStep());
			if (columns.canLearn()) {
				learnTables();
			}
		}

		public void openData() {
			leave(dataStep());
		}

		public void back() {
			leave(step);
		}

		private void leave(Step to) {
			forgetChange();
			show(to);
			focusPage();
		}
	}

	/** The question on the page Review is over, and nothing was changed. */
	private void forgetChange() {
		if (change == null) {
			return;
		}
		boolean asked = change.started;
		change = null;
		card = null;
		time.stop(); // that was the time with the change
		if (asked && tables.isTrying()) {
			tables.read(); // the program is still looking at it: its answer isn't wanted any more
		}
	}

	private void ask(Change asked, String title, List<String> lines) {
		tablesOfRun();
		List<String> all = new ArrayList<String>(lines);
		all.add(review.say("again.new"));
		all.add(review.say("again.test"));
		if (!tables.isBusy() && tables.getReading() != null && !tables.isAsIn((OwnDataRequest) run.getRequest())) {
			all.add(review.say("again.columnsToo"));
		}
		change = asked;
		card = new ColumnsCard.Again(say.data(), columnWords(), title, all, MessageFormat.format(words.getString("backTo"), words.getString(step.titleKey())), asked);
		show(step);
		asked.changed();
		card.first().requestFocusInWindow();
	}

	private void changeArc(ReviewModel.Way way, List<String> links, String choice) {
		final List<List<String>> same = new ArrayList<List<String>>(way.facts.sameRows);
		same.add(way.facts.links);
		same.remove(links);
		final JSONObject arc = TablesCheck.arc(way.facts.child, way.facts.parent, links, same, choice);
		boolean use = TablesCheck.USE.equals(choice);
		String named = review.say("again.arc", review.name(way.facts.parent), review.name(way.facts.child)), child = review.name(way.facts.child);
		List<String> lines = new ArrayList<String>();
		if (use) {
			lines.add(review.say("again.use", named, review.path(links)));
		} else {
			lines.add(review.say(same.isEmpty() ? "again.remove" : "again.remove.equal", child));
		}
		ask(new Change() {
			@Override
			String hindered() {
				return columnWords().hindered(arc, tables);
			}

			@Override
			JSONObject choices() {
				return tables.withArc(arc);
			}

			@Override
			void make() {
				tables.choose(arc);
			}
		}, use ? review.say("again.use.title") : review.say(isOneOfSeveral(way) ? "again.remove.path.title" : "again.remove.title", named, review.path(links)), lines);
	}

	/** Whether the model has another arc from the same parent to the same child, over other rows. */
	private boolean isOneOfSeveral(ReviewModel.Way way) {
		for (ReviewModel.Joined arc : review.model.arcs) {
			if (arc.ways.contains(way)) {
				return arc.ways.size() > 1;
			}
		}
		return false;
	}

	private void leaveOut(final String column) {
		String named = review.name(column);
		ask(new Change() {
			private JSONObject found() {
				for (JSONObject c : tables.getReading().columns()) {
					if (TablesCheck.nameOf(c).equals(column)) {
						return c;
					}
				}
				return null;
			}

			@Override
			String hindered() {
				return found() == null ? say.data().format("arcWaits.column", column) : null;
			}

			@Override
			JSONObject choices() {
				return tables.withoutColumn(found());
			}

			@Override
			void make() {
				tables.treat(found(), TablesCheck.LEAVE_OUT, new TablesCheck.Refused() {
					public void because(String why) {
						refuse(why);
					}
				});
			}
		}, review.say("again.leaveOut.title", named), Collections.singletonList(review.say("again.leaveOut", named)));
	}

	private ColumnsCard settingsCard(LearnSettings settings) {
		JSONObject date = null;
		List<JSONObject> dates = tables.getReading().list("dates");
		for (JSONObject d : dates) {
			if (settings.getDate() == null ? dates.size() == 1 : TablesCheck.nameOf(d).equals(settings.getDate())) {
				date = d;
			}
		}
		return new ColumnsCard.Settings(say.data(), columnWords(), settings, date, time, new ColumnsCard.Settings.Actions() {
			public void time(LearnSettings settings) {
				if (columns.canLearn()) {
					time.askFor(tables.getReading(), tables.toLearn(), settings);
				}
			}

			public void use(LearnSettings settings) {
				tables.setSettings(settings);
				closeCard();
			}

			public void cancel() {
				closeCard();
			}
		});
	}

	/** <b>Learn</b> on the page Columns. A run that takes long or needs much memory asks first; so it waits until that is known. */
	private void learnTables() {
		TimeCheck.Before before = time.before(tables.getReading(), tables.toLearn(), tables.getSettings());
		if (before == TimeCheck.Before.WAIT) {
			learnWhenTimed = true;
			refreshFoot();
			return;
		}
		if (before != TimeCheck.Before.ASK) {
			startTables(before == TimeCheck.Before.NOTHING);
			return;
		}
		final TimeCheck.Estimate estimate = time.getEstimate();
		int parents = tables.getSettings().getParents();
		openCard(new ColumnsCard.Question(say.data(), columnWords(), estimate, parents, new ColumnsCard.Question.Actions() {
			public void learn() {
				startTables(true);
			}

			public void useTwo() {
				tables.setSettings(tables.getSettings().withParents(LearnSettings.FEWEST_PARENTS));
				closeCard(); // the page says it when the time must be worked out first
				learnTables(); // which asks again when 2 are over a limit too
			}

			public void back() {
				closeCard();
			}
		}));
	}

	/** @param timeKnown whether the page said how long it takes, or the user agreed to the question */
	private void startTables(boolean timeKnown) {
		card = null;
		learnWhenTimed = false;
		time.stop();
		File source = tables.getSource();
		OwnDataRequest request;
		try {
			request = new OwnDataRequest(source, tables.choicesForRun(), tables.getSettings(), timeKnown, OwnDataRequest.newOutDir(source, places()));
		} catch (IOException e) {
			show(step);
			status.setForeground(Ui.palette().warning());
			status.setText(say.data().format("cannotStart", e.getMessage()));
			return;
		}
		LearnRun started = learnRun(new RunModel(LearningPaths.OWN_DATA, source.getName()), request);
		started.start();
		TablesCheck.Reading reading = tables.getReading();
		started.getModel().say(dataStep(), say.data().size(reading));
		started.getModel().say(columnsStep(), say.data().format("toLearn", reading.learned().size()));
		kept = tables;
		open(started.getModel(), new RunFolder(request.getOutDir()), started);
		kept = null;
	}

	/** The tables that the run being opened learns from: they stay open. */
	private TablesCheck kept;

	private boolean stateOpen(Step s) {
		return model.stateOf(s).isOpen();
	}

	/** Whether <i>Edit keys…</i> opened by itself for these tables. It does once; the page says what is missing after that. */
	private boolean askedForKeys;

	/** The tables whose waiting links were shown since <i>Decide…</i>, or null when the user isn't going through them. */
	private List<String> deciding;

	/** Opens <i>Edit keys…</i> for the next table with a link that waits. @return whether there was one */
	private boolean nextLink() {
		TablesCheck.Reading reading = tables.getReading();
		for (JSONObject k : deciding == null || reading == null ? new ArrayList<JSONObject>() : reading.list("links")) {
			String table = k.getString("table");
			if (DataWords.isWaiting(k) && !deciding.contains(table)) {
				deciding.add(table);
				editKeys(table);
				return true;
			}
		}
		deciding = null;
		return false;
	}

	private void editKeys(String table) {
		if (keys != null) {
			keys.close();
		}
		keys = new KeysPage(say.data(), tables, table, new KeysPage.Actions() {
			public void changed() {
				refreshFoot();
			}

			public void open(String other) {
				editKeys(other);
			}

			public void leftOut() {
				keys = null;
				askedForKeys = false; // the next table without a key
				show(dataStep());
			}
		});
		show(dataStep());
	}

	private void leaveKeys(boolean use) {
		KeysPage left = keys;
		keys = null;
		if (use) {
			askedForKeys = false; // the next table without a key
			left.use();
		} else {
			deciding = null;
			left.close();
		}
		if (keys == null && step == dataStep()) {
			show(step);
		}
	}

	private void refreshFoot() {
		boolean focused = Ui.focusedIn(foot) != null;
		String name = Ui.focusedIn(foot);
		page.remove(foot);
		foot = footer();
		page.add(foot, BorderLayout.SOUTH);
		shown();
		if (focused) {
			Component again = name.isEmpty() ? null : Ui.named(foot, name);
			if (again != null && again.isEnabled()) {
				again.requestFocusInWindow();
			} else {
				focusPage();
			}
		}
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
		closeQuestion();
		closeTables();
		closeSetup();
		model = null;
		folder = null;
		run = null;
		learning = null;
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
	public void open(RunModel model, RunFolder folder) {
		open(model, folder, null);
	}

	/**
	 * Starts a run and opens the page that follows it.
	 *
	 * @param source the name of what is learned from
	 */
	public void learn(LearningPath path, RunRequest request, String source) {
		LearnRun started = learnRun(new RunModel(path, source), request);
		started.start();
		open(started.getModel(), new RunFolder(request.getOutDir()), started);
	}

	private LearnRun learnRun(RunModel model, RunRequest request) {
		LearnRun made = new LearnRun(model, request, folders, locator, installer);
		made.fake = fake;
		return made;
	}

	/** A test's fake program; null runs the located one. */
	List<String> fake;

	private void open(final RunModel model, RunFolder folder, LearnRun run) {
		closeQuestion();
		if (model.getPath() != LearningPaths.OWN_DATA || folder != null && (kept == null || kept != tables)) {
			closeTables(); // the open run isn't about them
		}
		closeSetup();
		this.model = model;
		this.folder = folder;
		this.run = run;
		learning = null;
		quality = null;
		compare = null;
		qualityOpen = new QualityPage.Open();
		review = null;
		reviewOpen = new ReviewPage.Open();
		checkReviewOpen = new CheckReviewPage.Open();
		boolean focused = Ui.focusedIn(this) != null;
		build(model.firstToShow());
		setTitle(MessageFormat.format(words.getString("windowTitleOf"), model.getSource()));
		if (focused) {
			focusPage();
		}
		if (followed.add(model)) {
			model.addListener(new Runnable() {
				public void run() {
					if (LearningWindow.this.model == model) { // else the user went on to another run
						follow();
					} else if (LearningWindow.this.model == null && model.getRun() != StepState.RUNNING) {
						start.refresh(); // Recent says how it ended
					} else if (review != null && card == null && model.getRun() != StepState.RUNNING) {
						show(step); // it may have learned from the same tables, and then this one can be learned again now
					} else if (setupPage != null && model.getRun() != StepState.RUNNING) {
						readEarlier(setup); // it may be one on the same model
					}
				}
			});
		}
	}

	/** The open run went on. A page that shows it is put up to date in place; when the last step ends, the result opens. */
	private void follow() {
		StepState before = seen, now = model.getRun();
		if (now != before) {
			closeQuestion(); // its tables may be others now
		}
		if (learning == null || step != model.getPath().learnStep()) {
			if (now != before) {
				show(step);
			} else {
				rail.refresh(step);
			}
		} else if (before == StepState.RUNNING && now == StepState.DONE) {
			show(model.getPath().resultStep());
		} else {
			seen = now;
			learning.refresh();
			rail.refresh(step);
			if (now == before && now == StepState.RUNNING && (run == null || !run.isStopping())) {
				status.setText(doing());
			} else {
				refreshFoot();
			}
		}
	}

	/** @return what the status line says about a run that is going */
	private String doing() {
		if (run != null && run.isStopping()) {
			return words.getString("stopping");
		}
		LearningPath.Phase phase = model.goesOnWith();
		return phase == null ? " " : words.getString(phase.doingKey());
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
			if (step != columnsStep() || card != null) { // it isn't in the window, so it still has the old colours
				forgetChange();
				columns = null;
				card = null;
			}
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

	@Override
	public void doLayout() {
		if (rail != null) {
			rail.setNarrow(getWidth() < NARROW_BELOW * Math.max(1f, UIManager.getFont("Label.font").getSize2D() / Ui.BODY));
		}
		super.doLayout();
	}

	/** Opens a step, if it can be opened. */
	public void show(Step wanted) {
		if (!model.stateOf(wanted).isOpen()) {
			return;
		}
		if (wanted != step) {
			forgetChange();
			card = null;
			learnWhenTimed = false;
		}
		step = wanted;
		if (isOwn("data") || isOwn("columns")) {
			tablesOfRun();
		}
		rail.refresh(step);
		boolean focused = page != null && Ui.focusedIn(page) != null;
		if (page != null) {
			remove(page);
		}
		page = Ui.panel(new BorderLayout());
		seen = model.getRun();
		boolean open = learning != null && learning.isDetailsOpen(); // also in a page built again for a new theme
		learning = step != model.getPath().learnStep() || seen == StepState.AVAILABLE ? null : new LearnPage(words, say, model, run, folder == null ? null : folder.getDir(),
				new LearnPage.Actions() {
					public void openFolder() {
						host.openFolder(folder.getDir());
					}

					public void startPage() {
						showStart();
					}
				}, open);
		quality = null;
		compare = null;
		review = null;
		askPage = null;
		askBothPage = null;
		setupPage = null;
		JPanel ofCheck = isSetup() ? setupPage() : null;
		page.add(ofCheck != null ? ofCheck : learning != null ? learning : step == dataStep() ? dataPage() : step == columnsStep() ? columnsPage() : isQuality() && folder != null ? qualityPage()
				: (isCompare() || isCheckReview()) && folder != null ? comparePage()
				: isCheckAsk() && folder != null ? askBothPage()
				: isReview() && folder != null ? reviewPage() : isAsk() && folder != null ? askPage() : Ui.pad(stepPage(), 16, 18, 14, 18));
		foot = footer();
		page.add(foot, BorderLayout.SOUTH);
		add(page);
		shown();
		if (focused) {
			focusPage();
		}
	}

	/** The keyboard was on something that is gone; without this the window's shortcuts would stop working. */
	private void focusPage() {
		(main != null && main.isEnabled() ? main : Ui.named(rail, step.titleKey())).requestFocusInWindow();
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

	private JPanel dataPage() {
		if (data == null) {
			data = new DataPage(say.data(), tables, new DataPage.Actions() {
				public void anotherFolder() {
					start.chooseTables(LearningWindow.this, !tables.getSource().isDirectory());
				}

				public void editKeys(String table) {
					LearningWindow.this.editKeys(table);
				}

				public void decideLinks() {
					deciding = new ArrayList<String>();
					nextLink();
				}
			});
		} else if (keys == null) {
			data.refresh();
		}
		return keys != null ? keys : data;
	}

	/** In place of a page whose tables, MTheory or run can't be found. */
	private JPanel stepPage() {
		JPanel p = Ui.panel(new BorderLayout(0, 12));
		p.add(Ui.column(Ui.text(words.getString(step.titleKey()), Font.BOLD, Ui.TITLE, Ui.palette().text()), Ui.gap(3),
				Ui.text(words.getString(step.lineKey()), Font.PLAIN, Ui.BODY, Ui.palette().mutedText())), BorderLayout.NORTH);
		String gone = !isOwn("data") && !isOwn("columns") ? isSetup() ? words.getString("sourceUnknown") : null : run != null && run.getRequest() instanceof OwnDataRequest
				? say.data().format("sourceGone", ((OwnDataRequest) run.getRequest()).getSource().getPath()) : words.getString("sourceUnknown");
		JPanel card = Ui.card(gone != null, Ui.wrapped(gone != null ? gone : words.getString("stepFilesMissing"), 380, Ui.BODY, Ui.palette().text()));
		JPanel top = Ui.panel(new BorderLayout());
		top.add(card, BorderLayout.NORTH);
		p.add(top);
		return p;
	}

	private JPanel keysFooter() {
		JButton cancel = Ui.button(words.getString("cancel"));
		cancel.setName("cancelKeys");
		cancel.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				leaveKeys(false);
			}
		});
		status.setText(keys.status());
		main = Ui.primary(words.getString("useThisKey"));
		main.setName("main");
		main.setEnabled(keys.canUse());
		main.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				leaveKeys(true);
			}
		});
		return foot(Ui.row(8, status, Ui.push(), cancel, main));
	}

	private boolean isSetup() {
		return step.getId().equals("check.setup");
	}

	private boolean isQuality() {
		return isOwn("quality");
	}

	private boolean isOwn(String name) {
		return step.getId().equals("own." + name);
	}

	/** The page that says how well the model predicts (#3021), or why its report can't be read. */
	private JPanel qualityPage() {
		try {
			quality = new QualityWords(words, Locale.getDefault(), HeldOutResults.read(folder.report()));
			return new QualityPage(quality, qualityOpen);
		} catch (IOException e) {
			return unreadable(folder.report() + ": " + e.getMessage());
		} catch (JSONException e) {
			return unreadable(say("unreadable.other") + " " + folder.report() + ": " + e.getMessage());
		}
	}

	private boolean isCompare() {
		return step.getId().equals("check.compare");
	}

	private boolean isCheckReview() {
		return step.getId().equals("check.review");
	}

	/** The page that says how close the learned model came to the original, or the one that draws where it differs (#3024), or why the report can't be read. */
	private JPanel comparePage() {
		String why;
		try {
			CompareResults results = CompareResults.read(folder.report());
			if (isCheckReview()) {
				CheckReviewWords words = new CheckReviewWords(this.words, Locale.getDefault(), results, CheckReview.tables(folder.mapping()), model.getSource());
				return new CheckReviewPage(words, checkReviewOpen, askAboutIt());
			}
			compare = new CompareWords(words, Locale.getDefault(), results, model.getSource());
			return new ComparePage(compare);
		} catch (IOException e) {
			why = e.getClass().getSimpleName() + ": " + e.getMessage();
		} catch (JSONException e) {
			why = say("unreadable.other") + " " + folder.report() + ": " + e.getMessage();
		}
		return message(true, PageWords.format(words, Locale.getDefault(), "compare.unreadable", why), "compareUnreadable");
	}

	private boolean isCheckAsk() {
		return step.getId().equals("check.ask");
	}

	private Step checkAsk() {
		for (Step s : model.getPath().steps()) {
			if (s.getId().equals("check.ask")) {
				return s;
			}
		}
		throw new IllegalStateException("not a check");
	}

	private AskBothModel bothModels() throws IOException {
		if (bothModels == null) {
			bothModels = AskBothModel.read(folder, bothAsker != null ? bothAsker : new AskCommand(folder, locator, run));
		}
		return bothModels;
	}

	/** @return the way from an attribute on the page Review to a question about it, or null when the questions can't be read */
	private CheckReviewPage.Asker askAboutIt() {
		final AskBothModel both;
		try {
			both = bothModels();
		} catch (IOException e) {
			return null; // the page Ask says why
		} catch (JSONException e) {
			return null;
		}
		return new CheckReviewPage.Asker() {
			public boolean canAskAbout(String attribute) {
				return both.canAskAbout(attribute);
			}

			public void askAbout(String attribute) {
				AskBothModel.Question there = both.about(attribute);
				show(checkAsk());
				if (askBothPage == null) {
					return;
				}
				if (there != null) {
					both.choose(there);
				} else {
					askBothPage.openForm(attribute);
				}
			}
		};
	}

	/** The page that asks both models of a check the same question (#3024), or why it can't. */
	private JPanel askBothPage() {
		String why;
		try {
			askBothPage = new AskBothPage(new AskBothWords(words, Locale.getDefault(), bothModels(), model.getSource()), new AskPage.Copier() {
				public boolean copy(String text) {
					return toClipboard(text);
				}
			});
			return askBothPage;
		} catch (AskBothModel.TooOld e) {
			return message(true, PageWords.format(words, Locale.getDefault(), "compare.ask.old"), "askBothUnreadable");
		} catch (IOException e) {
			why = e.getClass().getSimpleName() + ": " + e.getMessage();
		} catch (JSONException e) {
			why = say("unreadable.other") + " " + e.getMessage();
		}
		return message(true, PageWords.format(words, Locale.getDefault(), "compare.unreadable", why), "askBothUnreadable");
	}

	/** @return whether the text is in the clipboard now */
	private boolean toClipboard(String text) {
		try {
			clip.put(text);
			return true;
		} catch (IllegalStateException e) {
			return false;
		} catch (HeadlessException e) {
			return false;
		}
	}

	private JPanel unreadable(String why) {
		return message(true, say("unreadable", why), "qualityUnreadable");
	}

	private static JPanel message(boolean warning, String text, String name) {
		JPanel p = Ui.panel(new BorderLayout());
		JPanel card = Ui.card(warning, Ui.flowing(QualityWords.html(text), Font.PLAIN, Ui.BODY, Ui.palette().text()));
		card.setName(name);
		p.add(card, BorderLayout.NORTH);
		return Ui.pad(p, 16, 18, 14, 18);
	}

	private boolean isReview() {
		return step.getId().equals("own.review");
	}

	/** The page that shows what was learned and what supports it (#3022), or why it can't be shown. */
	private JPanel reviewPage() {
		String why;
		try {
			review = new ReviewWords(words, Locale.getDefault(), new ReviewModel(folder));
			if (change != null) {
				return card;
			}
			return new ReviewPage(review, reviewOpen, new ReviewPage.Actions() {
				public boolean isAgain() {
					return run != null && run.getRequest() instanceof OwnDataRequest && ((OwnDataRequest) run.getRequest()).getSource().exists();
				}

				public boolean canLearn() {
					return !LearnRun.learnsFrom(((OwnDataRequest) run.getRequest()).getSource());
				}

				public void remove(ReviewModel.Way way) {
					changeArc(way, way.facts.links, TablesCheck.REMOVE);
				}

				public void use(ReviewModel.Way way, List<String> links) {
					changeArc(way, links, TablesCheck.USE);
				}

				public void leaveOut(String column) {
					LearningWindow.this.leaveOut(column);
				}

				public void allRows(ReviewWords say, String column) {
					String title = say.say("allRows.title", say.name(column), say.number(say.model.tableOf(column).rows.size()));
					rowsWindow.show(new RowsPanel(say, column, clip), title);
				}
			});
		} catch (IOException e) {
			why = e.getClass().getSimpleName() + ": " + e.getMessage();
		} catch (JSONException e) {
			why = say("unreadable.other") + " " + e.getMessage();
		}
		return message(true, PageWords.format(words, Locale.getDefault(), "review.unreadable", why), "reviewUnreadable");
	}

	/** Under the Review page: what was learned, and what to do with the model. */
	private JPanel reviewFooter(final Step ask) {
		if (change != null) {
			main = card.getMain();
			return foot(Ui.row(8, status));
		}
		status.setText(review.status());
		JButton save = Ui.button(review.say("save")), edit = Ui.button(review.say("open"));
		save.setName("save");
		save.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				saveModel();
			}
		});
		edit.setName("edit");
		edit.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				host.openLearned(folder.learned(), model.getSource());
			}
		});
		main = Ui.primary(review.say("ask"));
		main.setName("main");
		main.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				model.finish(step);
				show(ask);
			}
		});
		JPanel buttons = Ui.row(8, status, Ui.push(), save, edit, main);
		if (review.opensWith() == null) {
			return foot(buttons);
		}
		JLabel needs = Ui.flowing(Ui.escape(review.opensWith()), Font.PLAIN, Ui.SMALL, Ui.palette().mutedText()); // two lines in a small window
		needs.setName("opensWith");
		return foot(Ui.column(needs, Ui.gap(4), buttons)); // on a line of its own: beside the buttons, it pushed them out of a small window (#3994)
	}

	private void saveModel() {
		final RunFolder of = folder;
		final DataProgram program = !of.data().isDirectory() ? null : dataProgram != null ? dataProgram : new AskCommand(of, locator, run);
		SaveDataPanel data = new SaveDataPanel(new SaveDataWords(words, Locale.getDefault()), program, question != null && question.hasEverLeftOut());
		final ModelSaver.Choice chosen = modelSaver.ask(this, words, new File(System.getProperty("user.home"), model.getSource().replaceAll("[\\\\/:*?\"<>|]", "-") + ".ubf"), data);
		data.close();
		if (chosen == null) {
			return;
		}
		if (!chosen.data) {
			saveModel(of, chosen.ubf, null);
			return;
		}
		saved(false, review.say("save.data.saving"));
		final AbstractButton save = (AbstractButton) Ui.named(this, "save");
		save.setEnabled(false);
		program.write(ModelSaver.dataOf(chosen.ubf).getName(), chosen.ubf.getName(), new AskProgram.Asker() {
			public void answered(AskProgram.Reply reply) {
				save.setEnabled(true);
				if (reply.file != null) {
					saveModel(of, chosen.ubf, reply.file);
				} else {
					saved(true, PageWords.join(review.say("save.data.nothing"), new SaveDataWords(words, Locale.getDefault()).failed(reply)));
				}
			}
		});
	}

	private void saveModel(RunFolder of, File ubf, byte[] data) {
		try {
			ModelSaver.write(of.learned(), ubf, data);
			String as = ubf.getPath();
			saved(false, data == null ? review.say("save.done", as) : review.say("save.data.done", as, ModelSaver.dataOf(ubf).getName()));
		} catch (IOException e) {
			saved(true, PageWords.join(review.say("save.data.nothing"), review.say("save.failed", ubf.getPath(), e.toString())));
		}
	}

	/** Says what became of <i>Save as…</i>, which can end when the user is on another page: there, only that it failed matters. */
	private void saved(boolean failed, String what) {
		if (failed || Ui.named(this, "reviewPage") != null) {
			status.setForeground(failed ? Ui.palette().warning() : Ui.palette().mutedText());
			status.setText(what);
		}
	}

	private boolean isAsk() {
		return step.getId().equals("own.ask");
	}

	/** The page that asks the learned model (#3023). The first time, the run's tables are read in the background. */
	private JPanel askPage() {
		if (noQuestion != null) {
			return message(true, noQuestion, "askUnreadable");
		}
		if (question == null) {
			readTables();
			return message(false, PageWords.format(words, Locale.getDefault(), "ask.reading"), "askReading");
		}
		HeldOutResults tested;
		try {
			tested = HeldOutResults.read(folder.report());
		} catch (IOException e) {
			tested = null; // the page then says that it isn't known how well the column is predicted
		} catch (JSONException e) {
			tested = null;
		}
		askPage = new AskPage(new AskWords(words, Locale.getDefault(), question, tested), question, new AskPage.Actions() {
			public void backToData() {
				show(model.getPath().steps().get(0));
			}

			public boolean copy(String text) {
				return toClipboard(text);
			}
		}, model.getSource());
		return askPage;
	}

	private void readTables() {
		final int mine = ++asking;
		final RunFolder of = folder;
		final AskProgram program = asker != null ? asker : new AskCommand(folder, locator, run);
		Thread t = new Thread("mebn-learning tables") {
			@Override
			public void run() {
				AskTables tables = null;
				String why = null;
				try {
					tables = new AskTables(of);
				} catch (IOException e) {
					why = e.getClass().getSimpleName() + ": " + e.getMessage();
				} catch (JSONException e) {
					why = say("unreadable.other") + " " + e.getMessage();
				} catch (Throwable e) { // too little memory for the tables, for example: the page must not wait for ever
					e.printStackTrace();
					why = e.toString();
				}
				final AskTables read = tables;
				final String failed = why == null && read.columns.isEmpty() ? say("headline.noColumns") : why;
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (mine == asking) {
							question = failed == null ? new AskModel(read, program) : null;
							noQuestion = failed == null ? null : PageWords.format(words, Locale.getDefault(), "ask.unreadable", failed);
							if (isAsk()) {
								show(step);
							}
						}
					}
				});
			}
		};
		t.setDaemon(true);
		t.start();
	}

	/** The open run goes away or starts again: its question ends. */
	private void closeQuestion() {
		asking++;
		if (question != null) {
			question.close();
		}
		question = null;
		noQuestion = null;
		if (bothModels != null) {
			bothModels.close();
		}
		bothModels = null;
	}

	private String say(String key, Object... values) {
		return QualityWords.say(words, Locale.getDefault(), key, values);
	}

	/** Under the Quality page: how it was tested, the export, and where to go next. After a result with nothing better, that is back to Columns. */
	private JPanel qualityFooter(final List<Step> steps, final int at) {
		status.setText(quality.status());
		if (quality.isUsedAgain()) {
			status.setForeground(Ui.palette().warning());
		}
		JButton export = exportButton(QualityExport.of(quality, model.getSource()), "quality.export.name"), review = quality.isNothingBetter() ? Ui.button(say("review")) : Ui.primary(say("review"));
		review.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				model.finish(step);
				show(steps.get(at + 1));
			}
		});
		if (!quality.isNothingBetter()) {
			main = review;
			main.setName("main");
			return foot(Ui.row(8, status, Ui.push(), export, review));
		}
		review.setName("review");
		main = Ui.primary(MessageFormat.format(words.getString("backTo"), words.getString(steps.get(1).titleKey())));
		main.setName("main");
		main.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				show(steps.get(1));
			}
		});
		return foot(Ui.row(8, status, Ui.push(), export, review, main));
	}

	/** Under the page Review of a check: the learned model in the editor, and the page Ask. */
	private JPanel checkReviewFooter(final Step next) {
		status.setText(PageWords.format(words, Locale.getDefault(), "compare.review.status", model.getSource()));
		JButton edit = Ui.button(words.getString("review.open"));
		edit.setName("edit");
		edit.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				host.openLearned(folder.learned(), model.getSource());
			}
		});
		main = Ui.primary(words.getString("compare.ask.ask"));
		main.setName("main");
		main.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				show(next);
			}
		});
		return foot(Ui.row(8, status, Ui.push(), edit, main));
	}

	/** Under the page Compare: its export, the two models, and the way to another run. */
	private JPanel compareFooter() {
		status.setText(compare == null ? " " : compare.status());
		JButton both = Ui.button(words.getString("compare.openBoth"));
		both.setName("openBoth");
		both.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				host.showCheck(folder, model.getSource());
			}
		});
		main = Ui.primary(words.getString("compare.again"));
		main.setName("main");
		main.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				show(model.getPath().steps().get(0));
			}
		});
		return foot(compare == null ? Ui.row(8, status, Ui.push(), both, main) : Ui.row(8, status, Ui.push(), both, exportButton(compare, "compare.export.name"), main));
	}

	private JButton exportButton(final PageExport.Content content, final String nameKey) {
		JButton export = Ui.button(say("export"));
		export.setName("export");
		export.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				export(content, PageWords.format(words, Locale.getDefault(), nameKey, model.getSource()));
			}
		});
		return export;
	}

	private void export(PageExport.Content content, String name) {
		File proposed = new File(folder.getDir(), name.replaceAll("[\\\\/:*?\"<>|]", "-") + ".html");
		File file = saver.ask(this, words, proposed);
		if (file == null) {
			return;
		}
		try {
			PageExport.write(content, Locale.getDefault(), file);
			status.setForeground(Ui.palette().mutedText());
			status.setText(say("export.saved", file.getPath()));
		} catch (IOException e) {
			status.setForeground(Ui.palette().warning());
			status.setText(say("export.failed", file.getPath(), e.toString()));
		}
	}

	private JPanel footer() {
		final List<Step> steps = model.getPath().steps();
		final int at = steps.indexOf(step);
		status = Ui.status();
		main = null;
		status.setName("status");
		if (step == dataStep()) {
			if (keys != null) {
				return keysFooter();
			}
			status.setText(data.status());
		}
		if (step == columnsStep()) {
			status.setText(learnWhenTimed ? words.getString("timeWorking") : card instanceof ColumnsCard.Settings ? " " : columns.status());
			if (card != null) {
				main = card.getMain();
				return foot(Ui.row(8, status));
			}
		}
		if (quality != null) {
			return qualityFooter(steps, at);
		}
		if (isCompare() && folder != null) {
			return compareFooter();
		}
		if (isCheckReview() && folder != null) {
			return checkReviewFooter(checkAsk());
		}
		if (review != null) {
			return reviewFooter(steps.get(at + 1));
		}
		if (askPage != null) {
			status = askPage.status;
			main = askPage.ask;
			return foot(Ui.row(8, status, Ui.push(), askPage.cancel, askPage.copy, main));
		}
		if (askBothPage != null) {
			status = askBothPage.status;
			main = askBothPage.ask;
			final Step next = steps.get(at + 1);
			JButton compare = AskPage.button(Ui.button(words.getString(next.titleKey())), "toCompare", new Runnable() {
				public void run() {
					show(next);
				}
			});
			return foot(Ui.row(8, status, Ui.push(), askBothPage.cancel, askBothPage.copy, compare, main));
		}
		if (step == model.getPath().learnStep() && model.getRun() == StepState.RUNNING) {
			status.setText(doing());
			JButton cancel = Ui.button(words.getString("stopRun"));
			cancel.setName("cancel"); // not the main button: Ctrl+Enter must not stop a run
			cancel.setEnabled(run != null && !run.isStopping());
			cancel.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					run.cancel();
				}
			});
			return foot(Ui.row(8, status, Ui.push(), cancel));
		}
		boolean stopped = step == model.getPath().learnStep() && (model.getRun() == StepState.FAILED || model.getRun() == StepState.CANCELLED);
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
		if (stopped) {
			LearningPath.Phase phase = model.goesOnWith();
			status.setText(phase == null ? " " : MessageFormat.format(words.getString("stoppedAt"), words.getString(phase.titleKey())));
			main = Ui.primary(words.getString("runAgain"));
			main.setEnabled(LearnPage.canRunAgain(model, run) && !"over-limit".equals(model.getReason())); // nobody has agreed: Columns asks
			main.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					LearnRun going = LearnRun.going(run.getDir());
					if (going == null) {
						run.again();
					} else { // another window runs it already: follow that
						open(going.getModel(), folder, going);
					}
				}
			});
		} else if (step == columnsStep() && model.getRun() != StepState.RUNNING) {
			main = Ui.primary(words.getString("headLearn"));
			main.setEnabled(columns.canLearn() && !learnWhenTimed);
			main.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					learnTables();
				}
			});
		} else if (setupPage != null && model.getRun() != StepState.RUNNING) {
			status.setText(setupPage.status());
			main = Ui.primary(words.getString("setup.start"));
			main.setEnabled(setupPage.canStart());
			main.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					startCheck();
				}
			});
		} else if (at + 1 < steps.size() && (step != model.getPath().learnStep() || model.stateOf(steps.get(at + 1)).isOpen())) {
			main = Ui.primary(MessageFormat.format(words.getString("goOnTo"), words.getString(steps.get(at + 1).titleKey())));
			main.setEnabled(step != dataStep() || data.canGoOn());
			main.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					agreed = tables == null ? null : tables.getReading();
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
		return foot(row);
	}

	private static JPanel foot(JPanel row) {
		JPanel foot = Ui.filled(new BorderLayout(), Ui.palette().nodeFill());
		foot.add(row);
		foot.setMinimumSize(new Dimension(10, 44));
		return Ui.edge(foot, 1, 0, 0, 0, 9, 14);
	}
}
