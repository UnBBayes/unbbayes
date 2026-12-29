package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.io.DneIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.web.CoreSetup;
import unbbayes.web.limits.Limits;

/** The evidence that a Netica file was saved with counts after the import, and after the network is loaded again (#4119). */
class FileEvidenceImportTest {

	/** P(Sick) is 0.01; a positive test comes up in 0.9 of the sick and 0.05 of the others; Never can't be yes. */
	private static final String FILE = """
			// ~->[DNET-1]->~
			bnet Clinic {
			node Sick { kind = NATURE; discrete = TRUE; states = (yes, no); parents = (); probs = (0.01, 0.99); };
			node Test { kind = NATURE; discrete = TRUE; states = (positive, negative); parents = (Sick);
				probs = ((0.9, 0.1), (0.05, 0.95)); %s };
			node Never { kind = NATURE; discrete = TRUE; states = (yes, no); parents = (); probs = (0, 1); %s };
			};
			""";
	/** by hand: 0.009 / (0.009 + 0.0495) */
	private static final double SICK_IF_POSITIVE = 0.009 / 0.0585;

	private final InMemoryOpLog log = new InMemoryOpLog();
	private final List<NetworkService> services = new ArrayList<>();

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	/** A service that knows nothing but the log, as after a restart. */
	private NetworkService service() {
		NetworkService service = new NetworkService(log, new InMemorySnapshotStore(), new CoreSetup(), 64, 100);
		services.add(service);
		return service;
	}

	private static OpResult open(NetworkService service, String test, String never) throws Exception {
		OpResult result = service.importNetwork("ana", "clinic.dne", FILE.formatted(test, never).getBytes(StandardCharsets.UTF_8), null)
				.get(30, TimeUnit.SECONDS);
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result;
	}

	private static JSONObject run(NetworkService service, String id, long version, String action) throws Exception {
		OpResult result = service.submit(id, new Op("ana", action + version, version, action, new JSONObject())).get(30, TimeUnit.SECONDS);
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result.result().getJSONObject("data");
	}

	/** The probability that Sick is yes. */
	private static double sick(NetworkService service, String id) throws Exception {
		for (Object each : run(service, id, 0, "query").getJSONArray("posteriors")) {
			if ("Sick".equals(((JSONObject) each).getString("node"))) {
				return ((JSONObject) each).getJSONArray("probabilities").getDouble(0);
			}
		}
		throw new AssertionError("no answer for Sick");
	}

	private static JSONObject warning(OpResult opened) {
		return opened.result().getJSONObject("data").getJSONArray("warnings").getJSONObject(0);
	}

	@Test
	void countsAndStaysAfterARestart() throws Exception {
		NetworkService service = service();
		OpResult opened = open(service, "evidence = positive;", "");
		assertEquals("positive", opened.result().getJSONObject("data").getJSONObject("evidence").get("Test"));
		assertEquals("dne.evidence.entered", warning(opened).getString("code"));
		assertEquals("The file has evidence for Test. It is entered, so the answers count it. Clear evidence takes it out.",
				warning(opened).getString("message"));
		assertTrue(warning(opened).getString("messagePt").startsWith("O arquivo tem evidência para Test."));
		assertEquals(SICK_IF_POSITIVE, sick(service, opened.networkId()), 1e-6);
		assertEquals(SICK_IF_POSITIVE, sick(service(), opened.networkId()), 1e-6);
	}

	@Test
	void likelihoodsCount() throws Exception {
		NetworkService service = service();
		String id = open(service, "evidence = (0.5, 0.1);", "").networkId();
		double sick = 0.01 * (0.9 * 0.5 + 0.1 * 0.1), healthy = 0.99 * (0.05 * 0.5 + 0.95 * 0.1);
		assertEquals(sick / (sick + healthy), sick(service, id), 1e-6);
		assertEquals(sick / (sick + healthy), sick(service(), id), 1e-6);
	}

	@Test
	void clearedStaysClearedAfterARestart() throws Exception {
		NetworkService service = service();
		String id = open(service, "evidence = positive;", "").networkId();
		run(service, id, 1, "clear_evidence");
		assertEquals(0.01, sick(service, id), 1e-6);
		assertEquals(0.01, sick(service(), id), 1e-6);
	}

	/** All of the file's evidence is left out then, with a message, and the network answers without it. */
	@Test
	void impossibleEvidenceIsLeftOut() throws Exception {
		NetworkService service = service();
		OpResult opened = open(service, "evidence = positive;", "evidence = yes;");
		assertTrue(opened.result().getJSONObject("data").getJSONObject("evidence").isEmpty());
		assertEquals("dne.evidence.leftOut", warning(opened).getString("code"));
		assertTrue(warning(opened).getString("message").contains("not entered"), warning(opened).toString());
		assertTrue(warning(opened).getString("messagePt").contains("impossível"));
		assertEquals(0.01, sick(service, opened.networkId()), 1e-6);
		assertEquals(0.01, sick(service(), opened.networkId()), 1e-6);
	}

