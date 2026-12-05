package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Netica title nodes (issue #621). Netica writes a text box, such as a title or a copyright line, as a node of
 * kind CONSTANT that is not discrete and has no states. {@link DneIO} loads it as a constant: a chance node with
 * one state and a table of 1, whose description is the text. Before #621 the node got no state at all, and the
 * network could then not be saved in any format (XMLBIF wrote a file that does not load, NET and DNE threw).
 * <br/><br/>
 * Fixture: {@code testCases/dne/netica-title-node.dne} (see its README).
 */
public class DneTitleNodeTest {

	/** A network of two chance nodes and one title node. */
	static final String FILE = "/testCases/dne/netica-title-node.dne";

	/** Saved files, deleted after each test. */
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** @return the fixture, loaded with {@link DneIO} */
	private ProbabilisticNetwork load() throws Exception {
		File file = new File(getClass().getResource(FILE).toURI());
		return (ProbabilisticNetwork) new DneIO().load(file);
	}

	/** The title node is a constant: one state, a table of 1, its text as the description. */
	@Test
	public void titleNodeIsAConstant() throws Exception {
		Node title = load().getNode("TITLE1");
		assertNotNull(title);
		assertEquals(1, title.getStatesSize());
		assertEquals(DneIO.CONSTANT_STATE, title.getStateAt(0));
		assertEquals("Rain and wet grass", title.getDescription());
		assertEquals(1f, ((ProbabilisticNode) title).getProbabilityFunction().getValue(0), 0f);
	}

	/** Saved as XMLBIF, the network loads again. */
	@Test
	public void savesAsXmlbif() throws Exception {
		checkRoundTrip(new XMLBIFIO(), "title.xml");
	}

	/** Saved as NET, the network loads again. */
	@Test
	public void savesAsNet() throws Exception {
		checkRoundTrip(new NetIO(), "title.net");
	}

	/** Saved as NET in GZIP, the network loads again. */
	@Test
	public void savesAsNetGz() throws Exception {
		checkRoundTrip(new GZIPNetIO(), "title.net.gz");
	}

	/** Saved as Netica, the network loads again. */
	@Test
	public void savesAsDne() throws Exception {
		checkRoundTrip(new DneIO(), "title.dne");
	}

	/**
	 * Saves the fixture with a writer, loads the file with the same class, and checks the title node and the
	 * probabilities of the chance nodes after compiling: P(WetGrass = yes) = 0.2 * 0.9 + 0.8 * 0.3 = 0.42.
	 */
	private void checkRoundTrip(BaseIO io, String name) throws Exception {
		File saved = new File(folder.getRoot(), name);
		io.save(saved, load());
		assertTrue(saved.isFile());
		ProbabilisticNetwork back = (ProbabilisticNetwork) io.load(saved);
		assertEquals(3, back.getNodeCount());
		Node title = back.getNode("TITLE1");
		assertNotNull(name + ": TITLE1", title);
		assertEquals(name, 1, title.getStatesSize());
		assertEquals(name, "Rain and wet grass", title.getDescription());
		new JunctionTreeAlgorithm(back).run();
		assertEquals(name, 0.42, ((ProbabilisticNode) back.getNode("WetGrass")).getMarginalAt(0), 1e-6);
		assertEquals(name, 0.2, ((ProbabilisticNode) back.getNode("Rain")).getMarginalAt(0), 1e-6);
	}
}
