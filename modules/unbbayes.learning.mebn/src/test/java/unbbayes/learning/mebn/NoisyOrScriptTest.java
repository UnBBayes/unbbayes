package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * The noisy-or formula of the research lead's ruling (#1756 point 3), run: MIN, MAX and CARDINALITY inside an
 * {@code if any}, through the static compile and through a real SSBN query, for 0 to 7 related instances.
 */
public class NoisyOrScriptTest {

	static final double LEAK = 0.1, Q = 0.3;
	static final int K = 4;
	static final double[] WEIGHTS = { 0.25, 0.75 };

	/** P (Y, three states) has C children (Cause, two states); Y has the feature ANY(Cause = s1) over the children. */
	static final String THEORY = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"P\",\"C\"],\"fks\":[{\"name\":\"f\",\"src\":\"C\",\"dst\":\"P\"}],"
			+ "\"attrs\":[{\"name\":\"Cause\",\"etype\":\"C\",\"r\":2},{\"name\":\"Y\",\"etype\":\"P\",\"r\":3}],"
			+ "\"subs\":{},\"order\":[\"Cause\",\"Y\"]},\"families\":{"
			+ "\"Cause\":{\"entity_type\":\"C\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.5,0.5]]}},"
			+ "\"Y\":{\"entity_type\":\"P\",\"states\":3,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[{\"fk\":\"f\",\"fwd\":false}],"
			+ "\"attr\":\"Cause\",\"agg\":[\"ANY\",1]}],\"gate\":null,\"table\":[[0.3,0.3,0.4],[0.2,0.2,0.6]]}}}}";

	private static String script() {
		return NoisyOrScript.script("oC", "Cause", "Cause_s1", Arrays.asList("Y_s0", "Y_s1", "Y_s2"), 2, LEAK, Q, K, WEIGHTS);
	}

	@Test
	public void theScriptCompilesStatically() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.anyHelpers = false; // the noisy-or script reads the related instances itself, with the path context in the family
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "N");
		ResidentNode y = mebn.getDomainResidentNode("Y");
		y.setTableFunction(script());
		TheoryExporter.checkScript(y); // CARDINALITY is empty without an SSBN node: the static compile must still pass
	}

	@Test
	public void theBoundBeyondKIsTheOneOfTheRuling() {
		assertEquals(0.9 * Math.pow(0.7, 4), NoisyOrScript.boundBeyond(LEAK, Q, K), 1e-12);
	}

	private double[] query(int causeOn, int causeOff) throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.anyHelpers = false; // the noisy-or script reads the related instances itself, with the path context in the family
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "N");
		mebn.getDomainResidentNode("Y").setTableFunction(script());
		ObjectEntityInstance p1 = mebn.getObjectEntityContainer().getObjectEntityByName("P").addInstance("p1");
		mebn.getObjectEntityContainer().addEntityInstance(p1);
		ResidentNode f = mebn.getDomainResidentNode("f");
		ResidentNode cause = mebn.getDomainResidentNode("Cause");
		for (int i = 0; i < causeOn + causeOff; i++) {
			ObjectEntityInstance c = mebn.getObjectEntityContainer().getObjectEntityByName("C").addInstance("c" + i);
			mebn.getObjectEntityContainer().addEntityInstance(c);
			f.addRandomVariableFinding(new RandomVariableFinding(f, new ObjectEntityInstance[] { c }, p1, mebn));
			Entity state = null;
			for (Entity s : cause.getPossibleValueList()) {
				if (s.getName().equals(i < causeOn ? "Cause_s1" : "Cause_s0")) {
					state = s;
				}
			}
			cause.addRandomVariableFinding(new RandomVariableFinding(cause, new ObjectEntityInstance[] { c }, state, mebn));
		}
		return RoundTrip.query(mebn, exporter, "Y", "p1").marginals;
	}

	@Test
	public void theScriptGivesTheLearnersNoisyOrUpToKAndSaturatesBeyond() throws Exception {
		StringBuilder report = new StringBuilder();
		for (int c = 0; c <= 7; c++) {
			double[] got = query(c, 1); // one related instance in the other state, always
			double learner = NoisyOrScript.f(LEAK, Q, c);
			double expected = NoisyOrScript.f(LEAK, Q, Math.min(c, K)); // what the script says: saturated at K
			assertEquals("c = " + c + " on state", expected, got[2], 1e-4);
			assertEquals("c = " + c + " other state 0", (1 - expected) * WEIGHTS[0], got[0], 1e-4);
			assertEquals("c = " + c + " other state 1", (1 - expected) * WEIGHTS[1], got[1], 1e-4);
			double diff = Math.abs(learner - got[2]);
			if (c <= K) {
				assertTrue("c = " + c + " differs from the learner's by " + diff, diff <= 1e-4);
			} else {
				assertTrue("c = " + c + " differs by " + diff + ", more than the bound", diff <= NoisyOrScript.boundBeyond(LEAK, Q, K) + 1e-4);
			}
			report.append(String.format("c=%d: script %.6f, learner %.6f, difference %.2e%s%n", c, got[2], learner, diff,
					c > K ? " (beyond K = " + K + ", bound " + String.format("%.4f", NoisyOrScript.boundBeyond(LEAK, Q, K)) + ")" : ""));
		}
		System.out.println("NOISYOR>>\n" + report + "<<NOISYOR");
	}
}
