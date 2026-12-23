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

	/** A collider with its findings entered child first, and nodes at places .net cannot hold. */
	private NetworkSession collider() {
		NetworkSession session = newSession();
		run(session, "new_network", "{\"name\":\"Collider\"}");
		for (String name : List.of("A", "B", "C", "D")) {
			run(session, "add_node", "{\"name\":\"" + name + "\",\"states\":[\"yes\",\"no\"]}");
		}
		for (String parent : List.of("B", "A", "C")) {
			run(session, "add_edge", "{\"from\":\"" + parent + "\",\"to\":\"D\"}");
		}
		run(session, "set_cpt", "{\"node\":\"D\",\"probabilities\":[[0.1,0.9],[0.2,0.8],[0.3,0.7],[0.4,0.6],"
				+ "[0.5,0.5],[0.6,0.4],[0.7,0.3],[0.8,0.2]]}");
		for (String finding : List.of("{\"D\":\"yes\"}", "{\"B\":\"no\"}", "{\"A\":{\"likelihood\":[0.7,0.3]}}")) {
			run(session, "set_evidence", "{\"evidence\":" + finding + "}");
		}
		return session;
	}

	/** Networks whose nodes have several parents used to get no snapshot at all (#2953). */
	@Test
	void theOrderOfParentsAndFindingsSurvives() throws Exception {
		NetworkSession session = collider();
		NetworkSession loaded = roundTrip(session);
		assertEquals(List.of("B", "A", "C"), NetworkSession.names(loaded.getNetwork().getNode("D").getParents()));
		assertEquals(List.of("D", "B", "A"), List.copyOf(loaded.getEvidence().keySet()));
		assertEquals(posteriors(session).toString(), posteriors(loaded).toString());
		// the next edits do the same to both
		for (NetworkSession s : List.of(session, loaded)) {
			run(s, "remove_edge", "{\"from\":\"A\",\"to\":\"D\"}");
			run(s, "set_cpt", "{\"node\":\"D\",\"probabilities\":[[0.1,0.9],[0.2,0.8],[0.3,0.7],[0.4,0.6]]}");
		}
		assertEquals(NetworkSnapshots.fingerprint(session), NetworkSnapshots.fingerprint(loaded));
	}

	/** .net moves a coordinate of 0 and cuts fractions, which cost any network with such a node its snapshots (#2953). */
	@Test
	void everyPositionSurvives() throws Exception {
		NetworkSession session = collider();
		session.getNetwork().getNode("A").setPosition(0, 0);
		session.getNetwork().getNode("B").setPosition(-12, 340);
		session.getNetwork().getNode("C").setPosition(10.25, 1e6 + 0.1);
		NetworkSession loaded = roundTrip(session);
		assertEquals(session.getNetwork().getNode("C").getPosition(), loaded.getNetwork().getNode("C").getPosition());
	}

	/** Snapshots stored before format 3 still load. */
	@Test
	void theFormatBeforeThisOneIsStillRead() throws Exception {
		NetworkSession session = newSession();
		run(session, "open_network", "{\"path\":\"asia.net\"}");
		String node = session.getNetwork().getNodes().get(0).getName();
		run(session, "set_evidence", new JSONObject().put("evidence",
				new JSONObject().put(node, session.getNetwork().getNode(node).getStateAt(0))).toString());
		JSONObject content = new JSONObject(codec.encode(session, NetworkSnapshotsTest::newSession));
		content.remove("nodes");
		content.put("evidence", new JSONObject().put(node, content.getJSONArray("evidence").getJSONObject(0).get("finding")));
		NetworkSession loaded = codec.decode(content.toString(), newSession());
		assertEquals(List.of(node), List.copyOf(loaded.getEvidence().keySet()));
		assertEquals(posteriors(session).toString(), posteriors(loaded).toString());
		assertTrue(NetworkSnapshots.reads("net+evidence/2"));
		assertTrue(NetworkSnapshots.reads(NetworkSnapshots.FORMAT));
		org.junit.jupiter.api.Assertions.assertFalse(NetworkSnapshots.reads("net+evidence/1"));
	}

	@Test
	void nodesThatDoNotFitTheNetworkAreASnapshotException() throws Exception {
		JSONObject content = new JSONObject(codec.encode(collider(), NetworkSnapshotsTest::newSession));
		content.getJSONArray("nodes").getJSONObject(0).put("name", "Nobody");
		assertThrows(NetworkSnapshots.SnapshotException.class, () -> codec.decode(content.toString(), newSession()));
		content.put("nodes", new JSONArray().put(new JSONObject().put("name", "A")));
		assertThrows(NetworkSnapshots.SnapshotException.class, () -> codec.decode(content.toString(), newSession()));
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
