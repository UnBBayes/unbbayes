package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.junit.Test;

import unbbayes.learning.mebn.gui.resources.Resources_pt;

/**
 * The pages <i>Data</i> and <i>Edit keys…</i> (#3019), headless. {@link FakeMebnLearning} plays back what the real {@code check-data} said about small
 * tables; choices that the page shouldn't make have no answer, and fail.
 */
public class OwnTablesTest extends OwnTablesCase {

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

	/** A reason with a code has words in both languages: in English the program's own, as it says them. */
	@Test
	public void aReasonIsInTheWindowsLanguage() throws Exception {
		DataWords say = new DataWords(words, Locale.ENGLISH), diga = new DataWords(new Resources_pt(), new Locale("pt"));
		JSONObject recorded;
		try (InputStream in = OwnTablesTest.class.getResourceAsStream("check-data.json")) {
			recorded = new JSONObject(new JSONTokener(in));
		}
		int n = 0;
		for (String name : recorded.keySet()) {
			for (JSONObject answer : TablesCheck.objects(recorded.getJSONObject(name).getJSONArray("answers"))) {
				JSONObject check = answer.optJSONObject("check");
				for (String part : new String[] { "files_not_read", "links" }) {
					for (JSONObject of : check == null || !check.has(part) ? Collections.<JSONObject>emptyList() : TablesCheck.objects(check.getJSONArray(part))) {
						if (of.has("why") && !of.isNull("why")) {
							assertEquals(of.getString("reason"), say.reason(of));
							assertFalse(of.getString("reason"), of.getString("reason").equals(diga.reason(of)));
							n++;
						}
					}
				}
			}
		}
		assertTrue("some were recorded", n > 3);
		String[][] others = { { "empty-file", "", "the file is empty", "o arquivo está vazio" },
				{ "not-utf-8", "", "it has a character that isn't UTF-8; save the file as CSV UTF-8", "tem um caractere que não é UTF-8; salve o arquivo como CSV UTF-8" },
				{ "no-commas", "", "its cells aren't separated by commas; save it with commas", "as células não estão separadas por vírgulas; salve com vírgulas" },
				{ "no-name", "'column': 2", "column 2 has no name", "a coluna 2 não tem nome" }, { "same-name", "'name': 'Kind'", "two columns are called 'Kind'", "duas colunas se chamam 'Kind'" },
				{ "leave-table-out", "'table': 'Day'", "table Day is left out", "a tabela Day ficou de fora" }, { "table-not-read", "'table': 'Day'", "table Day couldn't be read", "não foi possível ler a tabela Day" },
				{ "not-csv", "'said': 'unexpected end of data'", "it isn't valid CSV: unexpected end of data", "não é um CSV válido: unexpected end of data" },
				{ "no-file", "", "the file isn't there", "o arquivo não está lá" },
				{ "file-name", "", "the table's name can't be used as a file name", "o nome da tabela não pode ser um nome de arquivo" },
				{ "no-csv", "", "there are no CSV files in this folder", "não há arquivos CSV nesta pasta" }, { "no-tables", "", "there are no tables in this file", "não há tabelas neste arquivo" },
				{ "no-key-yet", "", "not checked: one of its tables has no key yet", "não verificada: uma das tabelas ainda não tem chave" },
				{ "other-key", "'columns': 1, 'key': ['Machine', 'Day']", "it has 1 column, and the key Machine + Day has 2", "tem 1 coluna, e a chave Machine + Day tem 2" },
				{ "same-column", "", "the same column already has a link", "a mesma coluna já tem uma ligação" },
				{ "key-repeats", "'table': 'Day', 'columns': ['id'], 'rows': 3", "Day.id is the same in 3 rows, so it doesn't name one row", "Day.id é igual em 3 linhas, então não identifica uma linha só" } };
		for (String[] of : others) {
			JSONObject one = new JSONObject("{'reason': 'as the program says it', 'why': {'code': '" + of[0] + "'" + (of[1].isEmpty() ? "" : ", " + of[1]) + "}}");
			assertEquals(of[2], say.reason(one));
			assertEquals(of[3], diga.reason(one));
		}
		assertEquals("without a code, or with a new one, the program's words", "Permission denied", diga.reason(new JSONObject("{'reason': 'Permission denied'}")));
		assertEquals("later", diga.reason(new JSONObject("{'reason': 'later', 'why': {'code': 'later'}}")));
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

	// ---- the columns of a link aren't learned (#3313)

	private static final String NOT_LEARNED = "The columns Machine and Day are used to find the row in Reading, so they aren't learned themselves. If one of them matters, add a copy of the "
			+ "matching column to Reading under another name, then read the tables again. Columns of Alarm can then depend on the copy. It isn't learned if it is a date, or if it is used "
			+ "as a link itself. If a link is proposed for it, remove that link.";

	/** From now on, the tables that are open have what those of another recorded case have. */
	private void change(String now) throws Exception {
		Files.write(new File(tmp.getRoot(), "alarms/now.txt").toPath(), now.getBytes(StandardCharsets.UTF_8));
	}

	private void select(int row) throws Exception {
		on(() -> {
			((JTable) Ui.named(w, "tables")).setRowSelectionInterval(row, row);
			return null;
		});
	}

	@Test
	public void aStatedLinkOfSeveralColumnsSaysThatTheyArentLearned() throws Exception {
		open("alarms");
		assertEquals("Alarm", on(() -> ((JTable) Ui.named(w, "tables")).getValueAt(2, 0)));
		select(1);
		assertNull("a link of one column costs nothing", text("notLearned0"));
		select(2);
		assertEquals(NOT_LEARNED, text("notLearned0"));
		change("alarms-copy");
		click("readAgain");
		assertEquals("Alarm | 24 | Kind, Weekday | Reading", rows("tables").get(2));
	}

	@Test
	public void editKeysSaysItUnderTheLinkAndReadsAgainOnThePage() throws Exception {
		open("alarms");
		select(1);
		click("editKeys");
		assertHas("Keys of Reading");
		assertNull(text("notLearned0"));
		click("cancelKeys");
		select(2);
		click("editKeys");
		assertEquals(NOT_LEARNED, text("notLearned0"));
		assertNull(on(() -> Ui.named(w, "part4")));
		change("alarms-copy");
		on(() -> {
			((AbstractButton) Ui.named(w, "notLearned0Read")).doClick(0);
			assertFalse("nothing can be changed while it reads", Ui.named(w, "part0").isEnabled() || Ui.named(w, "keysOf").isEnabled() || Ui.named(w, "main").isEnabled());
			assertTrue(Ui.named(w, "cancelKeys").isEnabled());
			return null;
		});
		read();
		assertHas("Keys of Alarm", "Weekday");
		assertEquals(NOT_LEARNED, text("notLearned0"));
		assertTrue(canClick("part4") && canClick("main"));
		click("removeLink0");
		assertNull("it goes with its link", text("notLearned0"));
	}

	@Test
	public void readingAgainKeepsWhatWasChangedOnThePage() throws Exception {
		open("alarms");
		select(2);
		click("editKeys");
		click("removeLink0");
		click("addLink");
		pick("newLinkTo", "Reading");
		assertEquals(NOT_LEARNED, text("newLinkNote"));
		change("alarms-copy");
		click("newLinkNoteRead");
		assertEquals("the new link is still there, and counted", "24 of 24 rows of Alarm find their row in Reading.", text("newLinkResult"));
		assertNotNull(on(() -> Ui.named(w, "part4")));
		click("addThisLink");
		assertEquals(NOT_LEARNED, text("notLearned0"));
		click("main");
		assertEquals("Alarm | 24 | Kind, Weekday | Reading", rows("tables").get(2));
	}

	@Test
	public void readingAgainKeepsAKeyThatWasTickedAndAFormThatIsOpen() throws Exception {
		open("alarms");
		select(2);
		click("editKeys");
		click("part3");
		change("alarms-copy");
		click("notLearned0Read");
		assertTrue("Kind is still ticked", picked("part3"));
		assertEquals("id and Kind together name all 24 rows.", text("keyResult"));
		click("cancelKeys");
		click("editKeys");
		assertFalse("Cancel gave it up", picked("part3"));
		click("addLink");
		assertEquals("24 of 24 rows of Alarm find their row in Machine.", text("newLinkResult"));
		click("notLearned0Read");
		assertEquals("24 of 24 rows of Alarm find their row in Machine.", text("newLinkResult"));
	}

	@Test
	public void whatTheFilesDontHaveAnyMoreIsTakenOut() throws Exception {
		open("alarms");
		select(2);
		click("editKeys");
		click("part3");
		assertEquals("id and Kind together name all 24 rows.", text("keyResult"));
		change("alarms-less");
		click("notLearned0Read");
		assertHas("Keys of Alarm", "Level", "None yet.");
		assertTrue("id is still ticked", picked("part0"));
		assertEquals("id names all 24 rows.", text("keyResult"));
	}

	@Test
	public void withAFileThatCantBeReadThePageDataSaysWhy() throws Exception {
		open("alarms");
		select(2);
		click("editKeys");
		change("alarms-broken");
		click("notLearned0Read");
		assertNull("Edit keys is closed", on(() -> Ui.named(w, "keysPage")));
		assertHas("Machine.csv can't be read", "Line 4 of the file");
	}

	@Test
	public void withoutItsTableEditKeysCloses() throws Exception {
		open("alarms");
		select(2);
		click("editKeys");
		change("plain");
		click("notLearned0Read");
		assertNull(on(() -> Ui.named(w, "keysPage")));
		assertEquals("2 tables, 46 rows. Nothing to fix.", text("status"));
	}

	@Test
	public void cancelWhileItReadsAgainLeavesThePage() throws Exception {
		open("alarms");
		select(2);
		click("editKeys");
		on(() -> {
			((AbstractButton) Ui.named(w, "notLearned0Read")).doClick(0);
			((AbstractButton) Ui.named(w, "cancelKeys")).doClick(0);
			return null;
		});
		read();
		assertNull(on(() -> Ui.named(w, "keysPage")));
		assertEquals("3 tables, 48 rows. Nothing to fix.", text("status"));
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
