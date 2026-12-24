package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.BiFunction;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.ErrorCode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;

/**
 * Many findings that contradict each other are answered with the right posterior, or not at all (#2926). A block of findings that
 * favours one state can push another state out of the range of the floats, and of doubles that are only rescaled; later findings that
 * favour the lost state cannot bring it back, and what is left still adds up to 1.
 *
 * <p>The model is VehicleIdentification with simple tables: the type of Obj1 has a prior, and each report on it names the true type
 * with probability 0.98 and each other type with 0.01. So the posterior has a closed form that depends only on how many reports name each
 * type, not on their order.</p>
 */
public class ContradictingFindingsTest {

	private static final File VEHICLES = new File("../../examples/mebn/VehicleIdentification");
	/** The states of ObjectType, in the model's order, and the names the knowledge base uses. */
	private static final String[] STATES = { "NonVehicle", "Tracked", "Wheeled" };
	private static final double HIT = 0.98, MISS = 0.01;

	/** The order of the reports: one block per type, the blocks reversed, or one report of each type in turn. */
	private enum Order {
		BLOCKS, REVERSED, IN_TURN
	}

	/** The model with {@code counts[s]} reports that name state s, in that order, and this prior. */
	private static Model model(double[] prior, int[] counts, Order order) throws Exception {
		StringBuilder plm = new StringBuilder("(CL:IN-PACKAGE \"STELLA\")\n(DEFMODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\"\n"
				+ "  :CASE-SENSITIVE? FALSE)\n(IN-MODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1\")\n(IN-DIALECT :KIF)\n"
				+ "(ASSERT (OBJECT_LABEL OBJ1))\n(ASSERT (REGION_LABEL RGN1))\n(ASSERT (= (LOCATION OBJ1) RGN1))\n(ASSERT (TIMESTEP_LABEL T0))\n");
		int[] left = counts.clone();
		int total = Arrays.stream(counts).sum();
		int state = order == Order.REVERSED ? counts.length - 1 : 0;
		for (int i = 1; i <= total; i++) {
			while (left[state] == 0) {
				state = (state + (order == Order.REVERSED ? counts.length - 1 : 1)) % counts.length;
			}
			left[state]--;
			// zero-padded, so that an alphabetical order of the reports is this order
			String rpt = String.format("RPT%04d", i);
			plm.append("(ASSERT (REPORT_LABEL ").append(rpt).append("))\n(ASSERT (= (REPORTEDOBJECT ").append(rpt)
					.append(") OBJ1))\n(ASSERT (= (REPORTEDREGION ").append(rpt).append(") RGN1))\n(ASSERT (= (IMAGETYPEREPORT ").append(rpt)
					.append(") ").append(STATES[state].toUpperCase()).append("))\n");
			if (order == Order.IN_TURN) {
				state = (state + 1) % counts.length;
			}
		}
		File f = File.createTempFile("contradicting-findings", ".plm");
		f.deleteOnExit();
		Files.write(f.toPath(), plm.toString().getBytes(StandardCharsets.UTF_8));
		Model m = HeadlessMebn.load(new File(VEHICLES, "VehicleIdentification.ubf"), f);
		StringBuilder p = new StringBuilder("[ "), report = new StringBuilder();
		for (int s = 0; s < STATES.length; s++) {
			p.append(s == 0 ? "" : ", ").append(STATES[s]).append(" = ").append(prior[s]);
			StringBuilder row = new StringBuilder("[ ");
			for (int r = 0; r < STATES.length; r++) {
				row.append(r == 0 ? "" : ", ").append(STATES[r]).append(" = ").append(r == s ? HIT : MISS);
			}
			report.append(s < STATES.length - 1 ? "if any obj have ( ObjectType = " + STATES[s] + " ) " : "").append(row).append(" ]")
					.append(s < STATES.length - 1 ? " else " : "");
		}
		m.getMebn().getDomainResidentNode("ObjectType").setTableFunction(p.append(" ]").toString());
		m.getMebn().getDomainResidentNode("ImageTypeReport").setTableFunction(report.toString());
		return m;
	}

