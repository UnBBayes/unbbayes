package unbbayes.io;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The web editor writes a state whose name the desktop tokenizer would misread (a number such as
 * "2", or a name with a space or a non-ASCII letter) by its index, with the name in a comment
 * (issue #962, TL review on #987), counted from 1 as EvidenceIO counts them. The desktop must read that line as that state.
 */
public class EvidenceIOIndexTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	@Test
	public void readsTheIndexTheWebWritesForAnAwkwardName() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("odd");
		ProbabilisticNode n = node(net, "N", "1", "2", "3");
		ProbabilisticNode p = node(net, "P", "sim", "não");
		ProbabilisticNode q = node(net, "Q", "State 0", "State 1");
		File file = folder.newFile("evidence.txt");
		Files.write(file.toPath(), ("# UnBBayes evidence for odd: one \"Node: state\" per line\n"
				+ "N: 2 # 2\nP: 2 # não\nQ: 2 # State 1\n").getBytes(StandardCharsets.UTF_8));
		new EvidenceIO().loadEvidences(file, net);
		assertEquals(1, n.getEvidence());
		assertEquals(1, p.getEvidence());
		assertEquals(1, q.getEvidence());
	}
}
