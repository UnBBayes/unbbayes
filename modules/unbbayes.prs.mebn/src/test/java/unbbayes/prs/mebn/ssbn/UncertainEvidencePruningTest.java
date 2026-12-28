package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;

/**
 * A node with a likelihood isn't known, so the evidence behind it still counts (#3481). The model is VehicleIdentification with
 * simple tables, worked out by hand here.
 */
public class UncertainEvidencePruningTest {

	private static final File VEHICLES = new File("../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf");
	static final String[] STATES = {"NonVehicle", "Tracked", "Wheeled"};
	static final double[] TYPE = {0.5, 0.3, 0.2};
	/** A report given the type of its object, [type][report]. */
	static final double[][] REPORT = {{0.8, 0.1, 0.1}, {0.1, 0.7, 0.2}, {0.1, 0.3, 0.6}};
	/** A report given the type and the weather, [weather][type][report]: in Cloudy weather it says little. */
	private static final double[][][] BY_WEATHER = {REPORT, {{0.4, 0.3, 0.3}, {0.3, 0.4, 0.3}, {0.2, 0.3, 0.5}}};
	private static final double[] WEATHER = {0.75, 0.25};
	static final double[] LIKELIHOOD = {0.1, 0.5, 0.9};
	private static final double[] NEW_PROBABILITIES = {0.1, 0.5, 0.4};

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	static String table(double[] numbers) {
		StringBuilder text = new StringBuilder("[ ");
		for (int s = 0; s < STATES.length; s++) {
			text.append(s == 0 ? "" : ", ").append(STATES[s]).append(" = ").append(numbers[s]);
		}
		return text.append(" ]").toString();
	}

	static String byType(double[][] rows) {
		return "if any obj have ( ObjectType = NonVehicle ) " + table(rows[0]) + " else if any obj have ( ObjectType = Tracked ) "
				+ table(rows[1]) + " else " + table(rows[2]);
	}

	private Model model(boolean weather, String... more) throws Exception {
		return model(folder.newFile(), weather, 2, more);
	}

	/**
	 * Two objects in one region, with a report on each; what the second report says is known.
	 *
	 * @param file    where to write the knowledge base
	 * @param weather whether the reports depend on the weather too
	 * @param second  the object that the second report is about
	 * @param more    more facts
	 */
	static Model model(File file, boolean weather, int second, String... more) throws Exception {
		StringBuilder plm = new StringBuilder("(CL:IN-PACKAGE \"STELLA\")\n(DEFMODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\"\n"
				+ "  :CASE-SENSITIVE? FALSE)\n(IN-MODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\")\n(IN-DIALECT :KIF)\n"
				+ "(ASSERT (REGION_LABEL RGN1))\n(ASSERT (TIMESTEP_LABEL T0))\n");
		for (int i = 1; i <= 2; i++) {
			plm.append("(ASSERT (OBJECT_LABEL OBJ" + i + "))\n(ASSERT (REPORT_LABEL RPT" + i + "))\n(ASSERT (= (LOCATION OBJ" + i + ") RGN1))\n"
					+ "(ASSERT (= (REPORTEDOBJECT RPT" + i + ") OBJ" + (i == 1 ? 1 : second) + "))\n(ASSERT (= (REPORTEDREGION RPT" + i + ") RGN1))\n");
		}
		for (String line : more) {
			plm.append("(ASSERT ").append(line).append(")\n");
		}
		Files.write(file.toPath(), plm.toString().getBytes(StandardCharsets.UTF_8));
		Model model = HeadlessMebn.load(VEHICLES, file);
		node(model, "ObjectType").setTableFunction(table(TYPE));
		node(model, "Weather").setTableFunction("[ Clear = " + WEATHER[0] + ", Cloudy = " + WEATHER[1] + " ]");
		node(model, "ImageTypeReport").setTableFunction(!weather ? byType(REPORT)
				: "if any rgn have ( Weather = Clear ) [ " + byType(BY_WEATHER[0]) + " ] else [ " + byType(BY_WEATHER[1]) + " ]");
		return model;
	}

	static ResidentNode node(Model model, String name) {
		return model.getMebn().getDomainResidentNode(name);
	}

