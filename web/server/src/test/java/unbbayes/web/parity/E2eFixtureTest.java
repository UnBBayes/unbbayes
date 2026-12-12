package unbbayes.web.parity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * The numbers the browser tests (#959) expect, computed here the way the desktop app computes
 * them: the file read with {@link NetIO}, compiled with {@link JunctionTreeAlgorithm}, findings
 * entered on the nodes ({@code addFinding}, {@code addFinding(i, true)} for "not",
 * {@code addLikeliHood}) and propagated. The fixture is checked against the core here, so the
 * browser tests can't pass against numbers the desktop doesn't give.
 * <p>
 * To write the fixture again after changing the scenarios:
 * {@code mvn test -f web/server/pom.xml -Dtest=E2eFixtureTest -Dunbbayes.e2e.write=true}.
 */
class E2eFixtureTest {

	private static final File EXAMPLES = new File("../../examples/bn/net");
	private static final File FIXTURE = new File("../client/e2e/fixtures/desktop.json");

	/** Each file's evidence sets, in the web's finding form. */
	private static JSONObject scenarios() {
		return new JSONObject(new LinkedHashMap<>(Map.of()))
				.put("asia.net", new JSONArray()
						.put(new JSONObject())
						.put(new JSONObject().put("X", "yes"))
						.put(new JSONObject().put("X", "yes").put("D", new JSONObject().put("not", "yes")))
						.put(new JSONObject().put("S", new JSONObject().put("likelihood", new JSONArray().put(0.8).put(0.2)))))
				.put("oil-wildcatter.net", new JSONArray().put(new JSONObject()));
	}

	/** Every chance and decision node's posteriors (a decision's are its expected utilities). */
	static JSONObject desktop(File file, JSONObject evidence) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (String name : evidence.keySet()) {
			TreeVariable node = (TreeVariable) net.getNode(name);
			Object finding = evidence.get(name);
			if (finding instanceof String state) {
				node.addFinding(index(node, state));
			} else if (((JSONObject) finding).has("not")) {
				node.addFinding(index(node, ((JSONObject) finding).getString("not")), true);
			} else {
				JSONArray weights = ((JSONObject) finding).getJSONArray("likelihood");
				float[] likelihood = new float[weights.length()];
				for (int i = 0; i < likelihood.length; i++) {
					likelihood[i] = (float) weights.getDouble(i);
				}
				node.addLikeliHood(likelihood);
			}
		}
		algorithm.propagate();
		JSONObject posteriors = new JSONObject();
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable variable) {
				JSONArray values = new JSONArray();
				for (int i = 0; i < variable.getStatesSize(); i++) {
					values.put((double) variable.getMarginalAt(i));
				}
				posteriors.put(node.getName(), values);
			}
		}
		return posteriors;
	}

	private static int index(TreeVariable node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new IllegalArgumentException(node.getName() + " has no state " + state);
	}

	private static JSONObject computed() throws Exception {
		JSONObject all = scenarios();
		JSONObject out = new JSONObject();
		for (String file : all.keySet()) {
			JSONArray cases = new JSONArray();
			JSONArray sets = all.getJSONArray(file);
			for (int i = 0; i < sets.length(); i++) {
				JSONObject evidence = sets.getJSONObject(i);
				cases.put(new JSONObject().put("evidence", evidence).put("posteriors", desktop(new File(EXAMPLES, file), evidence)));
			}
			out.put(file, cases);
		}
		return out;
	}

	@Test
	void fixtureMatchesTheDesktop() throws Exception {
		JSONObject computed = computed();
		if (Boolean.getBoolean("unbbayes.e2e.write")) {
			Files.writeString(FIXTURE.toPath(), computed.toString(2) + "\n", StandardCharsets.UTF_8);
		}
		assertTrue(FIXTURE.isFile(), "missing " + FIXTURE + "; write it with -Dunbbayes.e2e.write=true");
		JSONObject fixture = new JSONObject(Files.readString(FIXTURE.toPath(), StandardCharsets.UTF_8));
		assertEquals(computed.keySet(), fixture.keySet());
		for (String file : computed.keySet()) {
			JSONArray want = computed.getJSONArray(file);
			JSONArray have = fixture.getJSONArray(file);
			assertEquals(want.length(), have.length(), file);
			for (int i = 0; i < want.length(); i++) {
				assertTrue(want.getJSONObject(i).getJSONObject("evidence").similar(have.getJSONObject(i).getJSONObject("evidence")), file + " #" + i);
				JSONObject w = want.getJSONObject(i).getJSONObject("posteriors");
				JSONObject h = have.getJSONObject(i).getJSONObject("posteriors");
				assertEquals(w.keySet(), h.keySet(), file + " #" + i);
				for (String node : w.keySet()) {
					for (int s = 0; s < w.getJSONArray(node).length(); s++) {
						assertEquals(w.getJSONArray(node).getDouble(s), h.getJSONArray(node).getDouble(s), 1e-9, file + " #" + i + " " + node);
					}
				}
			}
		}
	}
}