	/** prior[s] * HIT^counts[s] * MISS^(the others), normalised: only the differences of the counts matter. */
	private static double[] closedForm(double[] prior, int[] counts) {
		int max = Arrays.stream(counts).max().getAsInt();
		double[] p = new double[prior.length];
		double sum = 0;
		for (int s = 0; s < p.length; s++) {
			p[s] = prior[s] * Math.pow(HIT / MISS, counts[s] - max);
			sum += p[s];
		}
		for (int s = 0; s < p.length; s++) {
			p[s] /= sum;
		}
		return p;
	}

	private static Answer ask(double[] prior, int[] counts, Order order) throws Exception {
		return HeadlessMebn.query(model(prior, counts, order), Collections.<Finding>emptyList(),
				Collections.singletonList(new Question("ObjectType", "Obj1")), new Options()).getAnswers().get(0);
	}

	/** The answer is the closed form, state by state: a lost state shows even when the others add up to 1. */
	private static void check(double[] prior, int[] counts, Order order, String precision) throws Exception {
		String what = Arrays.toString(counts) + " reports, " + order;
		Answer a = ask(prior, counts, order);
		assertEquals(what, Arrays.asList(STATES), a.getStates());
		assertArrayEquals(what + ": " + Arrays.toString(a.getMarginals()), closedForm(prior, counts), a.getMarginals(),
				"float64".equals(a.getPrecision()) ? 1e-6 : 1.1e-5); // floats this close to the pass are the answer
		if (precision != null) {
			assertEquals(what, precision, a.getPrecision());
		}
	}

	/**
	 * As {@link #check}, to 1e-6, for an answer that either precision may give: the double-precision check has it on every core, and
	 * a core that keeps the state itself (#2923) leaves it to the floats.
	 */
	private static void checkEitherPrecision(double[] prior, int[] counts, Order order) throws Exception {
		Answer a = ask(prior, counts, order);
		String what = Arrays.toString(counts) + " reports, " + order + ", " + a.getPrecision() + ": " + Arrays.toString(a.getMarginals());
		assertEquals(what, Arrays.asList(STATES), a.getStates());
		assertArrayEquals(what, closedForm(prior, counts), a.getMarginals(), 1e-6);
		assertTrue(what, Arrays.asList("float32", "float64").contains(a.getPrecision()));
	}

	/** Three states that the findings leave equally likely, and two (the third is ruled out by its prior) that they leave at 3 and 97 %. */
	private static void checkBoth(int n, Order order, String precision) throws Exception {
		check(new double[] { 1 / 3.0, 1 / 3.0, 1 / 3.0 }, new int[] { n, n, n }, order, precision);
		check(new double[] { 0.75, 0.25, 0 }, new int[] { n, n + 1, 0 }, order, precision);
	}

	/** A few findings are the floats' to answer, as before. */
	@Test
	public void fewFindingsAreAnsweredByTheFloats() throws Exception {
		for (Order order : Order.values()) {
			checkBoth(5, order, "float32");
		}
	}

	/** The floats lose a state and still add up to 1: [0, 0.5, 0.5] at 15 of each kind, in blocks. */
	@Test
	public void aStateTheFloatsLoseIsNotLost() throws Exception {
		checkEitherPrecision(new double[] { 1 / 3.0, 1 / 3.0, 1 / 3.0 }, new int[] { 15, 15, 15 }, Order.BLOCKS);
		for (int n : new int[] { 15, 35, 50 }) {
			for (Order order : Order.values()) {
				checkBoth(n, order, null); // in some orders the floats are right, and either answer will do
			}
		}
	}

	/** Past about 155 of each kind the ratio between two states leaves the range of doubles too. {@link LogPosteriorTest} has more cases. */
	@Test
	public void aStateRescaledDoublesWouldLoseIsNotLost() throws Exception {
		checkEitherPrecision(new double[] { 1 / 3.0, 1 / 3.0, 1 / 3.0 }, new int[] { 400, 400, 400 }, Order.BLOCKS);
	}

