package unbbayes.learning.bench;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The bundled benchmark networks (#1895): they load from the jar with no network access, they are the gallery's
 * files, pinned by the same digests, and the networks that are not bundled are downloaded only when asked.
 */
public class BenchmarkNetworksTest {

	private static final File GALLERY = new File("../../examples/gallery/bnlearn");

	/** Every bundled network loads from the class path, with its name and the gallery's node count. */
	@Test
	public void theBundledNetworksLoadWithoutTheNetwork() throws IOException {
		Map<String, Integer> nodes = new LinkedHashMap<String, Integer>();
		nodes.put("sachs", 11);
		nodes.put("child", 20);
		nodes.put("insurance", 27);
		nodes.put("hailfinder", 56);
		nodes.put("win95pts", 76);
		assertEquals(Arrays.asList(nodes.keySet().toArray()), BenchmarkNetworks.bundled());
		for (Map.Entry<String, Integer> e : nodes.entrySet()) {
			ProbabilisticNetwork net = BenchmarkNetworks.load(e.getKey());
			assertEquals(e.getKey(), net.getName());
			assertEquals(e.getKey(), e.getValue().intValue(), net.getNodes().size());
		}
	}

	/**
	 * The jar's copies are the gallery's files byte for byte, their digests are the ones in gallery.yaml, and each
	 * comes from the bnlearn download that tools/gallery/catalogue.py pins.
	 */
	@Test
	public void theBundledFilesAreTheGallerysPinnedOnes() throws IOException {
		String yaml = new String(Files.readAllBytes(new File(GALLERY, "gallery.yaml").toPath()), StandardCharsets.UTF_8);
		String catalogue = new String(Files.readAllBytes(new File("../../tools/gallery/catalogue.py").toPath()),
				StandardCharsets.UTF_8);
		for (String name : BenchmarkNetworks.bundled()) {
			byte[] jar = read(BenchmarkNetworks.RESOURCES + name + ".net");
			byte[] gallery = Files.readAllBytes(new File(GALLERY, name + ".net").toPath());
			assertTrue(name + ": the jar's copy is not the gallery's file", Arrays.equals(gallery, jar));
			Matcher m = Pattern.compile("- id: \"" + name + "\"\\n(?:.*\\n)*?    sha256: \"([0-9a-f]{64})\""
					+ "\\n(?:.*\\n)*?    source:\\n(?:.*\\n)*?      sha256: \"([0-9a-f]{64})\"").matcher(yaml);
			assertTrue(name + " is not in gallery.yaml", m.find());
			assertEquals(name + ": gallery.yaml's digest", m.group(1), BenchmarkNetworks.sha256(jar));
			Matcher c = Pattern.compile("\"" + name + "\": \\{\\n(?:.*\\n)*?        \"sha256\": \"([0-9a-f]{64})\"")
					.matcher(catalogue);
			assertTrue(name + " is not in catalogue.py", c.find());
			assertEquals(name + ": the download catalogue.py pins", c.group(1), m.group(2));
		}
	}

	/** Asia is not bundled: without the explicit download option, loading it says how to get it. */
	@Test
	public void aNetworkThatIsNotBundledIsDownloadedOnlyWhenAsked() {
		assertTrue(!BenchmarkNetworks.isBundled("asia"));
		try {
			BenchmarkNetworks.load("asia");
			fail("asia is not bundled");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("--download true"));
		}
		try {
			new LearningBenchmark().load("asia");
			fail("the benchmark downloads only with setDownload(true)");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("not bundled"));
		}
	}

	/** An unknown name is refused, naming the known ones. */
	@Test(expected = IllegalArgumentException.class)
	public void anUnknownNetworkIsRefused() throws IOException {
		BenchmarkNetworks.load("nosuchnet");
	}

	private static byte[] read(String resource) throws IOException {
		try (InputStream in = BenchmarkNetworks.class.getResourceAsStream(resource)) {
			assertTrue(resource + " is not on the class path", in != null);
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			int n;
			while ((n = in.read(buffer)) > 0) {
				out.write(buffer, 0, n);
			}
			return out.toByteArray();
		}
	}
}
