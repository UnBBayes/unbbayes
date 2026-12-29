package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.InputStream;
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
import java.util.concurrent.FutureTask;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.AskModel.Doing;
import unbbayes.learning.mebn.gui.AskProgram.Question;
import unbbayes.learning.mebn.gui.AskProgram.Reply;
import unbbayes.learning.mebn.gui.AskResult.Cases;
import unbbayes.learning.mebn.gui.AskResult.Value;
import unbbayes.learning.mebn.gui.resources.Resources;

/**
 * The Ask page (#3023), headless. The files in {@code resources/ask} are from one run of {@code mebn-learning learn-data} on 45 machines and 398 readings,
 * with what {@code mebn-learning ask} wrote about <i>Temp</i> of the reading <i>rqx7</i>.
 */
public class AskPageTest {

	private static final Locale PT = new Locale("pt", "BR");
	private static final String KIND = "Machine.Kind#43", PART = "Reading.Part#7", STOPPED = "Reading.Stopped#7";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Locale before;
	private Preferences prefs;
	private File dir;
	private final Fake program = new Fake();

	@Before
	public void setUp() throws Exception {
		before = Locale.getDefault();
		Locale.setDefault(Locale.US);
		prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
		dir = tmp.newFolder("run");
		for (String name : new String[] { "learned/theory.json", "check/left-out.csv", "check/data/keys.json", "check/data/groups.json", "report.json", "events.jsonl" }) {
			File f = new File(dir, name);
			f.getParentFile().mkdirs();
			Files.write(f.toPath(), resource(name).getBytes(StandardCharsets.UTF_8));
		}
	}

	@After
	public void tearDown() throws Exception {
		Locale.setDefault(before);
		prefs.removeNode();
	}

