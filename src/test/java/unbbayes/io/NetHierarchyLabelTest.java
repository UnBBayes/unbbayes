package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static unbbayes.io.NodeHierarchyRoundTripTest.savedTreeDeclaration;
import static unbbayes.io.NodeHierarchyRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Labels of the node hierarchy that contain line breaks, quotes, backslashes or the separators of
 * the .net {@code tree} declaration (issue #103).
 * <br/><br/>
 * The hierarchy is written from the node descriptions. A description with a line break (Netica
 * titles often have one) split the quoted {@code tree} string over two lines, and the hierarchy
 * was dropped on reload; the description itself (the {@code label}) was cut at the line break.
 * Labels containing {@code (}, {@code )} or {@code ,} (e.g. the nodes of MEBN situation-specific
 * networks, #101) were split into folders.
 */
public class NetHierarchyLabelTest {

	static final String ASIA = "/testCases/asia.net";
	static final String SSBN_NET = "/testCases/net/FraudInPublicProcurement-SSBN.net";

	static ProbabilisticNetwork load(File file) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(file);
	}

	static File resource(String name) throws Exception {
		return new File(NetHierarchyLabelTest.class.getResource(name).toURI());
	}

	static ProbabilisticNetwork saveAndLoad(ProbabilisticNetwork net) throws Exception {
		File saved = tempFile(".net");
		new NetIO().save(saved, net);
		// the tree declaration is written on one line
		assertNotNull("no single-line tree declaration", savedTreeDeclaration(saved));
		return load(saved);
	}

	/**
	 * Rebuilds the hierarchy from the descriptions, as the GUI does when it shows the hierarchy
	 * pane, after descriptions were changed.
	 */
	static void rebuildHierarchy(ProbabilisticNetwork net) {
		net.setNodeHierarchy(new NodeHierarchy());
		net.updateNodeHierarchy();
	}

	/** Checks that every description node is linked to exactly one entry, and returns the hierarchy. */
	static String assertEachNodeOnce(ProbabilisticNetwork net) {
		NodeHierarchy hierarchy = net.getNodeHierarchy();
		List<Node> nodes = net.getDescriptionNodes();
		int entries = hierarchy.getRoot().breadthFirst().size() - 1;
		for (Node node : nodes) {
			NodeHierarchy.Entry entry = hierarchy.findEntryOf(node);
			assertNotNull(node.getName(), entry);
			assertEquals(node.getName(), node.getDescription(), entry.getLabel());
		}
		assertEquals(hierarchy.toString(), nodes.size(), hierarchy.getNodes().size());
		// the root label is not saved in .net files
		return hierarchy.toString().substring(hierarchy.getRoot().getLabel().length()) + " (" + entries + " entries)";
	}

	/**
	 * A description with a line break (the Netica chest clinic's "Tuberculosis\nor Cancer") is
	 * saved and read back, and so is the hierarchy.
	 */
	@Test
	public void testDescriptionWithLineBreak() throws Exception {
		ProbabilisticNetwork net = load(resource(ASIA));
		net.getNode("E").setDescription("Tuberculosis\nor cancer");
		net.getNode("X").setDescription("Positive\r\nX-ray?");
		rebuildHierarchy(net);
		String expected = assertEachNodeOnce(net);

		ProbabilisticNetwork reloaded = saveAndLoad(net);
		assertEquals("Tuberculosis\nor cancer", reloaded.getNode("E").getDescription());
		assertEquals("Positive\r\nX-ray?", reloaded.getNode("X").getDescription());
		assertEquals(expected, assertEachNodeOnce(reloaded));
		assertEquals(expected, assertEachNodeOnce(saveAndLoad(reloaded)));
	}

	/**
	 * Labels with the separators of the tree declaration, quotes and backslashes, in folders and
	 * nodes, survive a round trip.
	 */
	@Test
	public void testLabelsWithSpecialCharacters() throws Exception {
		ProbabilisticNetwork net = load(resource(ASIA));
		net.getNode("E").setDescription("Tuberculosis (or cancer)");
		net.getNode("L").setDescription("Lung cancer, any type");
		net.getNode("T").setDescription("Has \"TB\"");
		net.getNode("B").setDescription("C:\\temp\\bronchitis");
		rebuildHierarchy(net);
		NodeHierarchy hierarchy = net.getNodeHierarchy();
		NodeHierarchy.Entry folder = hierarchy.getRoot().add("Diseases (lungs, \"chest\")");
		NodeHierarchy.Entry inner = folder.add("Back\\slash)");
		folder.add(hierarchy.find("Tuberculosis (or cancer)"));
		folder.add(hierarchy.find("Lung cancer, any type"));
		inner.add(hierarchy.find("Has \"TB\""));
		inner.add(hierarchy.find("C:\\temp\\bronchitis"));
		hierarchy.fireChanged();
		String expected = assertEachNodeOnce(net);

		ProbabilisticNetwork reloaded = saveAndLoad(net);
		assertEquals("Has \"TB\"", reloaded.getNode("T").getDescription());
		assertEquals("C:\\temp\\bronchitis", reloaded.getNode("B").getDescription());
		assertEquals(expected, assertEachNodeOnce(reloaded));
		assertEquals(expected, assertEachNodeOnce(saveAndLoad(reloaded)));
	}

	/**
	 * The hierarchy of SSBN files written before #103 (labels with unescaped parentheses and
	 * commas, as in the shipped FraudInPublicProcurement-SSBN.net) is read as one entry per node,
	 * not as folders, and is written back escaped.
	 */
	@Test
	public void testUnescapedSsbnLabelsOfOlderFiles() throws Exception {
		ProbabilisticNetwork net = load(resource(SSBN_NET));
		NodeHierarchy hierarchy = net.getNodeHierarchy();
		assertEquals(16, hierarchy.getRoot().getChildCount());
		assertEquals("AreRelated(member3,person3)", hierarchy.getRoot().getChildAt(1).getLabel());
		assertSame(net.getNode("AreRelated(member3,person3)"), hierarchy.getRoot().getChildAt(1).getNode());
		String expected = assertEachNodeOnce(net);

		File saved = tempFile(".net");
		new NetIO().save(saved, net);
		String tree = savedTreeDeclaration(saved);
		assertTrue(tree, tree.startsWith("(HasToChangeCommittee\\\\(procurement2\\\\),AreRelated\\\\(member3\\\\,person3\\\\),"));
		assertEquals(expected, assertEachNodeOnce(load(saved)));
	}

	/**
	 * A folder of an older file whose label and children happen to spell a node description is
	 * kept as a folder when that description is already an entry of its own.
	 */
	@Test
	public void testFolderIsKeptWhenTheNodeHasItsOwnEntry() throws Exception {
		String content = String.join("\n",
				"net",
				"{",
				"     tree = \"(F(a),F\\\\(a\\\\))\";",
				"}",
				"node N",
				"{",
				"     label = \"F(a)\";",
				"     position = (10 10);",
				"     states = (\"yes\" \"no\");",
				"}",
				"potential (N)",
				"{",
				" data = ( 0.5 0.5 );",
				"}",
				"");
		File file = tempFile(".net");
		Files.write(file.toPath(), content.getBytes(StandardCharsets.US_ASCII));
		ProbabilisticNetwork net = load(file);
		assertEquals("Information Variable(F(a),F(a))", net.getNodeHierarchy().toString());
		assertEquals(1, net.getNodeHierarchy().getRoot().getChildAt(0).getChildCount());
		assertSame(net.getNode("N"), net.getNodeHierarchy().getRoot().getChildAt(1).getNode());
	}
}
