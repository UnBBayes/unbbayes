package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;

/**
 * The gallery list is empty until curated gallery models exist (#1882), and listing it reads no
 * network's log, whether the networks are fresh example copies or edited ones. It replaces #1343's
 * reads-once test, whose scan-and-cache path #1882 removed.
 */
class GalleryListsNothingTest {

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
		try (InputStream in = GalleryListsNothingTest.class.getResourceAsStream("/networks/asia.net")) {
			return in.readAllBytes();
		}
	}

	private String openExample(String example) throws Exception {
		OpResult result = service.importNetwork("ana", "asia.net", asia(), null, example).get(30, TimeUnit.SECONDS);
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result.networkId();
	}

	@Test
	void theGalleryListsNothingAndReadsNoLog() throws Exception {
		service = new NetworkService(counting(new InMemoryOpLog()), new CoreSetup(), 64);
		service.setListNetworks("gallery");
		openExample("one");
		openExample("two");
		synchronized (reads) {
			reads.clear();
		}

		for (int i = 0; i < 5; i++) {
			assertTrue(service.list(50).isEmpty(), "no curated gallery model exists, and a visitor's copy is not one (#1882)");
		}

		synchronized (reads) {
			assertTrue(reads.isEmpty(), "listing the gallery must not read any network's log: " + reads);
		}
	}

	@Test
	void withAnEditedCopyAndAFreshImportPresentTheGalleryStillListsNothing() throws Exception {
		service = new NetworkService(counting(new InMemoryOpLog()), new CoreSetup(), 64);
		service.setListNetworks("gallery");
		String edited = openExample("one");
		openExample("two");
		OpResult result = service.submit(edited, new Op("ana", "c1", 1, "add_node",
				new JSONObject().put("name", "Extra").put("states", new JSONArray().put("yes").put("no"))))
				.get(30, TimeUnit.SECONDS);
		assertTrue(result.isAccepted(), String.valueOf(result.message()));

		assertTrue(service.list(50).isEmpty(), "neither the edited copy nor the fresh import is a gallery model (#1882)");
	}
}
