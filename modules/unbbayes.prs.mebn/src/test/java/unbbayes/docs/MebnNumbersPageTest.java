package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Checker;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Compiler;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.NumberTestModel;

/**
 * The guide about numbers in a MEBN model, {@code docs/user-guide/mebn-numbers.md} and {@code docs/pt/mebn-numeros.md}, says what MEBN does (#2595):
 * its scripts compile, and its tables have MEBN's answers.
 */
public class MebnNumbersPageTest extends NumberTestModel {

	static final String FOLDER = "modules/unbbayes.prs.mebn/examples/mebn/ServerRoom/";
	private static final String ENGLISH = "docs/user-guide/mebn-numbers.md";
	private static final String PORTUGUESE = "docs/pt/mebn-numeros.md";
	/** S3 shows 29.3. */
	private static final List<Finding> THIRD_READING = Collections.singletonList(new Finding("Reading", new String[] { "S3" }, "29.3"));

	private static String page(String path) throws Exception {
		return new String(Files.readAllBytes(TutorialPage.projectFile(path).toPath()), StandardCharsets.UTF_8).replace("\r", "");
	}

	private static HeadlessMebn.Model example() throws Exception {
		File folder = TutorialPage.projectFile(FOLDER + "ServerRoom.ubf").getParentFile();
		return HeadlessMebn.load(new File(folder, "ServerRoom.ubf"), new File(folder, "ServerRoom.plm"));
	}

	private static Answer answer(HeadlessMebn.Model model, List<Finding> findings, String node, String entity) throws Exception {
		HeadlessMebn.Result result = HeadlessMebn.query(model, findings, Collections.singletonList(new Question(node, entity)));
		assertEquals(Collections.emptyList(), result.getWarnings());
		assertEquals(Collections.emptyList(), result.getKnowledgeBaseProblems());
		return result.getAnswers().get(0);
	}

	/** Checks that both pages have a row of a table, the Portuguese one with decimal commas. */
	private static void row(String english, String portuguese) throws Exception {
		assertTrue(english, page(ENGLISH).contains("\n" + english + "\n"));
		assertTrue(portuguese, page(PORTUGUESE).contains("\n" + portuguese.replace('.', ',') + "\n"));
	}

	private static String one(double number) {
		return String.format(Locale.ROOT, "%.1f", number);
	}

	/** The example with the nodes that only the page has. */
	private void moreNodes() throws Exception {
		mebn = example().getMebn();
		type("Person");
		mfrag("Person_MFrag", "p:Person").number("Age", "Int[0..inf]", "p");
		MFragOf smoke = mfrag("Smoke_MFrag", "r:Room");
		smoke.bool("Smoke", "r");
		smoke.input("Temperature", "r");
		MFragOf warm = mfrag("Warm_MFrag", "r:Room", "s:Sensor");
		warm.link("r", "Location", "s");
		warm.bool("Warm", "r");
		warm.input("Reading", "s");
	}

	/** Each script names its node in its first line; those of the example are the example's own. */
	/** The pages say that the example is in the folder of the plug-in; its package has a list of files, dist.xml. */
	@Test
	public void theExampleIsInThePackage() throws Exception {
		String list = page("modules/unbbayes.prs.mebn/dist.xml");
		String[] files = TutorialPage.projectFile(FOLDER + "ServerRoom.ubf").getParentFile().list();
		assertEquals(3, files.length);
		for (String file : files) {
			assertTrue(file, list.contains("<include>mebn/ServerRoom/" + file + "</include>"));
		}
	}

	@Test
	public void theScriptsCompile() throws Exception {
		moreNodes();
		List<List<String>> scripts = new ArrayList<List<String>>();
		for (String path : new String[] { ENGLISH, PORTUGUESE }) {
			List<String> found = new ArrayList<String>();
			Matcher block = Pattern.compile("```lpd\n(lpd2 *// (\\w+)\\(.*?)\n```", Pattern.DOTALL).matcher(page(path));
			while (block.find()) {
				ResidentNode node = mebn.getDomainResidentNode(block.group(2));
				Lpd2Checker.Result result = Lpd2Compiler.check(block.group(1), node);
				assertEquals(block.group(1), Collections.emptyList(), result.getErrors());
				assertEquals(block.group(1), Collections.emptyList(), result.getWarnings());
				if (node.getTableFunction() != null) {
					assertEquals("the example has the page's script", plain(node.getTableFunction()), plain(block.group(1)));
				}
				found.add(block.group(1));
			}
			scripts.add(found);
		}
		assertEquals(6, scripts.get(0).size());
		assertEquals("the same scripts in Portuguese", scripts.get(0), scripts.get(1));
	}

	private static String plain(String script) {
		return script.replaceAll("//.*", "").replaceAll("\\s+", " ").trim();
	}

