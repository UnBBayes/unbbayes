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
import java.util.function.BiFunction;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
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
		assertArrayEquals(what + ": " + Arrays.toString(a.getMarginals()), closedForm(prior, counts), a.getMarginals(), 1e-6);
		assertEquals(what, precision, a.getPrecision());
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

	/** Below the safe weight the floats lose a state and still add up to 1: [0, 0.5, 0.5] at 15 of each kind. */
	@Test
	public void aStateTheFloatsLoseIsNotLost() throws Exception {
		for (int n : new int[] { 15, 35, 40 }) {
			for (Order order : Order.values()) {
				checkBoth(n, order, "float64");
			}
		}
	}

	/** Past about 155 of each kind the ratio between two states leaves the range of doubles too. {@link LogPosteriorTest} goes to 400. */
	@Test
	public void aStateRescaledDoublesWouldLoseIsNotLost() throws Exception {
		checkBoth(170, Order.BLOCKS, "float64");
		checkBoth(170, Order.REVERSED, "float64");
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
	 * The rule itself on a chain of two-state nodes with one reading each (#2916). At 400 readings the findings' probability is
	 * 1e-62 or so, far below the limit, although no single step is improbable.
	 */
	@Test
	public void aLongChainOfReadingsIsBelowTheSafeWeight() throws Exception {
		for (int steps : new int[] { 5, 120, 240, 300, 400 }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
			List<ProbabilisticNode> readings = new ArrayList<ProbabilisticNode>();
			ProbabilisticNode before = null;
			for (int i = 0; i < steps; i++) {
				ProbabilisticNode x = node(net, "X" + i, before, 0.8f, 0.3f);
				readings.add(node(net, "R" + i, x, 0.9f, 0.2f));
				before = x;
			}
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			for (int i = 0; i < steps; i++) {
				readings.get(i).addFinding(i % 3 == 0 ? 1 : 0);
			}
			algorithm.propagate();
			double log10 = LogPosterior.of(net, before).logWeight / Math.log(10);
			assertEquals(steps + " readings, log10 of their probability " + log10, log10 >= -30, HeadlessMebn.floatsAreSafe(net));
		}
	}

	/** A two-state node: P(state 0) is p0 when the parent is in state 0 and p1 when it is in state 1; with no parent, 0.5. */
	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, ProbabilisticNode parent, float p0, float p1) throws Exception {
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
		float[] cells = parent == null ? new float[] { 0.5f, 0.5f } : new float[] { p0, 1 - p0, p1, 1 - p1 };
		for (int i = 0; i < cells.length; i++) {
			t.setValue(i, cells[i]);
		}
		return n;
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
			assertTrue(e.getMessage(), e.getMessage().startsWith("The findings are too improbable to compute ObjectType(Obj1) safely"));
		} finally {
			HeadlessMebn.exactPass = pass;
		}
	}
}
