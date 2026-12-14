package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;

/**
 * The gallery list reads each network's log at most once, however often it is called (#1343):
 * whether a network started as an example copy never changes, so {@link NetworkService#list} must
 * not repeat the query for every network on every request.
 */
class GalleryListReadsOnceTest {

	private final Map<String, Integer> reads = new HashMap<>();
	private NetworkService service;

	@AfterEach
	void shutDown() {
		if (service != null) {
			service.shutdown();
		}
	}

	/** An op log that counts, per network, how often its ops were read. */
	private OpLog counting(OpLog real) {
		return (OpLog) Proxy.newProxyInstance(OpLog.class.getClassLoader(), new Class<?>[] { OpLog.class },
				(proxy, method, args) -> {
					if (method.getName().equals("read") || method.getName().equals("latestVersion")) {
						synchronized (reads) {
							reads.merge((String) args[0], 1, Integer::sum);
						}
					}
					try {
						return method.invoke(real, args);
					} catch (java.lang.reflect.InvocationTargetException e) {
						throw e.getCause();
					}
				});
	}

	private static byte[] asia() throws Exception {
		try (InputStream in = GalleryListReadsOnceTest.class.getResourceAsStream("/networks/asia.net")) {
			return in.readAllBytes();
		}
	}

	private String openExample(String example) throws Exception {
		OpResult result = service.importNetwork("ana", "asia.net", asia(), null, example).get(30, TimeUnit.SECONDS);
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result.networkId();
	}

	@Test
	void eachNetworkIsReadAtMostOnceHoweverOftenTheGalleryIsListed() throws Exception {
		service = new NetworkService(counting(new InMemoryOpLog()), new CoreSetup(), 64);
		service.setListNetworks("gallery");
		Set<String> ids = Set.of(openExample("one"), openExample("two"), openExample("three"));
		synchronized (reads) {
			reads.clear();
		}

		for (int i = 0; i < 5; i++) {
			assertEquals(ids, service.list(50).stream().map(NetworkService.Listed::id).collect(Collectors.toSet()));
		}

		synchronized (reads) {
			for (String id : ids) {
				assertTrue(reads.getOrDefault(id, 0) <= 1, id + " was read " + reads.get(id) + " times by 5 lists");
			}
		}
	}

	@Test
	void anEditedCopyLeavesTheListEvenWhenItsFlagIsRemembered() throws Exception {
		service = new NetworkService(counting(new InMemoryOpLog()), new CoreSetup(), 64);
		service.setListNetworks("gallery");
		String id = openExample("one");
		assertEquals(1, service.list(50).size());

		OpResult edited = service.submit(id, new Op("ana", "c1", 1, "add_node",
				new JSONObject().put("name", "Extra").put("states", new JSONArray().put("yes").put("no"))))
				.get(30, TimeUnit.SECONDS);
		assertTrue(edited.isAccepted(), String.valueOf(edited.message()));

		assertTrue(service.list(50).isEmpty(), "the first edit takes it off the gallery");
	}
}