	/** What the text says is refused. */
	@Test
	public void theWrongScriptsAreRefused() throws Exception {
		moreNodes();
		mebn.getDomainResidentNode("Age").setTableFunction("lpd2 bins { 0..18: 0.2, 18..65: 0.6, 65..inf: 0.2 }");
		MFragOf old = mfrag("Old_MFrag", "p:Person");
		old.bool("Old", "p");
		old.number("Next", "Real", "p");
		old.input("Age", "p");
		String[][] wrong = { { "Reading", "truncate", "normal(mean: mean { r : Temperature(r) }, sd: 2)" }, { "Reading", "set", "truncate(normal(mean: Temperature(r), sd: 2), -50, 150)" },
				{ "Alarm", "=", "case { any { s : Reading(s) = 30 } -> true; else -> false }" }, { "Old", "40", "case { Age(p) >= 40 -> true; else -> false }" },
				{ "Next", "Age", "normal(mean: Age(p), sd: 1)" }, { "Age", "", "truncate(normal(mean: 40, sd: 9), 0, inf)" } };
		for (String[] each : wrong) {
			List<?> errors = Lpd2Compiler.check("lpd2 " + each[2], mebn.getDomainResidentNode(each[0])).getErrors();
			assertFalse(each[2], errors.isEmpty());
			assertTrue(errors.toString(), errors.toString().contains(each[1]));
		}
		assertEquals(Collections.emptyList(), Lpd2Compiler.check("lpd2 case { Age(p) >= 65 -> true; else -> false }", mebn.getDomainResidentNode("Old")).getErrors());
	}

	@Test
	public void theAnswersOfTheExample() throws Exception {
		HeadlessMebn.Model model = example();
		List<Finding> none = Collections.emptyList();
		Answer[] cooling = { answer(model, none, "Cooling", "R1"), answer(model, THIRD_READING, "Cooling", "R1") };
		String before = one(100 * cooling[0].getMarginal("broken")), after = one(100 * cooling[1].getMarginal("broken"));
		row("| Is the cooling broken? | " + before + " % | " + after + " % | approximate |",
				"| O ar-condicionado está quebrado? | " + before + " % | " + after + " % | aproximada |");
		Answer[] temperature = { answer(model, none, "Temperature", "R1"), answer(model, THIRD_READING, "Temperature", "R1") };
		before = one(temperature[0].getAverage()) + " °C";
		after = one(temperature[1].getAverage()) + " °C";
		row("| `Temperature(R1)`, average | " + before + " | " + after + " | approximate |", "| `Temperature(R1)`, média | " + before + " | " + after + " | aproximada |");
		double[][] ends = { temperature[0].getNineOfTen(), temperature[1].getNineOfTen() };
		row("| `Temperature(R1)`, 9 of 10 cases | " + one(ends[0][0]) + " to " + one(ends[0][1]) + " °C | " + one(ends[1][0]) + " to " + one(ends[1][1]) + " °C | approximate |",
				"| `Temperature(R1)`, 9 de 10 casos | " + one(ends[0][0]) + " a " + one(ends[0][1]) + " °C | " + one(ends[1][0]) + " a " + one(ends[1][1]) + " °C | aproximada |");
		for (Answer each : new Answer[] { cooling[0], cooling[1], temperature[0], temperature[1] }) {
			assertEquals("approximate", each.getLabel());
			assertTrue(each.getLabelReason(), each.getLabelReason().contains("uses the value of Temperature"));
		}
		assertTrue(page(ENGLISH).contains("// " + String.valueOf(temperature[1].getAverage()).substring(0, 7) + "…"));
		assertNull(temperature[1].getWideStep());
		// room R2 has no reading
		assertEquals(0.1, answer(model, none, "Cooling", "R2").getMarginal("broken"), 1e-6);
		assertEquals(22.8, answer(model, none, "Temperature", "R2").getAverage(), 1e-6);
		// a reading above 30: 12.85 % and 6.69 % by the formulas for normal distributions
		assertEquals(0.1285, answer(model, none, "Alarm", "R1").getMarginal("true"), 5e-4);
		assertEquals(0.0669, answer(model, none, "Alarm", "R2").getMarginal("true"), 5e-4);
		// the right values: a mixture of two normal distributions
		String first = one(100 * right(0.1, 30, 3, 2, 28.4, 27.1)[0]), second = one(100 * right(0.1, 30, 3, 2, 28.4, 27.1, 29.3)[0]);
		assertTrue(page(ENGLISH).contains("\nThe right values here are " + first + " % and " + second + " %, calculated without UnBBayes.\n"));
		assertTrue(page(PORTUGUESE).contains("\nOs valores certos aqui são " + first.replace('.', ',') + " % e " + second.replace('.', ',') + " %, calculados sem o UnBBayes.\n"));
	}

