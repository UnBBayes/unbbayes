package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static unbbayes.io.NodeHierarchyRoundTripTest.tempFile;

import java.io.File;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Issue #879: node names with a backslash or an unbalanced parenthesis, and a literal '#' in
 * explanation texts, survive a .net round trip.
 */
public class NetNameAndHashRoundTripTest {

	private static ProbabilisticNetwork saveAndLoad(ProbabilisticNetwork net) throws Exception {
		File saved = tempFile(".net");
		new NetIO().save(saved, net);
		return (ProbabilisticNetwork) new NetIO().load(saved);
	}

	private static ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(
				new File(NetNameAndHashRoundTripTest.class.getResource(NetHierarchyLabelTest.ASIA).toURI()));
	}

	private void checkName(String name) throws Exception {
		ProbabilisticNetwork net = asia();
		net.getNode("X").setName(name);
		ProbabilisticNetwork back = saveAndLoad(net);
		assertNotNull(name, back.getNode(name));
		assertEquals(8, back.getNodes().size());
	}

	@Test
	public void testBackslashName() throws Exception {
		checkName("A\\B");
	}

	@Test
	public void testUnbalancedParenthesisName() throws Exception {
		checkName("A(x");
		checkName("A)x");
	}

	@Test
	public void testHashInExplanationDescription() throws Exception {
		ProbabilisticNetwork net = asia();
		Node node = net.getNode("X");
		node.setInformationType(Node.EXPLANATION_TYPE);
		String text = "a#b\nc\\#d\\";
		node.setExplanationDescription(text);
		ProbabilisticNetwork back = saveAndLoad(net);
		assertEquals(text, back.getNode("X").getExplanationDescription());
	}
}
