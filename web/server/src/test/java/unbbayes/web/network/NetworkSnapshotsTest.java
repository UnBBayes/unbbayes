package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.FileAccess;
import unbbayes.actions.NetworkSession;
import unbbayes.prs.Node;
import unbbayes.web.CoreSetup;

/**
 * {@link NetworkSnapshots}: a snapshot loads back into a session that answers like the original
 * (issue #746). Uses the networks of the concurrency test of #712 and an influence diagram.
 */
class NetworkSnapshotsTest {

	private static final File EXAMPLES = new File("../../examples/bn/net");

	static {
		new CoreSetup();
	}

	private final ActionRegistry actions = ActionRegistry.standard();
	private final NetworkSnapshots codec = new NetworkSnapshots(actions);

	private static NetworkSession newSession() {
		NetworkSession session = new NetworkSession();
		try {
			session.setFileAccess(FileAccess.within(List.of(EXAMPLES)));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		return session;
	}

	private JSONObject run(NetworkSession session, String action, String args) {
		ActionResult result = actions.run(session, action, args == null ? null : new JSONObject(args));
		assertTrue(result.isOk(), action + ": " + result.toJSON());
		return result.toJSON();
	}

	private JSONArray posteriors(NetworkSession session) {
		JSONArray targets = new JSONArray();
		for (Node node : session.getNetwork().getNodes()) {
			targets.put(node.getName());
		}
		return run(session, "query", new JSONObject().put("targets", targets).toString()).getJSONObject("data")
				.getJSONArray("posteriors");
	}

	private NetworkSession roundTrip(NetworkSession session) throws Exception {
		String content = codec.encode(session, NetworkSnapshotsTest::newSession);
		assertNotNull(content, "the network should survive a snapshot");
		NetworkSession loaded = codec.decode(content, newSession());
		assertEquals(NetworkSnapshots.fingerprint(session), NetworkSnapshots.fingerprint(loaded));
		return loaded;
	}

	@ParameterizedTest
	@ValueSource(strings = { "asia.net", "alarm.net", "Cardio7Final4.net", "Football.net" })
	void aLoadedSnapshotGivesTheSamePosteriors(String file) throws Exception {
		NetworkSession session = newSession();
		run(session, "open_network", new JSONObject().put("path", file).toString());
		Node first = session.getNetwork().getNodes().get(0);
		Node last = session.getNetwork().getNodes().get(session.getNetwork().getNodeCount() - 1);
		JSONObject evidence = new JSONObject().put(first.getName(), first.getStateAt(0));
		double[] weights = new double[last.getStatesSize()];
		for (int i = 0; i < weights.length; i++) {
			weights[i] = i + 1;
		}
		evidence.put(last.getName(), new JSONObject().put("likelihood", new JSONArray(weights)));
		run(session, "set_evidence", new JSONObject().put("evidence", evidence).toString());

		NetworkSession loaded = roundTrip(session);
		assertEquals(session.getEvidence().keySet(), loaded.getEvidence().keySet());
		assertEquals(posteriors(session).toString(), posteriors(loaded).toString());
	}

	@Test
	void anInfluenceDiagramGivesTheSameExpectedUtilities() throws Exception {
		NetworkSession session = newSession();
		run(session, "open_network", "{\"path\":\"oil-wildcatter.net\"}");
		NetworkSession loaded = roundTrip(session);
		assertEquals(run(session, "expected_utilities", null).getJSONObject("data").toString(),
				run(loaded, "expected_utilities", null).getJSONObject("data").toString());
	}

	@Test
	void aNetworkBuiltByOpsSurvives() throws Exception {
		NetworkSession session = newSession();
		run(session, "new_network", "{\"name\":\"Garden\"}");
		run(session, "add_node", "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"],\"description\":\"Chuva \\u00e7\\u00e3o\"}");
		run(session, "add_node", "{\"name\":\"WetGrass\",\"states\":[\"yes\",\"no\"]}");
		run(session, "add_edge", "{\"from\":\"Rain\",\"to\":\"WetGrass\"}");
		run(session, "set_cpt", "{\"node\":\"Rain\",\"probabilities\":[0.2,0.8]}");
		run(session, "set_cpt", "{\"node\":\"WetGrass\",\"probabilities\":[[0.9,0.1],[0.25,0.75]]}");
		run(session, "set_evidence", "{\"evidence\":{\"WetGrass\":{\"not\":\"no\"}}}");
		NetworkSession loaded = roundTrip(session);
		assertEquals(posteriors(session).toString(), posteriors(loaded).toString());
		// later ops apply to the loaded session as to the original
		run(loaded, "add_node", "{\"name\":\"Sprinkler\",\"states\":[\"on\",\"off\"]}");
		run(loaded, "add_edge", "{\"from\":\"Sprinkler\",\"to\":\"WetGrass\"}");
	}

	/** The fingerprint sees a change in one table cell, so a lossy round trip is caught. */
	@Test
	void theFingerprintSeesATableChange() {
		NetworkSession a = newSession();
		NetworkSession b = newSession();
		run(a, "open_network", "{\"path\":\"asia.net\"}");
		run(b, "open_network", "{\"path\":\"asia.net\"}");
		assertEquals(NetworkSnapshots.fingerprint(a), NetworkSnapshots.fingerprint(b));
		Node node = b.getNetwork().getNodes().stream().filter(n -> n.getParents().isEmpty()).findFirst()
				.orElseThrow();
		double[] row = new double[node.getStatesSize()];
		java.util.Arrays.fill(row, 1.0 / row.length);
		JSONArray uniform = new JSONArray(row);
		run(b, "set_cpt", new JSONObject().put("node", node.getName()).put("probabilities", uniform).toString());
		org.junit.jupiter.api.Assertions.assertNotEquals(NetworkSnapshots.fingerprint(a),
				NetworkSnapshots.fingerprint(b));
	}

	@Test
	void aSessionWithoutANetworkSurvives() throws Exception {
		NetworkSession empty = newSession();
		String content = codec.encode(empty, NetworkSnapshotsTest::newSession);
		assertNull(codec.decode(content, newSession()).getNetwork());
	}

	@Test
	void decodingRestoresTheSessionsFileAccess() throws Exception {
		NetworkSession session = newSession();
		run(session, "open_network", "{\"path\":\"asia.net\"}");
		String content = codec.encode(session, NetworkSnapshotsTest::newSession);
		NetworkSession target = new NetworkSession();
		FileAccess none = FileAccess.within(List.of());
		target.setFileAccess(none);
		codec.decode(content, target);
		assertEquals(none, target.getFileAccess());
	}

	@Test
	void badContentIsASnapshotException() {
		assertThrows(NetworkSnapshots.SnapshotException.class, () -> codec.decode("not json", newSession()));
		assertThrows(NetworkSnapshots.SnapshotException.class,
				() -> codec.decode("{\"net\":\"this is not a net file\",\"evidence\":{}}", newSession()));
	}
}
