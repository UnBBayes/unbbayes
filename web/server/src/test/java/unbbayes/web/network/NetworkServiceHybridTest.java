package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;

/**
 * A hybrid network (continuous nodes) opens through the web import, read-only (#1206): every node
 * comes through, the continuous ones flagged with their distribution, discrete ones as before.
 * The web server reaches the reader through the core's {@code XMLBIFIO} (XMLBIF 0.4 to 0.6, which
 * reads the {@code ContinuousProbabilistic} variables and their normal distributions).
 */
class NetworkServiceHybridTest {

	private final List<NetworkService> services = new ArrayList<>();

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private NetworkService service(OpLog log) {
		NetworkService service = new NetworkService(log, new InMemorySnapshotStore(), new CoreSetup(), 64, 0,
				NetworkService.DEFAULT_MAX_NODES);
		services.add(service);
		return service;
	}

	private static OpResult await(CompletableFuture<OpResult> future) throws Exception {
		return future.get(60, TimeUnit.SECONDS);
	}

	private static JSONObject node(JSONObject data, String name) {
		JSONArray nodes = data.getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			if (nodes.getJSONObject(i).getString("name").equals(name)) {
				return nodes.getJSONObject(i);
			}
		}
		throw new AssertionError("no node " + name);
	}

	private static void assertHybrid(JSONObject data) {
		assertEquals(4, data.getJSONArray("nodes").length());
		JSONObject c0 = node(data, "C0");
		assertEquals("continuous", c0.getString("type"));
		assertTrue(c0.getBoolean("readOnly"));
		JSONObject function = c0.getJSONObject("distribution").getJSONArray("functions").getJSONObject(0);
		assertEquals(10.0, function.getDouble("mean"), 0);
		assertEquals(10.0, function.getDouble("variance"), 0);
		JSONObject c2 = node(data, "C2").getJSONObject("distribution");
		assertEquals(2, c2.getJSONArray("functions").length());
		assertEquals("C3", c2.getJSONArray("discreteParents").getString(0));
		JSONObject c3 = node(data, "C3");
		assertEquals("chance", c3.getString("type"));
		assertFalse(c3.has("readOnly"));
	}

	@Test
	void aHybridFileImportsAndLoadsAgainFromItsLog() throws Exception {
		byte[] cn = Files.readAllBytes(new File("../../examples/bn/xml-bif/CN.xml").toPath());
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log);
		OpResult imported = await(service.importNetwork("ana", "CN.xml", cn));
		assertEquals(OpResult.Status.ACCEPTED, imported.status(), imported.message());
		assertHybrid(imported.result().getJSONObject("data"));

		// a new service on the same log replays the import and shows the same network
		OpResult state = await(service(log).state(imported.networkId()));
		assertEquals(OpResult.Status.ACCEPTED, state.status(), state.message());
		assertHybrid(state.result());
	}

	/** What the editor's "Save a copy to my account" does (#1349): .net refuses the network, and .xml keeps all it shows. */
	@Test
	void aHybridNetworkIsCopiedThroughXml() throws Exception {
		NetworkService service = service(new InMemoryOpLog());
		String id = await(service.importNetwork("ana", "CN.xml",
				Files.readAllBytes(new File("../../examples/bn/xml-bif/CN.xml").toPath()))).networkId();
		OpResult moved = await(service.submit(id, new Op("ana", "m1", 1, "move_node",
				new JSONObject().put("name", "C3").put("x", 77).put("y", 188))));
		assertEquals(OpResult.Status.ACCEPTED, moved.status(), moved.message());

		OpResult net = await(service.exportNetwork(id, "net"));
		assertEquals("io_error", net.code(), "the editor goes on to .xml at this code");
		OpResult xml = await(service.exportNetwork(id, "xml"));
		assertEquals(OpResult.Status.ACCEPTED, xml.status(), xml.message());
		OpResult copy = await(service.importNetwork("bob", "copy.xml",
				Base64.getDecoder().decode(xml.result().getJSONObject("data").getString("content"))));
		assertEquals(OpResult.Status.ACCEPTED, copy.status(), copy.message());
		JSONObject original = await(service.state(id)).result();
		JSONObject copied = await(service.state(copy.networkId())).result();
		assertHybrid(copied);
		assertTrue(original.getJSONArray("nodes").similar(copied.getJSONArray("nodes")), copied.toString());
		assertTrue(original.getJSONArray("edges").similar(copied.getJSONArray("edges")), copied.toString());
	}
}
