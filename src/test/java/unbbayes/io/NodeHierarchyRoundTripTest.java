package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.tree.TreeModel;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;

/**
 * Round-trip tests of the node hierarchy (the folders of the "hierarchy" pane) in .net and
 * XMLBIF files (issue #66).
 * <br/><br/>
 * They were written before the hierarchy was moved out of the Swing tree, and passed on the old
 * code: they describe the behaviour that must be kept (which labels are read, which are added
 * when a .net file is loaded, and what is written back).
 * <br/><br/>
 * Fixtures (src/test/resources/testCases/hierarchy):
 * <ul>
 * <li>asia-folders.net: asia.net with nested folders, an empty folder, and 4 nodes not in the
 * hierarchy (they are added at the top level when the file is loaded);</li>
 * <li>asia-folders-v5.xml and asia-folders-v6.xml: the same network saved as XMLBIF 0.5 and 0.6
 * by the code before #66;</li>
 * <li>HumanIdentification_eng.net: a copy of examples/bn/net/HumanIdentification_eng.net (nested
 * folders, non-ASCII labels, CRLF).</li>
 * </ul>
 */
public class NodeHierarchyRoundTripTest {

	/** Hierarchy of asia-folders.net after loading, root included. */
	static final String ASIA_FOLDERS_LOADED = "Information Variable(Symptoms(Positive X-ray?,Dyspnoea?),"
			+ "Causes(Habits(Smoker?),Visit to Asia?),Empty folder,"
			+ "Has bronchitis,Has lung cancer,Has tuberculosis,Tuberculosis or cancer)";

	/** The "tree" declaration written when asia-folders.net is saved (no root). */
	static final String ASIA_FOLDERS_SAVED_TREE = ASIA_FOLDERS_LOADED.substring("Information Variable".length());

	/** Hierarchy of HumanIdentification_eng.net after loading. */
	static final String HUMAN_IDENTIFICATION_LOADED = "Information Variable(Identificação Humana(Face("
			+ "Mento(Arredondamento do mento,Proeminência do mento),Proeminência da glabela,Inclinação fronte,"
			+ "Forma dos incisivos superiores,Característica da órbita),Faixa etária do indivíduo))";

	static File resource(String name) throws Exception {
		return new File(NodeHierarchyRoundTripTest.class.getResource("/testCases/hierarchy/" + name).toURI());
	}

	static File tempFile(String suffix) throws Exception {
		File file = File.createTempFile("NodeHierarchyRoundTripTest", suffix);
		file.deleteOnExit();
		return file;
	}

	/**
	 * Describes the hierarchy of the network as "label(child,child(grandchild))", root included,
	 * using the deprecated Swing view {@link SingleEntityNetwork#getHierarchicTree()}
	 * (the only API before #66; kept for plug-ins).
	 */
	@SuppressWarnings("deprecation")
	static String describeTree(SingleEntityNetwork net) {
		TreeModel model = net.getHierarchicTree().getModel();
		StringBuilder sb = new StringBuilder();
		describe(model, model.getRoot(), sb);
		return sb.toString();
	}

	private static void describe(TreeModel model, Object node, StringBuilder sb) {
		sb.append(node.toString());
		int count = model.getChildCount(node);
		if (count > 0) {
			sb.append('(');
			for (int i = 0; i < count; i++) {
				if (i > 0) {
					sb.append(',');
				}
				describe(model, model.getChild(node, i), sb);
			}
			sb.append(')');
		}
	}