	static void uncertain(Model model, String name, String entity, double[] numbers, boolean likelihood) {
		ResidentNode node = node(model, name);
		ObjectEntityInstance argument = model.getMebn().getObjectEntityContainer().getEntityInstanceByName(entity);
		assertEquals("the numbers are in the states' order", Arrays.asList(STATES), Arrays.asList(node.getPossibleValueLinkList().stream()
				.map(link -> link.getState().getName()).filter(state -> !"absurd".equals(state)).toArray(String[]::new)));
		Float[] floats = Arrays.stream(numbers).mapToObj(number -> (float) number).toArray(Float[]::new);
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] {argument},
				new SoftEvidenceEntity("uncertain", Arrays.asList(floats), likelihood), model.getMebn()));
	}

	/** Asks with pruning, and if {@code both} also without. */
	private static void check(String what, double[] expected, Model model, Question question, boolean both) throws Exception {
		for (boolean prune : both ? new boolean[] {false, true} : new boolean[] {true}) {
			Answer answer = HeadlessMebn.query(model, Collections.<Finding>emptyList(), Collections.singletonList(question),
					new Options().prune(prune)).getAnswers().get(0);
			assertArrayEquals(what + (prune ? ", pruned: " : ", not pruned: ") + Arrays.toString(answer.getMarginals()), expected,
					answer.getMarginals(), 1e-6);
		}
	}

	static double[] normalized(double[] p) {
		double sum = Arrays.stream(p).sum();
		return Arrays.stream(p).map(one -> one / sum).toArray();
	}

	/** The example of #3481: a report on the object, and uncertain evidence on the object's own type. */
	@Test
	public void theReportOnANodeWithALikelihoodCounts() throws Exception {
		Model model = model(false, "(= (IMAGETYPEREPORT RPT1) TRACKED)");
		uncertain(model, "ObjectType", "Obj1", LIKELIHOOD, true);
		double[] p = new double[3];
		for (int s = 0; s < p.length; s++) {
			p[s] = TYPE[s] * LIKELIHOOD[s] * REPORT[s][1];
		}
		assertArrayEquals("the table of the issue", new double[] {0.0305, 0.6402, 0.3293}, normalized(p), 5e-5);
		check("likelihood", normalized(p), model, new Question("ObjectType", "Obj1"), true);
	}

	/**
	 * New probabilities are the node's own in the answer: the report is counted in them. So they do separate the node's two sides, and the
	 * pruner still takes the report away. The answer is the same without pruning (#3482).
	 */
	@Test
	public void newProbabilitiesStayWithAReport() throws Exception {
		Model model = model(false, "(= (IMAGETYPEREPORT RPT1) TRACKED)");
		uncertain(model, "ObjectType", "Obj1", NEW_PROBABILITIES, false);
		check("new probabilities", NEW_PROBABILITIES, model, new Question("ObjectType", "Obj1"), true);
	}

	/** With both kinds in one model nothing is separated. {@link NewProbabilitiesTest} checks the numbers. */
	@Test
	public void aLikelihoodBesideNewProbabilitiesPrunesNothing() throws Exception {
		Model model = model(false);
		uncertain(model, "ObjectType", "Obj1", NEW_PROBABILITIES, false);
		assertFalse("the report is behind the known numbers", hasTheReport(model));
		uncertain(model, "ImageTypeReport", "Rpt1", LIKELIHOOD, true);
		assertTrue("the report counts", hasTheReport(model));
	}

	private static boolean hasTheReport(Model model) throws Exception {
		return HeadlessMebn.query(model, Collections.<Finding>emptyList(), Collections.singletonList(new Question("ObjectType", "Obj1")),
				new Options().nodeTables(true)).getNodeTables().keySet().stream().anyMatch(node -> node.startsWith("ImageTypeReport"));
	}

	/**
	 * Rpt1 says something uncertain, and depends on Obj1 and on the weather. Rpt2 is known, and depends on the same weather. So Rpt2 says
	 * something about Obj1, through the report that both causes share. That holds only if the finding still connects its parents.
	 */
	@Test
	public void aLikelihoodOnACommonChildConnectsItsParents() throws Exception {
		double[] other = new double[WEATHER.length]; // of each weather, with what Rpt2 says
		for (int w = 0; w < other.length; w++) {
			for (int s = 0; s < TYPE.length; s++) {
				other[w] += WEATHER[w] * TYPE[s] * BY_WEATHER[w][s][1];
			}
		}
		double[] p = new double[TYPE.length];
		for (int s = 0; s < p.length; s++) {
			for (int w = 0; w < other.length; w++) {
				for (int r = 0; r < LIKELIHOOD.length; r++) {
					p[s] += TYPE[s] * other[w] * BY_WEATHER[w][s][r] * LIKELIHOOD[r];
				}
			}
		}
		Model model = model(true, "(= (IMAGETYPEREPORT RPT2) TRACKED)");
		uncertain(model, "ImageTypeReport", "Rpt1", LIKELIHOOD, true);
		check("likelihood", normalized(p), model, new Question("ObjectType", "Obj1"), true);
	}
}
