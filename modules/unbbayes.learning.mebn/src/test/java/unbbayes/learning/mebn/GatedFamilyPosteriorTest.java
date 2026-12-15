package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;

import java.util.Collections;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * #1756 slice 4: the two ways to write a gate (an input node and an if-branch, or MEBN's own context node and default
 * distribution), run through a real SSBN query in this JVM and compared with the learner's table rows. Both are exact
 * to 1e-4, with the gate true and false, positive and negative, and with the parent observed or not.
 */
public class GatedFamilyPosteriorTest {

	private static final String THEORY_POSITIVE = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"T\"],\"fks\":[],\"attrs\":[{\"name\":\"Par\",\"etype\":\"T\",\"r\":2},"
			+ "{\"name\":\"Child\",\"etype\":\"T\",\"r\":2}],\"subs\":{\"T\":[\"T_s\"]},\"order\":[\"Par\",\"Child\"]},"
			+ "\"subclass_shares\":{\"T_s\":0.25},\"families\":{"
			+ "\"Par\":{\"entity_type\":\"T\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.3,0.7]]}},"
			+ "\"Child\":{\"entity_type\":\"T\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":["
			+ "{\"path\":[],\"attr\":\"Par\",\"agg\":[\"VALUE\"]}],\"gate\":{\"sub\":\"T_s\",\"positive\":true},"
			+ "\"gate_probability\":0.5,\"table\":[[0.9,0.1],[0.2,0.8],[0.5,0.5]]}}}}";

	private static final String THEORY_NEGATIVE = THEORY_POSITIVE.replace("\"positive\":true", "\"positive\":false");

	private static Entity state(ResidentNode node, String name) {
		for (Entity e : node.getPossibleValueList()) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		throw new IllegalArgumentException(name);
	}

	private double[] posterior(String theory, boolean nativeGate, String par, Boolean gate) throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.setNativeGates(nativeGate);
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(theory), "G");
		ObjectEntityInstance e1 = mebn.getObjectEntityContainer().getObjectEntityByName("T").addInstance("e1");
		mebn.getObjectEntityContainer().addEntityInstance(e1);
		ResidentNode parNode = mebn.getDomainResidentNode("Par");
		if (par != null) {
			parNode.addRandomVariableFinding(
					new RandomVariableFinding(parNode, new ObjectEntityInstance[] { e1 }, state(parNode, par), mebn));
		}
		ResidentNode sub = mebn.getDomainResidentNode("T_s");
		Entity truth = gate != null && gate ? mebn.getBooleanStatesEntityContainer().getTrueStateEntity()
				: mebn.getBooleanStatesEntityContainer().getFalseStateEntity();
		if (gate != null) {
			sub.addRandomVariableFinding(new RandomVariableFinding(sub, new ObjectEntityInstance[] { e1 }, truth, mebn));
		}

		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		MEBNQueryService service = new MEBNQueryService();
		Query query = service.createQuery(mebn, "Child", "e1");
		SSBN ssbn = service.executeQuery(mebn, PowerLoomKB.getNewInstanceKB(), generator, Collections.singletonList(query));
		Network net = ssbn.getNetwork();
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("Child__e1");
		double[] out = new double[node.getStatesSize()];
		for (int i = 0; i < out.length; i++) {
			out[i] = node.getMarginalAt(i);
		}
		return out;
	}

	private void check(String theory, boolean nativeGate, String par, Boolean gate, double... expected) throws Exception {
		double[] p = posterior(theory, nativeGate, par, gate);
		for (int i = 0; i < expected.length; i++) {
			assertEquals("native=" + nativeGate + " par=" + par + " gate=" + gate + " state " + i, expected[i], p[i], 1e-4);
		}
	}

	@Test
	public void aPositiveGateGivesTheTableRowWhenTrueAndTheDefaultRowWhenFalse() throws Exception {
		for (boolean nativeGate : new boolean[] { false, true }) {
			check(THEORY_POSITIVE, nativeGate, "Par_s0", true, 0.9, 0.1);
			check(THEORY_POSITIVE, nativeGate, "Par_s1", true, 0.2, 0.8);
			check(THEORY_POSITIVE, nativeGate, "Par_s0", false, 0.5, 0.5);
			check(THEORY_POSITIVE, nativeGate, "Par_s1", false, 0.5, 0.5);
		}
	}

	@Test
	public void aNegativeGateSwapsThem() throws Exception {
		for (boolean nativeGate : new boolean[] { false, true }) {
			check(THEORY_NEGATIVE, nativeGate, "Par_s1", false, 0.2, 0.8);
			check(THEORY_NEGATIVE, nativeGate, "Par_s1", true, 0.5, 0.5);
		}
	}

	@Test
	public void withTheParentUnobservedTheGateTrueMarginalisesTheTableOverTheParent() throws Exception {
		// P(Child = s0) = 0.3 * 0.9 + 0.7 * 0.2 = 0.41
		for (boolean nativeGate : new boolean[] { false, true }) {
			check(THEORY_POSITIVE, nativeGate, null, true, 0.41, 0.59);
			check(THEORY_POSITIVE, nativeGate, null, false, 0.5, 0.5);
		}
	}

	/**
	 * With the gate not observed, the native route (context node) does not marginalise the gate: UnBBayes cannot prove
	 * the context, so it uses the default distribution (the gate-false row) silently, whatever the parent. The input-node
	 * route marginalises the gate with its table. A round trip must warn about the first (export notes, #1756).
	 */
	@Test
	public void withTheGateUnobservedTheNativeRouteSilentlyUsesTheGateFalseRow() throws Exception {
		double[] nativeRoute = posterior(THEORY_POSITIVE, true, "Par_s0", null);
		assertEquals("the default row", 0.5, nativeRoute[0], 1e-4);
		// the input-node route: P(gate) = 0.25 (the share), so 0.25 * 0.9 + 0.75 * 0.5 with Par = s0
		double[] inputNode = posterior(THEORY_POSITIVE, false, "Par_s0", null);
		assertEquals(0.6, inputNode[0], 1e-4);
	}
}
