package unbbayes.io;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.INode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The virtual parents of a node are written also when the mapping holds the nodes of another net (#37).
 */
public class ValueTreeNetIOVirtualParentsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/** The mapping is made from the nodes in use, and what is saved is a rebuilt copy of the net. */
	@Test
	public void virtualParentsAreFoundByName() throws Exception {
		ProbabilisticNetwork saved = new ProbabilisticNetwork("copy");
		saved.addNode(node("A"));
		saved.addNode(node("B"));
		ValueTreeNetIO io = new ValueTreeNetIO();
		Map<INode, List<INode>> virtualParents = Collections.<INode, List<INode>>singletonMap(node("B"),
				Collections.<INode>singletonList(node("A")));
		io.setVirtualParents(virtualParents);

		File file = folder.newFile("virtual.net");
		io.save(file, saved);

		String written = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
		assertTrue(written, written.contains("%virtual " + io.getDefaultNodeNamePrefix() + "A"));
	}

	/** @return a new node with two states, each with probability one half */
	private ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("x");
		node.appendState("y");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValue(0, 0.5f);
		node.getProbabilityFunction().setValue(1, 0.5f);
		return node;
	}
}