	/** Findings that all agree are not improbable, but the other states leave the range of floats: 100 give NaN there (#2926). */
	@Test
	public void manyFindingsThatAgreeAreAnswered() throws Exception {
		double[] third = { 1 / 3.0, 1 / 3.0, 1 / 3.0 };
		for (int n : new int[] { 100, 200 }) {
			for (int[] counts : new int[][] { { n, 0, 0 }, { 0, 0, n } }) {
				double[] p = ask(third, counts, Order.BLOCKS).getMarginals();
				assertArrayEquals(Arrays.toString(counts) + ": " + Arrays.toString(p), closedForm(third, counts), p, 1e-6);
			}
		}
	}

	/**
	 * The pass on the chain of #2916: two hidden states that stay the same with probability 0.9, and one noisy reading a step, as a
	 * likelihood whose larger value is 1. At 400 readings the findings' probability is 1e-62, and the junction tree's float total says
	 * 7e-20. The network is built directly, since an SSBN of this depth takes minutes.
	 */
	@Test
	public void aLongChainOfReadingsIsAnswered() throws Exception {
		for (int steps : new int[] { 120, 180, 240, 300, 400 }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
			Random random = new Random(3);
			List<ProbabilisticNode> readings = new ArrayList<ProbabilisticNode>();
			ProbabilisticNode a = null;
			int hidden = 0;
			double f0 = 0.5, f1 = 0.5, log10 = 0; // a forward pass: the right total
			for (int t = 0; t < steps; t++) {
				a = t == 0 ? node(net, "A0", null, 0.5, 0.5) : node(net, "A" + t, a, 0.9, 0.1, 0.1, 0.9);
				if (t > 0 && random.nextDouble() < 0.1) {
					hidden = 1 - hidden;
				}
				double x = 2 * hidden + random.nextGaussian();
				double l0 = -x * x / 2, l1 = -(x - 2) * (x - 2) / 2, max = Math.max(l0, l1);
				double w0 = StrictMath.exp(l0 - max), w1 = StrictMath.exp(l1 - max);
				readings.add(node(net, "X" + t, a, w0, 1 - w0, w1, 1 - w1));
				double g0 = t == 0 ? f0 : 0.9 * f0 + 0.1 * f1, g1 = t == 0 ? f1 : 0.1 * f0 + 0.9 * f1;
				double z = g0 * w0 + g1 * w1;
				f0 = g0 * w0 / z;
				f1 = g1 * w1 / z;
				log10 += Math.log10(z);
			}
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			for (ProbabilisticNode reading : readings) {
				reading.addFinding(0);
			}
			algorithm.propagate();
			LogPosterior exact = LogPosterior.of(net, a);
			assertEquals(steps + " readings, the second pass's total", log10, exact.logWeight / Math.log(10), 1e-4);
			assertEquals(steps + " readings, the last state", f0, exact.posterior[0], 1e-6);
		}
	}

