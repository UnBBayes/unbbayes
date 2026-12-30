package unbbayes.io;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.valueTree.ValueTreeProbabilisticNode;
import unbbayes.prs.builder.impl.DefaultProbabilisticNetworkBuilder;

/** A value tree node keeps what is typed for it through save and open (#2986). */
public class ValueTreeNetIONotesTest {

	@Test
	public void theFullNamePlaceAndNotesAreKept() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("trees");
		ValueTreeProbabilisticNode node = new ValueTreeProbabilisticNode();
		node.setName("Tree");
		node.setDescription("Severity of the \"case\"");
		node.setExplanationDescription("From the 2030 survey.\nSecond line.");
		node.setPosition(120, 80);
		node.appendState("low");
		node.appendState("high");
		net.addNode(node);
		File file = File.createTempFile("value-tree", ".net");
		file.deleteOnExit();

		ValueTreeNetIO io = new ValueTreeNetIO();
		io.save(file, net);
		Node loaded = ((ProbabilisticNetwork) io.load(file, DefaultProbabilisticNetworkBuilder.newInstance())).getNode("Tree");

		assertEquals(node.getDescription(), loaded.getDescription());
		assertEquals(node.getExplanationDescription(), loaded.getExplanationDescription());
		assertEquals(120, (int) loaded.getPosition().getX());
		assertEquals(80, (int) loaded.getPosition().getY());
		assertEquals(2, loaded.getStatesSize());
	}
}
