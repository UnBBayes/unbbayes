package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.NetworkSession;
import unbbayes.web.CoreSetup;

/** What a homework keeps of a network (#3892): all of it but the evidence. */
class GivenNetworkTest {

	private final BreakableLog log = new BreakableLog();
	private final NetworkService service = new NetworkService(log, new CoreSetup(), 100);
	private final ActionRegistry actions = ActionRegistry.standard();
	private long ops;

	private void run(String id, String action, String args) {
		OpResult result = service.submit(id, new Op("ana", "op-" + (++ops), service.version(id), action, new JSONObject(args)))
				.join();
		assertTrue(result.isAccepted(), result.message());
	}

	private String read(NetworkSession session, String action, String args) {
		var result = actions.run(session, action, new JSONObject(args));
		assertTrue(result.isOk(), () -> result.getError().getMessage());
		return result.getData().toString();
	}

	@Test
	void sourcesUnfilledTablesAndTheOrderOfParentsAreKept() throws Exception {
		String id = service.create();
		run(id, "new_network", "{\"name\":\"Trial\"}");
		for (String node : new String[] { "A", "B", "C" }) {
			run(id, "add_node", "{\"name\":\"" + node + "\",\"states\":[\"yes\",\"no\"]}");
		}
		run(id, "add_edge", "{\"from\":\"B\",\"to\":\"C\"}");
		run(id, "add_edge", "{\"from\":\"A\",\"to\":\"C\"}");
		run(id, "set_cpt", "{\"node\":\"A\",\"rows\":[{\"given\":{},\"probabilities\":[0.3,0.7]}],\"source\":\"literature\",\"reference\":\"Smith 2020\"}");
		run(id, "set_evidence", "{\"evidence\":{\"B\":\"yes\"}}");

		NetworkService.Given given = service.given(id).join();
		String kept = new String(given.content(), StandardCharsets.UTF_8);
		assertTrue(kept.contains("Smith 2020"), kept);

		NetworkSession copy = service.openGiven(given.content());
		assertTrue(copy.getEvidence().isEmpty(), "without the evidence");
		String table = read(copy, "get_cpt", "{\"node\":\"A\"}");
		assertTrue(table.contains("literature") && table.contains("Smith 2020"), table);
		assertFalse(copy.nodesWithDefaultTables().contains("A"));
		assertTrue(copy.nodesWithDefaultTables().contains("B") && copy.nodesWithDefaultTables().contains("C"),
				copy.nodesWithDefaultTables().toString());
		assertEquals("[B, A]", NetworkSession.names(copy.getNetwork().getNode("C").getParents()).toString());
		// the given network is a copy: the original still has its evidence
		assertTrue(service.readAt(id, service.version(id), "describe_network", new JSONObject()).join().result().toString()
				.contains("\"evidence\":{\"B\""), "the original keeps its evidence");
	}

	@Test
	void aNetworkWhoseLogNoLongerReplaysIsRefusedWithASentence() {
		String id = service.create();
		run(id, "new_network", "{\"name\":\"Trial\"}");
		run(id, "add_node", "{\"name\":\"A\",\"states\":[\"yes\",\"no\"]}");
		log.broken = true; // the network is open and still shows as before
		CompletionException refused = assertThrows(CompletionException.class, () -> service.given(id).join());
		assertEquals(ActionException.UNSUPPORTED_FORMAT, ((ActionException) refused.getCause()).getCode());
	}

	@Test
	void aNetworkTooLargeToGiveIsRefusedBeforeItsLogIsReplayed() {
		String many = service.create();
		run(many, "new_network", "{\"name\":\"Many\"}");
		for (int i = 0; i <= NetworkService.GIVEN_NODES; i++) {
			run(many, "add_node", "{\"name\":\"n" + i + "\",\"states\":[\"yes\",\"no\"]}");
		}
		// one table of 20^5 = 3.2 million cells
		String wide = service.create();
		run(wide, "new_network", "{\"name\":\"Wide\"}");
		String states = IntStream.range(0, 20).mapToObj(i -> "\"s" + i + "\"").collect(Collectors.joining(",", "[", "]"));
		for (int i = 0; i < 5; i++) {
			run(wide, "add_node", "{\"name\":\"w" + i + "\",\"states\":" + states + "}");
		}
		for (int i = 1; i < 5; i++) {
			run(wide, "add_edge", "{\"from\":\"w" + i + "\",\"to\":\"w0\"}");
		}
		log.broken = true; // a replay would now fail, with another answer
		for (String id : List.of(many, wide)) {
			CompletionException refused = assertThrows(CompletionException.class, () -> service.given(id).join());
			assertEquals(ActionException.TOO_LARGE, ((ActionException) refused.getCause()).getCode());
		}
	}

	/** A log that, once {@link #broken}, holds an action no session can run. */
	private static final class BreakableLog extends InMemoryOpLog {
		private volatile boolean broken;

		@Override
		public List<OpRecord> read(String networkId, long afterVersion) {
			List<OpRecord> ret = super.read(networkId, afterVersion);
			return !broken ? ret : ret.stream().map(op -> new OpRecord(op.networkId(), op.version(), op.author(),
					op.clientOpId(), op.baseVersion(), "no_such_action", op.args(), op.result(), op.time())).toList();
		}
	}
}
