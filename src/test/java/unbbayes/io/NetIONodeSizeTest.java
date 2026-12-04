package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests that {@link NetIO} keeps both numbers of {@code node_size = (width height)} (#159).
 */
public class NetIONodeSizeTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/** A one-node network whose nodes are wider than high. */
	private static final String NET_WITH_NODE_SIZE = "net\n"
			+ "{\n"
			+ "     node_size = (80 40);\n"
			+ "     name = \"NodeSize\";\n"
			+ "}\n"
			+ "\n"
			+ "node A\n"
			+ "{\n"
			+ "     label = \"A\";\n"
			+ "     position = (100 100);\n"
			+ "     states = (\"yes\" \"no\");\n"
			+ "}\n"
			+ "\n"
			+ "potential (A)\n"
			+ "{\n"
			+ " data = ( 0.3 0.7 );\n"
			+ "}\n";

	@Test
	public void testNodeSizeRoundTrip() throws Exception {
		File input = folder.newFile("nodeSize.net");
		Files.write(input.toPath(), NET_WITH_NODE_SIZE.getBytes(StandardCharsets.UTF_8));

		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
		assertEquals(80, net.getNodeSizeWidth(), 0);
		// the radius is half the height, as before
		assertEquals(20, net.getRadius(), 0);

		File output = folder.newFile("nodeSizeSaved.net");
		new NetIO().save(output, net);
		String saved = readFile(output);
		assertTrue(saved, saved.contains("node_size = (80 40);"));

		// and once more, from the saved file
		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) new NetIO().load(output);
		assertEquals(80, reloaded.getNodeSizeWidth(), 0);
		assertEquals(20, reloaded.getRadius(), 0);
	}

	/**
	 * A network that was not read from a .net file has no width: its nodes are saved square,
	 * as before.
	 */
	@Test
	public void testNodeSizeWithoutWidth() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("Square");
		net.setRadius(25);
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		assertEquals(50, net.getNodeSizeWidth(), 0);

		File output = folder.newFile("square.net");
		new NetIO().save(output, net);
		String saved = readFile(output);
		assertTrue(saved, saved.contains("node_size = (50 50);"));
	}

	private static String readFile(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}
}
