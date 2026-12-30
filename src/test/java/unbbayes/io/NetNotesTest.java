package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** The notes of a network and of its nodes in a .net file (issue #2986). */
public class NetNotesTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private static final String HARD = "Two lines:\nfrom \"Lauritzen\" \\ 1988 # not a break, ação";

	@Test
	public void theNotesOfEveryKindOfNodeAndOfTheNetworkComeBack() throws Exception {
		String[] notes = { HARD, "}", "%", "name" };
		ProbabilisticNetwork net = new ProbabilisticNetwork("notes");
		Node[] nodes = { new ProbabilisticNode(), new DecisionNode(), new UtilityNode(), new ProbabilisticNode() };
		for (int i = 0; i < nodes.length; i++) {
			nodes[i].setName("N" + i);
			if (!(nodes[i] instanceof UtilityNode)) {
				nodes[i].appendState("yes");
				nodes[i].appendState("no");
			}
			if (nodes[i] instanceof ProbabilisticNode) {
				((ProbabilisticNode) nodes[i]).getProbabilityFunction().addVariable(nodes[i]);
			} else if (nodes[i] instanceof UtilityNode) {
				((UtilityNode) nodes[i]).getProbabilityFunction().addVariable(nodes[i]);
			}
			nodes[i].setExplanationDescription(notes[i]);
			net.addNode(nodes[i]);
		}
		net.addProperty(NetIO.NOTES, HARD);

		ProbabilisticNetwork read = saveAndOpen(net);

		assertEquals(HARD, read.getProperty(NetIO.NOTES));
		for (int i = 0; i < nodes.length; i++) {
			Node node = read.getNode("N" + i);
			assertEquals(notes[i], node.getExplanationDescription());
			assertFalse(node.getInformationType() == Node.EXPLANATION_TYPE);
		}
	}

	@Test
	public void aFileWithoutNotesDoesNotNameThemAndAnExplanationNodeKeepsItsOldAttribute() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("none");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("yes");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		assertFalse(text(net).contains(NetIO.NOTES));

		node.setInformationType(Node.EXPLANATION_TYPE);
		node.setExplanationDescription("why");
		String text = text(net);
		assertFalse(text.contains(NetIO.NOTES));
		assertEquals(true, text.contains("%descricao \"why\""));
	}

	private String text(ProbabilisticNetwork net) throws Exception {
		File file = new File(folder.newFolder(), "n.net");
		new NetIO().save(file, net);
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
	}

	private ProbabilisticNetwork saveAndOpen(ProbabilisticNetwork net) throws Exception {
		File file = new File(folder.newFolder(), "n.net");
		new NetIO().save(file, net);
		return (ProbabilisticNetwork) new NetIO().load(file);
	}

}
