package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.resources.Resources;

/** The MEBN Learning window (#3017): each state of a step, the list of runs, a followed and a cancelled run, and its pages. Headless. */
public class LearningWindowTest {

	private static final LearningPath CHECK = LearningPaths.CHECK;
	private static final boolean WINDOWS = System.getProperty("os.name").startsWith("Windows");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ResourceBundle words = ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH);
	private final List<LearningWindow> windows = new ArrayList<LearningWindow>();
	private Preferences prefs;

	@Before
	public void setUp() {
		prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
	}

	@After
	public void tearDown() throws Exception {
		for (LearningWindow w : windows) {
			if (onSwing(w::getStep) == null) {
				settle(w); // a page that still reads would fail without the settings, and take the next test's page with it
			}
		}
		prefs.removeNode();
	}

	// ---- the state of each step

	/** @return the states of a path's steps, first letters: Locked, Available, Running, Failed, Cancelled, Done */
	private static String states(RunModel m) {
		StringBuilder s = new StringBuilder();
		for (Step step : m.getPath().steps()) {
			s.append(m.stateOf(step).name().charAt(0));
		}
		return s.toString();
	}

	private static ProgressEvent event(String json) {
		ProgressEvent e = ProgressEvent.parse("{\"v\": 1, " + json + "}");
		assertNotNull(json, e);
		return e;
	}

	@Test
	public void aStepOpensWhenTheOnesBeforeItAreDone() {
		RunModel m = new RunModel(LearningPaths.OWN_DATA, "tables");
		assertEquals("ALLLLL", states(m));
		m.finish(m.getPath().steps().get(0));
		assertEquals("DALLLL", states(m));
		m.finish(m.getPath().steps().get(1));
		assertEquals("DDALLL", states(m));
		m.finish(m.getPath().learnStep()); // only the program finishes this one
		assertEquals("DDALLL", states(m));
		m.starting();
		assertEquals("DDRLLL", states(m));
	}

	@Test
	public void aFinishedRunOpensTheResults() {
		RunModel m = new RunModel(CHECK, "Vehicle");
		m.replay(Arrays.asList(event("\"event\": \"step\", \"step\": \"learn\", \"state\": \"done\", \"seconds\": 2"), event("\"event\": \"run\", \"state\": \"done\"")));
		assertEquals("DDAAA", states(m));
		assertEquals("check.compare", m.firstToShow().getId());
		m.finish(m.getPath().steps().get(2));
		assertEquals("DDDAA", states(m));
		m.starting(); // again: the old results are gone
		assertEquals("DRLLL", states(m));
	}

	@Test
	public void aFailedACancelledAndAKilledRunStayOnLearn() {
		ProgressEvent learning = event("\"event\": \"step\", \"step\": \"learn\", \"state\": \"running\"");
		RunModel m = new RunModel(CHECK, "Vehicle");
		m.replay(Arrays.asList(learning, event("\"event\": \"run\", \"state\": \"failed\", \"step\": \"learn\", \"exit\": 4, \"reason\": \"step-failed\"")));
		assertEquals("DFLLL", states(m));
		assertEquals("check.learn", m.firstToShow().getId());
		assertEquals("learn", m.getStoppedIn());
		assertEquals("Stopped at: Learn. See the logs in the run folder.", new RunWords(words, Locale.US).result(m));

		m.replay(Arrays.asList(learning, event("\"event\": \"run\", \"state\": \"cancelled\", \"step\": \"learn\"")));
		assertEquals("DCLLL", states(m));
		assertEquals(StepState.CANCELLED, m.programStep("learn").getState());
		assertEquals("Cancelled", new RunWords(words, Locale.US).result(m));

		m.replay(Arrays.asList(learning)); // no last event: something ended the program
		assertEquals("DFLLL", states(m));
		assertEquals("learn", m.getStoppedIn());
		assertEquals("Stopped at: Learn", new RunWords(words, Locale.US).result(m));
	}

	/** A run that went on in the folder of a cancelled one (#3153): the old end doesn't count, and a kept step is done. */
	@Test
	public void aContinuedRunEndsAsItsLastLineSays() {
		List<ProgressEvent> events = new ArrayList<ProgressEvent>(Arrays.asList(event("\"event\": \"step\", \"step\": \"learn\", \"state\": \"running\""),
				event("\"event\": \"run\", \"state\": \"cancelled\", \"step\": \"learn\""), event("\"event\": \"run\", \"state\": \"continued\""),
				event("\"event\": \"step\", \"step\": \"import\", \"state\": \"kept\""), event("\"event\": \"step\", \"step\": \"learn\", \"state\": \"running\"")));
		RunModel m = new RunModel(CHECK, "Vehicle");
		m.replay(events);
		assertEquals("killed", "DFLLL", states(m));
		assertEquals(StepState.DONE, m.programStep("import").getState());
		events.add(event("\"event\": \"run\", \"state\": \"done\""));
		m.replay(events);
		assertEquals("DDAAA", states(m));
	}

	@Test
	public void onlyEventsOfVersionOneAreEvents() {
		for (String line : new String[] { "", "Learning...", "{\"v\": 2, \"event\": \"run\", \"state\": \"done\"}", "{\"v\": 1, \"event\": \"step\", \"state\": \"done\"}",
				"{\"v\": 1, \"event\": \"other\", \"state\": \"done\"}", "{broken}", "[1]" }) {
			assertNull(line, ProgressEvent.parse(line));
		}
	}

	/** Every step, state and reason has its words in both languages; a missing one would throw when the window is painted. */
	@Test
	public void everyStepAndStateHasItsWords() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			ResourceBundle b = ResourceBundle.getBundle(Resources.class.getName(), locale);
			for (LearningPath path : new LearningPath[] { LearningPaths.OWN_DATA, CHECK }) {
				assertFalse(b.getString(path.getId() + "Header").isEmpty());
				for (Step step : path.steps()) {
					assertFalse(b.getString(step.titleKey()).isEmpty());
					assertFalse(b.getString(step.lineKey()).isEmpty());
				}
				for (LearningPath.Phase phase : path.phases()) {
					assertFalse(b.getString(phase.titleKey()).isEmpty());
					assertFalse(b.getString(phase.doingKey()).isEmpty());
				}
				for (String step : path.programSteps()) {
					assertFalse(b.getString("program." + step).isEmpty());
				}
			}
			for (StepState state : StepState.values()) {
				assertFalse(b.getString("state." + state.name().toLowerCase(Locale.ROOT)).isEmpty());
				if (state != StepState.AVAILABLE) {
					assertFalse(b.getString("programState." + state.name().toLowerCase(Locale.ROOT)).isEmpty());
				}
			}
			for (String reason : new String[] { "java-not-found", "java-side-missing", "bad-input", "not-ready", "date-to-pick", "over-limit", "cannot-continue", "cannot-write", "step-failed", "unexpected-error",
					RunModel.OTHER_VERSION, RunModel.CANNOT_START, RunModel.FILES_MISSING, RunModel.TOO_OLD }) {
				for (String key : new String[] { "reason." + reason, "why." + reason, "why." + reason + ".text" }) {
					assertFalse(b.getString(key).isEmpty());
				}
			}
		}
		java.util.Set<String> en = new java.util.TreeSet<String>(ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH).keySet());
		assertEquals(en, new java.util.TreeSet<String>(new unbbayes.learning.mebn.gui.resources.Resources_pt().keySet()));
	}

	// ---- the list of runs

	@Test
	public void theListKeepsTheNewestRunsAndSaysWhatEachWas() throws Exception {
		File file = new File(tmp.getRoot(), "home/runs.jsonl"); // its folder doesn't exist yet
		RunFolders folders = new RunFolders(file);
		assertTrue(folders.list().isEmpty());
		File done = request("done").getOutDir(), old = tmp.newFolder("of-0.2.0"), empty = tmp.newFolder("empty"), gone = new File(tmp.getRoot(), "gone"),
				damaged = tmp.newFolder("damaged");
		assertEquals(PipelineRun.Status.DONE, follow(request("done"), "events").outcome.getStatus());
		for (File f : new RunFolder(old).missing()) {
			f.getParentFile().mkdirs();
			assertTrue(f.createNewFile());
		}
		Files.write(new File(damaged, "events.jsonl").toPath(), "{\"v\": 1, \"event\": \"run\", \"state\": \"done\"}\n".getBytes(StandardCharsets.UTF_8));
		Files.write(new File(damaged, "run.json").toPath(), "{\"seed\":".getBytes(StandardCharsets.UTF_8));
		for (File dir : new File[] { done, old, empty, gone, damaged, old }) { // old twice: listed once, at the top
			folders.add(CHECK, dir, dir.getName(), null);
		}
		Files.write(file.toPath(), "damaged line\n".getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.APPEND);

		List<String> seen = new ArrayList<String>();
		RunWords say = new RunWords(words, Locale.US);
		for (RunFolders.Run run : folders.list()) {
			RunModel m = run.getProblem() == null ? run.toModel() : null;
			seen.add(run.getName() + " | " + say.learnedFrom(run, m) + " | " + (m == null ? run.getProblem() : say.result(m)));
		}
		assertEquals(Arrays.asList("of-0.2.0 | Check | Finished", "damaged | Check | runUnreadable", "gone | Check | runGone", "empty | Check | runNoRecord",
				"done | Check: 60 rows of Object, seed 7 | 4 of 6 arcs recovered"), seen);

		for (int i = 0; i < RunFolders.KEPT + 3; i++) {
			folders.add(CHECK, new File(tmp.getRoot(), "run" + i), "run" + i, null);
		}
		assertEquals(RunFolders.KEPT, folders.list().size());
		assertEquals("run" + (RunFolders.KEPT + 2), folders.list().get(0).getName());
	}

	// ---- a run

	/** Follows a run; everything must arrive on the Swing thread. */
	private static final class Follower implements ProgressListener {
		final List<String> steps = Collections.synchronizedList(new ArrayList<String>());
		final List<String> lines = Collections.synchronizedList(new ArrayList<String>());
		final CountDownLatch ready = new CountDownLatch(1), end = new CountDownLatch(1);
		volatile boolean onSwing = true;
		volatile PipelineRun.Outcome outcome;

		public void step(String name, String state, double seconds, JSONObject detail) {
			onSwing &= SwingUtilities.isEventDispatchThread();
			steps.add(name + " " + state);
		}

		public void line(String text) {
			onSwing &= SwingUtilities.isEventDispatchThread();
			lines.add(text);
			if (text.equals("ready")) {
				ready.countDown();
			}
		}

		public void finished(PipelineRun.Outcome how) {
			onSwing &= SwingUtilities.isEventDispatchThread();
			outcome = how;
			end.countDown();
		}
	}

	private Follower follow(E2eRequest request, String mode) throws Exception {
		Follower f = new Follower();
		PipelineRun.withProgress(request, LearnMTheoryTest.fake(mode)).start(f);
		assertTrue("the run ended: " + f.lines, f.end.await(60, TimeUnit.SECONDS));
		assertTrue(f.onSwing);
		return f;
	}

	private Follower cancel(E2eRequest request, String mode) throws Exception {
		Follower f = new Follower();
		PipelineRun run = PipelineRun.withProgress(request, LearnMTheoryTest.fake(mode));
		run.start(f);
		assertTrue("the fake started: " + f.lines, f.ready.await(45, TimeUnit.SECONDS));
		run.cancel();
		assertTrue("the run ended", f.end.await(30, TimeUnit.SECONDS));
		return f;
	}

	private E2eRequest request(String name) throws IOException {
		File ubf = new File(tmp.getRoot(), "Vehicle.ubf"), population = new File(tmp.getRoot(), "population.json");
		ubf.createNewFile();
		population.createNewFile();
		List<String> problems = new ArrayList<String>();
		E2eRequest r = E2eRequest.fromForm(ubf.getPath(), population.getPath(), "7", new File(tmp.getRoot(), name).getPath(), problems);
		assertTrue(problems.toString(), problems.isEmpty());
		return r;
	}

	@Test
	public void aRunTellsItsStepsOnTheSwingThread() throws Exception {
		Follower f = follow(request("a"), "events");
		assertEquals(Arrays.asList("import running", "import done", "learn running", "learn done", "compare done"), f.steps);
		assertEquals(PipelineRun.Status.DONE, f.outcome.getStatus());
		assertTrue("the program's other lines go to Details: " + f.lines, f.lines.toString().contains("--progress json"));
		assertEquals(PipelineRun.Status.FAILED, follow(request("b"), "fail").outcome.getStatus());
	}

	/** Both ways to end leave a folder that says cancelled: the program's own last event, or the window's when it left none. */
	@Test
	public void aCancelledRunSaysSoInItsFolder() throws Exception {
		Assume.assumeFalse("Windows can't ask a program to end", WINDOWS);
		for (String mode : new String[] { "hang", "polite" }) {
			E2eRequest request = request(mode);
			Follower f = cancel(request, mode);
			assertEquals(mode, PipelineRun.Status.CANCELLED, f.outcome.getStatus());
			assertEquals(mode, "learn", f.outcome.getStoppedIn());
			String events = new String(Files.readAllBytes(new RunFolder(request.getOutDir()).events().toPath()), StandardCharsets.UTF_8);
			assertEquals(mode + ": one last event\n" + events, 2, events.split("\"cancelled\"", -1).length);
			RunFolders folders = new RunFolders(new File(tmp.getRoot(), mode + ".jsonl"));
			folders.add(CHECK, request.getOutDir(), "x", null);
			assertEquals(mode, "DCLLL", states(folders.list().get(0).toModel()));
		}
	}

	// ---- the window

	private static final class FakeHost implements WindowHost {
		final List<String> calls = new ArrayList<String>();

		public File openMTheory() {
			return new File("Open.ubf");
		}

		public void checkLearner(File mtheory) {
			calls.add("check " + mtheory.getName());
		}

		public void showCheck(RunFolder folder, String name) {
			calls.add("show " + folder.getDir().getName() + " as " + name);
		}

		public void openLearned(File ubf, String name) {
			calls.add("open " + ubf.getName() + " as " + name);
		}

		public void browse(String url) {
			calls.add("browse " + url);
		}

		public void openFolder(File dir) {
			calls.add("folder " + dir.getName());
		}
	}

	private static <T> T onSwing(Callable<T> what) throws Exception {
		FutureTask<T> task = new FutureTask<T>(what);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	private ProgramLocator locator(boolean found) throws IOException {
		File dir = new File(tmp.getRoot(), "bin");
		dir.mkdirs();
		if (found) {
			File program = new File(dir, WINDOWS ? "mebn-learning.exe" : "mebn-learning");
			program.createNewFile();
			assertTrue(program.setExecutable(true));
		}
		return new ProgramLocator(prefs, dir.getPath(), WINDOWS);
	}

	private static StartPage start(LearningWindow w) {
		return (StartPage) w.getComponent(0);
	}

	private static Component named(LearningWindow w, String name) {
		return Ui.named(w, name);
	}

	private static void click(LearningWindow w, String name) {
		((AbstractButton) named(w, name)).doClick(0);
	}

	/** Waits until the start page has read the runs. */
	private void settle(final LearningWindow w) throws Exception {
		long deadline = System.currentTimeMillis() + 20000;
		while (!onSwing(new Callable<Boolean>() {
			public Boolean call() {
				return !words.getString("readingRuns").equals(((javax.swing.JLabel) named(w, "startStatus")).getText());
			}
		})) {
			assertTrue("the runs were read", System.currentTimeMillis() < deadline);
			Thread.sleep(20);
		}
	}

	private LearningWindow window(final FakeHost host, final boolean found, final RunFolders folders) throws Exception {
		return window(host, found, folders, new ProgramInstaller());
	}

	private LearningWindow window(final FakeHost host, final boolean found, final RunFolders folders, final ProgramInstaller installer) throws Exception {
		final ProgramLocator locator = locator(found);
		LearningWindow w = onSwing(new Callable<LearningWindow>() {
			public LearningWindow call() {
				return new LearningWindow(words, host, locator, folders, installer);
			}
		});
		windows.add(w);
		settle(w);
		return w;
	}

	@Test
	public void withoutTheProgramTheStartPageSaysSoAndTakesOne() throws Exception {
		final FakeHost host = new FakeHost();
		final LearningWindow w = window(host, false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")));
		final File notAProgram = tmp.newFile("notes.txt");
		final File program = tmp.newFile(WINDOWS ? "mine.exe" : "mine");
		assertTrue(program.setExecutable(true));
		onSwing(new Callable<Void>() {
			public Void call() {
				for (String b : new String[] { "chooseTables", "chooseSqlite", "chooseMTheory" }) {
					assertFalse(b, named(w, b).isEnabled());
				}
				assertNotNull(named(w, "installLine"));
				assertNull("no runs, no list", named(w, "recent"));
				click(w, "howToInstall");
				assertEquals(1, host.calls.size());
				answer(w, notAProgram);
				click(w, "haveProgram");
				assertNotNull("says why it doesn't take the file", named(w, "refused"));
				assertFalse(named(w, "chooseTables").isEnabled());
				answer(w, program);
				click(w, "haveProgram");
				assertNull(named(w, "installLine"));
				assertTrue(named(w, "chooseTables").isEnabled());
				return null;
			}
		});
	}

	private static FakeHost hostOf(LearningWindow w) throws Exception {
		java.lang.reflect.Field f = LearningWindow.class.getDeclaredField("host");
		f.setAccessible(true);
		return (FakeHost) f.get(w);
	}

	private static void answer(LearningWindow w, final File file) {
		start(w).asker = new StartPage.Asker() {
			public File ask(Component over, String title, File proposed, String filter, String... extensions) {
				return file;
			}
		};
	}

	/** The next tables that the user chooses are ones without a problem, about which {@link FakeMebnLearning} knows. */
	private void plainTables(LearningWindow w) {
		w.fake = LearnMTheoryTest.fake("tables");
		w.places = new File(tmp.getRoot(), "places");
		answer(w, new File(tmp.getRoot(), "plain"));
	}

	private static void untilRead(final LearningWindow w) throws Exception {
		until(w, new Callable<Boolean>() {
			public Boolean call() {
				return named(w, "main").isEnabled();
			}
		});
	}

	@Test
	public void theTwoWaysAndARunOpenTheirSteps() throws Exception {
		RunFolders folders = new RunFolders(new File(tmp.getRoot(), "runs.jsonl"));
		follow(request("done"), "events");
		folders.add(CHECK, new File(tmp.getRoot(), "gone"), "Gone", null);
		folders.add(CHECK, new File(tmp.getRoot(), "done"), "Vehicle", null);
		final FakeHost host = new FakeHost();
		final LearningWindow w = window(host, true, folders);
		final Component button = named(w, "chooseTables");
		onSwing(new Callable<Void>() {
			public Void call() {
				w.refresh(); // as when a click activates the window
				return null;
			}
		});
		settle(w);
		assertTrue("the button under the click stays", button == named(w, "chooseTables"));
		onSwing(new Callable<Void>() {
			public Void call() {
				answer(w, new File("Open.ubf"));
				click(w, "chooseMTheory");
				assertEquals("check.setup", w.getStep().getId());
				assertEquals("MEBN Learning: Open", w.getTitle());
				assertEquals("the window has its own page for it", "[]", host.calls.toString());
				click(w, "startPage");

				plainTables(w);
				click(w, "chooseTables");
				assertEquals("own.data", w.getStep().getId());
				assertEquals("MEBN Learning: plain", w.getTitle());
				assertEquals("the list of steps has its width", StepRail.RAIL_WIDTH - 1, named(w, "step.own.data").getPreferredSize().width);
				assertFalse("a locked step can't be opened", named(w, "step.own.learn").isEnabled());
				key(w, "step3");
				assertEquals("own.data", w.getStep().getId());
				key(w, "mainButton");
				assertEquals("the tables are still being read", "own.data", w.getStep().getId());
				return null;
			}
		});
		untilRead(w);
		onSwing(new Callable<Void>() {
			public Void call() {
				key(w, "mainButton");
				assertEquals("own.columns", w.getStep().getId());
				assertEquals("Step 1, Data, done", named(w, "step.own.data").getAccessibleContext().getAccessibleName());
				key(w, "step1");
				assertEquals("own.data", w.getStep().getId());
				click(w, "startPage");
				assertNull(w.getStep());
				return null;
			}
		});
		settle(w);
		onSwing(new Callable<Void>() {
			public Void call() {
				JTable runs = (JTable) named(w, "recent");
				assertEquals(2, runs.getRowCount());
				assertEquals("The run folder is no longer there", runs.getValueAt(1, 2));
				runs.setRowSelectionInterval(1, 1);
				open(runs);
				assertNull("a run that is gone can't be opened", w.getStep());
				runs.setRowSelectionInterval(0, 0);
				open(runs);
				assertEquals("check.compare", w.getStep().getId());
				click(w, "openBoth");
				assertEquals("[show done as Vehicle]", host.calls.toString());
				click(w, "step.check.learn");
				click(w, "detailsToggle");
				assertTrue(((javax.swing.JTextArea) named(w, "details")).getText().contains("Read the tables: done"));
				return null;
			}
		});
	}

	/** Runs with the keyboard on this component, as far as painting asks: headless, nothing gets the real focus. */
	private static BufferedImage paint(LearningWindow w, final Component focused) {
		KeyboardFocusManager old = KeyboardFocusManager.getCurrentKeyboardFocusManager();
		KeyboardFocusManager.setCurrentKeyboardFocusManager(new DefaultKeyboardFocusManager() {
			@Override
			public Component getFocusOwner() {
				return focused;
			}
		});
		try {
			w.setSize(1200, 1000);
			layOut(w);
			BufferedImage image = new BufferedImage(w.getWidth(), w.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			w.paint(g);
			g.dispose();
			return image;
		} finally {
			KeyboardFocusManager.setCurrentKeyboardFocusManager(old);
		}
	}

	private static void layOut(Container c) {
		c.doLayout();
		for (Component child : c.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	/** The focus is an outline in the text colour, {@code out} px outside the part (inside when negative). */
	private static void assertOutlined(LearningWindow w, String name, int out, int row) {
		Component c = named(w, name);
		BufferedImage with = paint(w, c), without = paint(w, null);
		Rectangle r = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), w);
		int height = c instanceof JTable ? ((JTable) c).getRowHeight() : r.height;
		int x = r.x + r.width / 2, y = r.y + row * height - out;
		int text = Ui.palette().text().getRGB();
		assertEquals(name + " with the focus", Integer.toHexString(text), Integer.toHexString(with.getRGB(x, y)));
		assertFalse(name + " without it", text == without.getRGB(x, y));
	}

	@Test
	public void whatHasTheKeyboardHasAnOutline() throws Exception {
		RunFolders folders = new RunFolders(new File(tmp.getRoot(), "runs.jsonl"));
		folders.add(CHECK, new File(tmp.getRoot(), "gone"), "Gone", null);
		folders.add(CHECK, new File(tmp.getRoot(), "gone2"), "Gone too", null);
		final LearningWindow w = window(new FakeHost(), false, folders);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertOutlined(w, "howToInstall", 4, 0);
				assertOutlined(w, "installLine", 4, 0);
				assertOutlined(w, "recent", -1, 0);
				((JTable) named(w, "recent")).setRowSelectionInterval(1, 1);
				assertOutlined(w, "recent", -1, 1);
				click(w, "checkAgain");
				return null;
			}
		});
		settle(w);
		assertEquals(words.getString("stillMissing"), ((javax.swing.JLabel) named(w, "startStatus")).getText());
		final LearningWindow found = window(new FakeHost(), true, folders);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertOutlined(found, "chooseTables", 4, 0);
				plainTables(found);
				click(found, "chooseTables");
				return null;
			}
		});
		untilRead(found);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertOutlined(found, "main", 4, 0);
				return null;
			}
		});
	}

	@Test
	public void aNewThemeReachesTheOpenPageAndTheOneBehindIt() throws Exception {
		RunFolders folders = new RunFolders(new File(tmp.getRoot(), "runs.jsonl"));
		folders.add(CHECK, new File(tmp.getRoot(), "gone"), "Gone", null);
		final LearningWindow w = window(new FakeHost(), true, folders);
		final Object before = UIManager.get("Panel.background");
		onSwing(new Callable<Void>() {
			public Void call() {
				try {
					theme(w, Color.WHITE);
					theme(w, new Color(0x1E1E1E));
					assertTrue(Ui.palette().isDarkPalette());
					assertEquals("the start page", Ui.palette().nodeFill(), ((JTable) named(w, "recent")).getBackground());
					assertEquals("no frame around it", 0, ((javax.swing.JScrollPane) start(w).getComponent(0)).getInsets().top);
					plainTables(w);
					click(w, "chooseTables");
				} finally {
					UIManager.put("Panel.background", before);
				}
				return null;
			}
		});
		untilRead(w);
		onSwing(new Callable<Void>() {
			public Void call() {
				try {
					theme(w, new Color(0x1E1E1E));
					key(w, "mainButton");
					theme(w, Color.WHITE);
					assertEquals("own.columns", w.getStep().getId());
					Component rail = named(w, "step.own.data").getParent();
					assertEquals("the steps", Ui.palette().nodeFill(), rail.getBackground());
					assertEquals("once", 1, count(w, "step.own.data"));
					click(w, "startPage");
					assertEquals("the page that wasn't open", Ui.palette().nodeFill(), ((JTable) named(w, "recent")).getBackground());
					assertEquals(Ui.palette().canvas(), start(w).getBackground());
				} finally {
					UIManager.put("Panel.background", before);
				}
				return null;
			}
		});
	}

	private static void theme(LearningWindow w, Color background) {
		UIManager.put("Panel.background", background);
		SwingUtilities.updateComponentTreeUI(w); // as Theme.apply() does with each window
	}

	private static int count(Container root, String name) {
		int n = 0;
		for (Component c : root.getComponents()) {
			n += (name.equals(c.getName()) ? 1 : 0) + (c instanceof Container ? count((Container) c, name) : 0);
		}
		return n;
	}

	private static void open(JTable runs) {
		runs.getActionMap().get("openRun").actionPerformed(new ActionEvent(runs, 0, ""));
	}

	private static void key(LearningWindow w, String action) {
		w.getActionMap().get(action).actionPerformed(new ActionEvent(w, 0, ""));
	}

	// ---- installing the program

	private static final String WHEEL = "mebn_learning-0.3.0-py3-none-any.whl";

	private static final String JAR_SHA256 = new String(new char[64]).replace('\0', 'b');

	/** A release with one file in it: the program, if {@code published}, or something else in its place. */
	private ProgramFile release(boolean published) throws Exception {
		File there = new File(tmp.newFolder(), WHEEL);
		Files.write(there.toPath(), (published ? "wheel" : "whee1").getBytes(StandardCharsets.UTF_8));
		return new ProgramFile("0.3.0", there.toURI().toString(), "ba59926159d2aa256eb8739b8da7e2b574b960e1202c6d624cbe981cef996c91", JAR_SHA256);
	}

	private File uvLog() {
		return new File(tmp.getRoot(), "uv.log");
	}

	/** A uv that writes down what it is asked. {@code install} is what it does to install. */
	private File uv(String install) throws IOException {
		File dir = tmp.newFolder(), uv = new File(dir, "uv");
		String log = "'" + uvLog().getPath() + "'";
		Files.write(uv.toPath(), ("#!/bin/sh\necho \"$@\" >> " + log + "\nif [ \"$2\" = dir ]; then echo '" + dir + "'; exit 0; fi\n"
				+ "cat \"$3\" >> " + log + "\n" + install + "\n").getBytes(StandardCharsets.UTF_8));
		assertTrue(uv.setExecutable(true));
		program(dir, "program", FETCHES);
		return dir;
	}

	/** The program it installs is the script beside it, {@link #program}. */
	private static final String INSTALLS = "echo 'Resolved 3 packages'; cd \"$(dirname \"$0\")\"; cp program mebn-learning";

	/**
	 * A mebn-learning that only knows setup-java: whether its Java part is there is a file, {@code java-part}, and {@code fetch} is what it does to
	 * get it. It writes down what it is asked.
	 */
	private void program(File bin, String name, String fetch) throws IOException {
		program(bin, name, "0.3.0", fetch);
	}

	private void program(File bin, String name, String version, String fetch) throws IOException {
		File program = new File(bin, name);
		Files.write(program.toPath(), ("#!/bin/sh\n[ \"$1\" = --version ] && { echo 'mebn-learning " + version + "'; exit 0; }\ncd \"$(dirname \"$0\")\"\necho \"$0 $@\" >> '" + uvLog().getPath() + "'\nif [ \"$2\" = --check ]; then "
				+ "[ -f java-part ] && { echo ready: x; exit 0; }; echo missing: /cache/mebn-learning-bridge-0.3.0.jar; exit 1; fi\n" + fetch + "\n").getBytes(StandardCharsets.UTF_8));
		assertTrue(program.setExecutable(true));
	}

	private static final String FETCHES = "touch java-part; echo bridge jar ready: x";

	private LearningWindow missing(ProgramFile file, File uvDir) throws Exception {
		return window(new FakeHost(), false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")),
				new ProgramInstaller(file, java.util.Collections.singletonList(uvDir), WINDOWS));
	}

	/** Clicks Install, or Try again, and waits until it ends. */
	private void install(final LearningWindow w) throws Exception {
		assertFalse("nothing starts before the click", uvLog().exists() && uvLog().length() > 0);
		onSwing(new Callable<Void>() {
			public Void call() {
				click(w, "install");
				assertFalse(named(w, "install").isEnabled());
				assertNotNull("the card says how far it is", named(w, "installProgress"));
				return null;
			}
		});
		long deadline = System.currentTimeMillis() + 20000;
		while (onSwing(new Callable<Boolean>() {
			public Boolean call() {
				return named(w, "installProgress") != null;
			}
		})) {
			assertTrue("the install ended", System.currentTimeMillis() < deadline);
			Thread.sleep(20);
		}
		settle(w);
	}

	private String log() throws IOException {
		return uvLog().exists() ? new String(Files.readAllBytes(uvLog().toPath()), StandardCharsets.UTF_8) : "";
	}

	private static String textOf(final LearningWindow w, final String name) throws Exception {
		return onSwing(new Callable<String>() {
			public String call() {
				Component c = named(w, name);
				return c == null ? null : c instanceof AbstractButton ? ((AbstractButton) c).getText() : ((javax.swing.JLabel) c).getText();
			}
		});
	}

	@Test
	public void installTakesTheFileOfTheReleaseAndTheButtonsWork() throws Exception {
		Assume.assumeFalse("the fake uv is a shell script", WINDOWS);
		File bin = uv(INSTALLS);
		ProgramFile file = release(true);
		final LearningWindow w = missing(file, bin);
		String line = onSwing(new Callable<String>() {
			public String call() {
				return ((javax.swing.JTextField) named(w, "installLine")).getText();
			}
		});
		assertTrue(line, line.endsWith(" tool install " + file.getUrl())); // the same file as Install's
		install(w);
		String[] asked = log().split("\n");
		assertEquals("the program just installed, by its full path", new File(bin, "mebn-learning") + " setup-java --version 0.3.0 --sha256 " + JAR_SHA256, asked[2]);
		assertTrue(log(), asked[0].matches("tool install /.*/" + WHEEL)); // a file, never the name mebn-learning
		assertEquals(log(), "wheeltool dir --bin", asked[1]);
		assertFalse("the download is gone", new File(asked[0].substring("tool install ".length())).exists());
		assertNull("the card went away", named(w, "installLine"));
		assertTrue(named(w, "chooseTables").isEnabled() && named(w, "chooseMTheory").isEnabled());
		assertEquals(words.getString("installed"), textOf(w, "startStatus"));
		assertEquals("chooseTables", onSwing(start(w)::focusAfterInstall));
		assertEquals("found although it isn't on the PATH", new File(bin, "mebn-learning"), locator(false).locate());
	}

	@Test
	public void aFileThatIsNotThePublishedOneInstallsNothing() throws Exception {
		Assume.assumeFalse("the fake uv is a shell script", WINDOWS);
		LearningWindow w = missing(release(false), uv(INSTALLS));
		install(w);
		assertEquals("uv was never started", "", log());
		assertNull(locator(false).locate());
		assertTrue(textOf(w, "installFailed").contains(words.getString("installWrongFile")));
		assertEquals(words.getString("tryAgain"), textOf(w, "install"));
		assertFalse(named(w, "chooseTables").isEnabled());
		install(w); // the same again
		assertEquals("", log());
	}

	@Test
	public void aFailedInstallSaysWhyAndCanBeTriedAgain() throws Exception {
		Assume.assumeFalse("the fake uv is a shell script", WINDOWS);
		File bin = uv("[ -f \"$0.second\" ] || { touch \"$0.second\"; echo 'Resolving'; echo 'error: no <network>' >&2; echo >&2; exit 2; }\n" + INSTALLS);
		ProgramInstaller installer = new ProgramInstaller(release(true), java.util.Collections.singletonList(bin), WINDOWS);
		LearningWindow w = window(new FakeHost(), false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")), installer);
		install(w);
		assertTrue(textOf(w, "installFailed"), textOf(w, "installFailed").contains("error: no &lt;network&gt;"));
		assertNotNull(named(w, "copyDetails"));
		assertEquals("install", onSwing(start(w)::focusAfterInstall));
		assertTrue(uvLog().delete());
		install(w);
		assertNull(named(w, "installLine"));
		// what Copy the details has
		assertTrue(new File(bin, "uv.second").delete());
		try {
			installer.install(new ProgramInstaller.Progress() {
				public void downloading(int percent) {
				}

				public void installing() {
				}

				public void downloadingJavaPart() {
				}
			});
			org.junit.Assert.fail("installed");
		} catch (ProgramInstaller.Failure e) {
			assertEquals("error: no <network>", e.getMessage());
			assertEquals(ProgramInstaller.Reason.OTHER, e.getReason());
			assertFalse(e.isJavaPart());
			assertTrue(e.getDetails(), e.getDetails().contains("SHA-256: ") && e.getDetails().contains("Resolving\n") && e.getDetails().contains(WHEEL));
		}
	}

	@Test
	public void aFileThatCannotBeFetchedSaysSo() throws Exception {
		Assume.assumeFalse("the fake uv is a shell script", WINDOWS);
		LearningWindow w = missing(new ProgramFile("0.3.0", new File(tmp.getRoot(), "gone/" + WHEEL).toURI().toString(), "", ""), uv(INSTALLS));
		install(w);
		assertTrue(textOf(w, "installFailed"), textOf(w, "installFailed").contains(words.getString("downloadFailed")));
		assertEquals("", log());
	}

	/** The program is there and its Java part fails: the card says so, and Try again fetches only that (#3017). */
	@Test
	public void aFailedJavaPartIsTriedAgainAlone() throws Exception {
		Assume.assumeFalse("the fake uv is a shell script", WINDOWS);
		int code = 0;
		for (String said : new String[] { "javaPartWrongFile", "downloadFailed" }) {
			File bin = uv(INSTALLS);
			program(bin, "program", "echo 'mebn-learning: error: x' >&2; exit " + (3 + code++)); // bridge.py: 3 is a wrong file, 4 no download
			LearningWindow w = missing(release(true), bin);
			install(w);
			assertTrue(textOf(w, "installFailed"), textOf(w, "installFailed").contains(words.getString(said)));
			assertEquals(words.getString("tryAgain"), textOf(w, "install"));
			assertFalse(said, named(w, "chooseTables").isEnabled());
			assertFalse("not installed yet", words.getString("installed").equals(textOf(w, "startStatus")));
			assertNull("the program was found", named(w, "haveProgram"));
			program(bin, "mebn-learning", FETCHES);
			assertTrue(uvLog().delete());
			install(w);
			assertFalse("uv isn't asked again\n" + log(), log().contains("tool"));
			assertTrue(named(w, "chooseTables").isEnabled());
			assertEquals(words.getString("installed"), textOf(w, "startStatus"));
			assertTrue(uvLog().delete());
			prefs.clear();
		}
	}

	/** Installed in a terminal, without setup-java: the same card, for the Java part alone, and without uv. */
	@Test
	public void aProgramWithoutItsJavaPartGetsThat() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		File bin = new File(tmp.getRoot(), "bin");
		assertTrue(bin.mkdirs());
		program(bin, "mebn-learning", FETCHES);
		final LearningWindow w = missing(release(true), tmp.newFolder());
		settle(w);
		assertEquals(words.getString("installJavaPart"), textOf(w, "install"));
		assertTrue(named(w, "install").isEnabled());
		assertNull(named(w, "needsUv"));
		assertNull(named(w, "haveProgram"));
		assertFalse(named(w, "chooseMTheory").isEnabled());
		onSwing(new Callable<Void>() {
			public Void call() {
				assertEquals("mebn-learning setup-java", ((javax.swing.JTextField) named(w, "installLine")).getText());
				click(w, "checkAgain");
				return null;
			}
		});
		settle(w);
		assertEquals(words.getString("javaPartTitle"), textOf(w, "startStatus"));
		assertTrue(uvLog().delete());
		install(w);
		assertNull(named(w, "installLine"));
		assertTrue(named(w, "chooseMTheory").isEnabled());
		String before = log();
		onSwing(new Callable<Void>() {
			public Void call() {
				w.refresh();
				return null;
			}
		});
		settle(w);
		assertEquals("a complete program is asked once", 2, log().split("--check", -1).length);
		assertTrue(log().startsWith(before));
	}

	/** A program of another version, or a build without the release's files, is left as it is. */
	@Test
	public void anotherVersionsJavaPartIsNotMissing() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		File bin = tmp.newFolder();
		program(bin, "mebn-learning", "");
		File program = new File(bin, "mebn-learning");
		List<File> none = java.util.Collections.emptyList();
		assertTrue(new ProgramInstaller(release(true), none, false).isJavaPartMissing(program));
		assertFalse(new ProgramInstaller(new ProgramFile("0.4.0", "", "", ""), none, false).isJavaPartMissing(program));
		assertFalse(new ProgramInstaller(null, none, false).isJavaPartMissing(program));
		Files.write(program.toPath(), "#!/bin/sh\necho 'error: unrecognized arguments: --check' >&2; exit 2\n".getBytes(StandardCharsets.UTF_8)); // 0.2.0
		assertFalse(new ProgramInstaller(release(true), none, false).isJavaPartMissing(program));
	}

	/** Without the file of a failed write, the network isn't to blame (#3252). */
	@Test
	public void aFileThatCannotBeSavedSaysWhere() throws Exception {
		Assume.assumeFalse("the fake uv is a shell script", WINDOWS);
		File bin = uv(INSTALLS), gone = new File(tmp.getRoot(), "gone");
		ProgramInstaller installer = new ProgramInstaller(release(true), java.util.Collections.singletonList(bin), WINDOWS);
		installer.temp = gone;
		LearningWindow w = window(new FakeHost(), false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")), installer);
		install(w);
		assertTrue(textOf(w, "installFailed"), textOf(w, "installFailed").contains(java.text.MessageFormat.format(words.getString("saveFailed"), gone)));
		assertEquals("", log());

		installer.temp = tmp.getRoot(); // now the program is saved, and its Java part isn't: exit 5 of bridge.py
		program(bin, "program", "echo 'mebn-learning: error: x' >&2; exit 5");
		install(w);
		assertTrue(textOf(w, "installFailed"), textOf(w, "installFailed").contains(java.text.MessageFormat.format(words.getString("saveFailed"), "/cache")));
		assertEquals(words.getString("tryAgain"), textOf(w, "install"));
		assertNull("only the Java part is missing", named(w, "haveProgram"));
	}

	// ---- a program older than the plug-in (#3252)

	/** An older program in the folder of the PATH, which isn't the one where uv installs. */
	private File olderProgram(String version) throws IOException {
		File bin = new File(tmp.getRoot(), "bin");
		bin.mkdirs();
		program(bin, "mebn-learning", version, "");
		return new File(bin, "mebn-learning");
	}

	private static void clickNow(final LearningWindow w, final String name) throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				click(w, name);
				return null;
			}
		});
	}

	private static boolean on(final LearningWindow w, final String name) throws Exception {
		return onSwing(new Callable<Boolean>() {
			public Boolean call() {
				return named(w, name).isEnabled();
			}
		});
	}

	/** Everything the page says. */
	private static String page(final LearningWindow w) throws Exception {
		return onSwing(new Callable<String>() {
			public String call() {
				return page((Container) start(w));
			}
		}).replaceAll("<[^>]*>", "");
	}

	private static String page(Container root) {
		StringBuilder s = new StringBuilder();
		for (Component c : root.getComponents()) {
			String text = c instanceof javax.swing.JLabel ? ((javax.swing.JLabel) c).getText() : c instanceof AbstractButton ? ((AbstractButton) c).getText()
					: c instanceof javax.swing.JTextField ? ((javax.swing.JTextField) c).getText() : "";
			s.append(text).append('\n').append(c instanceof Container ? page((Container) c) : "");
		}
		return s.toString();
	}

	private String say(String key, Object... with) {
		return java.text.MessageFormat.format(words.getString(key), with);
	}

	@Test
	public void onlyAReadableOlderVersionIsOlder() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		assertTrue(ProgramInstaller.isOlder("0.2.0", "0.3.0") && ProgramInstaller.isOlder("0.9.0", "0.10.0") && ProgramInstaller.isOlder("0.2.0", "0.2.1"));
		assertFalse(ProgramInstaller.isOlder("0.3.0", "0.3.0") || ProgramInstaller.isOlder("0.3.1", "0.3.0") || ProgramInstaller.isOlder("1.0.0", "0.3.0"));
		File bin = tmp.newFolder(), program = new File(bin, "mebn-learning");
		List<File> none = java.util.Collections.emptyList();
		String[][] answers = { { "0.2.0", "0.2.0" }, { "0.3.0", null }, { "0.4.0", null }, { "0.3.0.dev1+g1234", null }, { "0.2.0.dev1", null }, { "unknown", null } };
		for (String[] a : answers) {
			program(bin, "mebn-learning", a[0], "");
			assertEquals(a[0], a[1], new ProgramInstaller(release(true), none, false).olderVersion(program));
		}
		program(bin, "mebn-learning", "0.2.0", "");
		assertNull("a build without the release's file has nothing to install", new ProgramInstaller(null, none, false).olderVersion(program));
		Files.write(program.toPath(), "#!/bin/sh\necho 'mebn-learning 0.2.0'; exit 2\n".getBytes(StandardCharsets.UTF_8));
		assertNull(new ProgramInstaller(release(true), none, false).olderVersion(program));
		Files.write(program.toPath(), ("#!/bin/sh\necho x >> '" + uvLog() + "'\nexec sleep 60\n").getBytes(StandardCharsets.UTF_8));
		ProgramInstaller slow = new ProgramInstaller(release(true), none, false);
		slow.answerMillis = 1000;
		assertNull(slow.olderVersion(program));
		assertNull(slow.olderVersion(program));
		assertEquals("asked once", "x\n", log());
	}

	/** Without the program, with an older one and after <i>go on with it</i>, all buttons stay inside a small window (#3994). */
	@Test
	public void theButtonsOfTheStartPageStayInsideASmallWindow() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		for (Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			words = ResourceBundle.getBundle(Resources.class.getName(), language);
			small(window(new FakeHost(), false, new RunFolders(new File(tmp.getRoot(), "none.jsonl"))), "no program");
		}
		olderProgram("0.2.0");
		File bin = uv(INSTALLS);
		for (Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			words = ResourceBundle.getBundle(Resources.class.getName(), language);
			LearningWindow w = missing(release(true), bin);
			if (named(w, "openUpdate") != null) { // remembered from the other language
				clickNow(w, "openUpdate");
			}
			small(w, "an older program");
			clickNow(w, "goOnWith");
			small(w, "goes on with it");
		}
	}

	private void small(final LearningWindow w, final String page) throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				SmallWindow.check(w, words.getLocale() + ", Start, " + page);
				return null;
			}
		});
	}

	/** The card offers the update, the user goes on with 0.2.0, and what that can't do is off with the reason. */
	@Test
	public void anOlderProgramCanStillBeUsed() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		File old = olderProgram("0.2.0"), bin = uv(INSTALLS);
		final LearningWindow w = missing(release(true), bin);
		String page = page(w);
		assertTrue(page, page.contains(words.getString("updateTitle")) && page.contains(say("updateText", "0.2.0", "0.3.0")) && page.contains(say("updateOwnData", "0.2.0"))
				&& page.contains(say("updateStays", "0.2.0", old.getParent())) && page.contains(words.getString("installPython")));
		assertEquals("Update to 0.3.0", textOf(w, "install"));
		assertTrue(on(w, "chooseMTheory"));
		assertFalse(on(w, "chooseTables") || on(w, "chooseSqlite"));
		assertTrue(page, page.contains("Needs mebn-learning 0.4.0 or later"));
		assertNull(named(w, "tryExample"));

		clickNow(w, "goOnWith");
		assertNull(named(w, "install"));
		assertEquals("Using mebn-learning 0.2.0. This window is made for 0.3.0.", textOf(w, "usingOlder"));
		assertTrue(on(w, "chooseMTheory"));
		assertFalse(on(w, "chooseTables"));
		onSwing(new Callable<Void>() {
			public Void call() {
				answer(w, new File("Open.ubf"));
				return null;
			}
		});
		clickNow(w, "chooseMTheory"); // it can't describe a model or report its progress: the dialog of 0.2.0 asks neither
		assertEquals("[check Open.ubf]", hostOf(w).calls.toString());
		assertNull(w.getStep());
		LearningWindow again = missing(release(true), bin);
		assertNotNull("remembered", named(again, "usingOlder"));
		LearningWindow newer = window(new FakeHost(), false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")),
				new ProgramInstaller(new ProgramFile("0.4.0", "", "", ""), java.util.Collections.singletonList(bin), WINDOWS));
		assertEquals("a newer plug-in asks again", "Update to 0.4.0", textOf(newer, "install"));

		clickNow(w, "openUpdate");
		assertEquals("Update to 0.3.0", textOf(w, "install"));
		assertFalse("nothing is installed by itself", log().contains("tool install"));
		assertTrue(uvLog().delete());
		install(w);
		assertNull(named(w, "install"));
		assertNull(named(w, "usingOlder"));
		assertTrue(on(w, "chooseTables"));
		assertEquals(new File(bin, "mebn-learning"), locator(false).locate());
		assertTrue("the old one is still there", old.isFile());
	}

	/** This window sends options that 0.3.1 doesn't know when it learns from tables (#3684). */
	@Test
	public void aProgramThatCanLearnFromTablesStillDoes() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		for (String version : new String[] { "0.3.1", "0.4.0" }) {
			boolean can = version.equals("0.4.0");
			olderProgram(version);
			LearningWindow w = window(new FakeHost(), false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")),
					new ProgramInstaller(new ProgramFile("0.5.0", "", "", ""), java.util.Collections.<File>emptyList(), WINDOWS));
			assertEquals("Update to 0.5.0", textOf(w, "install"));
			assertFalse("uv is needed", on(w, "install"));
			assertTrue(on(w, "goOnWith") && on(w, "chooseMTheory"));
			assertEquals(version, can, on(w, "chooseTables"));
			assertEquals(version, can, on(w, "chooseSqlite"));
			String page = page(w);
			assertEquals(page, !can, page.contains("With 0.3.1 you can check the learner, but not learn from your own data in this window."));
			assertEquals(page, !can, page.contains("Needs mebn-learning 0.4.0 or later"));
		}
	}

	/** Only the user's own tables need the newer program: a check of the learner still starts with 0.3.1 (reviewer on #4082). */
	@Test
	public void anOlderProgramStillChecksTheLearner() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		olderProgram("0.3.1");
		RunModel m = new RunModel(LearningPaths.CHECK, "vehicle");
		LearnRun run = new LearnRun(m, request("checked"), new RunFolders(new File(tmp.getRoot(), "none.jsonl")), locator(false),
				new ProgramInstaller(new ProgramFile("0.4.0", "", "", ""), java.util.Collections.<File>emptyList(), WINDOWS));
		startAndWait(run);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertFalse(RunModel.TOO_OLD.equals(m.getReason()));
				assertTrue(m.getLines().toString(), m.getLines().get(0).contains(" e2e "));
				return null;
			}
		});
	}

	private static void startAndWait(final LearnRun run) throws Exception {
		onSwing(new Callable<Void>() {
			public Void call() {
				run.start();
				return null;
			}
		});
		long deadline = System.currentTimeMillis() + 30000;
		while (LearnRun.going(run.getDir()) != null && System.currentTimeMillis() < deadline) {
			Thread.sleep(20);
		}
	}

	/** A run in the list opens with any program, so <i>Run again</i> and <i>Remove this arc</i> could still start an older one. */
	@Test
	public void anOlderProgramIsNotStartedOnTables() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		for (String version : new String[] { "0.3.1", "0.4.0" }) {
			olderProgram(version);
			ProgramInstaller installer = new ProgramInstaller(new ProgramFile("0.4.0", "", "", ""), java.util.Collections.<File>emptyList(), WINDOWS);
			RunModel m = new RunModel(LearningPaths.OWN_DATA, "tables");
			LearnRun run = new LearnRun(m, new OwnDataRequest(tmp.newFolder(), tmp.newFile(), LearnSettings.USUAL, true, new File(tmp.getRoot(), "learned-" + version)),
					new RunFolders(new File(tmp.getRoot(), "none.jsonl")), locator(false), installer);
			startAndWait(run);
			onSwing(new Callable<Void>() {
				public Void call() {
					assertEquals(version, version.equals("0.3.1"), RunModel.TOO_OLD.equals(m.getReason()));
					assertEquals(version + m.getLines(), version.equals("0.3.1"), m.getLines().isEmpty());
					return null;
				}
			});
		}
	}

	/** Only CELL1 needs a program that knows {@code --prior} (#3399); 0.4.0 still learns with BDeu1. */
	@Test
	public void onlyCell1NeedsTheNewerProgram() {
		LearnSettings cell1 = LearnSettings.USUAL.withPrior(LearnSettings.CELL1);
		assertNull(LearnRun.tooOld("0.4.0", LearnSettings.USUAL));
		assertEquals(RunModel.TOO_OLD_FOR_PRIOR, LearnRun.tooOld("0.4.0", cell1));
		assertNull(LearnRun.tooOld("0.5.0", cell1));
		assertNull("a version on its way to 0.5.0", LearnRun.tooOld("0.5.0.dev0", cell1));
		assertEquals("then nothing can be learned from tables", RunModel.TOO_OLD, LearnRun.tooOld("0.3.1", cell1));
		for (Locale l : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			ResourceBundle words = ResourceBundle.getBundle("unbbayes.learning.mebn.gui.resources.Resources", l);
			assertTrue(words.getString("why." + RunModel.TOO_OLD_FOR_PRIOR).contains(LearnSettings.PRIOR_SINCE));
			assertTrue(words.getString("why." + RunModel.TOO_OLD_FOR_PRIOR + ".text").contains(LearnSettings.BDEU1));
			assertTrue(words.getString("reason." + RunModel.TOO_OLD_FOR_PRIOR).contains(LearnSettings.CELL1));
		}
	}

	/** With CELL1, 0.4.0 would stop at an option it doesn't know, so it isn't started and the page can say why (#3399). */
	@Test
	public void aProgramWithoutThePriorsIsNotStartedWithCell1() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		for (final String version : new String[] { "0.4.0", "0.5.0" }) {
			olderProgram(version);
			ProgramInstaller installer = new ProgramInstaller(new ProgramFile("0.5.0", "", "", ""), java.util.Collections.<File>emptyList(), WINDOWS);
			final RunModel m = new RunModel(LearningPaths.OWN_DATA, "tables");
			startAndWait(new LearnRun(m, new OwnDataRequest(tmp.newFolder(), tmp.newFile(), LearnSettings.USUAL.withPrior(LearnSettings.CELL1), true, new File(tmp.getRoot(), "cell1-" + version)),
					new RunFolders(new File(tmp.getRoot(), "none.jsonl")), locator(false), installer));
			onSwing(new Callable<Void>() {
				public Void call() {
					assertEquals(version, version.equals("0.4.0"), RunModel.TOO_OLD_FOR_PRIOR.equals(m.getReason()));
					assertEquals(version + m.getLines(), version.equals("0.4.0"), m.getLines().isEmpty());
					return null;
				}
			});
		}
	}

	/** The start page's list names CELL1, and says nothing for the usual prior (#3399). */
	@Test
	public void recentNamesCell1() throws Exception {
		RunFolders folders = new RunFolders(new File(tmp.getRoot(), "priors.jsonl"));
		for (String prior : new String[] { LearnSettings.BDEU1, LearnSettings.CELL1 }) {
			File dir = tmp.newFolder("run-" + prior);
			folders.add(LearningPaths.OWN_DATA, dir, prior, new OwnDataRequest(tmp.getRoot(), tmp.newFile(), LearnSettings.USUAL.withPrior(prior), true, dir).toJson());
		}
		RunWords say = new RunWords(ResourceBundle.getBundle("unbbayes.learning.mebn.gui.resources.Resources", Locale.ENGLISH), Locale.ENGLISH);
		List<String> seen = new ArrayList<String>();
		for (RunFolders.Run run : folders.list()) {
			seen.add(run.getName() + ": " + say.learnedFrom(run, null));
		}
		Collections.sort(seen);
		assertEquals("[BDeu1: Your data, CELL1: Your data \u00b7 CELL1]", seen.toString());
	}

	/** In the folder where uv installs, the old file is replaced: then the card doesn't say that it stays. A failed update leaves the old one usable. */
	@Test
	public void aFailedUpdateLeavesTheOldProgram() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		File bin = uv("[ -f \"$0.second\" ] || { touch \"$0.second\"; echo 'error: Executable already exists: mebn-learning (use `--force` to overwrite)' >&2; exit 2; }\n" + INSTALLS);
		program(bin, "mebn-learning", "0.2.0", "");
		locator(false).setSetting(new File(bin, "mebn-learning").getPath());
		ProgramFile file = release(true);
		LearningWindow w = missing(file, bin);
		assertFalse(page(w), page(w).contains(" stays in "));
		assertTrue("uv isn't on the PATH: its full path", page(w).contains(new File(bin, "uv") + " tool install " + file.getUrl()));
		assertTrue(uvLog().delete());
		install(w);
		assertTrue(textOf(w, "installFailed"), textOf(w, "installFailed").contains(Ui.escape(say("programExists", bin))));
		assertTrue(page(w), page(w).contains("\npipx uninstall mebn-learning\n") && page(w).contains("\nIn a terminal:\n"));
		assertFalse("never by force", log().contains("--force"));
		assertTrue(on(w, "goOnWith") && on(w, "chooseMTheory"));
		clickNow(w, "checkAgain");
		settle(w);
		assertNull(named(w, "installFailed"));
		assertEquals("Update to 0.3.0", textOf(w, "install"));
		assertTrue(uvLog().delete());
		install(w);
		assertTrue(on(w, "chooseTables"));
	}

	@Test
	public void theUpdateWaitsForARunToEnd() throws Exception {
		Assume.assumeFalse("the program is a shell script", WINDOWS);
		olderProgram("0.2.0");
		final LearningWindow w = missing(release(true), uv(INSTALLS));
		assertTrue(on(w, "install"));
		Follower f = new Follower();
		PipelineRun run = PipelineRun.withProgress(request("going"), LearnMTheoryTest.fake("hang"));
		run.start(f);
		assertTrue("the fake started: " + f.lines, f.ready.await(45, TimeUnit.SECONDS));
		clickNow(w, "install"); // the card was built before the run began
		assertFalse(on(w, "install"));
		assertNull(named(w, "installProgress"));
		assertTrue(page(w).contains("Available when the run ends"));
		run.cancel();
		assertTrue(f.end.await(30, TimeUnit.SECONDS));
		long deadline = System.currentTimeMillis() + 10000;
		while (!on(w, "install")) {
			assertTrue("the button came back by itself", System.currentTimeMillis() < deadline);
			Thread.sleep(50);
		}
	}

	@Test
	public void theTerminalLineHasTheFullPathOnlyWhenItIsNeeded() throws Exception {
		File bin = tmp.newFolder("on the path"), home = tmp.newFolder("home"), other = new File(home, ".local/bin"), spaced = new File(home, "my programs");
		assertTrue(other.mkdirs() && spaced.mkdirs());
		String name = WINDOWS ? "mebn-learning.exe" : "mebn-learning";
		for (File dir : new File[] { bin, other, spaced }) {
			assertTrue(new File(dir, name).createNewFile() && new File(dir, name).setExecutable(true));
		}
		ProgramLocator onPath = new ProgramLocator(prefs, bin.getPath(), WINDOWS), notOnPath = new ProgramLocator(prefs, "", WINDOWS);
		assertEquals("mebn-learning", onPath.inTerminal(new File(bin, name), home));
		assertEquals((WINDOWS ? "& " : "") + '"' + new File(bin, name).getPath() + '"', notOnPath.inTerminal(new File(bin, name), home));
		if (!WINDOWS) { // there, a colon ends a folder of the PATH
			ProgramLocator windows = new ProgramLocator(prefs, "", true);
			assertEquals("PowerShell runs a path in quotes only after &", "& \"" + new File(spaced, name).getPath() + '"', windows.inTerminal(new File(spaced, name), home));
			assertEquals(new File(other, name).getPath().contains(" "), windows.inTerminal(new File(other, name), home).startsWith("&"));
		}
		Assume.assumeFalse("only a shell knows ~", WINDOWS);
		assertEquals("another one is first on the PATH", "~/.local/bin/mebn-learning", onPath.inTerminal(new File(other, name), home));
		assertEquals("~/\"my programs/mebn-learning\"", notOnPath.inTerminal(new File(spaced, name), home));
	}

	/** The keyboard stays where the user put it while the install ran. */
	@Test
	public void theInstallDoesNotTakeTheKeyboardBack() throws Exception {
		final LearningWindow w = window(new FakeHost(), false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")));
		final java.awt.KeyboardFocusManager old = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager();
		final Component[] owner = { null };
		onSwing(new Callable<Void>() {
			public Void call() {
				java.awt.KeyboardFocusManager.setCurrentKeyboardFocusManager(new java.awt.DefaultKeyboardFocusManager() {
					@Override
					public Component getFocusOwner() {
						return owner[0];
					}
				});
				try {
					owner[0] = named(w, "howToInstall");
					assertNull(start(w).focusAfterInstall());
					owner[0] = start(w); // where the click on Install left it
					assertEquals("install", start(w).focusAfterInstall());
				} finally {
					java.awt.KeyboardFocusManager.setCurrentKeyboardFocusManager(old);
				}
				return null;
			}
		});
	}

	/** Many users of the desktop packages have no Java on the PATH: a run gets the one UnBBayes runs on. */
	@Test
	public void aRunGetsTheJavaOfUnBBayes() throws Exception {
		File out = new File(tmp.getRoot(), "run");
		List<String> argv = new PipelineRun(new E2eRequest(new File("a.ubf"), new File("p.json"), 7, out), java.util.Collections.singletonList("m")).argv();
		File java = new File(argv.get(argv.indexOf("--java") + 1));
		assertTrue(argv.toString(), java.isFile() && java.toPath().startsWith(System.getProperty("java.home")));
		assertTrue("none to give", PipelineRun.ownJava(tmp.newFolder()).isEmpty());
	}

	@Test
	public void withoutUvTheCardOffersIt() throws Exception {
		final FakeHost host = new FakeHost();
		final LearningWindow w = window(host, false, new RunFolders(new File(tmp.getRoot(), "none.jsonl")),
				new ProgramInstaller(release(true), java.util.Collections.singletonList(tmp.newFolder()), WINDOWS));
		assertFalse(named(w, "install").isEnabled());
		assertEquals(words.getString("needsUv"), textOf(w, "needsUv"));
		onSwing(new Callable<Void>() {
			public Void call() {
				click(w, "getUv");
				return null;
			}
		});
		assertEquals("[browse https://docs.astral.sh/uv/getting-started/installation/]", host.calls.toString());
	}

	@Test
	public void uvIsAlsoFoundWhereItsInstallersPutIt() {
		String path = "relative" + File.pathSeparator + File.pathSeparator + tmp.getRoot().getAbsolutePath();
		List<File> places = ProgramInstaller.places(path, new File("home").getAbsoluteFile(), null, false);
		assertEquals("nothing in the current folder", tmp.getRoot().getAbsoluteFile(), places.get(0));
		assertTrue(places.contains(new File(new File("home").getAbsoluteFile(), ".local/bin")));
	}

	/** The plug-in's own build has no file; the release build gives it one, and only one of its own release is taken. */
	@Test
	public void onlyAFileOfTheSameReleaseIsTaken() {
		assertNull("a plug-in built by Maven", ProgramFile.builtIn());
		String sha256 = new String(new char[64]).replace('\0', 'a'), url = ProgramFile.RELEASES + "0.3.0/" + WHEEL;
		assertEquals(WHEEL, ProgramFile.of(properties("0.3.0", url, sha256)).getName());
		String[][] others = { { "0.3.0", "https://pypi.org/simple/mebn-learning/" + WHEEL, sha256 }, { "0.3.1", url, sha256 }, { "0.3.0", url, "" },
				{ "0.3.0", url.replace("https", "http"), sha256 }, { "", url, sha256 } };
		for (String[] other : others) {
			try {
				ProgramFile.of(properties(other[0], other[1], other[2]));
				org.junit.Assert.fail("took " + java.util.Arrays.toString(other));
			} catch (IllegalStateException e) {
				// refused
			}
		}
	}

	@Test
	public void theJavaPartIsOfTheSameReleaseToo() {
		String sha256 = new String(new char[64]).replace('\0', 'a'), url = ProgramFile.RELEASES + "0.3.0/" + WHEEL;
		assertEquals(JAR_SHA256, ProgramFile.of(properties("0.3.0", url, sha256)).getJavaSha256());
		String[][] others = { { "java.url", "https://example.org/mebn-learning-bridge-0.3.0.jar" }, { "java.url", "" }, { "java.sha256", "" } };
		for (String[] other : others) {
			java.util.Properties p = properties("0.3.0", url, sha256);
			p.setProperty(other[0], other[1]);
			try {
				ProgramFile.of(p);
				org.junit.Assert.fail("took " + other[0] + " " + other[1]);
			} catch (IllegalStateException e) {
				// refused
			}
		}
	}

	private static java.util.Properties properties(String version, String url, String sha256) {
		java.util.Properties p = new java.util.Properties();
		p.setProperty("version", version);
		p.setProperty("url", url);
		p.setProperty("sha256", sha256);
		p.setProperty("java.url", ProgramFile.RELEASES + "0.3.0/mebn-learning-bridge-0.3.0.jar");
		p.setProperty("java.sha256", JAR_SHA256);
		return p;
	}

	@Test
	public void theExampleTablesAreCopiedAndOpened() throws Exception {
		final LearningWindow w = window(new FakeHost(), true, new RunFolders(new File(tmp.getRoot(), "none.jsonl")));
		final File dir = new File(tmp.getRoot(), "examples/vehicles");
		assertTrue(dir.mkdirs());
		File mine = new File(dir, "Region.csv");
		Files.write(mine.toPath(), "mine".getBytes(StandardCharsets.UTF_8));
		onSwing(new Callable<Void>() {
			public Void call() {
				start(w).examples = dir;
				click(w, "tryExample");
				return null;
			}
		});
		assertEquals("MEBN Learning: vehicles", onSwing(w::getTitle));
		assertEquals(ExampleTables.FILES.length, dir.list().length);
		assertEquals("a changed table is kept", 4, mine.length());
		org.json.JSONObject database = new org.json.JSONObject(new String(Files.readAllBytes(new File(dir, "database.json").toPath()), StandardCharsets.UTF_8));
		for (String table : database.getJSONObject("tables").keySet()) {
			assertTrue(table, new File(dir, table + ".csv").isFile());
		}
	}

	/** Swing reads a text that starts with this tag as HTML; a folder can have that name. */
	@Test
	public void aNameThatLooksLikeHtmlIsShownAsItIs() throws Exception {
		for (final javax.swing.JLabel label : new javax.swing.JLabel[] { onSwing(() -> Ui.caption("<html><b>x</b>")), onSwing(() -> Ui.body("<html>x")) }) {
			assertNull(label.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
		}
		assertNotNull(onSwing(() -> Ui.wrapped("x", 100, 12f, java.awt.Color.BLACK)).getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
	}

	// ---- the page that learns (#3020)

	/** A request for either way; the fake needs only the folder. */
	private static RunRequest asked(final File dir) {
		return new RunRequest() {
			public File getOutDir() {
				return dir;
			}

			public List<String> argv(List<String> program) {
				List<String> argv = new ArrayList<String>(program);
				argv.addAll(Arrays.asList("--out", dir.getPath()));
				return argv;
			}

			public List<File> missing() {
				return Collections.emptyList();
			}

			public JSONObject toJson() {
				return new JSONObject();
			}
		};
	}

	private LearningWindow learn(final LearningPath path, final RunRequest request, String mode, FakeHost host, RunFolders folders) throws Exception {
		final LearningWindow w = window(host, true, folders);
		w.fake = LearnMTheoryTest.fake(mode);
		onSwing(new Callable<Void>() {
			public Void call() {
				w.learn(path, request, "vehicle-tables");
				return null;
			}
		});
		return w;
	}

	private RunFolders list() {
		return new RunFolders(new File(tmp.getRoot(), "runs.jsonl"));
	}

	private static void until(final LearningWindow w, final Callable<Boolean> what) throws Exception {
		long deadline = System.currentTimeMillis() + 45000;
		while (!onSwing(what)) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			Thread.sleep(20);
		}
	}

	private static void untilRun(final LearningWindow w, final StepState state) throws Exception {
		until(w, new Callable<Boolean>() {
			public Boolean call() {
				return w.getModel().getRun() == state;
			}
		});
	}

	private static void untilReady(final LearningWindow w) throws Exception {
		until(w, new Callable<Boolean>() {
			public Boolean call() {
				return w.getModel().getLines().contains("ready");
			}
		});
	}

	/** The states of the four steps, first letters. */
	private static String phases(RunModel m) {
		StringBuilder s = new StringBuilder();
		for (LearningPath.Phase phase : m.getPath().phases()) {
			s.append(m.stateOf(phase).name().charAt(0));
		}
		return s.toString();
	}

	private static String text(LearningWindow w, String name) {
		return ((javax.swing.JLabel) named(w, name)).getText();
	}

	/** Every point where a program can be, on both ways: no step before it is open, and none after it has begun. */
	@Test
	public void theFourStepsFollowTheProgram() {
		RunModel m = new RunModel(CHECK, "x");
		m.starting();
		assertEquals("RLLL", phases(m));
		m.step("check", "done", 0.1, new JSONObject());
		m.step("sample", "running", -1, new JSONObject());
		assertEquals("RLLL", phases(m));
		m.step("sample", "done", 1, new JSONObject());
		m.step("import", "done", 0.25, new JSONObject());
		assertEquals(1.35, m.secondsOf(CHECK.phases().get(0)), 1e-9);
		assertEquals("DLLL", phases(m));
		m.step("learn", "running", -1, new JSONObject());
		assertEquals("DRLL", phases(m));
		m.step("learn", "done", 1, new JSONObject());
		m.step("export", "done", 1, new JSONObject());
		assertEquals("one of its two steps is done", "DDRL", phases(m));
		m.refused("step-failed");
		assertEquals("stopped between two steps", "DDFL", phases(m));
		assertEquals("write", m.goesOnWith().getId());
		m.starting();
		assertEquals("what is kept stays while the program looks at it", "DDRL", phases(m));
		m.step("check", "running", -1, new JSONObject());
		m.step("check", "done", 0.1, new JSONObject());
		m.step("sample", "kept", -1, new JSONObject());
		assertEquals("DDRL", phases(m));
		assertEquals("write", m.goesOnWith().getId());
		m.step("import", "running", -1, new JSONObject());
		assertEquals("the program does it again after all", "RLLL", phases(m));
		RunWords say = new RunWords(words, Locale.US);
		assertEquals(Arrays.asList("", "0.01 s", "1.5 s", "12 s", "3 min 12 s", "1 h 20 min"),
				Arrays.asList(say.took(-1), say.took(0.01), say.took(1.5), say.took(12.2), say.took(192), say.took(4800)));
	}

	@Test
	public void theLearnPageFollowsARunAndOpensItsResult() throws Exception {
		RunFolders folders = list();
		final File dir = new File(tmp.getRoot(), "mine");
		final LearningWindow w = learn(LearningPaths.OWN_DATA, asked(dir), "own-halves-step-failed", new FakeHost(), folders);
		untilRun(w, StepState.FAILED);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertEquals("DDDDF", phases(w.getModel()));
				assertEquals("6 tables, 2,462 rows, 7 columns to learn", text(w, "about.read").replace('.', ','));
				assertEquals("6 arcs found", text(w, "about.learn"));
				assertFalse("Details starts closed", named(w, "details").getParent().getParent().isVisible());
				click(w, "main");
				assertEquals(StepState.RUNNING, w.getModel().getRun());
				assertEquals("DDDDR", phases(w.getModel()));
				return null;
			}
		});
		untilRun(w, StepState.DONE);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertEquals("the result opens by itself", "own.quality", w.getStep().getId());
				click(w, "step.own.learn");
				assertEquals("DDDDD", phases(w.getModel()));
				assertEquals("5 columns predicted better than by overall frequencies", text(w, "about.test"));
				assertEquals("Done", text(w, "about.halves"));
				assertEquals("a kept step has the time it took then", 0.5, w.getModel().secondsOf(LearningPaths.OWN_DATA.phases().get(1)), 1e-9);
				assertTrue(w.getModel().getLines().toString(), w.getModel().getLines().toString().contains("--progress json --continue"));
				return null;
			}
		});
		assertEquals(1, folders.list().size());
		assertEquals("a run opened later is the same", "DDDDD", phases(folders.list().get(0).toModel()));
		assertEquals(0.5, folders.list().get(0).toModel().secondsOf(LearningPaths.OWN_DATA.phases().get(1)), 1e-9);
	}

	@Test
	public void aRunningRunShowsHowFarItIsAndIsFoundAgain() throws Exception {
		final RunFolders folders = list();
		final File dir = new File(tmp.getRoot(), "mine");
		final LearningWindow w = learn(LearningPaths.OWN_DATA, asked(dir), "own-test-wait", new FakeHost(), folders);
		untilReady(w);
		final RunModel model = onSwing(w::getModel);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertEquals("Round 3 of 5: learn on four fifths of the objects, predict the rest. About 6 minutes left", text(w, "about.test"));
				assertEquals("Testing on rows it has not seen…", text(w, "status"));
				assertNull("Ctrl+Enter stops nothing", named(w, "main"));
				key(w, "mainButton");
				for (Object k : w.getInputMap(javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).allKeys()) {
					assertFalse("Esc stops nothing", ((javax.swing.KeyStroke) k).getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE);
				}
				assertEquals(StepState.RUNNING, model.getRun());
				Component toggle = named(w, "detailsToggle");
				click(w, "detailsToggle");
				model.line("one more line");
				assertTrue("the page is followed in place", toggle == named(w, "detailsToggle"));
				assertTrue(((javax.swing.JTextArea) named(w, "details")).getText().endsWith("one more line\n"));
				w.showStart();
				return null;
			}
		});
		settle(w);
		onSwing(new Callable<Void>() {
			public Void call() {
				JTable runs = (JTable) named(w, "recent");
				assertEquals("Running…", runs.getValueAt(0, 2));
				open(runs);
				assertTrue("the run itself, not what its folder says", model == w.getModel());
				click(w, "cancel");
				assertEquals("Stopping…", text(w, "status"));
				assertFalse(named(w, "cancel").isEnabled());
				return null;
			}
		});
		untilRun(w, StepState.CANCELLED);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertEquals("DCLLL", phases(model));
				assertEquals("You stopped this run.", text(w, "why"));
				assertTrue(text(w, "whyText"), text(w, "whyText").contains("Run again goes on with: Test on rows it has not seen."));
				assertTrue(named(w, "main").isEnabled());
				return null;
			}
		});
		assertNull(LearnRun.going(dir));
	}

	@Test
	public void aMissingJavaCanBeChosen() throws Exception {
		final FakeHost host = new FakeHost();
		final LearningWindow w = learn(LearningPaths.OWN_DATA, asked(new File(tmp.getRoot(), "mine")), "own-export-java-not-found", host, list());
		untilRun(w, StepState.FAILED);
		final File java = tmp.newFile(WINDOWS ? "java.exe" : "java"), notes = tmp.newFile("notes.txt");
		assertTrue(java.setExecutable(true));
		onSwing(new Callable<Void>() {
			public Void call() {
				assertEquals("3 of 5 steps finished. Nothing was lost.", text(w, "learnLine"));
				assertEquals("UnBBayes couldn't start Java to write the MTheory", text(w, "why"));
				assertEquals("Not run", text(w, "about.halves"));
				click(w, "openRunFolder");
				assertEquals("[folder mine]", host.calls.toString());
				choose(w, notes);
				assertTrue(text(w, "javaChosen"), text(w, "javaChosen").contains("Choose java itself"));
				choose(w, java);
				assertTrue(text(w, "javaChosen"), text(w, "javaChosen").contains(java.getName()));
				assertTrue(((LearnPage) named(w, "learnPage")).error().contains("reason=java-not-found"));
				click(w, "main");
				return null;
			}
		});
		untilRun(w, StepState.DONE);
		assertTrue(onSwing(w::getModel).getLines().toString().contains("--java " + java.getPath()));
	}

	private static void choose(LearningWindow w, final File file) {
		((LearnPage) named(w, "learnPage")).asker = new StartPage.Asker() {
			public File ask(Component over, String title, File proposed, String filter, String... extensions) {
				return file;
			}
		};
		click(w, "chooseJava");
	}

	/** A run that was stopped while it looked at what it can keep is the same when it is opened later, also after the second time (review of #3369). */
	@Test
	public void aRunStoppedWhileItLooksBackIsReopenedAsItWas() {
		String step = "{\"v\": 1, \"event\": \"step\", \"step\": \"%s\", \"state\": \"%s\", \"seconds\": 2}", run = "{\"v\": 1, \"event\": \"run\", \"state\": \"%s\", \"step\": \"%s\"}";
		List<ProgressEvent> events = new ArrayList<ProgressEvent>();
		for (String s : new String[] { "check", "copy", "sample", "import" }) {
			events.add(ProgressEvent.parse(String.format(step, s, "running")));
			events.add(ProgressEvent.parse(String.format(step, s, "done")));
		}
		events.add(ProgressEvent.parse(String.format(step, "learn", "running")));
		events.add(ProgressEvent.parse(String.format(run, "cancelled", "learn")));
		for (int stops = 0; stops < 3; stops++) {
			RunModel m = new RunModel(CHECK, "x");
			m.replay(events);
			assertEquals("stopped again " + stops + " times", "DCLL", phases(m));
			assertEquals("learn", m.getStoppedIn());
			assertEquals("learn", m.goesOnWith().getId());
			assertEquals(8, m.secondsOf(CHECK.phases().get(0)), 1e-9);
			events.add(ProgressEvent.parse(String.format(step, "check", "running")));
			events.add(ProgressEvent.parse(String.format(run, "continued", "")));
			if (stops == 1) {
				events.add(ProgressEvent.parse(String.format(step, "check", "done")));
			}
			events.add(ProgressEvent.parse(String.format(run, "cancelled", "check")));
		}
		events = new ArrayList<ProgressEvent>(events.subList(0, events.size() - 1)); // killed, not stopped
		RunModel killed = new RunModel(CHECK, "x");
		killed.replay(events);
		assertEquals("DFLL", phases(killed));
		events.add(ProgressEvent.parse(String.format(step, "check", "running")));
		events.add(ProgressEvent.parse(String.format(run, "continued", "")));
		events.add(ProgressEvent.parse(String.format(step, "check", "done")));
		for (String s : new String[] { "copy", "sample", "import" }) {
			events.add(ProgressEvent.parse("{\"v\": 1, \"event\": \"step\", \"step\": \"" + s + "\", \"state\": \"kept\"}"));
		}
		for (String s : new String[] { "learn", "export", "record", "compare" }) {
			events.add(ProgressEvent.parse(String.format(step, s, "running")));
			events.add(ProgressEvent.parse(String.format(step, s, "done")));
		}
		events.add(ProgressEvent.parse(String.format(run, "done", "")));
		RunModel done = new RunModel(CHECK, "x");
		done.replay(events);
		assertEquals("DDDD", phases(done));
		assertEquals("a kept step still has its time", 8, done.secondsOf(CHECK.phases().get(0)), 1e-9);
	}

	/** Two windows show the same stopped run: when one runs it again, the other one follows that instead of doing nothing. */
	@Test
	public void theSameRunInTwoWindowsIsFollowedByBoth() throws Exception {
		RunFolders folders = list();
		final RunRequest request = asked(new File(tmp.getRoot(), "mine"));
		final LearningWindow first = learn(LearningPaths.OWN_DATA, request, "own-learn-step-failed", new FakeHost(), folders);
		untilRun(first, StepState.FAILED);
		final LearningWindow second = learn(LearningPaths.OWN_DATA, request, "own-learn-step-failed", new FakeHost(), folders);
		untilRun(second, StepState.FAILED);
		onSwing(new Callable<Void>() {
			public Void call() {
				click(first, "main");
				click(second, "main");
				assertTrue(first.getModel() == second.getModel());
				return null;
			}
		});
		untilRun(second, StepState.DONE);
	}

	/** A check opened from the list has its command again, also after UnBBayes was closed. */
	@Test
	public void aRunOfTheListCanBeRunAgain() throws Exception {
		RunFolders folders = list();
		E2eRequest request = request("vehicle");
		LearningWindow first = learn(CHECK, request, "check-learn-step-failed", new FakeHost(), folders);
		untilRun(first, StepState.FAILED);
		final LearningWindow w = window(new FakeHost(), true, folders);
		w.fake = LearnMTheoryTest.fake("check-learn-step-failed");
		onSwing(new Callable<Void>() {
			public Void call() {
				open((JTable) named(w, "recent"));
				assertEquals("DFLL", phases(w.getModel()));
				assertEquals("The check stopped", text(w, "learnTitle"));
				assertEquals("Stopped at Learn the arcs and the tables.", text(w, "status"));
				click(w, "main");
				return null;
			}
		});
		untilRun(w, StepState.DONE);
		List<String> lines = onSwing(w::getModel).getLines();
		assertTrue(lines.toString(), lines.get(0).contains("--mtheory " + request.getMtheory().getAbsolutePath()) && lines.get(0).contains("--seed 7"));
		assertEquals("the list has it once", 1, folders.list().size());
	}

	/** What the program would refuse isn't offered, and a refusal shows the folder as it still is. */
	@Test
	public void runAgainIsOffWhenItCannotWork() throws Exception {
		RunFolders folders = list();
		File dir = new File(tmp.getRoot(), "vehicle");
		final LearningWindow first = learn(CHECK, request("vehicle"), "check-export-step-failed", new FakeHost(), folders);
		untilRun(first, StepState.FAILED);
		onSwing(new Callable<Void>() {
			public Void call() {
				RunModel m = first.getModel();
				m.starting();
				m.step("check", "running", -1, new JSONObject());
				m.finished(new PipelineRun.Outcome(PipelineRun.Status.FAILED, 2, null, Collections.<File>emptyList(), null,
						ProgressEvent.parse("{\"v\": 1, \"event\": \"run\", \"state\": \"failed\", \"step\": \"check\", \"exit\": 2, \"reason\": \"cannot-continue\"}")));
				assertEquals("the steps are still there", "DDFL", phases(m));
				assertEquals("This run can't go on from where it stopped", text(first, "why"));
				return null;
			}
		});
		assertTrue(LearnRun.isOtherVersion(new RunFolder(dir).madeBy(), "0.4.0"));
		assertFalse(LearnRun.isOtherVersion(new RunFolder(dir).madeBy(), "0.3.0"));
		assertFalse("a version that can't be told is left to the program", LearnRun.isOtherVersion(new RunFolder(dir).madeBy(), null));
		assertTrue(new File(dir, "state.json").delete());
		folders.add(CHECK, dir, "vehicle", request("other").toJson());
		check(folders, "This run was made with another version of mebn-learning, so it can't go on from where it stopped. Start a new one.");
		folders.add(CHECK, dir, "vehicle", null);
		check(folders, "UnBBayes doesn't know which files this run was started with");
	}

	/** Found on Windows (#2852): the page said that the run folder can't be written in, and not which folder that is. */
	@Test
	public void aRunThatCannotWriteNamesItsFolder() throws Exception {
		final String name = "a folder with a long name that has no end in one line of the card and goes on, and on, and on, so that the card has to break it, é";
		final LearningWindow w = learn(CHECK, request(name), "check-export-step-failed", new FakeHost(), list());
		untilRun(w, StepState.FAILED);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertNull("only when a file couldn't be written", named(w, "whyFolder"));
				w.getModel().finished(new PipelineRun.Outcome(PipelineRun.Status.FAILED, 3, null, Collections.<File>emptyList(), null,
						ProgressEvent.parse("{\"v\": 1, \"event\": \"run\", \"state\": \"failed\", \"step\": \"check\", \"exit\": 3, \"reason\": \"cannot-write\"}")));
				assertEquals("A file couldn't be written", text(w, "why"));
				return null;
			}
		});
		onSwing(new Callable<Void>() {
			public Void call() {
				paint(w, null); // gives the card its width
				javax.swing.JLabel folder = (javax.swing.JLabel) named(w, "whyFolder");
				String path = new File(tmp.getRoot(), name).getPath(), shown = folder.getText();
				assertEquals(path, folder.getAccessibleContext().getAccessibleName());
				assertTrue(shown, shown.split("<div>").length > 2);
				assertEquals("all of it, in lines", Ui.escape(path), shown.replaceAll("<[^>]*>", ""));
				assertTrue("not cut", folder.getPreferredSize().width <= folder.getWidth() + 1);
				return null;
			}
		});
	}

	private void check(RunFolders folders, final String why) throws Exception {
		final LearningWindow w = window(new FakeHost(), true, folders);
		onSwing(new Callable<Void>() {
			public Void call() {
				open((JTable) named(w, "recent"));
				assertFalse(named(w, "main").isEnabled());
				assertTrue(text(w, "whyText"), text(w, "whyText").contains(why));
				return null;
			}
		});
	}

	/** Without the program there is nothing to start; the start page says what to do. */
	@Test
	public void aRunWithoutTheProgramSaysSo() throws Exception {
		final LearningWindow w = window(new FakeHost(), false, list());
		onSwing(new Callable<Void>() {
			public Void call() {
				w.learn(LearningPaths.OWN_DATA, asked(new File(tmp.getRoot(), "mine")), "mine");
				return null;
			}
		});
		untilRun(w, StepState.FAILED);
		onSwing(new Callable<Void>() {
			public Void call() {
				assertEquals("mebn-learning couldn't be started", text(w, "why"));
				assertNull("there is no folder to open", named(w, "openRunFolder"));
				click(w, "toStartPage");
				assertNull(w.getStep());
				return null;
			}
		});
	}

	/** UnBBayes ends its runs when it ends, and their folders say so. */
	@Test
	public void noRunIsLeftBehind() throws Exception {
		final LearningWindow w = learn(LearningPaths.OWN_DATA, asked(new File(tmp.getRoot(), "mine")), "own-learn-wait", new FakeHost(), list());
		untilReady(w);
		assertTrue(PipelineRun.isGoing(new File(tmp.getRoot(), "mine")));
		PipelineRun.stopAll(20000);
		assertFalse(PipelineRun.isGoing(new File(tmp.getRoot(), "mine")));
		String events = new String(Files.readAllBytes(new File(tmp.getRoot(), "mine/events.jsonl").toPath()), StandardCharsets.UTF_8);
		assertTrue(events, events.trim().endsWith("\"step\":\"learn\"}") || events.contains("\"cancelled\""));
		untilRun(w, StepState.CANCELLED);
	}
}
