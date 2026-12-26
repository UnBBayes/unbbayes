package unbbayes.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Likelihood evidence adds nodes to a compiled network. A file saved then has only the network's own nodes, and the evidence
 * still counts in the network (issue #3972).
 */
public class EvidenceNodesNotSavedTest {

	private static final List<String> OWN = Arrays.asList("A", "B", "C");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	/** A, with B and C below it; compiled, with likelihood evidence on A, and on B under the condition A. */
	@Before
	public void setUp() throws Exception {
		net = network();
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		enterEvidence(net, algorithm);
		assertEquals("the evidence added its nodes", 5, net.getNodeCount());
	}

	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("three");
		for (String name : OWN) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.setDescription(name);
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			node.setPosition(100, 100);
			net.addNode(node);
		}
		net.addEdge(new Edge(net.getNode("A"), net.getNode("B")));
		net.addEdge(new Edge(net.getNode("A"), net.getNode("C")));
		fill(net, "A", .3f, .7f);
		fill(net, "B", .8f, .2f, .1f, .9f);
		fill(net, "C", .6f, .4f, .25f, .75f);
		return net;
	}

	private static void fill(ProbabilisticNetwork net, String name, float... values) {
		PotentialTable table = ((ProbabilisticNode) net.getNode(name)).getProbabilityFunction();
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	private static void enterEvidence(ProbabilisticNetwork net, JunctionTreeAlgorithm algorithm) {
		((ProbabilisticNode) net.getNode("A")).addLikeliHood(new float[] { .9f, .3f });
		algorithm.propagate();
		((ProbabilisticNode) net.getNode("B")).addLikeliHood(new float[] { .2f, .7f, .5f, .4f },
				Collections.<INode>singletonList(net.getNode("A")));
		algorithm.propagate();
	}

	private static float[] answers(ProbabilisticNetwork net) {
		float[] answers = new float[OWN.size()];
		for (int i = 0; i < answers.length; i++) {
			answers[i] = ((ProbabilisticNode) net.getNode(OWN.get(i))).getMarginalAt(0);
		}
		return answers;
	}

	private static List<String> names(ProbabilisticNetwork net) {
		List<String> names = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			names.add(node.getName());
		}
		Collections.sort(names);
		return names;
	}

	/** Saves, loads, and checks both the file and the open network. */
	private void check(BaseIO io, String extension) throws Exception {
		float[] before = answers(net);
		File file = new File(folder.getRoot(), "saved." + extension);
		io.save(file, net);
		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
		assertFalse(extension + " names no evidence node:\n" + text, text.contains("V_"));

		ProbabilisticNetwork loaded = (ProbabilisticNetwork) io.load(file);
		assertEquals(extension + ": nodes", OWN, names(loaded));
		assertEquals(extension + ": arcs", 2, loaded.getEdges().size());
		JunctionTreeAlgorithm fresh = new JunctionTreeAlgorithm(loaded);
		fresh.run();
		assertArrayEquals(extension + ": the file has no evidence", new float[] { .3f, .31f, .355f }, answers(loaded), 1e-5f);
		enterEvidence(loaded, fresh);
		assertArrayEquals(extension + ": the same evidence gives the same answers", before, answers(loaded), 1e-5f);

		assertEquals(extension + ": the open network keeps its evidence nodes", 5, net.getNodeCount());
		assertArrayEquals(extension + ": and its answers", before, answers(net), 0f);
		algorithm.propagate();
		assertArrayEquals(extension + ": also when it is propagated again", before, answers(net), 1e-5f);
	}

	@Test
	public void net() throws Exception {
		check(new NetIO(), "net");
	}

	@Test
	public void netWithCounts() throws Exception {
		check(new CountCompatibleNetIO(), "net");
	}

	@Test
	public void xmlBif() throws Exception {
		check(new XMLBIFIO(), "xml");
	}

	@Test
	public void dne() throws Exception {
		check(new DneIO(), "dne");
	}

	/** This format has no names: the first line is the number of tables. */
	@Test
	public void libDai() throws Exception {
		File file = new File(folder.getRoot(), "saved.fg");
		new LibDAIFactorGraphIO().save(file, net);
		assertEquals("3", Files.readAllLines(file.toPath()).get(0));
		File without = new File(folder.getRoot(), "without.fg");
		new LibDAIFactorGraphIO().save(without, network());
		assertEquals("as if there was no evidence", Files.readAllLines(without.toPath()), Files.readAllLines(file.toPath()));
	}

	/** The program's own copies need the evidence. */
	@Test
	public void aCopyMayKeepThem() throws Exception {
		NetIO io = new NetIO();
		assertFalse("left out unless asked", io.isToSaveEvidenceNodes());
		io.setToSaveEvidenceNodes(true);
		File file = new File(folder.getRoot(), "copy.net");
		io.save(file, net);
		assertEquals(names(net), names((ProbabilisticNetwork) io.load(file)));
	}

	@Test
	public void ownNodes() throws Exception {
		List<String> own = new ArrayList<String>();
		for (Node node : net.getOwnNodes()) {
			own.add(node.getName());
			assertNotNull(net.getNode(node.getName()));
			assertFalse(net.isEvidenceNode(node));
		}
		assertEquals(OWN, own);
		for (Node node : net.getNodes()) {
			assertEquals(node.getName(), node.getName().startsWith("V_"), net.isEvidenceNode(node));
		}
		algorithm.clearVirtualNodes();
		assertEquals(net.getNodes(), net.getOwnNodes());
		assertTrue(network().getOwnNodes().size() == 3);
	}
}
