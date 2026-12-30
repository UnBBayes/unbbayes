package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.resources.Resources;

/**
 * A check of the learner without the window's pages, headless (#2582, Uber TL's condition 4): the form, the program
 * lookup, the report's HTML, and real child processes of a fake mebn-learning ({@link FakeMebnLearning}). No window
 * is opened.
 */
public class LearnMTheoryTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Preferences prefs;

	@Before
	public void setUp() {
		prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
	}

	@After
	public void tearDown() throws Exception {
		prefs.removeNode();
	}

	// ---- the form

	@Test
	public void formBuildsTheE2eArgumentList() throws IOException {
		File ubf = tmp.newFile("vehicle.ubf");
		File population = tmp.newFile("vehicle.population.json");
		File out = new File(tmp.getRoot(), "run");
		List<String> problems = new ArrayList<String>();
		E2eRequest r = E2eRequest.fromForm(" " + ubf.getPath() + " ", population.getPath(), "7", out.getPath(), problems);
		assertTrue(problems.toString(), problems.isEmpty());
		assertEquals(Arrays.asList("/opt/mebn-learning", "e2e", "--mtheory", ubf.getAbsolutePath(), "--population",
				population.getAbsolutePath(), "--seed", "7", "--out", out.getAbsolutePath()),
				r.argv(Collections.singletonList("/opt/mebn-learning")));
	}

	@Test
	public void formNamesEachProblem() throws IOException {
		List<String> problems = new ArrayList<String>();
		assertNull(E2eRequest.fromForm("", "", "x", "", problems));
		assertEquals(Collections.singletonList("problemNumber"), problems);

		problems.clear();
		assertNull(E2eRequest.fromForm("", "", "1", "", problems));
		assertEquals(Arrays.asList("problemNoMTheory", "problemPopulation", "problemNoOutDir"), problems);

		problems.clear();
		File notUbf = tmp.newFile("data.csv");
		File aFile = tmp.newFile("taken");
		assertNull(E2eRequest.fromForm(notUbf.getPath(), "missing.json", "1", aFile.getPath(), problems));
		assertEquals(Arrays.asList("problemNotUbf", "problemPopulation", "problemOutDirIsFile"), problems);
	}

	@Test
	public void aRunFolderThatHoldsFilesIsRefused() throws IOException {
		File ubf = tmp.newFile("v.ubf");
		File population = tmp.newFile("v.population.json");
		File used = tmp.newFolder("used");
		new File(used, "run.json").createNewFile();
		File empty = tmp.newFolder("empty");
		List<String> problems = new ArrayList<String>();
		assertNull(E2eRequest.fromForm(ubf.getPath(), population.getPath(), "1", used.getPath(), problems));
		assertEquals(Collections.singletonList("problemOutDirNotEmpty"), problems);
		problems.clear();
		assertNotNull(E2eRequest.fromForm(ubf.getPath(), population.getPath(), "1", empty.getPath(), problems));
	}

	@Test
	public void everyProblemKeyHasEnglishAndPortugueseText() {
		ResourceBundle en = ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH);
		ResourceBundle pt = ResourceBundle.getBundle(Resources.class.getName(), new Locale("pt"));
		assertEquals(Collections.list(en.getKeys()).size(), Collections.list(pt.getKeys()).size());
		for (String key : Collections.list(en.getKeys())) {
			assertFalse(key, pt.getString(key).isEmpty());
		}
		assertTrue(en.getString("dialogTitle").contains("preview"));
		assertTrue(pt.getString("dialogTitle").contains("prévia"));
	}

	/**
	 * #2712: UnBBayes adds the window to the desktop, which selects it, before it asks for the open MTheory. The one to propose is that of the
	 * topmost window under it that has one (#3024). On the core's own desktop pane, without a display: Swing selects only a window that shows, so
	 * these say they do.
	 */
	@Test
	public void theOpenMTheoryIsProposed() throws Exception {
		unbbayes.gui.MDIDesktopPane desktop = new unbbayes.gui.MDIDesktopPane();
		LearningModule module = new LearningModule() {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isShowing() {
				return true;
			}
		};
		desktop.add(module);
		assertNull("no other window open", LearningModule.openMTheory(desktop));
		FileWindow other = new FileWindow(tmp.newFile("other.ubf")), vehicle = new FileWindow(tmp.newFile("vehicle.UBF"));
		desktop.add(other);
		desktop.add(vehicle);
		module.moveToFront();
		assertEquals(vehicle.getFile(), LearningModule.openMTheory(desktop));
		other.moveToFront(); // the user goes to the other model, and back to the window
		module.moveToFront();
		assertEquals(other.getFile(), LearningModule.openMTheory(desktop));
		for (File not : new File[] { tmp.newFile("asia.net"), null }) { // another kind of file, and a model that was never saved
			desktop.add(new FileWindow(not));
			assertEquals(String.valueOf(not), other.getFile(), LearningModule.openMTheory(desktop));
		}
	}

	/** A window with a file, as File &rarr; Open leaves one. */
	/** #4872: a model of a run opens without its file, so that <i>Save</i> can't write over what the run learned. */
	@Test
	public void aModelOfARunOpensWithoutItsFile() throws Exception {
		FileWindow window = new FileWindow(tmp.newFile("learned.ubf"));
		ResultsView.asNewModel(window, "flights, learned");
		assertNull(window.getFile());
		assertEquals("flights, learned", window.getTitle());
		assertEquals("flights, learned", window.getClientProperty("unbbayes.exampleTitle")); // what names its tab in the window of 5.0
	}

	/** A first save that fails puts the window back without a file; the classic editor's window then reads the property. */
	@Test
	public void theClassicWindowKeepsItsNameWhenTheFileIsTakenBack() throws Exception {
		unbbayes.gui.mebn.MEBNNetworkWindow window = new unbbayes.gui.mebn.MEBNNetworkWindow(new unbbayes.prs.mebn.MultiEntityBayesianNetwork("m"));
		ResultsView.asNewModel(window, "flights, learned");
		window.setFile(null);
		assertEquals("flights, learned", window.getTitle());
	}

	static final class FileWindow extends unbbayes.util.extension.UnBBayesModule {
		private static final long serialVersionUID = 1L;

		FileWindow(File file) {
			setTitle(String.valueOf(file));
			setFile(file);
		}

		@Override
		public boolean isShowing() {
			return true;
		}

		@Override
		public unbbayes.util.extension.UnBBayesModule openFile(File file) {
			return this;
		}

		@Override
		public String getModuleName() {
			return "file window";
		}

		public unbbayes.io.BaseIO getIO() {
			return null;
		}

		public unbbayes.prs.Graph getPersistingGraph() {
			return null;
		}
	}

	/**
	 * #2712: MessageFormat takes a single apostrophe for a quote and then shows {0} as it is. So each text with a placeholder must show its values,
	 * and a text without one, which is not formatted, must not have a doubled apostrophe. The Quality and Ask pages format all of their texts (#3021, #3023).
	 */
	@Test
	public void everyTextWithAPlaceholderShowsItsValues() {
		for (java.util.ListResourceBundle texts : new java.util.ListResourceBundle[] { new Resources(),
				new unbbayes.learning.mebn.gui.resources.Resources_pt() }) {
			int formatted = 0;
			for (String key : Collections.list(texts.getKeys())) {
				String text = texts.getString(key);
				String where = texts.getClass().getSimpleName() + " " + key;
				boolean quality = key.startsWith("quality.") || key.startsWith("ask.") || key.startsWith("review.") || key.startsWith("compare.");
				if (!quality && !text.contains("{0")) {
					assertFalse(where, text.contains("''"));
					continue;
				}
				formatted += quality ? 0 : 1;
				java.text.Format[] formats = new java.text.MessageFormat(text).getFormatsByArgumentIndex();
				Object[] values = new Object[formats.length];
				String plain = text.replace("''", "'");
				for (int i = 0; i < values.length; i++) {
					values[i] = formats[i] == null ? (Object) ("VALUE" + i) : (Object) (i + 2); // a number, or a choice by number
					plain = plain.replace("{" + i + "}", "VALUE" + i).replace("{" + i + ",number}", String.valueOf(i + 2));
				}
				String shown = java.text.MessageFormat.format(text, values);
				assertFalse(where + ": " + shown, shown.contains("{") || shown.contains("''"));
				if (!plain.contains(",choice,")) {
					assertEquals(where, plain, shown);
				}
			}
			assertEquals(texts.getClass().getSimpleName(), 187, formatted);
		}
	}

	/** The install command the plug-in shows names this plug-in's own release tag, not main (release prep of 0.2.0, #1761). */
	@Test
	public void installCommandNamesThePluginsReleaseTag() throws IOException {
		String xml = new String(Files.readAllBytes(new File("plugins/unbbayes.learning.mebn/plugin.xml").toPath()), "UTF-8");
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("<plugin id=\"unbbayes.learning.mebn\" version=\"([^\"]+)\"")
				.matcher(xml);
		assertTrue("plugin.xml has a version", m.find());
		// the release's file, not the source: Git on Windows can't check out the repository's longest paths (#2852)
		String file = ProgramFile.RELEASES + m.group(1) + "/mebn_learning-" + m.group(1) + "-py3-none-any.whl";
		String readme = new String(Files.readAllBytes(new File("plugins/unbbayes.learning.mebn/README.txt").toPath()), "UTF-8");
		for (String text : new String[] {
				ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH).getString("notFoundText"),
				ResourceBundle.getBundle(Resources.class.getName(), new Locale("pt")).getString("notFoundText"), readme }) {
			assertTrue(text, text.contains("uv tool install " + file));
			assertTrue(text, text.contains("pipx install " + file));
			assertFalse(text, text.contains("git+"));
		}
		for (Locale l : new Locale[] { Locale.ENGLISH, new Locale("pt") }) { // the line to copy on the window's start page
			assertEquals("uv tool install " + file, ResourceBundle.getBundle(Resources.class.getName(), l).getString("installLine"));
		}
	}

	/**
	 * The tutorial links of the "not found" dialog and of the window's start page (#3025), in each language, name a page of
	 * the docs and one of its headings (#2583), and the window's <i>Help</i> opens the same page as its start page. The PT
	 * link once named a page that had been renamed, so the dialog would have linked a 404. The site path after {@code /unbbayes/} is {@code docs/<path>.md}, and the anchor is the slug MkDocs gives a {@code ## }
	 * heading (mkdocs.yml: pymdownx slugify, lower case).
	 */
	@Test
	public void tutorialLinkNamesAnExistingPageAndHeading() throws Exception {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			ResourceBundle words = ResourceBundle.getBundle(Resources.class.getName(), locale);
			assertEquals(words.getString("helpUrl"), words.getString("installUrl").replaceFirst("#.*", ""));
			for (String key : new String[] { "tutorialUrl", "installUrl" }) {
				namesAPageAndHeading(words.getString(key));
			}
		}
	}

	private static void namesAPageAndHeading(String url) throws Exception {
		java.net.URI uri = new java.net.URI(url);	// the dialog opens it as a URI: it must parse as written
		String prefix = "/unbbayes/";
		assertTrue(url, uri.getPath().startsWith(prefix) && uri.getPath().endsWith("/"));
		String page = uri.getPath().substring(prefix.length(), uri.getPath().length() - 1);
		File md = new File("../../docs/" + page + ".md");
		assertTrue(url + ": no page " + md, md.isFile());
		assertNotNull(url + ": the link names a heading", uri.getFragment());
		List<String> slugs = new ArrayList<String>();
		for (String line : Files.readAllLines(md.toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
			if (line.startsWith("## ")) {
				slugs.add(slug(line.substring(3)));
			}
		}
		assertTrue(url + ": no heading of " + md + " has the slug " + uri.getFragment() + " " + slugs,
				slugs.contains(uri.getFragment()));
	}

	/** The slug pymdownx gives a heading with {@code case: lower}: lower case, word characters, hyphens and spaces kept, spaces as hyphens. */
	static String slug(String heading) {
		return heading.trim().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}_\\- ]", "").replace(' ', '-');
	}

	@Test
	public void slugMatchesTheSitesAnchors() {
		assertEquals("what-you-need", slug("What you need"));
		assertEquals("o-que-você-precisa", slug("O que você precisa"));
		assertEquals("3-read-the-report", slug("3. Read the report"));
	}

	@Test
	public void defaultRunFolderSitsNextToTheMTheoryAndSkipsUsedOnes() throws IOException {
		File ubf = new File(tmp.getRoot(), "Vehicle.UBF");
		File first = new File(tmp.getRoot(), "Vehicle-learned-seed42");
		assertEquals(first, E2eRequest.defaultOutDir(ubf, " 42"));
		assertTrue(first.mkdir());
		assertEquals("an empty folder is still free", first, E2eRequest.defaultOutDir(ubf, "42"));
		new File(first, "run.json").createNewFile();
		assertEquals(new File(tmp.getRoot(), "Vehicle-learned-seed42-2"), E2eRequest.defaultOutDir(ubf, "42"));
	}

	@Test
	public void defaultPopulationIsTheSiblingPopulationFile() throws IOException {
		File ubf = new File(tmp.getRoot(), "vehicle-identification.ubf");
		assertNull(E2eRequest.defaultPopulation(ubf));
		File population = tmp.newFile("vehicle-identification.population.json");
		assertEquals(population, E2eRequest.defaultPopulation(ubf));
	}

	// ---- finding mebn-learning

	@Test
	public void settingComesBeforePath() throws IOException {
		File onPath = executable(tmp.newFolder("bin"), "mebn-learning");
		File chosen = executable(tmp.newFolder("chosen"), "my-mebn-learning");
		ProgramLocator locator = new ProgramLocator(prefs, onPath.getParent(), false);
		assertEquals(onPath, locator.locate());
		locator.setSetting(chosen.getPath());
		assertEquals(chosen, locator.locate());
		locator.setSetting("  ");
		assertNull(locator.getSetting());
		assertEquals(onPath, locator.locate());
	}

	@Test
	public void aSettingThatIsGoneFallsBackToPath() throws IOException {
		File onPath = executable(tmp.newFolder("bin"), "mebn-learning");
		ProgramLocator locator = new ProgramLocator(prefs, File.pathSeparator + onPath.getParent(), false);
		locator.setSetting(new File(tmp.getRoot(), "removed").getPath());
		assertEquals(onPath, locator.locate());
	}

	@Test
	public void notFoundIsNull() throws IOException {
		tmp.newFile("mebn-learning"); // not executable: a file that can't run is not the program
		assertNull(new ProgramLocator(prefs, tmp.getRoot().getPath(), false).locate());
		assertNull(new ProgramLocator(prefs, null, false).locate());
	}

	@Test
	public void windowsRunsOnlyTheExe() throws IOException {
		File scripts = tmp.newFolder("scripts");
		File exe = executable(scripts, "mebn-learning.exe");
		assertEquals(exe, new ProgramLocator(prefs, scripts.getPath(), true).locate());
		assertNull(new ProgramLocator(prefs, scripts.getPath(), false).locate());
	}

	/**
	 * Java starts a batch file through cmd.exe, which reads & | ^ % in the chosen file paths as commands (BatBadBut). On
	 * Windows only an .exe runs, after Windows' own name normalization, so the other spellings of a batch file and an
	 * alternate data stream are refused too, as the setting and on PATH (#2735, the Uber TL's ruling).
	 */
	@Test
	public void windowsRunsNothingButAnExe() throws IOException {
		File scripts = tmp.newFolder("scripts");
		String[] refused = { "mebn-learning.cmd", "mebn-learning.BAT", "mebn-learning.cmd.", "mebn-learning.bat ",
				"mebn-learning.cmd::$DATA", "mebn-learning.com", "mebn-learning.exe.cmd", "mebn-learning" };
		for (String name : refused) {
			File f = executable(scripts, name);
			ProgramLocator windows = new ProgramLocator(prefs, scripts.getPath(), true);
			assertTrue(name, windows.refuses(f.getPath()));
			windows.setSetting(f.getPath());
			assertNull("not run as the setting: " + name, windows.locate());
		}
		ProgramLocator windows = new ProgramLocator(prefs, scripts.getPath(), true);
		windows.setSetting(null);
		assertNull("none of them is found on PATH", windows.locate());
		File exe = executable(scripts, "mebn-learning.exe");
		assertEquals(exe, windows.locate());
		File upper = executable(tmp.newFolder("upper"), "MEBN-LEARNING.EXE");
		windows.setSetting(upper.getPath());
		assertEquals(upper, windows.locate());
		windows.setSetting(null);

		// the string rule, the same on every platform
		for (String ok : new String[] { "mebn-learning.exe", "MEBN-LEARNING.EXE", "C:\\tools\\mebn-learning.exe",
				" C:/tools/mebn-learning.Exe ", "\\\\server\\share\\mebn-learning.exe", "C:\\a.cmd\\mebn-learning.exe" }) {
			assertTrue(ok, ProgramLocator.isWindowsExe(ok));
		}
		for (String bad : new String[] { null, "", ".exe", "C:\\tools\\mebn-learning.cmd.", "C:\\tools\\mebn-learning.bat . ",
				"C:\\tools\\mebn-learning.cmd::$DATA", "C:\\tools\\mebn-learning.exe:x.cmd", "C:\\tools\\mebn-learning.com",
				"C:\\tools\\mebn-learning.exe\\", "1:\\mebn-learning.exe", "\\\\?\\C:\\tools\\mebn-learning.exe" }) {
			assertFalse(String.valueOf(bad), ProgramLocator.isWindowsExe(bad));
		}
		// a device path is refused as a fail-safe, and the dialog then asks for the normal path (problemDevicePath)
		for (String device : new String[] { "\\\\?\\C:\\tools\\mebn-learning.exe", " \\\\.\\C:\\tools\\mebn-learning.exe",
				"//?/C:/tools/mebn-learning.exe", "\\\\?\\UNC\\server\\share\\mebn-learning.exe", "\\\\.\\pipe\\x.exe",
				"\\\\?\\GLOBALROOT\\Device\\HarddiskVolume1\\tools\\mebn-learning.exe", "\\\\?\\C:\\tools\\mebn-learning.exe." }) {
			assertFalse(device, ProgramLocator.isWindowsExe(device));
			assertTrue(device, ProgramLocator.isDevicePath(device));
		}
		assertFalse(ProgramLocator.isDevicePath("C:\\tools\\mebn-learning.exe"));
		assertFalse(ProgramLocator.isDevicePath("\\\\server\\share\\mebn-learning.exe"));
		assertFalse(ProgramLocator.isDevicePath(null));

		ProgramLocator unix = new ProgramLocator(prefs, null, false);
		File cmd = new File(scripts, "mebn-learning.cmd");
		assertFalse("elsewhere a .cmd is a plain executable", unix.refuses(cmd.getPath()));
		unix.setSetting(cmd.getPath());
		assertEquals(cmd, unix.locate());
	}

	// ---- the report

	@Test
	public void reportMarkdownBecomesEscapedHtml() {
		String html = MarkdownHtml.toHtml("# Report <x>\n\nText with `code` and **bold**.\n\n"
				+ "| arcs | in both |\n|---|---|\n| A&B | 3 |\n\n- one\n- two\n");
		assertTrue(html, html.contains("<h1>Report &lt;x&gt;</h1>"));
		assertTrue(html, html.contains("<p>Text with <code>code</code> and <b>bold</b>.</p>"));
		assertTrue(html, html.contains("<tr><th>arcs</th><th>in both</th></tr><tr><td>A&amp;B</td><td>3</td></tr>"));
		assertTrue(html, html.contains("<ul><li>one</li><li>two</li></ul>"));
		assertFalse(html, html.contains("---"));
	}

	// ---- running the fake mebn-learning

	@Test
	public void doneRunHasAllThreeFiles() throws IOException {
		Result r = run("ok");
		assertEquals(PipelineRun.Status.DONE, r.outcome.getStatus());
		assertTrue(r.outcome.getFolder().learned().isFile());
		assertTrue(r.outcome.getFolder().reportMarkdown().isFile());
		// the fake echoes the e2e arguments it was given, one argument each (no shell)
		// (a JVM may print "Picked up JAVA_TOOL_OPTIONS" first, so look for the echo)
		String echo = null;
		for (String line : r.lines) {
			if (line.startsWith("fake mebn-learning ")) {
				echo = line;
			}
		}
		assertNotNull(r.lines.toString(), echo);
		assertTrue(echo, echo.startsWith("fake mebn-learning e2e --mtheory "));
		assertTrue(echo, echo.endsWith(" --population " + new File(tmp.getRoot(), "a population.json").getAbsolutePath() + " --seed 3 --out "
				+ r.out.getAbsolutePath() + " " + String.join(" ", PipelineRun.ownJava(new File(System.getProperty("java.home"))))));
	}

	@Test
	public void failedRunKeepsItsExitCodeAndErrorOutput() throws IOException {
		Result r = run("fail");
		assertEquals(PipelineRun.Status.FAILED, r.outcome.getStatus());
		assertEquals(3, r.outcome.getExitCode());
		assertTrue(r.lines.toString(), r.lines.contains("error: the fake failed on purpose"));
	}

	@Test
	public void missingFilesAreNamed() throws IOException {
		Result r = run("partial");
		assertEquals(PipelineRun.Status.MISSING, r.outcome.getStatus());
		assertEquals(Arrays.asList(r.outcome.getFolder().learned(), r.outcome.getFolder().reportMarkdown()),
				r.outcome.getMissing());
	}

	@Test
	public void programThatCannotStart() throws IOException {
		E2eRequest req = request();
		PipelineRun.Outcome o = new PipelineRun(req,
				Collections.singletonList(new File(tmp.getRoot(), "no-such-program").getPath())).run(sink(new ArrayList<String>()));
		assertEquals(PipelineRun.Status.START_FAILED, o.getStatus());
		assertNotNull(o.getError());
	}

	@Test(timeout = 60000)
	public void cancelEndsTheProcessTree() throws Exception {
		Assume.assumeTrue("ProcessHandle needs Java 9 or later", hasProcessHandle());
		E2eRequest req = request();
		final PipelineRun run = new PipelineRun(req, fake("tree"));
		final List<String> lines = Collections.synchronizedList(new ArrayList<String>());
		final CountDownLatch bothStarted = new CountDownLatch(2);
		final AtomicReference<PipelineRun.Outcome> outcome = new AtomicReference<PipelineRun.Outcome>();
		Thread t = new Thread(new Runnable() {
			public void run() {
				outcome.set(run.run(new PipelineProcess.LineSink() {
					public void line(String line) {
						lines.add(line);
						if (line.startsWith("pid ") || line.startsWith("parent ")) {
							bothStarted.countDown();
						}
					}
				}));
			}
		});
		t.start();
		assertTrue("the fake and its child started: " + lines, bothStarted.await(45, TimeUnit.SECONDS));
		long parent = -1;
		long child = -1;
		synchronized (lines) {
			for (String l : lines) {
				if (l.startsWith("parent ")) {
					parent = Long.parseLong(l.substring(7).trim());
				} else if (l.startsWith("pid ")) {
					child = Long.parseLong(l.substring(4).trim());
				}
			}
		}
		assertTrue(isAlive(child));
		run.cancel();
		t.join(20000);
		assertEquals(PipelineRun.Status.CANCELLED, outcome.get().getStatus());
		long deadline = System.currentTimeMillis() + 10000;
		while ((isAlive(child) || isAlive(parent)) && System.currentTimeMillis() < deadline) {
			Thread.sleep(50);
		}
		assertFalse("the child " + child + " was ended", isAlive(child));
		assertFalse("the fake " + parent + " was ended", isAlive(parent));
	}

	/** #3994: UnBBayes keeps the program's input open while it lives. When it is ended by force, the input ends, and with that the program stops. */
	@Test(timeout = 60000)
	public void theProgramsInputEndsWithUnBBayes() throws Exception {
		final File ended = new File(tmp.getRoot(), "ended");
		List<String> argv = new ArrayList<String>(fake("starter"));
		argv.add(ended.getPath());
		Process starter = new ProcessBuilder(argv).redirectErrorStream(true).start();
		try {
			BufferedReader said = new BufferedReader(new InputStreamReader(starter.getInputStream(), "UTF-8"));
			String line;
			do {
				line = said.readLine();
				assertNotNull("the program never started", line);
			} while (!line.startsWith("told "));
			assertEquals("told 1", line);
			Thread.sleep(500);
			assertFalse("the input ended while the starter was there", ended.exists());
		} finally {
			starter.destroyForcibly();
		}
		assertEquals("ended, told 1", content(ended));
	}

	/** uv and other programs that aren't ours get an input that has ended, and don't hear of the variable. */
	@Test(timeout = 60000)
	public void anotherProgramGetsNoInput() throws Exception {
		File ended = new File(tmp.getRoot(), "ended");
		List<String> argv = new ArrayList<String>(fake("input"));
		argv.add(ended.getPath());
		assertEquals(0, new PipelineProcess(argv, null, false).run(sink(new ArrayList<String>())));
		assertEquals("ended, told null", content(ended));
	}

	// ---- helpers

	/** What is in a file, once it is there and written. The test's time limit ends a wait for nothing. */
	private static String content(File file) throws Exception {
		while (!file.isFile() || file.length() == 0) {
			Thread.sleep(50);
		}
		return new String(Files.readAllBytes(file.toPath()), "UTF-8");
	}

	private static final class Result {
		PipelineRun.Outcome outcome;
		List<String> lines;
		File out;
	}

	private Result run(String mode) throws IOException {
		E2eRequest req = request();
		Result r = new Result();
		r.lines = new ArrayList<String>();
		r.out = req.getOutDir();
		r.outcome = new PipelineRun(req, fake(mode)).run(sink(r.lines));
		return r;
	}

	private E2eRequest request() throws IOException {
		File ubf = new File(tmp.getRoot(), "original in a folder.ubf");
		File population = new File(tmp.getRoot(), "a population.json");
		if (!ubf.isFile()) {
			Files.write(ubf.toPath(), "x".getBytes("UTF-8"));
			Files.write(population.toPath(), "{}".getBytes("UTF-8"));
		}
		return new E2eRequest(ubf, population, 3, new File(new File(tmp.getRoot(), "runs"), "run 1"));
	}

	/** The fake's command prefix: this JVM's java, the test class path, the fake's class and its mode. */
	static List<String> fake(String mode) {
		return Arrays.asList(FakeMebnLearning.java(), "-cp", System.getProperty("java.class.path"),
				FakeMebnLearning.class.getName(), mode);
	}

	private static PipelineProcess.LineSink sink(final List<String> lines) {
		return new PipelineProcess.LineSink() {
			public void line(String line) {
				lines.add(line);
			}
		};
	}

	private static File executable(File dir, String name) throws IOException {
		File f = new File(dir, name);
		Files.write(f.toPath(), "#!/bin/sh\n".getBytes("UTF-8"));
		assertTrue(f.setExecutable(true));
		return f;
	}

	private static boolean hasProcessHandle() {
		try {
			Class.forName("java.lang.ProcessHandle");
			return true;
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	/** ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false), by reflection (the tests compile for Java 8). */
	private static boolean isAlive(long pid) throws Exception {
		Class<?> ph = Class.forName("java.lang.ProcessHandle");
		Object optional = ph.getMethod("of", long.class).invoke(null, pid);
		Method isPresent = optional.getClass().getMethod("isPresent");
		if (!(Boolean) isPresent.invoke(optional)) {
			return false;
		}
		Object handle = optional.getClass().getMethod("get").invoke(optional);
		return (Boolean) ph.getMethod("isAlive").invoke(handle);
	}
}
