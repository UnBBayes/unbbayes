package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.actions.ActionException;
import unbbayes.web.CoreSetup;

/**
 * Every import of a start-page example is a network of its own (#1879). Until then an import naming an
 * example reused the newest unedited copy for everyone, so strangers opening Chest clinic shared one network.
 * (This replaces ExampleReuseTest, #1260: the assertions that two opens give one network, and that only an
 * unedited copy of the same file is reused, are replaced by the ones below.)
 */
class ExamplePrivateCopiesTest {

	private final List<NetworkService> services = new ArrayList<>();
	private final InMemoryOpLog log = new InMemoryOpLog();
	private NetworkService service;

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private NetworkService service() {
		NetworkService s = new NetworkService(log, new CoreSetup(), 64);
		services.add(s);
		return s;
	}

	private static byte[] asia() throws Exception {
		try (InputStream in = ExamplePrivateCopiesTest.class.getResourceAsStream("/networks/asia.net")) {
			return in.readAllBytes();
		}
	}

	private static OpResult await(CompletableFuture<OpResult> future) throws Exception {
		return future.get(30, TimeUnit.SECONDS);
	}

	private OpResult open(String example, byte[] content) throws Exception {
		OpResult result = await(service.importNetwork("ana", "asia.net", content, null, example));
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result;
	}

	/** Two visitors opening Asia get two networks, each logged: nothing is shared. */
	@Test
	void twoImportsOfTheSameExampleAreTwoNetworks() throws Exception {
		service = service();
		OpResult first = open("asia", asia());
		OpResult second = open("asia", asia());
		assertTrue(first.logged());
		assertTrue(second.logged());
		assertNotEquals(first.networkId(), second.networkId());
		assertEquals(2, log.count());
		// both answer as an import does: describe_network's data, with the reader's warnings
		assertTrue(second.result().getJSONObject("data").has("warnings"));
	}

	/** What one visitor does to their copy never reaches the other's. */
	@Test
	void anEditToOneCopyLeavesTheOtherAtVersionOne() throws Exception {
		service = service();
		OpResult a = open("asia", asia());
		OpResult b = open("asia", asia());
		OpResult moved = await(service.submit(a.networkId(), new Op("ana", "m1", 1, "move_node",
				new JSONObject("{\"name\":\"A\",\"x\":10,\"y\":20}"))));
		assertTrue(moved.isAccepted(), moved.toJSON().toString());
		assertEquals(2, service.version(a.networkId()));
		assertEquals(1, service.version(b.networkId()));
		// and the next visitor gets yet another copy, never A's edited one nor B's
		OpResult c = open("asia", asia());
		assertNotEquals(a.networkId(), c.networkId());
		assertNotEquals(b.networkId(), c.networkId());
	}

	/** The example marker is still recorded: it survives a restart (the delete guard reads it). */
	@Test
	void theExampleMarkerSurvivesARestart() throws Exception {
		service = service();
		String id = open("asia", asia()).networkId();
		service.shutdown();
		service = service();
		assertEquals(NetworkService.EXAMPLE_COPY, code(() -> service.delete(id, null, service.issueOwnerToken(id))));
	}

	/** A malformed example id is refused and creates nothing. */
	@Test
	void aMalformedExampleIdIsRefused() throws Exception {
		service = service();
		for (String bad : new String[] { "", "Asia", "../asia", "a".repeat(41) }) {
			OpResult result = await(service.importNetwork("ana", "asia.net", asia(), null, bad));
			assertEquals(ActionException.INVALID_ARGUMENTS, result.code(), bad);
		}
		assertEquals(0, log.count());
	}

	private static String code(Runnable call) {
		return assertThrows(LimitExceededException.class, call::run).getCode();
	}
}
