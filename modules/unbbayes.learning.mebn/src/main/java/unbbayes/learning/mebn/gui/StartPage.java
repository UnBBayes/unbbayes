package unbbayes.learning.mebn.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutionException;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.ListSelectionEvent;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;

/**
 * The window's first page (#3017): the two ways to start, the runs there have been, and what to do when the learning program isn't
 * installed.
 */
final class StartPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the user can choose here. */
	interface Choices {
		/** @param tables a folder of CSV files, or an SQLite file */
		void ownData(File tables);

		void check(File mtheory);

		/** @param live the run itself while it is going, or null */
		void open(RunFolders.Run run, RunModel model, LearnRun live);
	}

	/** Asks for a file; the tests answer instead of the user. */
	interface Asker {
		/** @return the file, or null; {@code extensions} is null for a folder */
		File ask(Component over, String title, File proposed, String filter, String... extensions);
	}

	private final ResourceBundle words;
	private final RunWords say;
	private final WindowHost host;
	private final ProgramLocator locator;
	private final RunFolders folders;
	private final ProgramInstaller installer;
	private final Choices choices;
	/** Where the example tables are copied to. */
	File examples = ExampleTables.place();
	Asker asker = FILES;

	/** The system's way to ask. */
	static final Asker FILES = new Asker() {
		public File ask(Component over, String title, File proposed, String filter, String... extensions) {
			JFileChooser chooser = new JFileChooser();
			chooser.setDialogTitle(title);
			if (extensions == null) {
				chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
			} else if (extensions.length > 0) {
				chooser.setFileFilter(new FileNameExtensionFilter(filter, extensions));
			}
			if (proposed != null) {
				chooser.setSelectedFile(proposed);
			}
			return chooser.showOpenDialog(over) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
		}
	};

	private final JPanel content = new Sheet();
	private final JLabel status = Ui.caption(" ");
	private List<Row> rows = Collections.emptyList();
	private String refused = null;
	/** What the install is doing, or null when none runs. */
	private String installing = null;
	/** The program is there, or was when the install began, and only its Java part is missing. */
	private boolean onlyJavaPart = false;
	/** Whether the program said that its Java part is missing. */
	private boolean javaPartMissing = false;
	/** The version that brought the learning from the user's own tables; the program before it can only check the learner (#3252). */
	private static final String OWN_DATA_SINCE = "0.3.0";
	/** The version of the program when it is older than this window's, or null. */
	private String older = null;
	/** The folder an older program stays in, because uv puts the new one somewhere else, or null. */
	private File staysIn = null;
	/** The user went on with the older program, and now wants the card back. */
	private boolean updateOpened = false;
	/** Looks whether a run has ended while the update waits for it. */
	private final Timer runs = new Timer(500, new ActionListener() {
		public void actionPerformed(ActionEvent e) {
			if (!PipelineRun.isAnyGoing()) {
				runs().stop();
				if (!signature().equals(shown)) {
					build();
				}
			}
		}
	});
	/** Why the last install didn't work, or null. */
	private ProgramInstaller.Failure failed = null;
	/** What the status line says when the runs have been read. */
	private String said = " ";
	/** The user asked to look again, and gets an answer also when nothing changed. */
	private boolean checkedAgain = false;
	/** What the page shows now, to leave it alone when nothing changed. */
	private String shown = "";
	private int reading;

	/** A run as the table shows it. */
	private static final class Row {
		RunFolders.Run run;
		RunModel model;
		LearnRun live;
		String from;
		String result;
		String when;
	}

	StartPage(ResourceBundle words, Locale locale, WindowHost host, ProgramLocator locator, RunFolders folders, ProgramInstaller installer, Choices choices) {
		super(new BorderLayout());
		this.words = words;
		this.say = new RunWords(words, locale);
		this.host = host;
		this.locator = locator;
		this.folders = folders;
		this.installer = installer;
		this.choices = choices;
		setBackground(Ui.palette().canvas());
		JScrollPane scroll = new JScrollPane(content);
		scroll.setBorder(BorderFactory.createEmptyBorder()); // null would bring the theme's own back when the theme changes
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll);
		status.setName("startStatus");
		add(Ui.pad(Ui.row(0, status), 2, 24, 6, 24), BorderLayout.SOUTH);
		build();
	}

	/** The theme changed: the page is built again in its colours, also while a run is open and this page isn't. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (content != null) { // null while JPanel's constructor calls this
			setBackground(Ui.palette().canvas());
			content.setBackground(Ui.palette().canvas());
			status.setForeground(Ui.palette().mutedText());
			build();
		}
	}

	/**
	 * Looks for the program and reads the runs again. The page is built again only when something changed: this also runs when a click
	 * activates the window, and the button under that click has to stay.
	 */
	void refresh() {
		if (!signature().equals(shown)) {
			build();
		}
		final int turn = ++reading;
		status.setText(words.getString("readingRuns"));
		final boolean asked = installing == null;
		final File program = asked ? locator.locate() : null;
		new SwingWorker<List<Row>, Void>() {
			private boolean missing;
			private String version;
			private File stays;

			@Override
			protected List<Row> doInBackground() {
				version = installer.olderVersion(program);
				missing = version == null && installer.isJavaPartMissing(program); // an older one is updated, with its Java part
				stays = version == null || isWhereUvInstalls(program) ? null : program.getAbsoluteFile().getParentFile();
				return read();
			}

			@Override
			protected void done() {
				if (turn != reading) {
					return; // read again since
				}
				status.setText(checkedAgain && missing ? words.getString("javaPartTitle") : said);
				said = " ";
				checkedAgain = false;
				try {
					rows = get();
					if (program != null) {
						javaPartMissing = missing;
					}
					if (asked) {
						older = version;
						staysIn = stays;
					}
					if (!signature().equals(shown)) {
						build();
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (ExecutionException e) {
					e.getCause().printStackTrace();
					status.setText(words.getString("runUnreadable"));
				}
			}
		}.execute();
	}

	/** @return false only when uv says that it puts programs somewhere else */
	private boolean isWhereUvInstalls(File program) {
		File place = installer.whereUvInstalls();
		try {
			return place == null || place.getCanonicalFile().equals(program.getAbsoluteFile().getParentFile().getCanonicalFile());
		} catch (IOException e) {
			return true;
		}
	}

	private Timer runs() {
		return runs;
	}

	private List<Row> read() {
		List<Row> all = new ArrayList<Row>();
		long now = System.currentTimeMillis();
		for (RunFolders.Run run : folders.list()) {
			Row row = new Row();
			row.run = run;
			boolean going = run.isGoing();
			row.live = LearnRun.going(run.getDir()); // a run of the 0.2.0 dialog has none: it is followed there
			row.model = going ? row.live == null ? null : row.live.getModel() : run.getProblem() == null ? run.toModel() : null;
			row.from = say.learnedFrom(run, going ? null : row.model); // the Swing thread changes the model of a run that is going
			row.result = going ? words.getString("resultRunning") : row.model == null ? words.getString(run.getProblem()) : say.result(row.model);
			row.when = say.when(run.getStarted(), now);
			all.add(row);
		}
		return all;
	}

	private String signature() {
		StringBuilder s = new StringBuilder().append(isMissing()).append(refused).append(installing != null)
				.append(onlyJavaPart()).append(isOlder() ? older + staysIn + isUpdateShown() + (isUpdateShown() && PipelineRun.isAnyGoing()) : "")
				.append(failed == null ? "" : failed.getReason() + failed.getMessage());
		if (isCardShown() && installer.getFile() != null) {
			s.append(installer.findUv() == null);
		}
		for (Row row : rows) {
			s.append('\n').append(row.run.getDir()).append('|').append(row.from).append('|').append(row.result).append('|').append(row.when);
		}
		return s.toString();
	}

	/** While it is being installed the program may already be found, but it isn't ready. */
	private boolean isMissing() {
		return installing != null || locator.locate() == null || javaPartMissing;
	}

	/** Whether the card is about the Java part alone. */
	private boolean onlyJavaPart() {
		return installing != null ? onlyJavaPart : locator.locate() != null && javaPartMissing;
	}

	/** Whether the program is there and older than this window's; it can be used, but not for everything. */
	private boolean isOlder() {
		return older != null && (installing != null || locator.locate() != null);
	}

	/** Whether the card offers the update; else one line says which version is used. */
	private boolean isUpdateShown() {
		return isOlder() && (installing != null || updateOpened || failed != null || !locator.wentOn(older, installer.getFile().getVersion()));
	}

	private boolean isCardShown() {
		return isMissing() || isUpdateShown();
	}

	private void build() {
		shown = signature();
		String focused = Ui.focusedIn(content);
		boolean missing = isMissing();
		content.removeAll();
		JLabel title = Ui.text(words.getString("startTitle"), Font.BOLD, Ui.HEADLINE, Ui.palette().text());
		content.add(isCardShown() ? Ui.column(title, Ui.gap(12), wide(missingCard())) : isOlder() ? Ui.column(title, Ui.gap(8), olderLine()) : title,
				BorderLayout.NORTH);
		JPanel rest = Ui.panel(new BorderLayout(0, 14));
		JPanel cards = Ui.panel(new BorderLayout(14, 0));
		cards.add(ownCard(missing));
		JPanel check = checkCard(missing);
		check.setPreferredSize(new Dimension(390, check.getPreferredSize().height));
		cards.add(check, BorderLayout.EAST);
		rest.add(cards, BorderLayout.NORTH);
		if (!rows.isEmpty()) {
			rest.add(recent());
		}
		JPanel top = Ui.panel(new BorderLayout());
		top.add(rest, BorderLayout.NORTH);
		content.add(top);
		content.revalidate();
		content.repaint();
		if (focused != null) {
			focus(focused);
		}
	}

	/**
	 * The install ended: the keyboard goes to <i>Try again</i>, or to <i>Choose a folder of tables</i>, unless the user has moved it.
	 *
	 * @return the name of the button that got it, or null
	 */
	String focusAfterInstall() {
		Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		if (owner != null && owner != this) { // install() gave it to the page itself
			return null;
		}
		String button = isCardShown() ? "install" : "chooseTables";
		focus(button);
		return button;
	}

	/** Gives the keyboard to a part of the page, or to the first button that is there and on. */
	void focus(String wanted) {
		for (String name : new String[] { wanted, "chooseTables", "haveProgram", "chooseMTheory" }) {
			Component c = Ui.named(content, name);
			if (c != null && c.isEnabled()) {
				c.requestFocusInWindow();
				return;
			}
		}
	}

	private static JComponent wide(JComponent c) {
		c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
		return c;
	}

	// ---- the two ways

	private JPanel ownCard(boolean missing) {
		boolean tooOld = isOlder() && ProgramInstaller.isOlder(older, OWN_DATA_SINCE);
		boolean off = missing || tooOld;
		JButton folder = off ? Ui.button(words.getString("chooseTables")) : Ui.primary(words.getString("chooseTables"));
		JButton sqlite = Ui.button(words.getString("chooseSqlite"));
		act(folder, "chooseTables", new Runnable() {
			public void run() {
				own(asker.ask(StartPage.this, words.getString("chooseTables"), null, null, (String[]) null));
			}
		});
		act(sqlite, "chooseSqlite", new Runnable() {
			public void run() {
				own(asker.ask(StartPage.this, words.getString("chooseSqlite"), null, words.getString("sqliteFilter"), "db", "sqlite", "sqlite3"));
			}
		});
		JButton example = Ui.link(words.getString("tryExample"));
		act(example, "tryExample", new Runnable() {
			public void run() {
				try {
					own(ExampleTables.copyTo(examples));
				} catch (IOException e) {
					status.setText(MessageFormat.format(words.getString("exampleFailed"), e.getMessage()));
				}
			}
		});
		folder.setEnabled(!off);
		sqlite.setEnabled(!off);
		return Ui.card(false, Ui.text(words.getString("ownTitle"), Font.BOLD, 20f, Ui.palette().text()), Ui.gap(6),
				Ui.wrapped(words.getString("ownText"), 470, Ui.BODY, Ui.palette().text()), Ui.gap(10), new TablesToModel(), Ui.gap(14),
				off ? Ui.column(Ui.row(8, folder, sqlite), Ui.gap(6), Ui.caption(missing ? whenOn() : format("needsVersion", OWN_DATA_SINCE)))
						: Ui.row(8, folder, sqlite, example), Ui.gap(9),
				Ui.wrapped(words.getString("ownNote"), 480, Ui.SMALL, Ui.palette().mutedText()));
	}

	/** When the ways that are off can be used. */
	private String whenOn() {
		return words.getString(isOlder() ? "afterUpdate" : "afterInstall");
	}

	private void own(File tables) {
		if (tables != null) {
			choices.ownData(tables);
		}
	}

	private JPanel checkCard(boolean missing) {
		JButton choose = Ui.button(words.getString("chooseMTheory"));
		act(choose, "chooseMTheory", new Runnable() {
			public void run() {
				File f = asker.ask(StartPage.this, words.getString("chooseMTheory"), host.openMTheory(), words.getString("ubfFilter"), "ubf");
				if (f != null) {
					choices.check(f);
				}
			}
		});
		choose.setEnabled(!missing);
		return Ui.card(false, Ui.text(words.getString("checkTitle"), Font.BOLD, 16f, Ui.palette().text()), Ui.gap(6),
				Ui.wrapped(words.getString("checkText"), 255, Ui.BODY, Ui.palette().text()), Ui.gap(14),
				missing ? Ui.row(8, choose, Ui.caption(whenOn())) : Ui.row(8, choose), Ui.gap(9),
				Ui.wrapped(words.getString("checkNote"), 250, Ui.SMALL, Ui.palette().mutedText()));
	}

	// ---- the program is missing, or older than this window's

	/** After <i>Go on with …</i>: which version is used, and the way back to the card. */
	private JPanel olderLine() {
		JLabel using = Ui.body(format("usingOlder", older, installer.getFile().getVersion()));
		using.setName("usingOlder");
		JButton update = Ui.link(words.getString("openUpdate"));
		act(update, "openUpdate", new Runnable() {
			public void run() {
				updateOpened = true;
				build();
				focus("install");
			}
		});
		return Ui.row(4, using, update);
	}

	private String format(String key, Object... with) {
		return MessageFormat.format(words.getString(key), with);
	}

	/** What the card says about the older program and the update. */
	private String updateText(ProgramFile file) {
		StringBuilder s = new StringBuilder(format("updateText", older, file.getVersion()));
		if (ProgramInstaller.isOlder(older, OWN_DATA_SINCE)) {
			s.append(' ').append(format("updateOwnData", older));
		}
		if (staysIn != null) {
			s.append(' ').append(format("updateStays", older, staysIn));
		}
		return s.append(' ').append(words.getString("installPython")).toString();
	}

	/** Whether uv found a program that it didn't install: then the line for the terminal is the next step, not another way to install. */
	private boolean isExisting() {
		return failed != null && failed.getReason() == ProgramInstaller.Reason.EXISTS;
	}

	/** @return the line that does the same in a terminal */
	private String terminalLine(ProgramFile file, boolean javaPart) {
		File home = new File(System.getProperty("user.home")), program = locator.locate(), uv = installer.findUv();
		if (isExisting()) {
			return "pipx uninstall mebn-learning";
		}
		if (javaPart) {
			return (program == null ? "mebn-learning" : locator.inTerminal(program, home)) + " setup-java";
		}
		String line = words.getString("installLine");
		if (file != null) {
			line = line.replaceFirst("@mebn-learning-v[^#]+#", "@mebn-learning-v" + file.getVersion() + "#");
		}
		return uv == null ? line : locator.inTerminal(uv, home) + line.substring("uv".length());
	}

	private JPanel missingCard() {
		final boolean update = isOlder();
		final String haveText = words.getString(update ? "chooseOther" : "haveProgram");
		JButton have = Ui.button(haveText), copy = Ui.button(words.getString("copy")), again = Ui.button(words.getString("checkAgain"));
		JButton how = Ui.link(words.getString("howToInstall"));
		final ProgramFile file = installer.getFile();
		boolean javaPart = onlyJavaPart();
		final String line = terminalLine(file, javaPart), inTerminal = words.getString(isExisting() ? "nextInTerminal" : "inTerminal");
		JTextField command = new JTextField(line);
		command.setEditable(false);
		command.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
		command.setName("installLine");
		command.getAccessibleContext().setAccessibleName(inTerminal);
		command.setMinimumSize(new Dimension(80, command.getPreferredSize().height));
		command.setMaximumSize(new Dimension(command.getPreferredSize().width + 16, command.getPreferredSize().height));
		command.setCaretPosition(0);
		command.setToolTipText(line);
		command.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Ui.palette().mutedText()), // 3:1 on the card in both themes
				BorderFactory.createEmptyBorder(4, 6, 4, 6)));
		Ui.outlined(command);
		act(have, "haveProgram", new Runnable() {
			public void run() {
				File f = asker.ask(StartPage.this, haveText, null, null);
				if (f == null) {
					return;
				}
				if (locator.refuses(f.getPath())) {
					refused = words.getString(ProgramLocator.isDevicePath(f.getPath()) ? "problemDevicePath" : "problemNotExe");
				} else if (!f.canExecute()) {
					refused = words.getString("notAProgram");
				} else {
					refused = null;
					failed = null;
					updateOpened = false;
					locator.setSetting(f.getPath());
				}
				refresh();
			}
		});
		act(how, "howToInstall", new Runnable() {
			public void run() {
				host.browse(words.getString("tutorialUrl"));
			}
		});
		act(copy, "copyInstallLine", new Runnable() {
			public void run() {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(line), null);
				status.setText(words.getString("copied"));
			}
		});
		act(again, "checkAgain", new Runnable() {
			public void run() {
				refused = null;
				if (isExisting()) {
					failed = null; // the user may have removed it since
				}
				checkedAgain = true;
				refresh();
				said = locator.locate() == null ? words.getString("stillMissing") : " ";
			}
		});
		List<JComponent> parts = new ArrayList<JComponent>();
		Collections.addAll(parts, Ui.text(words.getString(update ? "updateTitle" : javaPart ? "javaPartTitle" : "missingTitle"), Font.BOLD, Ui.SECTION, Ui.palette().text()), Ui.gap(3),
				Ui.wrapped(update ? updateText(file) : javaPart ? words.getString("javaPartText") : file == null ? words.getString("missingText")
						: words.getString("missingInstallText") + ' ' + words.getString("installPython"), 820, Ui.BODY, Ui.palette().text()), Ui.gap(8));
		if (refused != null) {
			JLabel why = Ui.wrapped(refused, 820, Ui.BODY, Ui.palette().warning());
			why.setName("refused");
			Collections.addAll(parts, why, Ui.gap(8));
		}
		have.setEnabled(installing == null);
		again.setEnabled(installing == null);
		Collections.addAll(parts, file == null ? Ui.row(8, have, how) : installRow(file, javaPart, have, how, parts), Ui.gap(9), Ui.row(8, Ui.caption(inTerminal), command, copy, again));
		return Ui.card(true, parts.toArray(new JComponent[0]));
	}

	/** The buttons with <i>Install</i> before them, and what there is to say about it on {@code above}. */
	private JPanel installRow(final ProgramFile file, boolean javaPart, JButton have, JButton how, List<JComponent> above) {
		final ProgramInstaller.Failure failed = this.failed != null && this.failed.isJavaPart() == javaPart ? this.failed : null;
		final boolean update = isOlder();
		JButton install = Ui.primary(failed != null ? words.getString("tryAgain") : update ? format("update", file.getVersion())
				: words.getString(javaPart ? "installJavaPart" : "install"));
		act(install, "install", new Runnable() {
			public void run() {
				install(file);
			}
		});
		if (installing != null) {
			install.setEnabled(false);
			JLabel progress = Ui.body(installing);
			progress.setName("installProgress");
			return Ui.row(8, install, progress);
		}
		if (failed != null) {
			String reason = failed.getReason() == ProgramInstaller.Reason.DOWNLOAD ? words.getString("downloadFailed")
					: failed.getReason() == ProgramInstaller.Reason.WRONG_FILE ? words.getString(javaPart ? "javaPartWrongFile" : "installWrongFile")
					: failed.getReason() == ProgramInstaller.Reason.SAVE ? format("saveFailed", failed.getPlace())
					: failed.getReason() == ProgramInstaller.Reason.EXISTS ? format("programExists", failed.getPlace())
							: format("installFailed", failed.getMessage());
			JLabel why = Ui.wrapped(reason, 820, Ui.BODY, Ui.palette().warning());
			why.setName("installFailed");
			Collections.addAll(above, why, Ui.gap(8));
		}
		List<JComponent> row = new ArrayList<JComponent>();
		row.add(install);
		if (!javaPart && installer.findUv() == null) {
			install.setEnabled(false);
			JButton get = Ui.button(words.getString("getUv"));
			act(get, "getUv", new Runnable() {
				public void run() {
					host.browse(words.getString("uvUrl"));
				}
			});
			JLabel needs = Ui.body(words.getString("needsUv"));
			needs.setName("needsUv");
			Collections.addAll(above, needs, Ui.gap(8));
			row.add(get);
		} else if (update && PipelineRun.isAnyGoing()) {
			install.setEnabled(false);
			row.add(Ui.caption(words.getString("afterRun")));
			runs.start();
		}
		if (failed != null) {
			row.add(detailsButton(failed.getDetails()));
		}
		if (update) {
			JButton goOn = Ui.button(format("goOnWith", older));
			act(goOn, "goOnWith", new Runnable() {
				public void run() {
					locator.goOn(older, file.getVersion());
					updateOpened = false;
					StartPage.this.failed = null;
					refused = null;
					build();
				}
			});
			row.add(goOn);
		}
		if (!javaPart) {
			row.add(have);
		}
		row.add(how);
		return Ui.row(8, row.toArray(new JComponent[0]));
	}

	private JButton detailsButton(final String text) {
		JButton details = Ui.button(words.getString("copyDetails"));
		act(details, "copyDetails", new Runnable() {
			public void run() {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
				status.setText(words.getString("copied"));
			}
		});
		return details;
	}

	private void install(final ProgramFile file) {
		if (isOlder() && PipelineRun.isAnyGoing()) {
			build(); // a run began since the card was built, and it uses the program
			return;
		}
		final File there = onlyJavaPart() ? locator.locate() : null;
		onlyJavaPart = there != null;
		refused = null;
		failed = null;
		installing = there != null ? words.getString("downloadingJavaPart") : MessageFormat.format(words.getString("downloading"), file.getVersion());
		build();
		requestFocusInWindow(); // the button that had it is off now
		new SwingWorker<Void, String>() {
			/** The program, once it is there; its Java part can still fail. */
			private volatile File program = there;

			@Override
			protected Void doInBackground() throws ProgramInstaller.Failure {
				ProgramInstaller.Progress progress = new ProgramInstaller.Progress() {
					public void downloading(int percent) {
						String text = MessageFormat.format(words.getString("downloading"), file.getVersion());
						publish(percent < 0 ? text : text + " " + percent + "%");
					}

					public void installing() {
						publish(MessageFormat.format(words.getString("installing"), file.getVersion()));
					}

					public void downloadingJavaPart() {
						publish(words.getString("downloadingJavaPart"));
					}
				};
				if (program == null) {
					program = installer.install(progress);
				}
				installer.installJavaPart(program, progress);
				return null;
			}

			@Override
			protected void process(List<String> texts) {
				if (installing != null) {
					installing = texts.get(texts.size() - 1);
					Component label = Ui.named(content, "installProgress");
					if (label != null) {
						((JLabel) label).setText(installing);
					}
				}
			}

			@Override
			protected void done() {
				installing = null;
				if (program != null) {
					locator.setSetting(program.getPath()); // its folder may not be on this program's PATH
					older = null;
					updateOpened = false;
				}
				try {
					get();
					javaPartMissing = false;
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (ExecutionException e) {
					Throwable cause = e.getCause();
					failed = cause instanceof ProgramInstaller.Failure ? (ProgramInstaller.Failure) cause
							: new ProgramInstaller.Failure(ProgramInstaller.Reason.OTHER, program != null, String.valueOf(cause), String.valueOf(cause));
					javaPartMissing = program != null;
				}
				refresh();
				focusAfterInstall();
				if (failed == null) {
					said = words.getString("installed");
				}
			}
		}.execute();
	}

	private static void act(JButton b, String name, final Runnable what) {
		b.setName(name);
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
	}

	// ---- the runs

	private JComponent recent() {
		final RunsTable table = new RunsTable();
		table.setName("recent");
		table.getAccessibleContext().setAccessibleName(words.getString("recent"));
		table.setRowHeight(42);
		table.setShowVerticalLines(false);
		table.setShowHorizontalLines(true);
		table.setGridColor(Ui.palette().divider());
		table.setBackground(Ui.palette().nodeFill());
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setSelectionBackground(Ui.palette().selectionFill());
		table.setSelectionForeground(Ui.palette().text());
		table.setDefaultRenderer(Object.class, new RunCell());
		table.getTableHeader().setReorderingAllowed(false);
		table.getTableHeader().setDefaultRenderer(new HeadCell());
		int[] widths = { 210, 290, 370, 150, 90 };
		for (int i = 0; i < widths.length; i++) {
			table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
		}
		table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openRun");
		// Tab leaves the table: its cells can't be edited, and the arrow keys move between the runs
		table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0), "leave");
		table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, KeyEvent.SHIFT_DOWN_MASK), "leaveBack");
		table.getActionMap().put("leave", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				table.transferFocus();
			}
		});
		table.getActionMap().put("leaveBack", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				table.transferFocusBackward();
			}
		});
		table.getActionMap().put("openRun", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				open(table.outlinedRow());
			}
		});
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (table.columnAtPoint(e.getPoint()) == 4 || e.getClickCount() == 2) {
					open(table.rowAtPoint(e.getPoint()));
				}
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				int row = table.rowAtPoint(e.getPoint());
				boolean link = table.columnAtPoint(e.getPoint()) == 4 && row >= 0 && rows.get(row).model != null;
				table.setCursor(link ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
			}
		};
		table.addMouseListener(mouse);
		table.addMouseMotionListener(mouse);
		JPanel box = Ui.panel(new BorderLayout());
		box.add(table.getTableHeader(), BorderLayout.NORTH);
		box.add(table);
		box.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		return box;
	}

	private void open(int row) {
		if (row >= 0 && rows.get(row).model != null) {
			choices.open(rows.get(row).run, rows.get(row).model, rows.get(row).live);
		}
	}

	/** With the keyboard, it has an outline around the selected run, or the first one: the one Enter opens. */
	private final class RunsTable extends JTable {
		private static final long serialVersionUID = 1L;

		RunsTable() {
			super(new RunsModel());
			addFocusListener(Ui.repainter(this));
		}

		int outlinedRow() {
			return Math.max(0, getSelectedRow());
		}

		@Override
		public void valueChanged(ListSelectionEvent e) {
			super.valueChanged(e);
			repaint(); // the outline may leave a row whose selection didn't change
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			if (isFocusOwner() && getRowCount() > 0) {
				Graphics2D g = Ui.smooth(g0);
				g.setColor(Ui.palette().text());
				g.setStroke(new BasicStroke(2f));
				g.draw(new Rectangle2D.Double(1, outlinedRow() * getRowHeight() + 1, getWidth() - 2, getRowHeight() - 3));
				g.dispose();
			}
		}
	}

	private final class RunsModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		public int getRowCount() {
			return rows.size();
		}

		public int getColumnCount() {
			return 5;
		}

		@Override
		public String getColumnName(int column) {
			return column == 4 ? "" : words.getString(new String[] { "recent", "learnedFrom", "result", "when" }[column]);
		}

		public Object getValueAt(int row, int column) {
			Row r = rows.get(row);
			return column == 0 ? r.run.getName() : column == 1 ? r.from : column == 2 ? r.result : column == 3 ? r.when
					: r.model == null ? "" : words.getString("open");
		}
	}

	/** The column names start where the cells' text does. */
	private static final class HeadCell extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
			super.getTableCellRendererComponent(table, value, false, false, row, column);
			setFont(Ui.font(Font.BOLD, Ui.SMALL));
			setForeground(Ui.palette().text());
			setBackground(Ui.palette().tableHeader());
			setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.palette().divider()),
					BorderFactory.createEmptyBorder(6, 10, 6, 6)));
			return this;
		}
	}

	private final class RunCell extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
			super.getTableCellRendererComponent(table, value, selected, focus, row, column);
			Row r = rows.get(row);
			putClientProperty("html.disable", Boolean.TRUE); // a file can be named like a tag
			setFont(Ui.font(Font.PLAIN, Ui.BODY));
			setForeground(column == 4 ? Ui.palette().accent() : column == 2 && r.model == null ? Ui.palette().warning() : Ui.palette().text());
			setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 6));
			setToolTipText(column == 0 ? r.run.getDir().getPath() : column < 3 ? String.valueOf(value) : null);
			return this;
		}
	}

	// ---- the picture

	/** Three tables, and the model they become. */
	private static final class TablesToModel extends JComponent {
		private static final long serialVersionUID = 1L;

		TablesToModel() {
			setPreferredSize(new Dimension(700, 142));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = Ui.smooth(g0);
			CanvasPalette p = Ui.palette();
			g.scale(1.12, 1.12);
			String[] names = { "Region", "Object", "Report" };
			for (int i = 0; i < names.length; i++) {
				double x = 4 + i * 88, y = 14 + (i % 2) * 18;
				g.setColor(p.canvas());
				g.fill(new Rectangle2D.Double(x, y, 74, 74));
				g.setColor(p.tableHeader());
				g.fill(new Rectangle2D.Double(x, y, 74, 20));
				g.setStroke(new BasicStroke(1f));
				g.setColor(p.divider());
				for (int r = 1; r < 4; r++) {
					g.draw(new Line2D.Double(x + 1, y + 20 + r * 13.5, x + 73, y + 20 + r * 13.5));
				}
				g.setColor(p.mutedText());
				g.draw(new Rectangle2D.Double(x, y, 74, 74));
				g.setColor(p.text());
				g.setFont(Ui.font(Font.BOLD, 11.5f));
				g.drawString(names[i], (float) x + 7, (float) y + 14);
			}
			Ui.arrow(g, 282, 59, 338, 59, p.accent(), new BasicStroke(2.4f));
			Ui.arrow(g, 468, 45, 508, 34, p.arc(), new BasicStroke(1.6f));
			Ui.arrow(g, 468, 69, 508, 82, p.arc(), new BasicStroke(1.6f));
			node(g, p, 360, 40, "TerrainType");
			node(g, p, 508, 6, "GISReport");
			node(g, p, 508, 78, "ObjectType");
			g.dispose();
		}

		private static void node(Graphics2D g, CanvasPalette p, double x, double y, String name) {
			RoundRectangle2D card = new RoundRectangle2D.Double(x, y, 108, 34, 14, 14);
			g.setColor(p.nodeFill());
			g.fill(card);
			Shape clip = g.getClip();
			g.clip(card);
			g.setColor(p.badge(NodeStyle.Kind.CHANCE));
			g.fill(new Rectangle2D.Double(x, y, 4, 34));
			g.setClip(clip);
			g.setColor(p.mutedText());
			g.setStroke(new BasicStroke(1f));
			g.draw(card);
			g.setColor(p.text());
			g.setFont(Ui.font(Font.BOLD, 12.5f));
			g.drawString(name, (float) (x + 56 - g.getFontMetrics().stringWidth(name) / 2.0), (float) y + 21.5f);
		}
	}

	/** As wide as the window, and as high as it needs: only a small window scrolls. */
	static final class Sheet extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		Sheet() {
			super(new BorderLayout(0, 14));
			setBackground(Ui.palette().canvas());
			Ui.pad(this, 20, 24, 10, 24);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
			return 16;
		}

		public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		public boolean getScrollableTracksViewportWidth() {
			return getParent() != null && getParent().getWidth() >= getMinimumSize().width;
		}

		public boolean getScrollableTracksViewportHeight() {
			return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
		}
	}
}
