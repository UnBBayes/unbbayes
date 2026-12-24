package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.resources.Resources;
import unbbayes.learning.mebn.gui.resources.Resources_pt;

/**
 * The pages <i>Data</i> and <i>Edit keys…</i> (#3019), headless. {@link FakeMebnLearning} plays back what the real {@code check-data} said about small
 * tables; choices that the page shouldn't make have no answer, and fail.
 */
public class OwnTablesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final ResourceBundle words = ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH);
	private Preferences prefs;
	private LearningWindow w;

	@Before
	public void setUp() throws Exception {
		prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
		File bin = tmp.newFolder("bin");
		File program = new File(bin, System.getProperty("os.name").startsWith("Windows") ? "mebn-learning.exe" : "mebn-learning");
		assertTrue(program.createNewFile() && program.setExecutable(true));
		w = window(bin);
	}

	private LearningWindow window(final File bin) throws Exception {
		return on(new Callable<LearningWindow>() {
			public LearningWindow call() {
				WindowHost host = (WindowHost) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { WindowHost.class },
						(proxy, method, args) -> null);
				LearningWindow made = new LearningWindow(words, host, new ProgramLocator(prefs, bin.getPath(), System.getProperty("os.name").startsWith("Windows")), new RunFolders(new File(tmp.getRoot(), "runs.jsonl")));
				made.places = new File(tmp.getRoot(), "places");
				return made;
			}
		});
	}

	@After
	public void tearDown() throws Exception {
		on(() -> {
			w.close();
			return null;
		});
		until(() -> now() == null); // the program has ended, and the folder can be removed
		until(() -> !words.getString("readingRuns").equals(((JLabel) Ui.named(((Container) startPage()), "startStatus")).getText()));
		prefs.removeNode();
	}

	private Component startPage() throws Exception {
		java.lang.reflect.Field f = LearningWindow.class.getDeclaredField("start");
		f.setAccessible(true);
		return (Component) f.get(w);
	}

	private static <T> T on(Callable<T> what) throws Exception {
		FutureTask<T> task = new FutureTask<T>(what);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	private static void until(Callable<Boolean> what) throws Exception {
		long deadline = System.currentTimeMillis() + 45000;
		while (!on(what)) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			Thread.sleep(10);
		}
	}

	/** Opens tables that the fake program has answers about. */
	private void open(String name, String mode) throws Exception {
		File source = new File(tmp.getRoot(), name);
		if (source.mkdir()) {
			InputStream recorded = OwnTablesTest.class.getResourceAsStream("check-data.json");
			for (Object file : new JSONObject(new JSONTokener(recorded)).getJSONObject(name).getJSONArray("files")) {
				assertTrue(new File(source, (String) file).createNewFile());
			}
			recorded.close();
		}
		on(() -> {
			w.fake = LearnMTheoryTest.fake(mode);
			StartPage start = (StartPage) startPage();
			start.asker = (over, title, proposed, filter, extensions) -> source;
			start.chooseTables(w, false);
			return null;
		});
	}

	private void open(String name) throws Exception {
		open(name, "tables");
		read();
	}

	/** Waits until the program has answered, also a question of <i>Edit keys…</i>. */
	private void read() throws Exception {
		until(() -> {
			String status = ((JLabel) Ui.named(w, "status")).getText();
			return !status.endsWith("\u2026"); // Reading Sale, 2 of 3… and Counting…
		});
	}

	private void click(String name) throws Exception {
		on(() -> {
			AbstractButton b = (AbstractButton) Ui.named(w, name);
			assertNotNull(name, b);
			assertTrue(name, b.isEnabled());
			b.doClick(0);
			return null;
		});
		read();
	}

	private boolean canClick(String name) throws Exception {
		return on(() -> Ui.named(w, name) != null && Ui.named(w, name).isEnabled());
	}

	private boolean picked(String name) throws Exception {
		return on(() -> ((AbstractButton) Ui.named(w, name)).isSelected());
	}

	private void pick(String combo, String value) throws Exception {
		on(() -> {
			((JComboBox<?>) Ui.named(w, combo)).setSelectedItem(value);
			return null;
		});
		read();
	}

	private String text(String name) throws Exception {
		return on(() -> {
			Component c = Ui.named(w, name);
			return c == null ? null : plain(((JLabel) c).getText());
		});
	}

	private static String plain(String html) {
		return html.replace("<br><br>", "\n").replaceAll("<[^>]*>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
	}

	/** @return every text of the page, one in a line */
	private String page() throws Exception {
		return on(() -> texts(w, new StringBuilder()).toString());
	}

	private static StringBuilder texts(Container c, StringBuilder s) {
		for (Component child : c.getComponents()) {
			String text = child instanceof JLabel ? ((JLabel) child).getText() : child instanceof AbstractButton ? ((AbstractButton) child).getText() : null;
			if (text != null) {
				s.append(plain(text)).append('\n');
			}
			if (child instanceof Container) {
				texts((Container) child, s);
			}
		}
		return s;
	}

	private void assertHas(String... texts) throws Exception {
		String page = page();
		for (String t : texts) {
			assertTrue("\"" + t + "\" in:\n" + page, page.contains(t));
		}
	}

	private List<String> rows(String table) throws Exception {
		return on(() -> {
			JTable t = (JTable) Ui.named(w, table);
			List<String> rows = new ArrayList<String>();
			for (int i = 0; i < t.getRowCount(); i++) {
				StringBuilder row = new StringBuilder();
				for (int c = 0; c < t.getColumnCount(); c++) {
					row.append(c == 0 ? "" : " | ").append(t.getValueAt(i, c));
				}
				rows.add(row.toString());
			}
			return rows;
		});
	}

	/** @return the folder where the choices for the open tables are kept */
	/** @return the folder where the program writes now, or null when no check has one */
	private File now() {
		File[] all = place().listFiles((dir, name) -> name.startsWith("now-"));
		return all == null || all.length == 0 ? null : all[0];
	}

	private File place() {
		File[] all = new File(tmp.getRoot(), "places").listFiles();
		return all == null || all.length == 0 ? new File(tmp.getRoot(), "no place") : all[0];
	}

	private JSONObject saved() throws Exception {
		return new JSONObject(new String(Files.readAllBytes(new File(place(), "my-choices.json").toPath()), StandardCharsets.UTF_8));
	}

	private String step() throws Exception {
		return on(() -> w.getStep().getId());
	}

	// ---- Data

	@Test
	public void goodTablesAreListedWithTheirLinks() throws Exception {
		open("plain");
		assertEquals(Arrays.asList("Shop | 6 | Size | \u2013", "Sale | 40 | Paid | Shop"), rows("tables"));
		assertEquals("2 tables, 46 rows. Nothing to fix.", text("status"));
		assertHas("2 CSV files \u00b7 keys read from database.json", "How the tables link");
		// the first table to look at is the one with something to know about its link
		assertEquals("Sale", text("inspected"));
		assertEquals("40 rows \u00b7 key: id", text("aboutTable"));
		assertEquals("6.7 rows of Sale for each row of Shop on average, 35 at most.", text("link0"));
		assertTrue(text("many.Shop"), text("many.Shop").startsWith("1 of 6 rows of Shop links more than about "));
		assertTrue(text("many.Shop"), text("many.Shop").contains(" rows of Sale, 35 at most. The learner may still find an arc across that link."));
		LinkMap map = on(() -> (LinkMap) Ui.named(w, "map"));
		assertTrue("the table it points at is on its left", map.placeOf("Shop").getMaxX() < map.placeOf("Sale").getMinX());
		on(() -> {
			Rectangle2D shop = map.placeOf("Shop");
			map.dispatchEvent(new java.awt.event.MouseEvent(map, java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, (int) shop.getCenterX(), (int) shop.getCenterY(), 1, false));
			return null;
		});
		assertEquals("a click in the picture", "Shop", text("inspected"));
		assertEquals("and the list goes along", Integer.valueOf(0), on(() -> ((JTable) Ui.named(w, "tables")).getSelectedRow()));
		on(() -> {
			((JTable) Ui.named(w, "tables")).setRowSelectionInterval(1, 1);
			return null;
		});
		assertEquals("a row of the list", "Sale", text("inspected"));
		click("main");
		assertEquals("own.columns", step());
		assertFalse("nothing was chosen", saved().getJSONArray("choices").length() > 0);
	}

	/** In the words of {@code check-data} (#3560). */
	@Test
	public void aProposedLinkSaysWhatWaitsAndBothWaysOut() throws Exception {
		open("unlinked");
		on(() -> {
			((JTable) Ui.named(w, "tables")).setRowSelectionInterval(2, 2);
			return null;
		});
		assertEquals("We think Repair.Machine names a row of Machine.\nUntil you decide, the link isn't used and Machine isn't learned.\n"
				+ "If it isn't a link, Machine is learned as an ordinary column, with its 6 values.", text("link0"));
		assertTrue(text("link1"), text("link1").endsWith("If it isn't a link, Owner is learned as an ordinary column, with its 5 most frequent values. The 3 others become \u201cother\u201d."));
		assertEquals("no link is used yet", "2 links wait for your decision. Until then, nothing in one table can explain another.", text("dataLine"));
		assertEquals("3 tables, 30 rows. 2 links wait for a decision.", text("status"));
		assertTrue("the user can go on without deciding", canClick("main"));
		assertEquals("Repair | 16 | Cost | Machine (proposed), Owner (proposed)", rows("tables").get(2));
		click("decideLink1");
		assertHas("Keys of Repair", "Machine (proposed)", "Owner (proposed)");
		click("cancelKeys");
		assertHas("Your tables");
		click("decideLinks");
		assertHas("Keys of Repair");
		click("main");
		until(() -> Ui.named(w, "keysPage") == null && Ui.named(w, "dataLine") != null && ((AbstractButton) Ui.named(w, "main")).isEnabled());
		assertEquals("both links hold now", "Check that every table is here and that the links between them are right.", text("dataLine"));
		assertNull(on(() -> Ui.named(w, "decideLinks")));
	}

	@Test
	public void aColumnInTwoProposedLinksIsFreeOnlyWithoutBoth() throws Exception {
		JSONArray links;
		try (InputStream recorded = OwnTablesTest.class.getResourceAsStream("check-data.json")) {
			links = new JSONObject(new JSONTokener(recorded)).getJSONObject("twolinks").getJSONArray("answers").getJSONObject(0).getJSONObject("check").getJSONArray("links");
		}
		DataWords say = new DataWords(words, Locale.ENGLISH), diga = new DataWords(new Resources_pt(), new Locale("pt"));
		String both = "so it is learned only if you give up both. Then Machine is learned as an ordinary column, with its 6 values.";
		assertEquals("We think Repair.Machine names a row of Machine.\nUntil you decide, the link isn't used.\n"
				+ "If it isn't a link, Machine is also in the proposed link to Reading, " + both, say.about(links.getJSONObject(0), null));
		String second = say.about(links.getJSONObject(1), null);
		assertTrue(second, second.contains("the link isn't used and Day isn't learned.\nIf it isn't a link, Machine is also in the proposed link to Machine, " + both + " Day is learned"));
		String pt = diga.about(links.getJSONObject(0), null);
		assertTrue(pt, pt.contains("Machine também está na ligação proposta para Reading, então só é aprendida se você desistir das duas."));
	}

	/** The program copies every row used, and what it found holds whole rows, also of columns that the user leaves out later. A run folder is made to be shared, so they never go there. */
	@Test
	public void theFirstRowsStayInTheUsersOwnFolderAndGoWithThePage() throws Exception {
		assertEquals(new File(System.getProperty("user.home"), ".unbbayes/mebn-learning-checks"), TablesCheck.places());
		open("plain");
		File found = new File(now(), "a/check.json");
		assertTrue(new String(Files.readAllBytes(found.toPath()), StandardCharsets.UTF_8).contains("\"first\""));
		assertFalse("the program's copy of all the rows is gone at once", new File(now(), "a/data").exists());
		assertEquals("nothing is written beside the tables", 3, new File(tmp.getRoot(), "plain").list().length);
		on(() -> {
			w.close();
			return null;
		});
		until(() -> now() == null);
		assertEquals("only the choices are kept", Arrays.asList("my-choices.json"), Arrays.asList(place().list()));
	}

	@Test
	public void eachProblemHasItsChoicesAndShowsWhoIsLeftOut() throws Exception {
		open("gaps");
		assertEquals("3 things need a decision. The usual choice is already picked.", text("dataLine"));
		assertEquals("3 things to check in Sale.", text("status"));
		assertHas("2 rows of Sale have no Shop", "1 row of Sale names a row of Shop that isn't there", "2 rows of Sale have no Paid", "Leave that row out", "Leave those 2 rows out",
				"Keep them, and don't use this link at all", "Learn \u201cmissing\u201d as a state of its own", "Don't learn this column");
		assertEquals("Shop says s9 in 1 row, and Shop has no such row.", text("problemText1"));
		assertTrue(picked("choice0.leave-rows-out") && picked("choice1.leave-rows-out") && picked("choice2.learn-missing"));
		assertHas("3 rows of Line belong to 3 rows of Sale left out.");
		assertNotNull("a large difference turns the card to the warning colours", on(() -> Ui.named(w, "consequencesWarning")));
		assertEquals("Almost all of the rows left out have Paid card. Of the rows kept, 5% do. With so few rows, this can be chance.", text("who.Sale"));
		assertTrue("the usual choices are enough to go on", canClick("main"));

		click("showLeftOut");
		List<String> rows = rows("leftOutRows");
		assertEquals(6, rows.size());
		assertEquals("Sale | 4 | c3 | Shop is empty", rows.get(0));
		click("backToTables");
		click("showTables");
		assertEquals(3, rows("tables").size());
		click("showProblems");

		// Not using a link is one choice about the link, for both of its problems
		click("main");
		assertEquals("own.columns", step());
		click("back");
		click("choice1.drop-link");
		assertTrue(picked("choice0.drop-link") && picked("choice1.drop-link"));
		assertEquals(2, saved().getJSONArray("choices").length());
		assertNull("nothing is left out now", on(() -> Ui.named(w, "showLeftOut")));
		assertFalse("the next step waits for the new choice", canClick("step.own.columns"));
		click("showTables");
		on(() -> {
			((JTable) Ui.named(w, "tables")).setRowSelectionInterval(1, 1);
			return null;
		});
		assertEquals("You chose not to use this link.", text("link0"));

		on(() -> {
			w.showStart();
			return null;
		});
		until(() -> now() == null);
		open("gaps");
		assertTrue("the choices are still there", picked("choice0.drop-link"));
		click("choice0.leave-rows-out");
		assertEquals("the usual choice isn't written down", 0, saved().getJSONArray("choices").length());
		assertTrue(picked("choice1.leave-rows-out"));
	}

	@Test
	public void whatCantBeReadIsNamedWithItsLineAndReason() throws Exception {
		open("broken");
		assertHas("Shop.csv can't be read", "Line 4 of the file: the line has 3 cells and the header has 2", "Read the tables again");
		assertFalse(canClick("main"));
		assertNull("no key can be chosen before the file is right", on(() -> Ui.named(w, "editKeys")));
		assertEquals("The tables can't be learned from yet.", text("status"));
	}

	@Test
	public void aFolderWithNoTablesAsksForAnother() throws Exception {
		open("empty");
		assertHas("There are no CSV files in this folder.");
		assertEquals("nothing is broken", "Choose a folder with one CSV file for each table.", text("dataLine"));
		assertFalse(canClick("main"));
		open("plain");
		on(() -> {
			((StartPage) startPage()).asker = (over, title, proposed, filter, extensions) -> null;
			return null;
		});
		click("chooseAnother");
		assertEquals("a cancelled dialog changes nothing", 2, rows("tables").size());
	}

	@Test
	public void readingSaysWhichTableAndStopsWithThePage() throws Exception {
		open("plain", "tables-wait");
		until(() -> "Reading Sale, 2 of 3\u2026".equals(((JLabel) Ui.named(w, "status")).getText()));
		assertFalse(canClick("main"));
		assertTrue(new File(now(), "asked.json").exists());
		on(() -> {
			w.showStart();
			return null;
		});
		until(() -> now() == null); // removed after the program, which would wait for ten minutes, has ended
	}

	@Test
	public void theSameTablesCanBeOpenedAgainAtOnce() throws Exception {
		for (int i = 0; i < 6; i++) { // a page that is gone cleans up its own files, and none of the next page's
			open("plain");
			assertEquals("time " + i, 2, rows("tables").size());
			until(() -> place().list().length == 2); // the choices, and one folder
			assertTrue("time " + i, new File(now(), "a/check.json").exists());
		}
	}

	/** A program that opens tables and quits as UnBBayes does: nobody closes the page. */
	public static final class Quits {
		public static void main(String[] args) throws Exception {
			TablesCheck check = new TablesCheck(new File(args[0]), new File(args[1]), LearnMTheoryTest.fake(args[2]));
			SwingUtilities.invokeAndWait(check::read);
			while (args[2].endsWith("wait") ? check.getProgress() == null : check.getReading() == null) {
				Thread.sleep(10);
			}
			if ("closed".equals(args[3])) {
				SwingUtilities.invokeAndWait(check::close);
			}
			System.out.println("there " + list(new File(args[1])));
			if ("killed".equals(args[3])) {
				Runtime.getRuntime().halt(0);
			}
			System.exit(0);
		}
	}

	private static List<String> list(File places) {
		List<String> all = new ArrayList<String>();
		for (File home : places.listFiles()) {
			for (String name : home.list()) {
				if (name.startsWith("now-")) {
					all.add(name);
				}
			}
		}
		return all;
	}

	private static String quit(File source, File places, String mode, String how) throws Exception {
		Process p = new ProcessBuilder(FakeMebnLearning.java(), "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"), Quits.class.getName(), source.getPath(), places.getPath(), mode, how)
				.redirectErrorStream(true).start();
		p.getOutputStream().close();
		StringBuilder said = new StringBuilder();
		try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			for (String line = in.readLine(); line != null; line = in.readLine()) {
				said.append(line).append('\n');
			}
		}
		assertEquals(said.toString(), 0, p.waitFor());
		return said.toString();
	}

	/** The program leaves a copy of the user's rows, and only the user may see it, for as long as it is needed. */
	@Test
	public void theCopyGoesWhenUnBBayesEnds() throws Exception {
		File source = tmp.newFolder("plain"), places = new File(tmp.getRoot(), "others");
		for (String how : new String[] { "open", "closed" }) {
			String said = quit(source, places, "tables", how);
			assertTrue(said, said.contains("there ["));
			assertEquals("quit with the page " + how, Collections.emptyList(), list(places));
		}
		quit(source, places, "tables-wait", "open");
		assertEquals("quit while the program reads", Collections.emptyList(), list(places));
		quit(source, places, "tables", "killed");
		assertEquals(1, list(places).size());
		File left = new File(places, places.list()[0]), other = new File(places, "other-1");
		assertTrue(left.renameTo(other));
		final TablesCheck[] next = new TablesCheck[1];
		on(() -> {
			next[0] = new TablesCheck(source, places, LearnMTheoryTest.fake("tables"));
			next[0].read();
			return null;
		});
		until(() -> next[0].getReading() != null);
		assertEquals("what a killed UnBBayes left is removed with the next tables", 0, other.listFiles((d, name) -> name.startsWith("now-")).length);
		CheckPlace.sweep(places);
		assertEquals("but not what this one uses", 1, list(places).size());
		quit(source, places, "tables", "open");
		assertEquals("nor does another UnBBayes remove it", 1, list(places).size());
		if (Files.getFileStore(places.toPath()).supportsFileAttributeView("posix")) {
			assertEquals("rwx------", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(places.toPath())));
		}
		on(() -> {
			next[0].close();
			return null;
		});
		until(() -> list(places).isEmpty());
	}

	@Test
	public void aTrialChangesNothingAndOnlyTheLastOneIsAnswered() throws Exception {
		open("gaps");
		java.lang.reflect.Field f = LearningWindow.class.getDeclaredField("tables");
		f.setAccessible(true);
		TablesCheck check = (TablesCheck) f.get(w);
		File leftOut = check.getReading().leftOut();
		String before = new String(Files.readAllBytes(leftOut.toPath()), StandardCharsets.UTF_8);
		JSONArray other;
		try (InputStream recorded = OwnTablesTest.class.getResourceAsStream("check-data.json")) {
			other = new JSONObject(new JSONTokener(recorded)).getJSONObject("gaps").getJSONArray("answers").getJSONObject(1).getJSONArray("choices");
		}
		List<String> answers = Collections.synchronizedList(new ArrayList<String>());
		JSONObject asked = new JSONObject().put("v", 1).put("choices", other);
		on(() -> {
			check.tryOut(asked, found -> answers.add("first"));
			check.tryOut(asked, found -> answers.add(found == null ? "failed" : "last"));
			return null;
		});
		until(() -> !answers.isEmpty());
		// an answer that comes after a newer question
		on(() -> {
			check.tryOut(asked, found -> answers.add("late"));
			return null;
		});
		Thread.sleep(50);
		on(() -> {
			check.tryOut(asked, found -> answers.add("newest"));
			return null;
		});
		until(() -> answers.contains("newest"));
		assertEquals(Arrays.asList("last", "newest"), answers);
		assertTrue(leftOut.exists());
		assertEquals("the page still shows the rows of the choices in force", before, new String(Files.readAllBytes(leftOut.toPath()), StandardCharsets.UTF_8));
	}

	@Test
	public void choicesThatNoLongerFitCanBeForgotten() throws Exception {
		open("plain");
		Files.write(new File(place(), "my-choices.json").toPath(),
				"{\"v\": 1, \"choices\": [{\"problem\": \"no-key\", \"table\": \"Gone\", \"columns\": [], \"choice\": \"leave-table-out\"}]}".getBytes(StandardCharsets.UTF_8));
		open("plain");
		assertHas("The tables couldn't be checked");
		assertTrue("what the program said: " + text("why"), text("why").startsWith("no recorded answer for "));
		assertFalse(canClick("main"));
		click("startAnew");
		assertEquals("2 tables, 46 rows. Nothing to fix.", text("status"));
		assertEquals(0, saved().getJSONArray("choices").length());
	}

	// ---- Edit keys

	@Test
	public void tablesWithoutKeysAskForThemOneAfterTheOther() throws Exception {
		open("nokeys");
		assertHas("Keys of Machine", "We propose this key. Check that it is the right one.");
		assertTrue("id is ticked", picked("part0"));
		assertEquals("id names all 6 rows.", text("keyResult"));
		assertEquals("Machine: 6 rows, 6 different keys. 1 more table needs a key after this one.", text("status"));
		click("main");
		assertHas("Keys of Reading");
		assertEquals("Tick at least one column.", text("keyResult"));
		assertFalse(canClick("main"));
		click("part0");
		assertEquals("Machine names only 6 of the 18 rows.", text("keyResult"));
		assertFalse("a key that repeats can't be used", canClick("main"));
		click("part1");
		assertEquals("Machine and Day together name all 18 rows.", text("keyResult"));
		assertHas("Machine alone names only 6 of the 18 rows.", "Machine (proposed)", "18 of 18", "We propose this link.");
		click("main");
		assertEquals("Data again, with nothing left to settle", "2 tables, 24 rows. Nothing to fix.", text("status"));
		assertEquals(Arrays.asList("Machine | 6 | Age | \u2013", "Reading | 18 | Heat | Machine"), rows("tables"));
		assertTrue(canClick("main"));
	}

	@Test
	public void cancelLeavesTheKeyOpenAndContinueOff() throws Exception {
		open("nokeys");
		click("cancelKeys");
		assertEquals("Machine and Reading need a key before you can go on.", text("dataLine"));
		assertEquals("2 tables need a key.", text("status"));
		assertFalse("a proposed key isn't a key", canClick("main"));
		assertHas("Machine has only a proposed key: id", "Reading has no key");
		assertFalse("nothing was chosen", new File(place(), "my-choices.json").exists() && saved().getJSONArray("choices").length() > 0);
		click("editKeys");
		click("main");
		assertHas("Keys of Reading");
		click("leaveOut");
		assertHas("This table is left out.");
		assertTrue(canClick("main"));
	}

	@Test
	public void aLinkCanBeRemovedAndAdded() throws Exception {
		open("nokeys");
		click("main");
		click("part0");
		click("part1");
		click("removeLink0");
		assertHas("None yet. Without a link, nothing in the other tables can explain a row of Reading.");
		assertFalse("one change at a time", canClick("keysOf"));
		click("addLink");
		assertEquals("the column with the name of the table is the first guess", "Machine", on(() -> ((JComboBox<?>) Ui.named(w, "newLinkPart0")).getSelectedItem()));
		assertEquals("18 of 18 rows of Reading find their row in Machine.", text("newLinkResult"));
		assertFalse("the new link comes first", canClick("main"));
		pick("newLinkPart0", "Day");
		assertEquals("No row matches. Is it the right column?", text("newLinkResult"));
		assertFalse(canClick("addThisLink"));
		assertHas("0 of 3");
		pick("newLinkPart0", "Machine");
		click("addThisLink");
		assertHas("18 of 18", "Remove");
		click("addLink");
		assertEquals("These columns already have a link.", text("newLinkResult"));
		assertFalse(canClick("addThisLink"));
		assertEquals("Add the new link first, or choose Don't add.", text("status"));
		click("dontAdd");
		click("main");
		assertEquals("2 tables, 24 rows. Nothing to fix.", text("status"));
		assertEquals("Reading | 18 | Heat | Machine", rows("tables").get(1));
	}

	// ---- the picture, the words

	/** Every arrow goes around the tables that it passes, and a ring of links has a picture too. */
	@Test
	public void noArrowRunsThroughATable() {
		LinkMap map = new LinkMap(Arrays.asList("A", "B", "C", "D", "E"), null);
		String[] links = { "B>A", "C>B", "D>C", "D>A", "C>A", "E>B", "E>A", "A>D", "A>A" };
		for (String k : links) {
			map.add(k.substring(0, 1), k.substring(2), true);
		}
		map.layOut();
		map.setSize(map.getPreferredSize());
		BufferedImage image = new BufferedImage(map.getWidth(), map.getHeight(), BufferedImage.TYPE_INT_RGB);
		map.paint(image.createGraphics());
		for (String k : links) {
			String from = k.substring(0, 1), to = k.substring(2);
			if (from.equals(to)) {
				assertNull(map.pathOf(from, to));
				continue;
			}
			List<Point2D> path = map.pathOf(from, to);
			for (Point2D p : path.subList(1, path.size() - 1)) {
				assertNull(k, map.at(new java.awt.Point((int) p.getX(), (int) p.getY())));
			}
		}
		List<Rectangle2D> places = new ArrayList<Rectangle2D>();
		for (String t : Arrays.asList("A", "B", "C", "D", "E")) {
			for (Rectangle2D other : places) {
				assertFalse(t, other.intersects(map.placeOf(t)));
			}
			places.add(map.placeOf(t));
		}
	}

	@Test
	public void theRowsLeftOutAreReadAsTheyWereWritten() {
		assertEquals(Arrays.asList(Arrays.asList("a", "b"), Arrays.asList("1, \"2\"", ""), Arrays.asList("x\ny", "z")), DataPage.csv("a,b\r\n\"1, \"\"2\"\"\",\r\n\"x\ny\",z\r\n"));
	}

	/** A text with numbers in it works in both languages, takes the same ones, and keeps its apostrophes. */
	@Test
	public void everyTextTakesTheSameValuesInBothLanguages() {
		ResourceBundle pt = new Resources_pt();
		Object[] values = { 2, 2, 2, 2, 2, 2 };
		for (String key : words.keySet()) {
			String en = words.getString(key), other = pt.getString(key);
			if (en.contains("{0")) {
				assertEquals(key, new MessageFormat(en).getFormatsByArgumentIndex().length, new MessageFormat(other).getFormatsByArgumentIndex().length);
				for (String s : new String[] { en, other }) {
					String said = MessageFormat.format(s, values);
					assertFalse(key + ": " + said, said.contains("{") || said.contains("''"));
				}
			}
		}
	}
}
