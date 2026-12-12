package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
 * Opening a start-page example again reopens its unedited copy (#1260): only a copy still at
 * version 1, imported as that example, with the very same file.
 */
class ExampleReuseTest {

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
		try (InputStream in = ExampleReuseTest.class.getResourceAsStream("/networks/asia.net")) {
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

	/** Opening Asia twice without editing gives the same network, and nothing new is logged. */
	@Test
	void anUneditedCopyIsReopened() throws Exception {
		service = service();
		OpResult first = open("asia", asia());
		assertTrue(first.logged());
		OpResult again = open("asia", asia());
		assertFalse(again.logged());
		assertEquals(first.networkId(), again.networkId());
		assertEquals(1, again.version());
		// answered as the import was: describe_network's data, with the reader's warnings
		assertEquals(first.result().getJSONObject("data").getString("name"),
				again.result().getJSONObject("data").getString("name"));
		assertTrue(again.result().getJSONObject("data").has("warnings"));
		assertEquals(1, log.count());
	}

	/** A copy with an edit is never reused: the example opens as a fresh copy. */
	@Test
	void anEditedCopyIsNotReopened() throws Exception {
		service = service();
		OpResult first = open("asia", asia());
		OpResult moved = await(service.submit(first.networkId(), new Op("ana", "m1", 1, "move_node",
				new JSONObject("{\"name\":\"A\",\"x\":10,\"y\":20}"))));
		assertTrue(moved.isAccepted(), moved.toJSON().toString());
		OpResult again = open("asia", asia());
		assertTrue(again.logged());
		assertNotEquals(first.networkId(), again.networkId());
		assertEquals(2, log.count());
		// and the next open reuses that new, unedited copy
		assertEquals(again.networkId(), open("asia", asia()).networkId());
	}

	/** A file imported without the marker, or with another example's, is never reused. */
	@Test
	void onlyCopiesOfThatExampleAreReopened() throws Exception {
		service = service();
		OpResult plain = open(null, asia());
		OpResult other = open("sprinkler", asia());
		OpResult asia = open("asia", asia());
		assertTrue(asia.logged());
		assertNotEquals(plain.networkId(), asia.networkId());
		assertNotEquals(other.networkId(), asia.networkId());
		// an ordinary import never reuses either
		assertTrue(open(null, asia()).logged());
	}

	/**
	 * The client names the example, so the file must match too: a doctored file uploaded as
	 * "asia" is a copy of its own, and the real Asia never opens it.
	 */
	@Test
	void aDifferentFileUnderTheSameNameIsNotReused() throws Exception {
		service = service();
		byte[] doctored = new String(asia(), StandardCharsets.UTF_8).replace("0.01", "0.99")
				.getBytes(StandardCharsets.UTF_8);
		OpResult planted = open("asia", doctored);
		OpResult real = open("asia", asia());
		assertTrue(real.logged());
		assertNotEquals(planted.networkId(), real.networkId());
		assertEquals(real.networkId(), open("asia", asia()).networkId());
	}

	/** The marker survives a restart: a new service on the same log reopens the copy. */
	@Test
	void aCopyIsReopenedAfterARestart() throws Exception {
		service = service();
		String id = open("asia", asia()).networkId();
		service.shutdown();
		service = service();
		assertEquals(id, open("asia", asia()).networkId());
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
}
