package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static unbbayes.io.InfluenceDiagramRoundTripTest.names;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Constructs of the Netica .dne format found in files saved by Netica (issue #113). The fixtures
 * are written by hand (see src/test/resources/testCases/dne/README.md); each is also loaded with
 * CRLF line breaks, as Netica writes on Windows.
 */
public class DneConstructsTest {

	static final String USER_BLOCK = "/testCases/dne/netica-user-block.dne";

	/** Loads a fixture as it is (LF) and with CRLF line breaks. */
	static ProbabilisticNetwork[] loadBoth(String fixture) throws Exception {
		File lf = resource(fixture);
		String text = new String(Files.readAllBytes(lf.toPath()), StandardCharsets.ISO_8859_1)
				.replace("\r\n", "\n").replace("\n", "\r\n");
		File crlf = tempFile(".dne");
		Files.write(crlf.toPath(), text.getBytes(StandardCharsets.ISO_8859_1));
		return new ProbabilisticNetwork[] {new DneIO().load(lf), new DneIO().load(crlf)};
	}

	static String values(Node node) {
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		StringBuilder values = new StringBuilder();
		for (int i = 0; i < table.tableSize(); i++) {
			values.append(i > 0 ? " " : "").append(table.getValue(i));
		}
		return values.toString();
	}

	/**
	 * A "user" block (user-defined fields) inside a node is skipped: the node does not end at its
	 * closing brace, so the attributes after it (title, parents, table, position) are read.
	 */
	@Test
	public void testUserBlockInsideNode() throws Exception {
		for (ProbabilisticNetwork net : loadBoth(USER_BLOCK)) {
			assertEquals("UserFields", net.getName());
			assertEquals("[A, B]", names(net.getNodes()).toString());
			Node a = net.getNode("A");
			assertEquals("Node A", a.getDescription());
			assertEquals(100, (int) a.getPosition().getX());
			assertEquals(120, (int) a.getPosition().getY());
			assertEquals("0.3 0.7", values(a));
			Node b = net.getNode("B");
			assertEquals("Node B", b.getDescription());
			assertEquals("[A]", names(b.getParents()).toString());
			assertEquals(3, b.getStatesSize());
			assertEquals("0.2 0.3 0.5 0.6 0.3 0.1", values(b));
			assertEquals(200, (int) b.getPosition().getX());
			assertEquals(240, (int) b.getPosition().getY());
		}
	}
}