	/** A two-state node with this table: P(first state), P(second state), for each state of the parent. */
	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, ProbabilisticNode parent, double... table) throws Exception {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		n.appendState("a");
		n.appendState("b");
		PotentialTable t = n.getProbabilityFunction();
		t.addVariable(n);
		net.addNode(n);
		if (parent != null) {
			net.addEdge(new Edge(parent, n));
		}
		for (int i = 0; i < table.length; i++) {
			t.setValue(i, (float) table[i]);
		}
		return n;
	}

	/** Likelihood and soft findings, which a program can put on the model, are checked by the pass too, and are still answered. */
	@Test
	public void likelihoodAndSoftFindingsAreAnswered() throws Exception {
		for (boolean likelihood : new boolean[] { true, false }) {
			Model m = HeadlessMebn.load(new File(VEHICLES, "VehicleIdentification.ubf"), new File(VEHICLES, "VehicleIdentification.plm"));
			ResidentNode type = m.getMebn().getDomainResidentNode("ObjectType");
			type.setTableFunction("[ NonVehicle = 0.1, Tracked = 0.8, Wheeled = 0.1 ]");
			ObjectEntityInstance obj = m.getMebn().getObjectEntityContainer().getEntityInstanceByName("Obj1");
			type.addRandomVariableFinding(new RandomVariableFinding(type, new ObjectEntityInstance[] { obj },
					new SoftEvidenceEntity("evidence", new ArrayList<Float>(Arrays.asList(0.9f, 0.05f, 0.05f)), likelihood), m.getMebn()));
			Answer a = HeadlessMebn.query(m, Collections.<Finding>emptyList(), Collections.singletonList(new Question("ObjectType", "Obj1")),
					new Options()).getAnswers().get(0);
			// a likelihood multiplies what the reports of the object's speed say (#3481); soft evidence is the posterior itself
			double[] reports = HeadlessMebnTest.OBJ1; // derived by hand in VehicleIdentificationByHandTest, with this same prior
			double sum = reports[0] * 0.9 + reports[1] * 0.05 + reports[2] * 0.05;
			double[] expected = likelihood ? new double[] { reports[0] * 0.9 / sum, reports[1] * 0.05 / sum, reports[2] * 0.05 / sum }
					: new double[] { 0.9, 0.05, 0.05 };
			assertArrayEquals("likelihood " + likelihood + ": " + Arrays.toString(a.getMarginals()), expected, a.getMarginals(), 1e-6);
			assertEquals("float32", a.getPrecision());
		}
	}

	/**
	 * A state that is possible never reads 0, on any core (#3190). 25 reports that agree leave the other two states near 1e-50, which no
	 * float holds. The floats 1, 0, 0 are well within the tolerance, so only the zeros show that the double-precision answer is needed.
	 */
	@Test
	public void aPossibleStateIsNotZero() throws Exception {
		double[] prior = { 0.2, 0.3, 0.5 };
		int[] counts = { 25, 0, 0 };
		double[] expected = closedForm(prior, counts);
		Answer a = ask(prior, counts, Order.BLOCKS);
		assertEquals(Arrays.toString(a.getMarginals()), "float64", a.getPrecision());
		for (int s = 0; s < expected.length; s++) {
			// the tables are floats, so 25 reports carry their rounding 25 times
			assertEquals(STATES[s] + ": " + Arrays.toString(a.getMarginals()), 1, a.getMarginals()[s] / expected[s], 1e-4);
		}
	}

	/** Every other answer stays the floats': one whose small states a float holds, and one with a state the model rules out, which is 0. */
	@Test
	public void anImpossibleStateStaysZeroInTheFloatsAnswer() throws Exception {
		Answer small = ask(new double[] { 0.2, 0.3, 0.5 }, new int[] { 5, 0, 0 }, Order.BLOCKS);
		assertEquals(Arrays.toString(small.getMarginals()), "float32", small.getPrecision());
		Answer ruledOut = ask(new double[] { 0.5, 0.5, 0 }, new int[] { 1, 0, 0 }, Order.BLOCKS);
		assertEquals(Arrays.toString(ruledOut.getMarginals()), "float32", ruledOut.getPrecision());
		assertEquals(0, ruledOut.getMarginals()[2], 0);
	}

	/** When the second pass cannot run, floats that look normal are not returned: 0.5, 0.5 and 0 add up to 1 and are wrong. */
	@Test
	public void normalLookingFloatsAreNotReturnedWhenTheSecondPassCannotRun() throws Exception {
		BiFunction<ProbabilisticNetwork, ProbabilisticNode, double[]> pass = HeadlessMebn.exactPass;
		HeadlessMebn.exactPass = (net, node) -> {
			double sum = 0;
			for (int i = 0; i < node.getStatesSize(); i++) {
				sum += node.getMarginalAt(i);
			}
			assertEquals("the floats look like an answer", 1, sum, 1e-5);
			throw new IllegalStateException("stubbed failure");
		};
		try {
			ask(new double[] { 1 / 3.0, 1 / 3.0, 1 / 3.0 }, new int[] { 15, 15, 15 }, Order.BLOCKS);
			fail("an answer that the floats cannot give safely was returned");
		} catch (HeadlessMebnException e) {
			assertEquals(e.getMessage(), ErrorCode.EVIDENCE_UNDERFLOW, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().startsWith("No safe answer for ObjectType(Obj1): "));
		} finally {
			HeadlessMebn.exactPass = pass;
		}
	}
}