	/** Few steps can be far from the right answer, and more bring it closer. */
	@Test
	public void moreStepsComeCloser() throws Exception {
		for (int steps : new int[] { 32, 64, 128 }) {
			clear();
			type("Room", "R1");
			type("Sensor", "S1", "S2");
			mfrag("Location_MFrag", "s:Sensor").entity("Location", "Room", "s");
			MFragOf room = mfrag("Room_MFrag", "r:Room");
			ResidentNode cooling = room.states("Cooling", Arrays.asList("works", "broken"), "r");
			cooling.setTableFunction("lpd2 { works: 0.95, broken: 0.05 }");
			ResidentNode temperature = room.number("Temperature", new NodeNumber(NumericType.parse("Real"), steps, Collections.<Double>emptyList()), "r");
			temperature.setTableFunction("lpd2 case { Cooling(r) = works -> normal(22, 2); else -> normal(32, 4) }");
			room.edge(cooling, temperature);
			MFragOf reading = mfrag("Reading_MFrag", "s:Sensor", "r:Room");
			reading.link("r", "Location", "s");
			reading.number("Reading", "Real", "s").setTableFunction("lpd2 normal(mean { r : Temperature(r) }, 1)");
			reading.input("Temperature", "r");
			find("Location", "R1", "S1");
			find("Location", "R1", "S2");
			find("Reading", "29.5", "S1");
			find("Reading", "30.2", "S2");
			Answer broken = ask("Cooling", "R1"), average = ask("Temperature", "R1");
			String row = "| " + steps + " | " + one(100 * broken.getMarginal("broken")) + " % | " + one(average.getAverage()) + " °C |";
			row(row, row);
			assertNotNull("the warning about a wide step", average.getWideStep());
			assertNull("Cooling has only its label", broken.getWideStep());
			assertEquals("approximate", broken.getLabel());
		}
		double[] right = right(0.05, 32, 4, 1, 29.5, 30.2);
		String values = " | **" + one(100 * right[0]) + " %** | **" + one(right[1]) + " °C** |";
		row("| **The right answer**" + values, "| **A resposta certa**" + values);
	}

	/** A finding outside the type, one that isn't a single number, and the values of four numbers. */
	@Test
	public void whatStopsAQuestion() throws Exception {
		HeadlessMebn.Model model = example();
		for (String value : new String[] { "200", "28..30", "warm" }) {
			try {
				answer(model, Collections.singletonList(new Finding("Reading", new String[] { "S3" }, value)), "Cooling", "R1");
				fail(value);
			} catch (HeadlessMebnException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains(value));
			}
		}
		for (int sensors : new int[] { 3, 4 }) {
			clear();
			type("Room", "R1");
			type("Sensor", Arrays.copyOf(new String[] { "S1", "S2", "S3", "S4" }, sensors));
			mfrag("Reading_MFrag", "s:Sensor").number("Reading", "Real", "s").setTableFunction("lpd2 normal(22, 2)");
			MFragOf average = mfrag("Average_MFrag", "r:Room", "s:Sensor");
			average.number("Average", "Real", "r").setTableFunction("lpd2 normal(mean { s : Reading(s) }, 1)");
			average.input("Reading", "s");
			try {
				assertEquals(22, ask("Average", "R1").getAverage(), 0.1);
				assertEquals("only three fit", 3, sensors);
			} catch (HeadlessMebnException expected) {
				assertEquals(expected.getMessage(), 4, sensors);
				assertTrue(expected.getMessage(), expected.getMessage().contains("nobody observed"));
			}
		}
	}

	/** S3 shows 31 and there is no alarm: only a question that depends on both findings sees that they contradict each other. */
	@Test
	public void findingsThatContradictEachOther() throws Exception {
		HeadlessMebn.Model model = example();
		mebn = model.getMebn();
		MFragOf both = mfrag("Both_MFrag", "r:Room", "s:Sensor");
		both.link("r", "Location", "s");
		both.bool("Both", "r").setTableFunction("lpd2 case { Alarm(r) = true and any { s : Reading(s) > 30 } -> true; else -> false }");
		both.input("Reading", "s");
		both.input("Alarm", "r");
		Finding reading = new Finding("Reading", new String[] { "S3" }, "31"), noAlarm = new Finding("Alarm", new String[] { "R1" }, "false");
		assertEquals("the alarm adds nothing", answer(model, Collections.singletonList(reading), "Cooling", "R1").getMarginal("broken"),
				answer(model, Arrays.asList(reading, noAlarm), "Cooling", "R1").getMarginal("broken"), 1e-6);
		try {
			answer(model, Arrays.asList(reading, noAlarm), "Both", "R1");
			fail("it depends on both");
		} catch (HeadlessMebnException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("can't all be true"));
		}
	}

	/**
	 * The probability that the cooling is broken and the average temperature, by the formulas for normal distributions.
	 *
	 * @param error the standard deviation of a sensor
	 */
	private static double[] right(double broken, double mean, double sd, double error, double... readings) {
		double[][] cases = { { broken, mean, sd * sd }, { 1 - broken, 22, 4 } };
		for (double[] each : cases) {
			for (double reading : readings) {
				double spread = each[2] + error * error, share = each[2] / spread, off = reading - each[1];
				each[0] *= Math.exp(-off * off / (2 * spread)) / Math.sqrt(spread);
				each[1] += share * off;
				each[2] *= 1 - share;
			}
		}
		double sum = cases[0][0] + cases[1][0];
		return new double[] { cases[0][0] / sum, (cases[0][0] * cases[0][1] + cases[1][0] * cases[1][1]) / sum };
	}
}
