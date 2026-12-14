package unbbayes.parity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * Runs every case of the shared parity corpus ({@code testdata/parity/cases/*.json}, issue #1321,
 * format of the REST v1 ADR #1329 §6) on the engine. Adding a case is adding a JSON file: this class finds it.
 * <p>
 * Two checks per case:
 * <ol>
 * <li>{@link #testEngineMatchesExpected()}: the actions layer (the code under the REST API and
 * the MCP server), after the case's {@code ops}, gives each {@code expect} entry's numbers within
 * its tolerance;</li>
 * <li>{@link #testDesktopAgrees()}: the desktop's own path (the file reader, a
 * {@link JunctionTreeAlgorithm}, {@link TreeVariable#addFinding(int)} or
 * {@link TreeVariable#addLikeliHood(float[])}, {@code propagate()}) gives the same beliefs, to
 * float precision. This is the cross-check of engine-made expected values against the desktop.</li>
 * </ol>
 * This is also the recorder (§6's "recording comes from the core, not REST"): to fill in or refresh
 * the numbers of the {@code "source": "engine"} cases, run
 * with {@code -Dparity.regenerate=true}; the test then writes the files and fails, so a
 * regeneration is never mistaken for a pass. {@code "source": "hand"} cases are never rewritten.
 */
@RunWith(Parameterized.class)
public class ParityCorpusTest {

	/** Relative tolerance for the desktop cross-check: marginals are floats (about 7 digits). */
	private static final double DESKTOP_RELATIVE = 1e-6;

	private final File file;

	/** @param file one case file; {@code name} is its id, shown in test reports */
	public ParityCorpusTest(String name, File file) {
		this.file = file;
	}

	/** One run per case file, named by the case id. */
	@Parameters(name = "{0}")
	public static Collection<Object[]> cases() {
		List<Object[]> ret = new ArrayList<Object[]>();
		for (File file : ParityCorpus.caseFiles()) {
			ret.add(new Object[] { file.getName().replace(".json", ""), file });
		}
		assertTrue("the parity corpus has no cases", !ret.isEmpty());
		return ret;
	}

	/** The engine, through the actions layer, gives each {@code expect} entry's recorded numbers. */
	@Test
	public void testEngineMatchesExpected() throws Exception {
		boolean regenerate = Boolean.getBoolean("parity.regenerate");
		JSONObject spec = ParityCorpus.read(file, !regenerate);
		List<JSONObject> results = ParityCorpus.run(spec);
		boolean engine = "engine".equals(spec.getString("source"));
		if (regenerate && engine) {
			Files.write(file.toPath(), ParityCorpus.withResults(spec, results).getBytes(StandardCharsets.UTF_8));
			throw new AssertionError("regenerated " + file + "; review the diff and run again without -Dparity.regenerate");
		}
		List<JSONObject> entries = ParityCorpus.expects(spec);
		for (int i = 0; i < entries.size(); i++) {
			JSONObject entry = entries.get(i);
			String label = file.getName() + " expect[" + i + "] " + entry.getString("action");
			List<String> problems = ParityCorpus.compare(ParityCorpus.recorded(entry), results.get(i), ParityCorpus.tolerance(entry));
			assertTrue(label + " differs:\n  " + String.join("\n  ", problems), problems.isEmpty());
			JSONObject args = entry.optJSONObject("args");
			if (engine && "query".equals(entry.getString("action")) && (args == null || !args.has("targets"))) {
				// an engine-made query lists every chance node, so a node added to the network is noticed
				assertEquals(label + ": the nodes in beliefs", results.get(i).getJSONObject("beliefs").keySet(),
						entry.getJSONObject("beliefs").keySet());
			}
		}
	}

	/**
	 * The desktop's propagation gives the recorded beliefs of each {@code query} entry. Skipped
	 * when {@code ops} has a step other than {@code set_evidence}, or a finding the desktop path
	 * here does not enter (conditional); those cases still run in
	 * {@link #testEngineMatchesExpected()}. A query with its own what-if {@code evidence} is
	 * left to the engine check too.
	 */
	@Test
	public void testDesktopAgrees() throws Exception {
		assumeTrue("not while regenerating", !Boolean.getBoolean("parity.regenerate"));
		JSONObject spec = ParityCorpus.read(file);
		ProbabilisticNetwork net = load(new File(ParityCorpus.root(), spec.getString("network")));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		// set_evidence keeps findings on other nodes and replaces a node's earlier finding (its
		// contract, pinned by the case asia-evidence-merge-and-replace), so collect the findings
		// per node, the last one winning, and enter each node's once, as the desktop would
		Map<String, Object> findings = new LinkedHashMap<String, Object>();
		JSONArray ops = spec.optJSONArray("ops");
		for (int i = 0; ops != null && i < ops.length(); i++) {
			JSONObject op = ops.getJSONObject(i);
			assumeTrue("desktop path covers set_evidence steps only", "set_evidence".equals(op.getString("action")));
			JSONObject evidence = op.getJSONObject("args").getJSONObject("evidence");
			for (String name : evidence.keySet()) {
				findings.put(name, evidence.get(name));
			}
		}
		// soft (Jeffrey) findings are the desktop's "use soft evidence instead of likelihood
		// evidence" option: the extractor is chosen before run(), the other findings go in and are
		// propagated first, then each soft target goes in as a likelihood and is propagated again
		boolean anySoft = false;
		for (Object finding : findings.values()) {
			anySoft |= finding instanceof JSONObject && ((JSONObject) finding).has("soft");
		}
		if (anySoft) {
			algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		}
		algorithm.run();
		for (Map.Entry<String, Object> finding : findings.entrySet()) {
			TreeVariable node = (TreeVariable) net.getNode(finding.getKey());
			assertNotNull(file.getName() + ": no node " + finding.getKey(), node);
			if (!isSoft(finding.getValue())) {
				assumeTrue("desktop path covers state, not, likelihood and soft findings", enter(node, finding.getValue()));
			}
		}
		algorithm.propagate();
		for (Map.Entry<String, Object> finding : findings.entrySet()) {
			if (isSoft(finding.getValue())) {
				enterSoft((TreeVariable) net.getNode(finding.getKey()), (JSONObject) finding.getValue());
			}
		}
		if (anySoft) {
			algorithm.propagate();
		}
		int checked = 0;
		for (JSONObject entry : ParityCorpus.expects(spec)) {
			JSONObject args = entry.optJSONObject("args");
			if (!"query".equals(entry.getString("action")) || args != null && args.has("evidence")) {
				continue;
			}
			checked++;
			JSONObject beliefs = entry.getJSONObject("beliefs");
			for (String name : beliefs.keySet()) {
				Node node = net.getNode(name);
				assertNotNull(file.getName() + ": no node " + name, node);
				JSONObject states = beliefs.getJSONObject(name);
				for (int i = 0; i < node.getStatesSize(); i++) {
					String state = node.getStateAt(i);
					if (states.has(state)) {
						double expected = states.getDouble(state);
						double desktop = ((TreeVariable) node).getMarginalAt(i);
						// a hand case is only as precise as its own tolerance
						double tolerance = Math.max(DESKTOP_RELATIVE, ParityCorpus.tolerance(entry)) * Math.max(1.0, Math.abs(expected));
						assertEquals(file.getName() + " desktop P(" + name + " = " + state + ")", expected, desktop, tolerance);
					}
				}
			}
		}
		assumeTrue("no query entry without what-if evidence", checked > 0);
	}

	/**
	 * Enters one finding the way the desktop does.
	 *
	 * @return false for a kind of finding this path does not enter
	 */
	private static boolean enter(TreeVariable node, Object finding) {
		if (finding instanceof String) {
			node.addFinding(index(node, (String) finding));
			return true;
		}
		JSONObject object = (JSONObject) finding;
		if (object.has("state")) {
			node.addFinding(index(node, object.getString("state")));
			return true;
		}
		if (object.has("not")) {
			node.addFinding(index(node, object.getString("not")), true);
			return true;
		}
		if (object.has("likelihood")) {
			JSONArray weights = object.getJSONArray("likelihood");
			float[] likelihood = new float[weights.length()];
			for (int i = 0; i < likelihood.length; i++) {
				likelihood[i] = (float) weights.getDouble(i);
			}
			node.addLikeliHood(likelihood);
			return true;
		}
		return false;
	}

	private static boolean isSoft(Object finding) {
		return finding instanceof JSONObject && ((JSONObject) finding).has("soft");
	}

	/** Enters a soft (Jeffrey) finding: the target probabilities, normalised, as the desktop's dialog does. */
	private static void enterSoft(TreeVariable node, JSONObject finding) {
		JSONArray targets = finding.getJSONArray("soft");
		double total = 0;
		for (int i = 0; i < targets.length(); i++) {
			total += targets.getDouble(i);
		}
		float[] target = new float[targets.length()];
		for (int i = 0; i < target.length; i++) {
			target[i] = (float) (targets.getDouble(i) / total);
		}
		node.addLikeliHood(target);
	}

	private static int index(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new AssertionError("no state " + state + " in " + node.getName());
	}

	/** The file reader the desktop picks by extension. */
	private static ProbabilisticNetwork load(File file) throws Exception {
		String name = file.getName().toLowerCase();
		BaseIO io = name.endsWith(".net") ? new NetIO() : name.endsWith(".dne") ? new DneIO() : new XMLBIFIO();
		return (ProbabilisticNetwork) io.load(file);
	}
}