	private static String resource(String name) throws Exception {
		InputStream in = AskPageTest.class.getResourceAsStream("/ask/" + name);
		assertNotNull(name, in);
		try {
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] part = new byte[8192];
			for (int n = in.read(part); n > 0; n = in.read(part)) {
				out.write(part, 0, n);
			}
			return new String(out.toByteArray(), StandardCharsets.UTF_8);
		} finally {
			in.close();
		}
	}

	/** A new number between the cut and the limit that the page shows is in the group that the words say (#4392). */
	@Test
	public void aNewNumberIsComparedWithTheLimitThatIsShown() throws Exception {
		JSONObject known = json("known");
		JSONArray limits = known.getJSONObject("columns").getJSONObject("Reading.Temp").getJSONArray("limits");
		limits.getJSONObject(0).put("up_to", 64.4554);
		limits.getJSONObject(1).put("over", 64.4554);
		AskModel m = answered(known, json("answer"));
		assertEquals("up to 64.4554", words(m, Locale.US).stateNames("Reading.Temp").get(0));
		AskResult.States temp = m.getKnown().states.get("Reading.Temp");
		assertEquals("the cut is 64.45538", 0, temp.of(64.45539));
		assertEquals(0, temp.of(64.4554));
		assertEquals(1, temp.of(64.45541));
	}

	private static JSONObject json(String name) throws Exception {
		return new JSONObject(resource(name + ".json"));
	}

	/** Remembers what it is asked, and answers when the test says so. */
	private static final class Fake implements AskProgram {
		final List<Question> asked = new ArrayList<Question>();
		private Asker asker;
		int cancelled;

		public Runnable ask(Question question, final Asker asker) {
			asked.add(question);
			this.asker = asker;
			return new Runnable() {
				public void run() {
					cancelled++;
					Fake.this.asker = null;
				}
			};
		}

		Question last() {
			return asked.get(asked.size() - 1);
		}

		void says(JSONObject written) {
			reply(new Reply(written, null));
		}

		void reply(Reply reply) {
			Asker a = asker;
			asker = null;
			a.answered(reply);
		}
	}

	private static final class Quiet implements AskModel.Listener {
		public void changed() {
		}

		public void tick() {
		}
	}

	private AskModel model() throws Exception {
		AskModel m = new AskModel(new AskTables(new RunFolder(dir)), program);
		m.setListener(new Quiet());
		return m;
	}

	/** @return the model with the question about Temp of rqx7, whose known values are listed */
	private AskModel listed(JSONObject known) throws Exception {
		AskModel m = model();
		m.setColumn("Reading.Temp");
		m.choose(7);
		program.says(known);
		return m;
	}

	private AskModel answered(JSONObject known, JSONObject answer) throws Exception {
		AskModel m = listed(known);
		m.ask();
		program.says(answer);
		return m;
	}

	private AskWords words(AskModel m, Locale locale) throws Exception {
		ResourceBundle b = ResourceBundle.getBundle(Resources.class.getName(), Locale.US.equals(locale) ? Locale.ENGLISH : locale);
		return new AskWords(b, locale, m, HeldOutResults.read(new File(dir, "report.json")));
	}

	private static Value value(AskModel m, String id) {
		for (Value v : m.getKnown().known) {
			if (v.id().equals(id)) {
				return v;
			}
		}
		throw new AssertionError(id);
	}

	private static String plain(List<String> texts) {
		return PageWords.plain(String.join("\n", texts));
	}

	// ---- the rows

	@Test
	public void aPartOfAKeyFindsItsRows() throws Exception {
		AskModel m = model();
		AskWords say = words(m, Locale.US);
		assertEquals(Arrays.asList("Machine.Kind", "Reading.Temp", "Reading.Part", "Reading.Stopped"), m.tables.columns);
		assertEquals("45 rows. Type a part of a key to find one.", say.rows());
		m.setColumn("Reading.Temp");
		assertEquals("398 rows. Type a part of a key to find one.", say.rows());
		assertEquals("without a word every row matches", 398, m.matching().count);
		m.type(0, "qx3");
		assertEquals("50 of 111 rows. Type more to find yours.", say.rows());
		assertEquals(50, m.matching().rows.size());
		m.type(0, "RQX39");
		assertEquals("11 rows match. Choose yours.", say.rows());
		assertEquals("the whole key first", "rqx39", say.key("Reading.Temp", m.matching().rows.get(0)));
		assertEquals("a key that others begin with isn't chosen by itself", -1, m.getRow());
		m.type(0, "rqx999");
		assertEquals("No row of Reading has id rqx999.", say.rows());
		assertFalse(say.isLeftOut());
		assertTrue(program.asked.isEmpty());
		m.type(0, "rqx398");
		assertEquals("a whole key that no other begins with is chosen", 396, m.getRow());
		assertEquals("Reading.Temp", program.last().column);
		assertEquals("the row's number in the checked tables: two rows before it were left out", 396, program.last().row);
		m.type(0, "rqx39");
		assertEquals("another key is typed: that row isn't meant any more", -1, m.getRow());
		assertEquals("its list isn't waited for", 1, program.cancelled);
	}

	@Test
	public void aRowThatWasLeftOutSaysWhy() throws Exception {
		AskModel m = model();
		m.setColumn("Reading.Temp");
		m.type(0, "rqx100");
		assertEquals("This row was left out in Data, because its machine is mqx999, which isn't in Machine. So the model can't answer about it.", words(m, Locale.US).rows());
		assertEquals("Esta linha foi deixada de fora em Dados, porque seu valor em machine é mqx999, que não está em Machine. Por isso o modelo não responde sobre ela.", words(m, PT).rows());
		assertTrue(words(m, Locale.US).isLeftOut());
		assertEquals("its machine is empty", why("machine is empty"));
		assertEquals("its Machine and Day is empty", why("its key Machine + Day is empty"));
		assertEquals("its m and d is a, b, which isn't in T", why("\"m + d names a, b, which isn't in T\""));
		assertEquals("it belongs to a row of Machine that was left out", why("it belongs to a row of Machine that is left out"));
		assertEquals("something new", why("something new"));
	}

	/** Runs since #3633 have the reason as a code too, in a column of its own. The words are then the page's own, whatever the program's are. */
	@Test
	public void aReasonWithACodeNeedsNoReadingOfWords() throws Exception {
		assertEquals("its machine is mqx999, which isn't in Machine", why("x", "{'code': 'not-there', 'columns': ['machine'], 'value': 'mqx999', 'table': 'Machine'}"));
		assertEquals("its a + b and c is 1, 2, which isn't in T", why("x", "{'code': 'not-there', 'columns': ['a + b', 'c'], 'value': '1, 2', 'table': 'T'}"));
		assertEquals("its machine is empty", why("x", "{'code': 'empty', 'columns': ['machine']}"));
		assertEquals("its Machine and Day is empty", why("x", "{'code': 'empty-key', 'columns': ['Machine', 'Day']}"));
		assertEquals("it belongs to a row of Machine that was left out", why("x", "{'code': 'belongs', 'table': 'Machine'}"));
		assertEquals("a code from a newer program: its words", "x y", why("x y", "{'code': 'new'}"));
		assertEquals("no code: its words are read", "its machine is empty", why("machine is empty", ""));
		assertEquals("not JSON", "its machine is empty", why("machine is empty", "{"));
		write("why,reason,more,key,row,table\n,machine is empty,,rqx100,101,Reading\n");
		assertEquals("the columns are found by their names", "its machine is empty", whyOfTheRow());
		for (String unreadable : new String[] { "", "table,row\nReading,101\n", "table,row,key,reason\nReading,101\n" }) {
			write(unreadable);
			AskModel m = model();
			m.setColumn("Reading.Temp");
			m.type(0, "rqx100");
			assertEquals("No row of Reading has id rqx100.", words(m, Locale.US).rows());
		}
		assertTrue(new File(dir, "check/left-out.csv").delete());
		assertFalse(words(model(), Locale.US).isLeftOut());
	}

	/** With numbers as keys, a left-out key is often a part of others: 13 of 113. */
	@Test
	public void aRowThatWasLeftOutSaysWhyAlsoWhenOthersMatch() throws Exception {
		write("table,row,key,reason\nReading,1,rqx39,machine is empty\nReading,2,qx3,machine is empty\nReading,3,qx397,machine is empty\nMachine,1,rqx37,machine is empty\nReading,4,rqx38,machine is empty\nReading,5,,its key id is empty\n");
		JSONObject keys = new JSONObject(resource("check/data/keys.json"));
		JSONArray of = keys.getJSONObject("Reading").getJSONArray("keys");
		for (int i = of.length() - 1; i >= 0; i--) {
			if (of.getJSONArray(i).getString(0).equals("rqx39")) {
				of.getJSONArray(i).put(0, "zz");
			}
		}
		Files.write(new File(dir, "check/data/keys.json").toPath(), keys.toString().getBytes(StandardCharsets.UTF_8));
		AskModel m = model();
		AskWords say = words(m, Locale.US);
		m.setColumn("Reading.Temp");
		assertFalse("nothing is typed, and a row without a key was left out", say.isLeftOut());
		String why = "This row was left out in Data, because its machine is empty. So the model can't answer about it. ";
		m.type(0, " rqx39 ");
		assertEquals(why + "10 other rows have this text in their key.", say.rows());
		assertTrue(say.isLeftOut());
		assertEquals("the others can still be chosen", 10, m.matching().rows.size());
		m.type(0, "qx397");
		assertEquals(why + "1 other row has this text in its key.", say.rows());
		assertTrue(words(m, PT).rows().endsWith(" 1 outra linha tem esse texto na chave."));
		m.type(0, "qx3");
		assertEquals(why + "50 of 110 rows. Type more to find yours.", say.rows());
		m.type(0, "rqx3");
		assertFalse("only a part of its key", say.isLeftOut());
		m.type(0, "rqx37");
		assertFalse("the one left out is of another table", say.isLeftOut());
		m.type(0, " rqx38 ");
		assertEquals("this key is there too", "11 rows match. Choose yours.", say.rows());
		m.type(0, "rqx39");
		m.choose(m.matching().rows.get(0));
		assertFalse("a row is chosen", say.isLeftOut());
	}

	/** A reason has the names of the asked column's table, so one from another table would be seen. */
	@Test
	public void aRowIsLookedForAmongThoseLeftOutOfItsOwnTable() throws Exception {
		write("table,row,key,reason\nReading,101,both,\"machine names mqx999, which isn't in Machine\"\nMachine,7,both,kind is empty\nReading,102,only,machine is empty\n");
		AskModel m = model();
		AskWords say = words(m, Locale.US);
		assertEquals("Machine", m.table().name);
		m.type(0, "both");
		assertTrue(say.rows(), say.rows().startsWith("This row was left out in Data, because its kind is empty."));
		m.type(0, "only");
		assertFalse("only a reading had this key: " + say.rows(), say.isLeftOut());
		assertFalse(say.rows(), say.rows().contains("machine is empty"));
		m.setColumn("Reading.Temp");
		m.type(0, "both");
		assertTrue(say.rows(), say.rows().startsWith("This row was left out in Data, because its machine is mqx999"));
	}

	private void write(String leftOut) throws Exception {
		Files.write(new File(dir, "check/left-out.csv").toPath(), leftOut.getBytes(StandardCharsets.UTF_8));
	}

	private String why(String reason) throws Exception {
		write("table,row,key,reason\nReading,101,rqx100," + reason + "\n");
		return whyOfTheRow();
	}

	/** @param why with single quotes for double ones */
	private String why(String reason, String why) throws Exception {
		write("table,row,key,reason,why\r\nReading,101,rqx100," + reason + ",\"" + why.replace("'", "\"\"") + "\"\r\n");
		return whyOfTheRow();
	}

	private String whyOfTheRow() throws Exception {
		AskModel m = model();
		m.setColumn("Reading.Temp");
		m.type(0, "rqx100");
		String said = words(m, Locale.US).rows(), from = "This row was left out in Data, because ";
		assertTrue(said, said.startsWith(from));
		return said.substring(from.length(), said.indexOf(". So the model"));
	}

	/** A key of two columns has a field for each. */
	@Test
	public void aKeyOfTwoColumns() throws Exception {
		JSONObject keys = new JSONObject(resource("check/data/keys.json"));
		keys.put("Machine", new JSONObject("{'columns': ['Machine', 'Day'], 'keys': [['m1', 'd1'], ['m1', 'd10'], ['m2', 'd1']]}".replace('\'', '"')));
		Files.write(new File(dir, "check/data/keys.json").toPath(), keys.toString().getBytes(StandardCharsets.UTF_8));
		AskModel m = model();
		AskWords say = words(m, Locale.US);
		m.type(1, "d1");
		assertEquals(Arrays.asList(0, 2, 1), m.matching().rows);
		m.type(0, "m1");
		assertEquals("2 rows match. Choose yours.", say.rows());
		assertEquals("m1, d1", say.key("Machine.Kind", 0));
		m.type(0, "m3");
		m.type(1, "d9");
		assertEquals("No row of Machine has Machine m3 and Day d9.", say.rows());
		m.type(0, "m1");
		m.type(1, "d10");
		assertEquals(1, m.getRow());
	}

	@Test
	public void cellsInQuotesAreWhole() {
		assertEquals(Arrays.asList(Arrays.asList("a", "b, \"c\"\nd", ""), Arrays.asList("e")), AskTables.csv("a,\"b, \"\"c\"\"\nd\",\r\ne"));
	}

	// ---- what the page says

	/** Everything that the page says of a real answer, also as it is copied. Of the tables it copies only the values that the page shows as ticked. */
	@Test
	public void aRealAnswerInWords() throws Exception {
		AskModel m = answered(json("known"), json("answer"));
		AskWords say = words(m, Locale.US);
		assertEquals("Temp of rqx7\n" //
				+ "- 64.4554 to 74.4433: 74.6%\n" //
				+ "- over 74.4433: 25.4%\n" //
				+ "- up to 64.4554: under 0.1%\n" //
				+ "With the 3 values below. One of them can't change the answer. The model learned 3 groups, so it can't say which number.\n" //
				+ "\n" //
				+ "What is known\n" //
				+ "- Stopped (rqx7): yes\n" //
				+ "- Kind (mqx43): Drill\n" //
				+ "- Part (rqx7): a\n" //
				+ "\n" //
				+ "Before any of them\n" //
				+ "- 64.4554 to 74.4433: 33.5%\n" //
				+ "- over 74.4433: 34.6%\n" //
				+ "- up to 64.4554: 31.9%\n" //
				+ "Knowing only which rows are linked to it.\n" //
				+ "\n" //
				+ "How far to trust it\n" //
				+ "In Quality, Temp is better than its frequencies: gain " + gain() + ".\n" //
				+ "This row was used for learning, so this answer isn't a test.\n" //
				+ "- Temp, when Kind is Drill: 131\n" //
				+ "- Stopped, when Temp is 64.4554 to 74.4433: 132\n" //
				+ "\n" //
				+ "Calculated exactly from the learned model.\n" //
				+ "MEBN Learning, my tables\n", say.copy("my tables"));
		assertEquals("on the page, the same is said of what is seen there", "With the 3 values ticked on the left. One of them, in grey, can't change the answer.", say.answerLines().get(0).replaceAll(" The model.*", ""));
		assertEquals("64.4554 to 74.4433: 74.6%", say.headline());
		assertEquals("Temp of rqx7 is 72.87328 in your tables. It isn't used, or the answer would be given away.", say.inTables());
		assertTrue("the most likely one leads", say.lines().get(0).first && !say.lines().get(1).first && say.before().get(1).first);
		AskWords pt = words(m, PT);
		assertEquals("64,4554 a 74,4433: 74,6%", pt.headline());
		assertEquals("Temp de rqx7 é 72,87328 nas suas tabelas. Não é usado, senão entregaria a resposta.", pt.inTables());
		m.use(value(m, PART), false);
		program.says(json("known"));
		m.ask();
		program.says(json("answer"));
		assertFalse("a value that isn't used isn't copied", say.copy("x").contains("Part (rqx7)"));
	}

	private String gain() throws Exception {
		for (HeldOutResults.Column c : HeldOutResults.read(new File(dir, "report.json")).columns) {
			if (c.name.equals("Reading.Temp")) {
				return String.format(Locale.US, "%.2f", c.given.mean);
			}
		}
		throw new AssertionError();
	}

	@Test
	public void aMergedValueNamesTheOthers() throws Exception {
		JSONObject known = json("known");
		known(known, PART).put("state", "other").put("state_number", 5).put("cell", "zeta").put("used", true);
		AskModel m = answered(known, json("answer"));
		AskWords say = words(m, Locale.US);
		assertEquals("zeta, learned as “other”", say.value(value(m, PART)));
		assertEquals("zeta counts as “other” here, together with eta and theta.", say.answerLines().get(1));
		JSONObject merged = known.getJSONObject("other").getJSONObject("Reading.Part");
		merged.put("different", 1).put("values", new JSONArray().put("zeta"));
		assertEquals("zeta counts as “other” here.", words(answered(known, json("answer")), Locale.US).answerLines().get(1));

		// the asked column has rare values itself
		known.getJSONObject("other").remove("Reading.Part");
		JSONObject mine = new JSONObject().put("state_number", 2).put("different", 17).put("values", new JSONArray(Arrays.asList("a", "b", "c", "d", "e", "f", "g")));
		known.getJSONObject("other").put("Reading.Temp", mine);
		known.getJSONObject("columns").getJSONObject("Reading.Temp").put("states", new JSONArray(Arrays.asList("x", "y", "other"))).remove("limits");
		m = answered(known, json("answer"));
		say = words(m, Locale.US);
		assertEquals("y, 74.6%", say.headline());
		assertEquals("“other” is a, b, c, d, e and 12 more.", say.answerLines().get(1));
		assertEquals("the program names the most frequent ones", "a, b, c, d, e, f, g and 10 more", say.allOthers());
		mine.put("different", 6).put("values", new JSONArray(Arrays.asList("a", "b", "c", "d", "e", "f")));
		say = words(answered(known, json("answer")), Locale.US);
		assertEquals("“other” is a, b, c, d, e and f.", say.answerLines().get(1));
		assertNull(say.allOthers());
	}

	private static JSONObject known(JSONObject list, String id) {
		for (Object k : list.getJSONArray("known")) {
			JSONObject v = (JSONObject) k;
			if (id.equals(v.getString("node") + "#" + v.getInt("row"))) {
				return v;
			}
		}
		throw new AssertionError(id);
	}

	@Test
	public void manyStatesAndSmallPartsAreRead() throws Exception {
		JSONObject known = json("known"), answer = json("answer");
		JSONArray states = new JSONArray(), parts = new JSONArray(), parts0 = new JSONArray();
		for (int i = 0; i < 10; i++) {
			states.put("s" + i);
			parts.put(i == 4 ? 0.9996 : i == 5 ? 0.0004 : 0);
			parts0.put(0.1);
		}
		known.getJSONObject("columns").getJSONObject("Reading.Temp").put("states", states).remove("limits");
		answer.put("states", states).put("probabilities", parts).getJSONObject("before").put("probabilities", parts0);
		AskWords say = words(answered(known, answer), Locale.US);
		assertEquals("s4, over 99.9%", say.headline());
		assertEquals(8, say.lines().size());
		assertEquals("under 0.1%", say.lines().get(1).percent);
		assertEquals("impossible is said as it is", "0.0%", say.lines().get(2).percent);
		assertEquals("3 other values", say.lines().get(7).name);
		assertEquals("30.0%", say.before().get(7).percent);
		for (AskWords.Line l : say.before()) {
			assertFalse("all are as likely", l.first);
		}
	}

	@Test
	public void casesSayWhatTheyAreOf() throws Exception {
		JSONObject answer = json("answer");
		answer.put("cases", new JSONArray("[{'node': 'Reading.Temp', 'when': [], 'cases': 398, 'low': false}, {'node': 'Machine.Kind', 'when': [{'node': 'Reading.Temp', 'is': 'some', 'state': 'up to 64.4554'}, {'node': 'Reading.Part', 'is': 'none', 'state': 'b'}], 'cases': 1204, 'low': true}, {'node': 'Reading.Part', 'when': [{'node': 'Machine.Kind', 'is': 'is', 'state': 'Saw'}], 'cases': null, 'low': false}]"
				.replace('\'', '"')));
		answer.getJSONArray("warnings").put("One.").put("Two.");
		AskModel m = answered(json("known"), answer);
		String all = words(m, Locale.US).copy("x");
		assertTrue(all, all.contains("- Temp: 398\n- Kind, when at least one Temp is up to 64.4554 and no Part is b: 1,204, fewer than 20\n- Part: it depends on a value that isn't known\nUnBBayes says: One. Two.\n"));
		answer.put("cases", JSONObject.NULL).getJSONObject("rows").put("left_out", 12);
		all = words(answered(json("known"), answer), Locale.US).copy("x");
		assertTrue(all, all.contains("isn't a test.\nUnBBayes says") && all.contains("Leaves out 12 linked rows, because the question got too large. The answer can differ."));
		assertFalse("then it isn't called exact", all.contains("exactly"));
		answer.getJSONObject("rows").put("left_out", 1);
		assertEquals("one is enough", "Leaves out 1 linked row, because the question got too large. The answer can differ.", words(answered(json("known"), answer), Locale.US).status());
	}

	/** #3684: the program says {@code most} and the value, or {@code empty} when no row is linked. */
	@Test
	public void casesOfAMostCommonValue() throws Exception {
		JSONObject answer = json("answer");
		answer.put("cases", new JSONArray("[{'node': 'Machine.Kind', 'when': [{'node': 'Reading.Part', 'is': 'most', 'state': 'b'}], 'cases': 90, 'low': false}, {'node': 'Machine.Kind', 'when': [{'node': 'Reading.Part', 'is': 'empty', 'state': null}], 'cases': 40, 'low': false}]"
				.replace('\'', '"')));
		String en = words(answered(json("known"), answer), Locale.US).copy("x"), pt = words(answered(json("known"), answer), PT).copy("x");
		assertTrue(en, en.contains("- Kind, when the most common Part is b: 90\n- Kind, when there is no Reading: 40\n"));
		assertTrue(pt, pt.contains("- Kind, quando o valor mais comum de Part é b: 90\n- Kind, quando não há linha de Reading: 40\n"));
	}

	/** A run of 0.5.0 says from which numbers it learned. */
	private void ranges() throws Exception {
		File file = new File(dir, "check/data/groups.json");
		JSONObject groups = AskTables.read(file);
		groups.getJSONObject("Reading.Temp").put("smallest", 41.5).put("largest", 1099.7);
		Files.write(file.toPath(), groups.toString().getBytes(StandardCharsets.UTF_8));
	}

	/** The question about Stopped, with Temp of the same row among the known values, and the cases that hang on it. */
	private AskModel aboutStopped(String cell, int state, String group) throws Exception {
		JSONObject list = json("known"), answer = json("answer");
		known(list, PART).put("node", "Reading.Temp").put("state_number", state).put("cell", cell).put("used", true);
		list.put("node", "Reading.Stopped").put("in_tables", new JSONObject().put("state_number", 1));
		AskModel m = model();
		m.setColumn("Reading.Stopped");
		m.choose(7);
		program.says(list);
		answer.put("node", "Reading.Stopped").put("states", new JSONArray("[\"no\", \"yes\"]")).put("probabilities", new JSONArray("[0.25, 0.75]")).put("before", JSONObject.NULL).remove("limits");
		answer.put("cases", new JSONArray().put(new JSONObject().put("node", "Reading.Stopped").put("when", new JSONArray().put(new JSONObject().put("node", "Reading.Temp").put("is", "is").put("state", group))).put("cases", 303).put("low", false)));
		m.ask();
		program.says(answer);
		return m;
	}

	/** #3400: a number beyond the data is information, and the answer comes all the same. */
	@Test
	public void aNumberBeyondTheDataSaysSo() throws Exception {
		ranges();
		AskModel m = aboutStopped("1200", 2, "over 74.4433");
		AskWords say = words(m, Locale.US), diga = words(m, PT);
		assertEquals(Arrays.asList("1,200 is more than any Temp the model learned from (41.5 to 1,099.7). It counts as over 74.4433."), say.beyondData());
		assertEquals(Arrays.asList("1.200 é mais do que qualquer Temp com que o modelo aprendeu (41,5 a 1.099,7). Conta como acima de 74,4433."), diga.beyondData());
		Cases c = m.getAnswer().cases.get(0);
		assertEquals("None of them has a Temp over 1,099.7.", say.noCaseLikeIt(c));
		assertEquals("Nenhum deles tem Temp acima de 1.099,7.", diga.noCaseLikeIt(c));
		assertEquals("the answer comes all the same", "yes, 75.0%", say.headline());
		String copy = say.copy("x");
		assertTrue(copy, copy.contains("1,200 is more than any Temp the model learned from. It counts as over 74.4433.\n"));
		assertFalse("the largest and the smallest are numbers of other rows: " + copy, copy.contains("1,099.7") || copy.contains("41.5"));

		m = aboutStopped("-3", 0, "up to 64.4554");
		say = words(m, Locale.US);
		assertEquals(Arrays.asList("-3 is less than any Temp the model learned from (41.5 to 1,099.7). It counts as up to 64.4554."), say.beyondData());
		assertEquals("None of them has a Temp under 41.5.", say.noCaseLikeIt(m.getAnswer().cases.get(0)));
	}

	@Test
	public void onlyAKnownNumberCanBeBeyondTheData() throws Exception {
		assertEquals("a run of 0.4.0 doesn't say from which numbers it learned", 0, words(aboutStopped("1200", 2, "over 74.4433"), Locale.US).beyondData().size());
		ranges();
		for (String cell : new String[] { "1099.7", "80" }) { // the largest itself is in the data
			AskModel m = aboutStopped(cell, 2, "over 74.4433");
			assertEquals(cell, 0, words(m, Locale.US).beyondData().size());
			assertNull(cell, words(m, Locale.US).noCaseLikeIt(m.getAnswer().cases.get(0)));
		}
		AskModel m = aboutStopped("80", 2, "over 74.4433");
		Value temp = value(m, "Reading.Temp#7");
		m.set(temp, 2, 1200.0);
		assertEquals("typed", 1, words(m, Locale.US).beyondData().size());
		m.use(temp, false);
		assertEquals("left out", 0, words(m, Locale.US).beyondData().size());
		m.use(temp, true);
		m.set(temp, 0, null);
		assertEquals("a group that is picked has no number", 0, words(m, Locale.US).beyondData().size());
	}

	/** The cases hang on a number that can be another row's: then nothing is said of them. */
	@Test
	public void theCasesAreOnlyToldApartByTheNumberTheyHangOn() throws Exception {
		ranges();
		AskModel m = aboutStopped("1200", 2, "over 74.4433");
		AskWords say = words(m, Locale.US);
		assertNull("other numbers were found", say.noCaseLikeIt(cases("Reading.Stopped", "is", "up to 64.4554", 9)));
		assertNull("about many rows", say.noCaseLikeIt(cases("Reading.Stopped", "some", "over 74.4433", 9)));
		assertNull("about another column", say.noCaseLikeIt(cases("Reading.Part", "is", "over 74.4433", 9)));
		assertNull("no cases at all", say.noCaseLikeIt(cases("Reading.Stopped", "is", "over 74.4433", 0)));
		assertNotNull(say.noCaseLikeIt(cases("Reading.Stopped", "is", "over 74.4433", 9)));
	}

	private Cases cases(String column, String how, String state, int n) throws Exception {
		JSONObject answer = json("answer");
		answer.put("cases", new JSONArray().put(new JSONObject().put("node", column).put("when", new JSONArray().put(new JSONObject().put("node", "Reading.Temp").put("is", how).put("state", state))).put("cases", n)));
		return new AskResult(answer).cases.get(0);
	}

	@Test
	public void numbersAreReadAsTheyAreWrittenInEachLanguage() throws Exception {
		AskModel m = listed(json("known"));
		AskWords en = words(m, Locale.US), pt = words(m, PT);
		assertEquals(46.1, en.typedNumber(" 46.1 "), 0);
		assertEquals(1234.5, en.typedNumber("1,234.5"), 0);
		assertEquals(-3, en.typedNumber("−3"), 0);
		assertEquals(46.1, pt.typedNumber("46,1"), 0);
		assertEquals("a point isn't a thousand here", 46.1, pt.typedNumber("46.1"), 0);
		assertEquals(1234.5, pt.typedNumber("1.234,5"), 0);
		for (String no : new String[] { "", "x", "1,2,3", "1e5", "NaN", "46.1 kg" }) {
			assertNull(no, en.typedNumber(no));
		}
		AskResult.States temp = m.getKnown().states.get("Reading.Temp");
		double limit = temp.upTo.get(0);
		assertEquals("a limit belongs to the group below it, as in the program", 0, temp.of(limit));
		assertEquals(1, temp.of(limit + 1e-9));
		assertEquals(2, temp.of(1e9));
	}

	/** What the program refuses with is text: this holds the page's reading of it against the program's sources, where they are beside this module. */
	@Test
	public void theProgramsRefusalsAreKnown() throws Exception {
		AskModel m = listed(json("known"));
		String large = "<b>This row is linked to too many others for an exact answer.</b>";
		assertEquals(PageWords.html(large.replace("<b>", "\u0002").replace("</b>", "\u0003") + " Late of N105UW depends on Temp in 1,204 linked rows, through Late.plane."),
				PageWords.html(refused(m, "no answer: the question is too large. Late of N105UW depends on Temp in 1,204 linked rows (through Late.plane). UnBBayes said: 2,000 clusters")));
		assertEquals("This row is linked to too many others for an exact answer.", PageWords.plain(refused(m, "no answer: the question is too large. UnBBayes said: x")));
		assertEquals("This answer couldn't be checked, so it isn't shown. no memory",
				PageWords.plain(refused(m, "no answer: the state space is large, and the check in double precision could not run: no memory")));
		assertEquals("There is no answer. mebn-learning says: something else", PageWords.plain(refused(m, "something else")));
		m.ask();
		program.reply(Reply.NO_PROGRAM);
		assertTrue(words(m, Locale.US).failed().contains("mebn-learning wasn't found,"));
		m.use(value(m, PART), false);
		program.says(json("known"));
		assertTrue(PageWords.plain(refused(m, "the question is too large. UnBBayes said: x")).endsWith("Tick more values on the left: a known value can make the question smaller."));

		File program = new File("../../python/mebn-learning/src/mebn_learning");
		assumeTrue(program.isDirectory());
		holds(new File(program, "ask.py"), "\"no answer: the question is too large\"", "f\". {link}\"", "f\". UnBBayes said: {last['error']}\"");
		holds(new File(program, "near.py"), " of {self.called(self.type_of[child], i)} depends on {attr} in {count} linked rows (through {via})\"");
		holds(new File(program, "owndata.py"), "\"empty-key\", columns=list(key))", "\"empty\", columns=empty)", "\"not-there\", columns=columns, value=named, table=to)", "\"belongs\", table=k.fk.references)",
				"[\"table\", \"row\", \"key\", \"reason\", \"why\"]");
		holds(new File("src/main/java/unbbayes/learning/mebn/RoundTrip.java"), "the check in double precision could not run: \" + why");
	}

	private String refused(AskModel m, String error) throws Exception {
		m.ask();
		program.reply(new Reply(null, error));
		return words(m, Locale.US).failed();
	}

	private static void holds(File source, String... texts) throws Exception {
		String all = new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8);
		for (String t : texts) {
			assertTrue(source.getName() + " has " + t, all.contains(t));
		}
	}

	@Test
	public void everyTextIsWholeInBothLanguages() {
		ResourceBundle en = new Resources(), pt = new unbbayes.learning.mebn.gui.resources.Resources_pt();
		int texts = 0;
		for (String key : en.keySet()) {
			if (key.startsWith("ask.")) {
				texts++;
				assertTrue(key, pt.containsKey(key));
				for (ResourceBundle b : new ResourceBundle[] { en, pt }) {
					String text = b.getString(key);
					assertFalse(key + ": a lone apostrophe", text.replace("''", "").contains("'"));
					assertEquals(key + ": bold is closed", text.split("<b>", -1).length, text.split("</b>", -1).length);
					for (int i = 0; i < 6; i++) {
						assertEquals(key + ": {" + i + "}", en.getString(key).contains("{" + i + "}"), text.contains("{" + i + "}"));
					}
				}
			}
		}
		assertTrue(texts + " texts", texts > 80);
	}

	// ---- the question

	/** After each change the values are listed again; the answer without them is asked for once. */
	@Test
	public void aChangeAsksForANewListAndTheAnswerGoes() throws Exception {
		AskModel m = listed(json("known"));
		assertTrue(program.last().list);
		assertEquals(0, program.last().changes.length());
		m.ask();
		assertTrue(program.last().before && !program.last().list);
		assertFalse("one at a time", m.canAsk());
		program.says(json("answer"));
		assertNotNull(m.getAnswer());

		m.use(value(m, STOPPED), false);
		assertNull("it was the answer to another question", m.getAnswer());
		assertEquals("What is known has changed. Choose Ask to see the new answer.", again(m));
		assertTrue(program.last().list);
		assertEquals("[{\"node\":\"Reading.Stopped\",\"row\":7,\"state_number\":null}]", sorted(program.last().changes));
		m.set(value(m, KIND), 2, null);
		assertEquals("the list for the change before isn't waited for", 1, program.cancelled);
		assertEquals("[{\"node\":\"Reading.Stopped\",\"row\":7,\"state_number\":null},{\"node\":\"Machine.Kind\",\"row\":43,\"state_number\":2}]", sorted(program.last().changes));
		program.says(json("known"));
		assertEquals("Saw, instead of Drill", words(m, Locale.US).value(value(m, KIND)));
		m.ask();
		assertFalse("no change can alter the answer without any of them", program.last().before);
		JSONObject answer = json("answer");
		answer.remove("before");
		program.says(answer);
		assertEquals(3, words(m, Locale.US).before().size());

		m.use(value(m, KIND), false);
		assertTrue("changed, but left out", sorted(program.last().changes).contains("\"row\":43,\"state_number\":null"));
		m.use(value(m, KIND), true);
		assertTrue("the change is back", sorted(program.last().changes).contains("\"row\":43,\"state_number\":2"));
		int asked = program.asked.size();
		m.set(value(m, KIND), 2, null);
		m.use(value(m, STOPPED), false);
		assertEquals("nothing changed", asked, program.asked.size());
		m.set(value(m, KIND), 0, null);
		m.use(value(m, STOPPED), true);
		assertFalse("both are as in the tables again", m.isAnythingChanged());
		assertEquals(0, program.last().changes.length());
	}

	/** @return what the page says once the list is there */
	private String again(AskModel m) throws Exception {
		AskModel.Doing doing = m.getDoing();
		assertEquals(Doing.LISTING, doing);
		return words(m, Locale.US).nothingYet();
	}

	private static String sorted(JSONArray changes) {
		List<String> all = new ArrayList<String>();
		for (Object o : changes) {
			JSONObject c = (JSONObject) o;
			all.add("{\"node\":\"" + c.getString("node") + "\",\"row\":" + c.getInt("row") + ",\"state_number\":" + c.get("state_number") + "}");
		}
		return "[" + String.join(",", all) + "]";
	}

	/** Those that can change the answer first, the asked row's own before others'. A change doesn't move them, and a new one comes last. */
	@Test
	public void valuesThatMatterComeFirstAndStayInPlace() throws Exception {
		JSONObject known = json("known");
		AskModel m = listed(known);
		assertEquals(Arrays.asList(STOPPED, KIND, PART), ids(m));
		known(known, STOPPED).put("used", false);
		known(known, PART).put("used", true);
		known.getJSONArray("known").put(0, new JSONObject(known(known, KIND).toString()).put("row", 9));
		known.getJSONArray("known").put(new JSONObject(json("known").getJSONArray("known").getJSONObject(0).toString()));
		m.use(value(m, STOPPED), false);
		program.says(known);
		assertEquals(Arrays.asList(STOPPED, KIND, PART, "Machine.Kind#9"), ids(m));
		m.choose(7);
		program.says(known);
		assertEquals("another question starts again", Arrays.asList(PART, "Machine.Kind#9", KIND, STOPPED), ids(m));
	}

	private static List<String> ids(AskModel m) {
		List<String> all = new ArrayList<String>();
		for (Value v : m.getKnown().known) {
			all.add(v.id());
		}
		return all;
	}

	@Test
	public void withNothingUsedThereIsNoBefore() throws Exception {
		AskModel m = listed(json("known"));
		for (String id : new String[] { KIND, PART, STOPPED }) {
			m.use(value(m, id), false);
			program.says(json("known"));
		}
		m.ask();
		program.says(json("answer"));
		AskWords say = words(m, Locale.US);
		assertNull("it would be the same answer twice", say.before());
		assertTrue(say.answerLines().get(0).startsWith("With no value ticked on the left."));
		assertTrue(say.copy("x"), say.copy("x").contains("\nWith no value known. The model") && !say.copy("x").contains("What is known"));
		m.reset();
		assertEquals(0, program.last().changes.length());
	}

	@Test
	public void anotherColumnOfTheTableKeepsTheRow() throws Exception {
		AskModel m = answered(json("known"), json("answer"));
		m.setColumn("Reading.Stopped");
		assertEquals(7, m.getRow());
		assertNull(m.getAnswer());
		assertNull("the answer without known values is of the other column", m.getBefore());
		assertEquals("Reading.Stopped", program.last().column);
		m.setColumn("Machine.Kind");
		assertEquals("another table", -1, m.getRow());
		assertEquals(Collections.singletonList(""), m.getTyped());
	}

	@Test
	public void cancelStopsTheProgram() throws Exception {
		AskModel m = listed(json("known"));
		m.ask();
		assertEquals("Working it out… 0 s", words(m, Locale.US).status());
		m.cancel();
		assertEquals(1, program.cancelled);
		assertTrue("the row and what is known stay", m.canAsk());
		assertNull(m.getFailed());
		m.choose(8);
		m.cancel();
		assertEquals("a row without a list can't be asked about", -1, m.getRow());
		assertEquals("Choose a row to see an answer.", words(m, Locale.US).nothingYet());
	}

	// ---- the command

	@Test
	public void theCommandHasTheQuestionAndLeavesNoFile() throws Exception {
		RunFolder folder = new RunFolder(dir);
		JSONArray changes = new JSONArray("[{\"node\": \"Machine.Kind\", \"row\": 43, \"state_number\": 2}]");
		Reply r = run(folder, "asks", new Question("Reading.Temp", 7, changes, false, true));
		assertNull(r.error, r.error);
		List<String> args = AskTables.strings(r.written.getJSONArray("arguments"));
		File in = new File(r.written.getString("folder"));
		assertEquals(Arrays.asList("ask", folder.data().getPath(), folder.theory().getPath(), "--node", "Reading.Temp", "--row", "7", "--known", new File(in, "known.json").getPath(), "--before"),
				args.subList(0, 10));
		assertEquals(Arrays.asList("--out", new File(in, "out.json").getPath()), args.subList(args.size() - 2, args.size()));
		assertTrue(changes.similar(r.written.getJSONArray("known")));
		assertFalse("it had values of the user's tables", in.exists());

		r = run(folder, "asks", new Question("Reading.Temp", 7, new JSONArray(), true, false));
		args = AskTables.strings(r.written.getJSONArray("arguments"));
		assertEquals("a list needs no Java", Arrays.asList("--list", "--out"), args.subList(7, 9));
		assertFalse(args.contains("--known"));

		assertEquals("no answer: the fake has none", run(folder, "ask-refused", new Question("Reading.Temp", 7, new JSONArray(), true, false)).error);
		assertFalse(AskCommand.isAnyGoing());
	}

	/** <i>Also save the data</i> (#4121) runs the same way. */
	@Test
	public void theRowsAreSavedByTheProgramToo() throws Exception {
		RunFolder folder = new RunFolder(dir);
		Reply r = run(folder, "saves", new Asking() {
			public void ask(AskCommand command, AskProgram.Asker asker) {
				command.facts(asker);
			}
		});
		List<String> args = AskTables.strings(r.written.getJSONArray("arguments"));
		assertEquals(Arrays.asList("save-data", dir.getPath(), "--facts"), args.subList(0, 3));
		r = run(folder, "saves", new Asking() {
			public void ask(AskCommand command, AskProgram.Asker asker) {
				command.write("Fábrica 1.plm", "Fábrica 1.ubf", asker);
			}
		});
		assertNull(r.error, r.error);
		args = AskTables.strings(new JSONObject(new String(r.file, StandardCharsets.UTF_8)).getJSONArray("arguments"));
		File made = new File(args.get(2));
		assertEquals("Fábrica 1.plm", made.getName());
		assertEquals(Arrays.asList("--model-name", "Fábrica 1.ubf"), args.subList(3, 5));
		assertFalse("it had the user's rows", made.getParentFile().exists());
	}

	private interface Asking {
		void ask(AskCommand command, AskProgram.Asker asker);
	}

	private Reply run(RunFolder folder, String mode, final Question question) throws Exception {
		return run(folder, mode, new Asking() {
			public void ask(AskCommand command, AskProgram.Asker asker) {
				command.ask(question, asker);
			}
		});
	}

	/** Asks the fake program as the page does, and waits for what it says. */
	private Reply run(RunFolder folder, String mode, final Asking question) throws Exception {
		LearnRun run = new LearnRun(null, null, null, null, null);
		run.fake = LearnMTheoryTest.fake(mode);
		final AskCommand command = new AskCommand(folder, locator(), run, new File(tmp.getRoot(), "questions"));
		final Reply[] said = new Reply[1];
		onSwing(new Callable<Void>() {
			public Void call() {
				question.ask(command, new AskProgram.Asker() {
					public void answered(Reply reply) {
						assertTrue(SwingUtilities.isEventDispatchThread());
						said[0] = reply;
					}
				});
				return null;
			}
		});
		for (int i = 0; i < 600 && said[0] == null; i++) {
			Thread.sleep(50);
			onSwing(NOTHING);
		}
		assertNotNull("an answer in 30 s", said[0]);
		return said[0];
	}

	/** Whatever goes wrong, the page gets an answer; without one it would say <i>Working it out…</i> for ever. */
	@Test
	public void anUnexpectedErrorIsAnAnswerToo() throws Exception {
		String error = run(new RunFolder(dir), "ask", new Question("Reading.Temp", 7, null, true, false)).error;
		assertTrue(error, error.startsWith("java.lang.NullPointerException"));
		assertFalse(AskCommand.isAnyGoing());
	}

	/** A question that nobody waits for ends with its process, and says nothing. */
	@Test
	public void aCancelledQuestionEndsItsProcess() throws Exception {
		LearnRun run = new LearnRun(null, null, null, null, null);
		run.fake = LearnMTheoryTest.fake("sleep");
		final AskCommand command = new AskCommand(new RunFolder(dir), locator(), run, new File(tmp.getRoot(), "questions"));
		final int[] said = new int[1];
		Runnable cancel = onSwing(new Callable<Runnable>() {
			public Runnable call() {
				return command.ask(new Question("Reading.Temp", 7, new JSONArray(), true, false), new AskProgram.Asker() {
					public void answered(Reply reply) {
						said[0]++;
					}
				});
			}
		});
		for (int i = 0; i < 600 && !PipelineRun.isAnyGoing(); i++) {
			Thread.sleep(20);
		}
		assertTrue("the program can't be replaced meanwhile", PipelineRun.isAnyGoing());
		cancel.run();
		for (int i = 0; i < 600 && AskCommand.isAnyGoing(); i++) {
			Thread.sleep(20);
		}
		assertFalse(AskCommand.isAnyGoing());
		onSwing(NOTHING);
		assertEquals(0, said[0]);
	}

	@Test
	public void withoutTheProgramThePageSaysSo() throws Exception {
		final AskCommand command = new AskCommand(new RunFolder(dir), locator(), null);
		final Reply[] said = new Reply[1];
		onSwing(new Callable<Void>() {
			public Void call() {
				command.ask(new Question("Reading.Temp", 7, new JSONArray(), true, false), new AskProgram.Asker() {
					public void answered(Reply reply) {
						said[0] = reply;
					}
				});
				return null;
			}
		});
		onSwing(NOTHING);
		assertSame(Reply.NO_PROGRAM, said[0]);
	}

	// ---- the window

	/** What a screen reader hears of a cell besides its text. */
	private static String described(JTable table, int row, int column) {
		return table.prepareRenderer(table.getCellRenderer(row, column), row, column).getAccessibleContext().getAccessibleDescription();
	}

	/** What the table does when the keyboard comes to it; without a screen no component gets the real focus. */
	private static void focus(JTable table) {
		for (java.awt.event.FocusListener l : table.getFocusListeners()) {
			l.focusGained(new java.awt.event.FocusEvent(table, java.awt.event.FocusEvent.FOCUS_GAINED));
		}
	}

	@Test
	public void theWholeWayInTheWindow() throws Exception {
		final LearningWindow w = open();
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				assertEquals(" ", status(w));
				assertFalse(button(w, "main").isEnabled());
				((JComboBox<?>) Ui.named(w, "askColumn")).setSelectedIndex(1);
				assertEquals("of this row of Reading:", ((JLabel) Ui.named(w, "askOfThis")).getText());
				type(w, "rqx7");
				JList<?> found = (JList<?>) Ui.named(w, "askMatches");
				assertEquals("rqx7", found.getModel().getElementAt(0));
				assertEquals(11, found.getModel().getSize());
				assertTrue(texts(w).contains("Choose a row to see an answer."));
				found.setSelectedIndex(0);
				press(found, "ENTER");
				assertEquals(7, program.last().row);
				assertEquals("Looking up what is known… 0 s", status(w));
				assertTrue(button(w, "cancel").isVisible());
				program.says(json("known"));
				assertFalse(button(w, "cancel").isVisible());
				assertFalse(button(w, "copyAnswer").isEnabled());
				JTable known = (JTable) Ui.named(w, "askKnown");
				assertEquals("Stopped (rqx7)", known.getValueAt(0, 0));
				assertEquals("Kind (mqx43)", known.getValueAt(1, 0));
				assertEquals("Drill", known.getValueAt(1, 1));
				assertEquals(true, known.getValueAt(1, 2));
				assertFalse(button(w, "resetKnown").isVisible());
				assertEquals("a grey row says so to a screen reader", "It can't change this answer.", described(known, 2, 0));
				assertEquals("It can't change this answer.", described(known, 2, 1));
				assertEquals("It can't change this answer.", described(known, 2, 2));
				assertNull(described(known, 0, 0));
				assertNull(described(known, 0, 2));

				assertEquals(-1, known.getSelectedRow());
				focus(known);
				assertEquals("the row that Space and Enter are about", 0, known.getSelectedRow());
				press(known, "SPACE");
				program.says(json("known"));
				assertEquals(false, known.getValueAt(0, 2));
				known.setRowSelectionInterval(1, 1);
				focus(known);
				assertEquals("a row that is selected stays so", 1, known.getSelectedRow());
				known.setRowSelectionInterval(0, 0);
				press(known, "SPACE");
				program.says(json("known"));
				assertEquals(true, known.getValueAt(0, 2));

				button(w, "main").doClick(0);
				program.says(json("answer"));
				assertEquals("64.4554 to 74.4433: 74.6%", said(w, "askHeadline"));
				assertEquals("Calculated exactly from the learned model.", status(w));
				assertNull("Temp is better, so nothing comes before the answer", Ui.named(w, "askWarning"));
				assertNotNull(Ui.named(w, "askBefore"));
				button(w, "copyAnswer").doClick(0);
				assertTrue(copied, copied.startsWith("Temp of rqx7\n") && copied.endsWith("MEBN Learning, my tables\n"));
				assertEquals("Copied.", status(w));

				known.setRowSelectionInterval(2, 2);
				press(known, "SPACE");
				program.says(json("known"));
				assertEquals(false, known.getValueAt(2, 2));
				assertEquals("the same row stays selected", 2, known.getSelectedRow());
				assertTrue(texts(w).toString(), texts(w).contains("What is known has changed. Choose Ask to see the new answer."));
				assertFalse("an old answer isn't copied", button(w, "copyAnswer").isEnabled());
				button(w, "resetKnown").doClick(0);
				program.says(json("known"));
				assertEquals(true, known.getValueAt(2, 2));
				return null;
			}
		});
	}

	/** For a number the user types another one, or picks a group. */
	@Test
	public void aNumberIsChangedByTyping() throws Exception {
		ranges();
		final LearningWindow w = open();
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				JSONObject list = json("known");
				JSONObject temp = known(list, PART); // a number among the known values
				temp.put("node", "Reading.Temp").put("state_number", 1).put("cell", "72.87328").put("used", true);
				((JComboBox<?>) Ui.named(w, "askColumn")).setSelectedIndex(3);
				type(w, "rqx7");
				((JTextField) Ui.named(w, "askKey0")).postActionEvent(); // Enter
				program.says(list.put("node", "Reading.Stopped").put("in_tables", new JSONObject().put("state_number", 1)));
				JTable known = (JTable) Ui.named(w, "askKnown");
				assertEquals("72.87328 · 64.4554 to 74.4433", known.getValueAt(0, 1));
				edit(known, 0, "80");
				assertEquals(2, program.last().changes.getJSONObject(0).getInt("state_number"));
				program.says(list);
				assertEquals("80 · over 74.4433, instead of 72.87328", known.getValueAt(0, 1));
				edit(known, 0, "up to 64.4554");
				program.says(list);
				assertEquals("up to 64.4554, instead of 72.87328", known.getValueAt(0, 1));
				assertFalse("a group that is picked has no number", Ui.named(w, "askBeyond").isVisible());
				edit(known, 0, "1200.5");
				program.says(list);
				assertTrue(Ui.named(w, "askBeyond").isVisible());
				assertTrue(all(Ui.named(w, "askBeyond")), all(Ui.named(w, "askBeyond")).contains("1,200.5 is more than any Temp the model learned from (41.5 to 1,099.7). It counts as over 74.4433."));
				edit(known, 0, "up to 64.4554");
				program.says(list);
				assertFalse(Ui.named(w, "askBeyond").isVisible());
				int asked = program.asked.size();
				edit(known, 0, "warm");
				assertEquals("nothing to ask", asked, program.asked.size());
				assertEquals("Temp has no value “warm”. Type a number or pick a group.", said(w, "askKnownNote"));
				assertTrue(Ui.named(w, "askKnownNote").isVisible());
				edit(known, 2, "Saw");
				assertEquals(2, program.last().changes.length());
				return null;
			}
		});
	}

	/** With a changed value and its sentence, all buttons stay inside a small window (#3994). */
	@Test
	public void theButtonsStayInsideASmallWindow() throws Exception {
		for (final Locale spoken : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			language = spoken;
			final LearningWindow w = withParts("Kind");
			onSwing(new Callable<Void>() {
				public Void call() throws Exception {
					SmallWindow.check(w, spoken + ", Ask before a question");
					JTable known = askedAbout(w);
					edit(known, 1, "Saw");
					SmallWindow.check(w, spoken + ", Ask at work");
					program.says(json("known"));
					assertTrue(Ui.named(w, "askOnlyValue").isVisible());
					SmallWindow.check(w, spoken + ", Ask with a changed value");
					return null;
				}
			});
		}
	}

	/** Another value of a column that finds the rows of another table doesn't find other rows (#3315). */
	@Test
	public void aChangedPartOfAKeySaysThatTheLinksStay() throws Exception {
		final LearningWindow w = withParts("Kind");
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				JTable known = askedAbout(w);
				edit(known, 0, "yes".equals(known.getValueAt(0, 1)) ? "no" : "yes");
				program.says(json("known"));
				assertFalse("Stopped finds no row", Ui.named(w, "askOnlyValue").isVisible());
				edit(known, 1, "Saw");
				program.says(json("known"));
				assertTrue(Ui.named(w, "askOnlyValue").isVisible());
				assertEquals("Changing Kind doesn't change which rows are linked, so the other values stay the same.", said(w, "askOnlyValue"));
				button(w, "resetKnown").doClick(0);
				program.says(json("known"));
				assertFalse(Ui.named(w, "askOnlyValue").isVisible());
				return null;
			}
		});
	}

	@Test
	public void severalChangedPartsOfKeysAreNamedInTheOrderOfTheList() throws Exception {
		final LearningWindow w = withParts("Stopped", "Kind");
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				JTable known = askedAbout(w);
				edit(known, 1, "Saw");
				program.says(json("known"));
				edit(known, 0, "yes".equals(known.getValueAt(0, 1)) ? "no" : "yes");
				program.says(json("known"));
				assertEquals("Changing Stopped and Kind doesn't change which rows are linked, so the other values stay the same.", said(w, "askOnlyValue"));
				return null;
			}
		});
	}

	/** The window of a run in which these columns are parts of keys. */
	private LearningWindow withParts(String... columns) throws Exception {
		org.json.JSONArray parts = new org.json.JSONArray();
		for (String c : columns) {
			for (String table : new String[] { "Machine", "Reading" }) {
				parts.put(new JSONObject().put("table", table).put("column", c).put("part", new JSONObject().put("of", "key")));
			}
		}
		Files.write(new File(dir, "check/check.json").toPath(), new JSONObject().put("columns", parts).toString().getBytes(StandardCharsets.UTF_8));
		return open();
	}

	/** Chooses a row to ask about. @return the list of its known values */
	private JTable askedAbout(LearningWindow w) throws Exception {
		((JComboBox<?>) Ui.named(w, "askColumn")).setSelectedIndex(1);
		type(w, "rqx7");
		((JTextField) Ui.named(w, "askKey0")).postActionEvent(); // Enter
		program.says(json("known"));
		return (JTable) Ui.named(w, "askKnown");
	}

	private static void edit(JTable known, int row, String text) {
		known.setRowSelectionInterval(row, row);
		press(known, "F2");
		assertTrue(known.isEditing());
		JComboBox<?> box = (JComboBox<?>) known.getEditorComponent();
		box.setSelectedItem(text);
		if (known.isEditing()) { // picking a group ends it by itself
			known.getCellEditor().stopCellEditing();
		}
	}

	/** Quality's warning comes before the answer, and a line with few cases is marked. */
	@Test
	public void aColumnThatIsNotPredictedWarnsFirst() throws Exception {
		JSONObject report = json("report");
		for (Object c : report.getJSONArray("columns")) {
			((JSONObject) c).put("label", "not-clear");
		}
		Files.write(new File(dir, "report.json").toPath(), report.toString().getBytes(StandardCharsets.UTF_8));
		final LearningWindow w = open();
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				((JComboBox<?>) Ui.named(w, "askColumn")).setSelectedIndex(1);
				type(w, "rqx7");
				((JTextField) Ui.named(w, "askKey0")).postActionEvent(); // Enter
				program.says(json("known"));
				button(w, "main").doClick(0);
				program.says(json("answer"));
				List<String> all = texts((Container) Ui.named(w, "askAnswer"));
				assertEquals("In Quality, it is not clear that Temp is better than its frequencies.", all.get(0));
				button(w, "copyAnswer").doClick(0);
				assertTrue(copied, copied.startsWith("In Quality, it is not clear"));
				button(w, "main").doClick(0);
				program.reply(new Reply(null, "no answer: x"));
				assertEquals("There is no answer. mebn-learning says: no answer: x", texts((Container) Ui.named(w, "askFailed")).get(0));
				assertEquals(" ", status(w));
				return null;
			}
		});
	}

	/** Whatever isn't better is said before the answer. */
	@Test
	public void everyLabelButBetterWarns() throws Exception {
		String[][] said = { { "worse", "In Quality, Temp did worse than its frequencies: gain " }, { "no-better", "In Quality, Temp is no better than its frequencies." },
				{ "not-clear", "In Quality, it is not clear that Temp" }, { "untested", "In Quality, Temp was not tested." }, { "better", null } };
		for (String[] label : said) {
			JSONObject report = json("report");
			for (Object c : report.getJSONArray("columns")) {
				((JSONObject) c).put("label", label[0]);
			}
			Files.write(new File(dir, "report.json").toPath(), report.toString().getBytes(StandardCharsets.UTF_8));
			AskWords say = words(answered(json("known"), json("answer")), Locale.US);
			assertEquals(label[0], label[1] != null, say.isDoubted());
			assertEquals(say.copy("x"), label[1] != null, say.copy("x").startsWith("In Quality, "));
			assertTrue(say.copy("x"), label[1] == null || say.copy("x").startsWith(label[1]));
		}
	}

	/** Without a score there is nothing to warn from: the page says that it doesn't know. */
	@Test
	public void withoutAScoreThereIsNoWarning() throws Exception {
		JSONObject report = json("report");
		report.put("columns", new JSONArray());
		Files.write(new File(dir, "report.json").toPath(), report.toString().getBytes(StandardCharsets.UTF_8));
		AskWords say = words(answered(json("known"), json("answer")), Locale.US);
		assertFalse(say.isDoubted());
		assertTrue(say.copy("x"), say.copy("x").contains("How far to trust it\nThe report of this run doesn't say how well Temp is predicted.\n"));
		say = new AskWords(ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH), Locale.US, answered(json("known"), json("answer")), null);
		assertFalse("a report that can't be read", say.isDoubted());
	}

	/** Another theme or another page builds the page again: the question is still there. The start page ends it. */
	@Test
	public void theQuestionStaysWhileTheRunIsOpen() throws Exception {
		final LearningWindow w = open();
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				List<Step> steps = w.getModel().getPath().steps();
				((JComboBox<?>) Ui.named(w, "askColumn")).setSelectedIndex(1);
				type(w, "rqx7");
				((JTextField) Ui.named(w, "askKey0")).postActionEvent(); // Enter
				program.says(json("known"));
				button(w, "main").doClick(0);
				w.show(steps.get(3));
				program.says(json("answer"));
				w.show(steps.get(5));
				assertEquals("64.4554 to 74.4433: 74.6%", said(w, "askHeadline"));
				assertEquals("rqx7", ((JTextField) Ui.named(w, "askKey0")).getText());
				assertEquals(1, ((JComboBox<?>) Ui.named(w, "askColumn")).getSelectedIndex());
				type(w, "rqx100");
				assertTrue(button(w, "backToData").isVisible());
				button(w, "backToData").doClick(0);
				assertNull(Ui.named(w, "askPage"));
				w.show(steps.get(5));
				type(w, "rqx396");
				assertEquals(0, program.cancelled);
				w.showStart();
				assertEquals("nobody waits for it", 1, program.cancelled);
				return null;
			}
		});
		settle(w);
	}

	/** The program doesn't go on working for a window that is gone. */
	@Test
	public void closingTheWindowEndsItsQuestion() throws Exception {
		final LearningWindow w = open();
		onSwing(new Callable<Void>() {
			public Void call() {
				((JComboBox<?>) Ui.named(w, "askColumn")).setSelectedIndex(1);
				type(w, "rqx396");
				assertEquals("it is being asked", 394, program.last().row); // two rows before it were left out
				assertEquals(0, program.cancelled);
				w.close();
				assertEquals(1, program.cancelled);
				return null;
			}
		});
	}

	/** Tables that are read after the user opened another run aren't that run's. */
	@Test
	public void tablesOfAnotherRunAreDropped() throws Exception {
		final LearningWindow w = window(); // the first run's tables are being read, or were just now
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				RunFolder folder = new RunFolder(dir);
				RunModel m = new RunModel(LearningPaths.OWN_DATA, "other tables");
				m.replay(folder.readEvents());
				w.open(m, folder);
				w.show(m.getPath().steps().get(5)); // reads again
				w.open(m, folder);
				return null;
			}
		});
		for (Thread t : Thread.getAllStackTraces().keySet()) {
			if (t.getName().equals("mebn-learning tables")) {
				t.join(20000);
			}
		}
		onSwing(NOTHING);
		onSwing(new Callable<Void>() {
			public Void call() {
				w.show(w.getModel().getPath().steps().get(5));
				assertNotNull("it reads its own", Ui.named(w, "askReading"));
				return null;
			}
		});
		until(w, "askPage");
	}

	@Test
	public void tablesThatCannotBeReadAreNamed() throws Exception {
		Files.delete(new File(dir, "check/data/keys.json").toPath());
		final LearningWindow w = window();
		until(w, "askUnreadable");
		onSwing(new Callable<Void>() {
			public Void call() {
				String said = texts((Container) Ui.named(w, "askUnreadable")).toString();
				assertTrue(said, said.contains("The tables of this run can't be read.") && said.contains("keys.json"));
				return null;
			}
		});
	}

	/** Not one of the errors that a damaged file is expected to give; the page would read for ever if it weren't caught. */
	@Test
	public void anUnexpectedErrorWhileTheTablesAreReadIsShown() throws Exception {
		Files.write(new File(dir, "learned/theory.json").toPath(), "{\"schema\": {\"attrs\": [1]}, \"families\": {}}".getBytes(StandardCharsets.UTF_8));
		final LearningWindow w = window();
		until(w, "askUnreadable");
		onSwing(new Callable<Void>() {
			public Void call() {
				String said = texts((Container) Ui.named(w, "askUnreadable")).toString();
				assertTrue(said, said.contains("java.lang.ClassCastException"));
				return null;
			}
		});
	}

	// ---- helpers

	private String copied;
	private Locale language = Locale.ENGLISH;

	private ProgramLocator locator() {
		return new ProgramLocator(prefs, tmp.getRoot().getPath(), false);
	}

	private LearningWindow open() throws Exception {
		LearningWindow w = window();
		until(w, "askPage");
		return w;
	}

	private LearningWindow window() throws Exception {
		final LearningWindow w = onSwing(new Callable<LearningWindow>() {
			public LearningWindow call() {
				return new LearningWindow(ResourceBundle.getBundle(Resources.class.getName(), language), new QualityPageTest.NoHost(), locator(),
						new RunFolders(new File(tmp.getRoot(), "runs")));
			}
		});
		settle(w);
		onSwing(new Callable<Void>() {
			public Void call() throws Exception {
				w.asker = program;
				w.clip = new LearningWindow.Clip() {
					public void put(String text) {
						copied = text;
					}
				};
				RunFolder folder = new RunFolder(dir);
				RunModel m = new RunModel(LearningPaths.OWN_DATA, "my tables");
				m.replay(folder.readEvents());
				w.open(m, folder);
				w.show(m.getPath().steps().get(5));
				return null;
			}
		});
		return w;
	}

	/** The start page reads the runs in the background, and needs the settings, which go with the test. */
	static void settle(final LearningWindow w) throws Exception {
		final List<String> reading = Arrays.asList(ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH).getString("readingRuns"),
				ResourceBundle.getBundle(Resources.class.getName(), new Locale("pt", "BR")).getString("readingRuns"));
		for (int i = 0; reading.contains(onSwing(new Callable<String>() {
			public String call() {
				return ((JLabel) Ui.named(w, "startStatus")).getText();
			}
		})); i++) {
			assertTrue("the runs were read", i < 2000);
			Thread.sleep(10);
		}
	}

	/** Waits until the tables are read. */
	private static void until(final LearningWindow w, final String name) throws Exception {
		for (int i = 0; i < 600; i++) {
			if (onSwing(new Callable<Boolean>() {
				public Boolean call() {
					return Ui.named(w, name) != null;
				}
			})) {
				return;
			}
			Thread.sleep(20);
		}
		throw new AssertionError(name + " isn't there");
	}

	private static final Callable<Void> NOTHING = new Callable<Void>() {
		public Void call() {
			return null;
		}
	};

	private static <T> T onSwing(Callable<T> what) throws Exception {
		FutureTask<T> task = new FutureTask<T>(what);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	private static AbstractButton button(LearningWindow w, String name) {
		return (AbstractButton) Ui.named(w, name);
	}

	private static String status(LearningWindow w) {
		return ((JLabel) Ui.named(w, "status")).getText();
	}

	private static String said(LearningWindow w, String name) {
		return Ui.named(w, name).getAccessibleContext().getAccessibleName();
	}

	/** All that the labels of a part of the page say. */
	private static String all(Component c) {
		StringBuilder said = new StringBuilder(c instanceof JLabel && ((JLabel) c).getText() != null ? ((JLabel) c).getAccessibleContext().getAccessibleName() : "");
		for (Component x : c instanceof JComponent ? ((JComponent) c).getComponents() : new Component[0]) {
			said.append(all(x));
		}
		return said.toString();
	}

	private static void type(LearningWindow w, String text) {
		((JTextField) Ui.named(w, "askKey0")).setText(text);
	}

	/** Does what the key is bound to, as the keyboard would. */
	private static void press(JComponent c, String key) {
		Object name = c.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(key));
		name = name == null ? c.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(KeyStroke.getKeyStroke(key)) : name;
		assertNotNull(key, name);
		c.getActionMap().get(name).actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, String.valueOf(name)));
	}

	/** The texts that can be seen, in order. */
	private static List<String> texts(Container c) {
		List<String> all = new ArrayList<String>();
		for (Component x : c.getComponents()) {
			if (x.isVisible() && x instanceof JLabel) {
				all.add(x.getAccessibleContext().getAccessibleName());
			}
			if (x.isVisible() && x instanceof Container) {
				all.addAll(texts((Container) x));
			}
		}
		return all;
	}
}
