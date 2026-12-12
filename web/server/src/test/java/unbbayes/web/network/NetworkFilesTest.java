package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.TreeMap;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import unbbayes.actions.ActionException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.web.CoreSetup;

/** Import and export in every format the web offers (#961): .net, .net.gz, XMLBIF and .dne. */
class NetworkFilesTest {

	private static final File EXAMPLES = new File("../../examples/bn/net");

	static {
		new CoreSetup();
	}

	private static byte[] example(String name) throws Exception {
		return Files.readAllBytes(new File(EXAMPLES, name).toPath());
	}

	/** Each node's type, states, parents and table values, to compare two networks. */
	private static TreeMap<String, String> shape(ProbabilisticNetwork net) {
		TreeMap<String, String> shape = new TreeMap<>();
		for (Node node : net.getNodes()) {
			StringBuilder text = new StringBuilder(node.getClass().getSimpleName()).append(' ');
			for (int i = 0; i < node.getStatesSize(); i++) {
				text.append(node.getStateAt(i)).append(',');
			}
			text.append(" | ");
			node.getParentNodes().stream().map(p -> p.getName()).sorted().forEach(p -> text.append(p).append(','));
			Object function = node instanceof DecisionNode ? null
					: node instanceof UtilityNode utility ? utility.getProbabilityFunction()
					: node instanceof unbbayes.prs.bn.ProbabilisticNode chance ? chance.getProbabilityFunction() : null;
			if (function instanceof PotentialTable table) {
				text.append(" [");
				for (int i = 0; i < table.tableSize(); i++) {
					text.append(String.format(java.util.Locale.ROOT, "%.4f ", table.getValue(i)));
				}
				text.append(']');
			}
			shape.put(node.getName(), text.toString());
		}
		return shape;
	}

	@ParameterizedTest
	@CsvSource({ "asia.net, net", "asia.net, net.gz", "asia.net, xml", "asia.net, dne", "oil-wildcatter.net, net",
			"oil-wildcatter.net, net.gz", "oil-wildcatter.net, dne" })
	void roundTrips(String example, String format) throws Exception {
		ProbabilisticNetwork original = NetworkFiles.read(example, example(example), 1000).network();
		byte[] written = NetworkFiles.write(original, format);
		ProbabilisticNetwork again = NetworkFiles.read("again." + format, written, 1000).network();
		assertEquals(shape(original), shape(again), example + " as ." + format);
		assertTrue(NetworkFiles.fileName(original, format).endsWith("." + format));
	}

	@Test
	void gzipIsReallyGzipped() throws Exception {
		ProbabilisticNetwork asia = NetworkFiles.read("asia.net", example("asia.net"), 1000).network();
		byte[] gz = NetworkFiles.write(asia, "net.gz");
		assertEquals((byte) 0x1f, gz[0]);
		assertEquals((byte) 0x8b, gz[1]);
		assertArrayEquals(NetworkFiles.write(asia, "net"), NetworkFiles.gunzip("asia.net.gz", gz));
	}

	@Test
	void importsAGzippedFileByItsName() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
			zip.write(example("asia.net"));
		}
		ProbabilisticNetwork net = NetworkFiles.read("Asia.NET.GZ", out.toByteArray(), 1000).network();
		assertEquals(8, net.getNodeCount());
	}

	@Test
	void refusesAGzipThatUnpacksTooFar() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
			byte[] zeros = new byte[1024 * 1024];
			for (int i = 0; i <= NetworkFiles.MAX_UNPACKED_BYTES / zeros.length; i++) {
				zip.write(zeros);
			}
		}
		assertTrue(out.size() < 100_000, "a small upload");
		ActionException e = assertThrows(ActionException.class, () -> NetworkFiles.read("bomb.net.gz", out.toByteArray(), 1000));
		assertEquals(ActionException.TOO_LARGE, e.getCode());
	}

	@Test
	void refusesAFileThatIsNotGzip() {
		ActionException e = assertThrows(ActionException.class,
				() -> NetworkFiles.read("plain.net.gz", "net {}".getBytes(), 1000));
		assertEquals(ActionException.IO_ERROR, e.getCode());
	}

	@Test
	void refusesAnUnknownExportFormat() throws Exception {
		ProbabilisticNetwork asia = NetworkFiles.read("asia.net", example("asia.net"), 1000).network();
		ActionException e = assertThrows(ActionException.class, () -> NetworkFiles.write(asia, "bif"));
		assertEquals(ActionException.UNSUPPORTED_FORMAT, e.getCode());
	}

	@Test
	void utilityNodesSurviveDne() throws Exception {
		ProbabilisticNetwork oil = NetworkFiles.read("oil-wildcatter.net", example("oil-wildcatter.net"), 1000).network();
		ProbabilisticNetwork again = NetworkFiles.read("oil.dne", NetworkFiles.write(oil, "dne"), 1000).network();
		assertTrue(again.getNodes().stream().anyMatch(n -> n instanceof UtilityNode));
		assertTrue(again.getNodes().stream().anyMatch(n -> n instanceof DecisionNode));
	}
}
