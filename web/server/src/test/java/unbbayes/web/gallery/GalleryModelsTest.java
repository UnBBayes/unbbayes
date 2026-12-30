package unbbayes.web.gallery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.web.network.NetworkFiles;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.InMemoryOpLog;
import unbbayes.web.network.Ownership;
import unbbayes.web.CoreSetup;

/** The models that the server ships (#1339): each is what its version says, and answers as the desktop does. */
class GalleryModelsTest {

	private final Gallery gallery = new Gallery();

	/**
	 * A version never changes. {@code gallery/released.txt} has a hash of each version's file, starting evidence, licence
	 * and source: to change one of them, add a new version in models.json and a new line there, and keep the old ones.
	 */
	@Test
	void noPublishedVersionHasChanged() throws Exception {
		List<String> lines = new ArrayList<>();
		for (GalleryModel model : gallery.versions()) {
			JSONArray evidence = new JSONArray();
			model.evidence().forEach(f -> evidence.put(new JSONArray().put(f.node()).put(f.finding())));
			String all = String.join("\n", model.sha256(), evidence.toString(), model.licence(), model.source());
			lines.add(model.ref() + " " + HexFormat.of()
					.formatHex(MessageDigest.getInstance("SHA-256").digest(all.getBytes(StandardCharsets.UTF_8))));
		}
		try (InputStream pinned = getClass().getResourceAsStream("/gallery/released.txt")) {
			// in any order: a new version's line goes wherever it is easiest to read
			assertEquals(new String(pinned.readAllBytes(), StandardCharsets.UTF_8).lines().sorted().toList(),
					lines.stream().sorted().toList());
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	@Test
	void thereAreTenEachWithItsCredit() {
		assertEquals(10, gallery.list().size());
		for (GalleryModel model : gallery.list()) {
			assertFalse(model.licence().isBlank(), model.ref());
			assertFalse(model.source().isBlank(), model.ref());
			assertFalse(model.citation().isBlank(), model.ref());
		}
		assertTrue(gallery.find("asia@01").isEmpty());
		assertTrue(gallery.find(null).isEmpty());
	}

	/** A restart, or a network dropped from memory, loads a copy from its log: it keeps the model's name and findings. */
	@Test
	void aCopyLoadedFromItsLogKeepsTheModelsNameAndFindings() {
		GalleryModel model = gallery.find("base-rate@1").orElseThrow();
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService before = new NetworkService(log, new CoreSetup(), 10);
		String id;
		try {
			id = before.copy("someone", model.file(), model.content(), gallery.asCopied(model), "client",
					Ownership.ofGuest("someone"), false).result().networkId();
		} finally {
			before.shutdown();
		}
		NetworkService after = new NetworkService(log, new CoreSetup(), 10);
		try {
			JSONObject data = after.state(id).join().result();
			assertEquals(model.title(), data.getString("name"));
			assertEquals("positive", data.getJSONObject("evidence").getString("Test"));
		} finally {
			after.shutdown();
		}
	}

	/** Each model compiles, and its beliefs with the starting evidence are those of the desktop's junction tree. */
	@Test
	void eachModelAnswersAsTheDesktopDoes() throws Exception {
		NetworkService networks = new NetworkService(new InMemoryOpLog(), new CoreSetup(), 10);
		try {
			for (GalleryModel model : gallery.list()) {
				JSONObject beliefs = networks.describeFile(model.file(), model.content(), gallery.asCopied(model),
						List.of(Map.entry("query", new JSONObject()))).get(0).getJSONObject("data");
				ProbabilisticNetwork net = NetworkFiles.read(model.file(), model.content(), Integer.MAX_VALUE).network();
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
				algorithm.run();
				for (GalleryModel.Finding finding : model.evidence()) {
					TreeVariable node = (TreeVariable) net.getNode(finding.node());
					for (int i = 0; i < node.getStatesSize(); i++) {
						if (node.getStateAt(i).equals(finding.finding())) {
							node.addFinding(i);
						}
					}
				}
				if (!model.evidence().isEmpty()) {
					algorithm.propagate();
				}
				int checked = 0;
				for (Node node : net.getNodes()) {
					if (node instanceof TreeVariable variable) {
						checked += compare(model.ref(), beliefs, variable);
					}
				}
				assertTrue(checked > 0, model.ref() + " compared nothing: " + beliefs);
			}
		} finally {
			networks.shutdown();
		}
	}

	/** Compares one node with its entry in query's posteriors; 0 if the answer has none for it. */
	private static int compare(String ref, JSONObject beliefs, TreeVariable node) {
		JSONArray posteriors = beliefs.getJSONArray("posteriors");
		for (int p = 0; p < posteriors.length(); p++) {
			JSONObject posterior = posteriors.getJSONObject(p);
			if (posterior.getString("node").equals(node.getName())) {
				JSONArray states = posterior.getJSONArray("states");
				JSONArray probabilities = posterior.getJSONArray("probabilities");
				for (int i = 0; i < node.getStatesSize(); i++) {
					assertEquals(node.getStateAt(i), states.getString(i), ref + " " + node.getName());
					assertEquals(node.getMarginalAt(i), probabilities.getDouble(i), 1e-4,
							ref + " " + node.getName() + " " + node.getStateAt(i));
				}
				return 1;
			}
		}
		return 0;
	}
}