	/**
	 * @return the value of the {@code tree = "...";} declaration of a saved .net file, or null.
	 */
	public static String savedTreeDeclaration(File netFile) throws Exception {
		BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(netFile), "UTF-8"));
		try {
			Pattern pattern = Pattern.compile("^\\s*tree\\s*=\\s*\"(.*)\";\\s*$");
			String line;
			while ((line = reader.readLine()) != null) {
				Matcher matcher = pattern.matcher(line);
				if (matcher.matches()) {
					return matcher.group(1);
				}
			}
			return null;
		} finally {
			reader.close();
		}
	}

	/**
	 * @return the {@code <hierarchy>} element of an XMLBIF file, whitespace between tags removed.
	 */
	static String hierarchyElement(File xmlFile) throws Exception {
		StringBuilder content = new StringBuilder();
		BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(xmlFile), "UTF-8"));
		try {
			String line;
			while ((line = reader.readLine()) != null) {
				content.append(line.trim());
			}
		} finally {
			reader.close();
		}
		Matcher matcher = Pattern.compile("<xbifns:hierarchy>.*</xbifns:hierarchy>|<xbifns:hierarchy/>").matcher(content);
		return matcher.find() ? matcher.group() : null;
	}

	/**
	 * Loading a .net file reads its folders, and adds the description nodes that are not in
	 * the hierarchy at the top level. Saving writes the same hierarchy back, and loading the
	 * saved file gives the same hierarchy again.
	 */
	@Test
	public void testNetRoundTripWithFolders() throws Exception {
		NetIO io = new NetIO();
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(resource("asia-folders.net"));
		assertEquals(ASIA_FOLDERS_LOADED, describeTree(net));

		File saved = tempFile(".net");
		io.save(saved, net);
		assertEquals(ASIA_FOLDERS_SAVED_TREE, savedTreeDeclaration(saved));

		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) io.load(saved);
		assertEquals(ASIA_FOLDERS_LOADED, describeTree(reloaded));

		// saving again gives exactly the same declaration
		File savedAgain = tempFile(".net");
		io.save(savedAgain, reloaded);
		assertEquals(ASIA_FOLDERS_SAVED_TREE, savedTreeDeclaration(savedAgain));
	}

	/**
	 * Nested folders with non-ASCII labels survive a .net round trip.
	 */
	@Test
	public void testNetRoundTripOfExampleWithNestedFolders() throws Exception {
		NetIO io = new NetIO();
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(resource("HumanIdentification_eng.net"));
		assertEquals(HUMAN_IDENTIFICATION_LOADED, describeTree(net));

		File saved = tempFile(".net");
		io.save(saved, net);
		assertEquals(HUMAN_IDENTIFICATION_LOADED.substring("Information Variable".length()), savedTreeDeclaration(saved));
		assertEquals(HUMAN_IDENTIFICATION_LOADED, describeTree((ProbabilisticNetwork) io.load(saved)));
	}

	/**
	 * A .net file without a hierarchy gets all description nodes at the top level when loaded,
	 * and they are written on save.
	 */
	@Test
	public void testNetWithoutHierarchy() throws Exception {
		NetIO io = new NetIO();
		File asia = new File(getClass().getResource("/testCases/asia.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(asia);
		assertEquals("root(Positive X-ray?,Has bronchitis,Dyspnoea?,Visit to Asia?,Smoker?,"
				+ "Has lung cancer,Has tuberculosis,Tuberculosis or cancer)", describeTree(net));
		File saved = tempFile(".net");
		io.save(saved, net);
		assertEquals("(Positive X-ray?,Has bronchitis,Dyspnoea?,Visit to Asia?,Smoker?,"
				+ "Has lung cancer,Has tuberculosis,Tuberculosis or cancer)", savedTreeDeclaration(saved));
	}

	/**
	 * A network built in code has an empty hierarchy (only the root), and no "tree" declaration
	 * is written for it.
	 */
	@Test
	public void testNetworkBuiltInCodeHasEmptyHierarchy() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("built");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("N");
		node.setDescription("A node");
		node.appendState("yes");
		node.appendState("no");
		node.initMarginalList();
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		assertEquals("root", describeTree(net));

		File saved = tempFile(".net");
		new NetIO().save(saved, net);
		assertNull(savedTreeDeclaration(saved));
	}

	/**
	 * Saving as XMLBIF (0.6) writes the hierarchy as in the files written by the code before #66,
	 * and loading it back gives the same hierarchy (with the root label read from the file).
	 */
	@Test
	public void testXmlbifRoundTrip() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(resource("asia-folders.net"));
		File xml = tempFile(".xml");
		new XMLBIFIO().save(xml, net);
		assertNotNull(hierarchyElement(xml));
		assertEquals(hierarchyElement(resource("asia-folders-v6.xml")), hierarchyElement(xml));

		ProbabilisticNetwork reloaded = new XMLBIFIO().load(xml);
		assertEquals(ASIA_FOLDERS_LOADED, describeTree(reloaded));

		// and back to .net
		File saved = tempFile(".net");
		new NetIO().save(saved, reloaded);
		assertEquals(ASIA_FOLDERS_SAVED_TREE, savedTreeDeclaration(saved));
	}

	/**
	 * XMLBIF 0.6 and 0.5 files with nested folders are read.
	 */
	@Test
	public void testXmlbifVersionsAreRead() throws Exception {
		assertEquals(ASIA_FOLDERS_LOADED, describeTree(new XMLBIFIO().load(resource("asia-folders-v6.xml"))));
		assertEquals(ASIA_FOLDERS_LOADED, describeTree(new XMLBIFIO().load(resource("asia-folders-v5.xml"))));
		// an older 0.5 file with a flat hierarchy
		File wetGrass = new File(getClass().getResource("/testCases/evaluation/WetGrass.xml").toURI());
		assertEquals("root(Cloudy,Springler,Rain,Wet)", describeTree(new XMLBIFIO().load(wetGrass)));
	}

	/**
	 * Loading an XMLBIF file does not add nodes to the hierarchy (unlike .net), so a file whose
	 * hierarchy lists some nodes only is written back unchanged.
	 */
	@Test
	public void testXmlbifKeepsPartialHierarchy() throws Exception {
		File wetGrass = new File(getClass().getResource("/testCases/evaluation/WetGrass.xml").toURI());
		ProbabilisticNetwork net = new XMLBIFIO().load(wetGrass);
		File xml = tempFile(".xml");
		new XMLBIFIO().save(xml, net);
		assertEquals(hierarchyElement(wetGrass), hierarchyElement(xml));
		assertTrue(hierarchyElement(xml).contains("<xbifns:root name=\"root\">"));
	}
}