	/** Networks imported before #4119 have no evidence in their log, so their answers don't change. */
	@Test
	void anOlderImportStaysAsItWas() throws Exception {
		OpResult opened = open(service(), "evidence = positive;", "");
		OpRecord now = log.read(opened.networkId(), 0).get(0);
		JSONObject args = new JSONObject(now.args());
		assertTrue(args.has("evidence"));
		args.remove("evidence");
		InMemoryOpLog older = new InMemoryOpLog();
		older.create(now.networkId());
		older.append(new OpRecord(now.networkId(), 1, now.author(), now.clientOpId(), 0, now.action(), args.toString(), now.result(), now.time()));
		NetworkService service = new NetworkService(older, new InMemorySnapshotStore(), new CoreSetup(), 64, 100);
		services.add(service);
		assertEquals(0.01, sick(service, now.networkId()), 1e-6);
	}

	/** A later version may refuse a finding that this one logged (#4185); the network still opens, without the evidence. */
	@Test
	void aNetworkOpensWithoutEvidenceThatNoLongerApplies() throws Exception {
		OpResult opened = open(service(), "evidence = positive;", "");
		OpRecord now = log.read(opened.networkId(), 0).get(0);
		JSONObject args = new JSONObject(now.args());
		args.getJSONArray("evidence").put(new JSONObject().put("node", "Gone").put("finding", new JSONObject().put("state", "yes")));
		InMemoryOpLog changed = new InMemoryOpLog();
		changed.create(now.networkId());
		changed.append(new OpRecord(now.networkId(), 1, now.author(), now.clientOpId(), 0, now.action(), args.toString(), now.result(), now.time()));
		NetworkService service = new NetworkService(changed, new InMemorySnapshotStore(), new CoreSetup(), 64, 100);
		services.add(service);
		assertEquals(0.01, sick(service, now.networkId()), 1e-6);
	}

	/** Too large to calculate here: the network opens, and the message says so and doesn't call the evidence impossible. */
	@Test
	void evidenceOfANetworkTooLargeToCalculate() throws Exception {
		NetworkService service = new NetworkService(log, new InMemorySnapshotStore(), new CoreSetup(), 64, 100,
				NetworkService.DEFAULT_MAX_NODES, Limits.DEFAULTS.withCompileCells(1));
		services.add(service);
		OpResult opened = open(service, "evidence = positive;", "");
		assertEquals("dne.evidence.leftOut", warning(opened).getString("code"));
		assertTrue(warning(opened).getString("message").contains("would need more than"), warning(opened).toString());
		assertTrue(warning(opened).getString("messagePt").contains("grande demais"));
		assertTrue(opened.result().getJSONObject("data").getJSONObject("evidence").isEmpty());
	}

	/** A table that isn't a distribution is neither impossible evidence nor a large network, in either language. */
	@Test
	void aBrokenTableIsNotCalledTooLarge() throws Exception {
		String broken = FILE.replace("probs = (0.01, 0.99)", "probs = (0.01, 0.69)").formatted("evidence = positive;", "");
		OpResult opened = service().importNetwork("ana", "clinic.dne", broken.getBytes(StandardCharsets.UTF_8), null)
				.get(30, TimeUnit.SECONDS);
		assertTrue(opened.isAccepted(), opened.toJSON().toString());
		JSONObject said = null;
		for (Object each : opened.result().getJSONObject("data").getJSONArray("warnings")) {
			if ("dne.evidence.leftOut".equals(((JSONObject) each).getString("code"))) {
				said = (JSONObject) each;
			}
		}
		assertTrue(said != null, opened.toJSON().toString());
		assertTrue(said.getString("message").contains("not a distribution"), said.toString());
		assertTrue(said.getString("messagePt").endsWith("a rede não pôde ser calculada."), said.toString());
	}

	/** A shipped example that has evidence (seven findings): the numbers are those of the desktop app, which compiles first. */
	@Test
	void theShippedExampleGivesTheDesktopsNumbers() throws Exception {
		File file = new File("../../examples/bn/dne/AirID.dne");
		DneIO io = new DneIO();
		ProbabilisticNetwork desktop = (ProbabilisticNetwork) io.load(file);
		desktop.compile();
		assertTrue(io.getEvidence().enter(desktop).isEmpty());
		desktop.updateEvidences();

		NetworkService service = service();
		OpResult opened = service.importNetwork("ana", file.getName(), Files.readAllBytes(file.toPath()), null).get(60, TimeUnit.SECONDS);
		assertTrue(opened.isAccepted(), opened.toJSON().toString());
		assertEquals(7, opened.result().getJSONObject("data").getJSONObject("evidence").length());
		JSONArray posteriors = run(service, opened.networkId(), 0, "query").getJSONArray("posteriors");
		int compared = 0;
		for (Object each : posteriors) {
			JSONObject answer = (JSONObject) each;
			ProbabilisticNode node = (ProbabilisticNode) desktop.getNode(answer.getString("node"));
			for (int i = 0; i < node.getStatesSize(); i++) {
				assertEquals(node.getMarginalAt(i), answer.getJSONArray("probabilities").getDouble(i), 1e-5, node.getName());
				compared++;
			}
		}
		assertTrue(compared > 10, "compared only " + compared);
	}

	@Test
	void aFileWithoutEvidenceLogsNone() throws Exception {
		OpResult opened = open(service(), "", "");
		assertFalse(new JSONObject(log.read(opened.networkId(), 0).get(0).args()).has("evidence"));
	}
}
