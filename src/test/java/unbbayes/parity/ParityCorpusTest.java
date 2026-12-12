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
import java.util.List;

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
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * Runs every case of the shared parity corpus ({@code testdata/parity/cases/*.json}, issue #1321)
 * on the engine. Adding a case is adding a JSON file: this class finds it.
 * <p>
 * Two checks per case:
 * <ol>
 * <li>{@link #testEngineMatchesExpected()}: the actions layer (the code under the REST API and
 * the MCP server) gives the case's {@code expected} numbers within its tolerance;</li>
 * <li>{@link #testDesktopAgrees()}: the desktop's own path (the file reader, a
 * {@link JunctionTreeAlgorithm}, {@link TreeVariable#addFinding(int)} or
 * {@link TreeVariable#addLikeliHood(float[])}, {@code propagate()}) gives the same beliefs, to
 * float precision. This is the cross-check of engine-made expected values against the desktop.</li>
 * </ol>
 * To fill in or refresh the {@code expected} block of the {@code "source": "engine"} cases, run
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

	/** The engine, through the actions layer, matches the case's expected block. */
	@Test
	public void testEngineMatchesExpected() throws Exception {
		boolean regenerate = Boolean.getBoolean("parity.regenerate");
		JSONObject spec = ParityCorpus.read(file, !regenerate);
		JSONObject actual = ParityCorpus.run(spec);
		if (regenerate && "engine".equals(spec.getString("source"))) {
			Files.write(file.toPath(), ParityCorpus.withExpected(spec, actual).getBytes(StandardCharsets.UTF_8));
			throw new AssertionError("regenerated " + file + "; review the diff and run again without -Dparity.regenerate");
		}
		List<String> problems = ParityCorpus.compare(spec.getJSONObject("expected"), actual, ParityCorpus.tolerance(spec));
		assertTrue(file.getName() + " differs:\n  " + String.join("\n  ", problems), problems.isEmpty());
		if ("engine".equals(spec.getString("source"))) {
			// an engine-made case lists every chance node, so a node added to the network is noticed
			assertEquals(file.getName() + ": the nodes in expected.beliefs",
					actual.getJSONObject("beliefs").keySet(), spec.getJSONObject("expected").getJSONObject("beliefs").keySet());
		}
	}

	/**
	 * The desktop's propagation gives the case's expected beliefs. Skipped for evidence the
	 * desktop path here does not enter (soft or conditional findings); those still run in
	 * {@link #testEngineMatchesExpected()}.
	 */
	@Test
	public void testDesktopAgrees() throws Exception {
		assumeTrue("not while regenerating", !Boolean.getBoolean("parity.regenerate"));
		JSONObject spec = ParityCorpus.read(file);
		ProbabilisticNetwork net = load(new File(ParityCorpus.root(), spec.getString("network")));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		JSONObject evidence = spec.optJSONObject("evidence");
		if (evidence != null) {
			for (String name : evidence.keySet()) {
				TreeVariable node = (TreeVariable) net.getNode(name);
				assertNotNull(file.getName() + ": no node " + name, node);
				assumeTrue("desktop path covers state, not and likelihood findings", enter(node, evidence.get(name)));
			}
		}
		algorithm.propagate();
		JSONObject beliefs = spec.getJSONObject("expected").getJSONObject("beliefs");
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
					double tolerance = Math.max(DESKTOP_RELATIVE, ParityCorpus.tolerance(spec)) * Math.max(1.0, Math.abs(expected));
					assertEquals(file.getName() + " desktop P(" + name + " = " + state + ")", expected, desktop, tolerance);
				}
			}
		}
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
