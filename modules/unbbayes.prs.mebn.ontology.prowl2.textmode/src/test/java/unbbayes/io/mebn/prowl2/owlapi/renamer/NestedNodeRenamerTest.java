package unbbayes.io.mebn.prowl2.owlapi.renamer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * The marks that a nested renaming command takes from the command above it: <code>${node}</code>, the name of the node
 * the parent ran on, and <code>${arg}</code>, the name of that node's argument that matched. No other mark is filled,
 * whatever the parent's properties are called (#5011).
 */
public class NestedNodeRenamerTest {

	/** Every mark the parent could be asked for, written in each of the fields that are filled. */
	private static final String MARKS = "${node}|${ arg }|${argNum}|${residentNodeName}|${replaceNameTo}|${nothing}";

	@Test
	public void theNodeAndTheArgumentFillEveryField() throws Exception {
		NestedNodeRenamer child = init(parent("Speed__ship1", "ship1"), MARKS);
		String filled = "Speed__ship1|ship1|${argNum}|${residentNodeName}|${replaceNameTo}|${nothing}";

		assertEquals(filled, child.getResidentNodeName());
		assertEquals(filled, child.getObjectEntityNameToExpect());
		assertEquals(filled, child.getArgNameMatch());
		assertEquals(filled, child.getReplaceNameFrom());
		assertEquals(filled, child.getReplaceNameTo());
		assertEquals(filled, child.getReplaceArgTo());
		assertEquals(filled, child.getReplaceStateFrom());
		assertEquals(filled, child.getReplaceStateTo());
		assertEquals(filled, child.getNodeIRI());
	}

	@Test
	public void theArgumentMarkStaysWhenTheNodeHasNoArgument() throws Exception {
		NestedNodeRenamer child = init(parent("Speed", null), "${node}_${arg}");

		assertEquals("Speed_${arg}", child.getReplaceNameTo());
	}

	@Test
	public void anEmptyNodeNameEmptiesItsMarkAndAnUnsetFieldStaysUnset() throws Exception {
		NestedNodeRenamer parent = parent("", null);
		NestedNodeRenamer child = new NestedNodeRenamer();
		child.setParent(parent);
		child.setReplaceNameTo("a${node}b");

		child.init(new MultiEntityBayesianNetwork("mebn"), null);

		assertEquals("ab", child.getReplaceNameTo());
		assertNull(child.getReplaceNameFrom());
		assertNull(child.getNodeIRI());
	}

	/** A command that has run on a node with the given name and, unless it is null, one argument. */
	private static NestedNodeRenamer parent(String nodeName, String argument) throws Exception {
		MFrag mfrag = new MFrag("MFrag", new MultiEntityBayesianNetwork("mebn"));
		ProbabilisticNode probNode = new ProbabilisticNode();
		probNode.setName(nodeName);
		SSBNNode node = SSBNNode.getInstance(new ProbabilisticNetwork("net"), new ResidentNode("Speed", mfrag), probNode,
				false);
		if (argument != null) {
			node.addArgument(OVInstance.getInstance(new OrdinaryVariable("x", mfrag.getMultiEntityBayesianNetwork().getTypeContainer().getDefaultType(), mfrag),
					LiteralEntityInstance.getInstance(argument, null)));
		}
		NestedNodeRenamer parent = new NestedNodeRenamer();
		parent.setSSBNNode(node);
		return parent;
	}

	/** A command below the parent with the text in every field that holds a mark, after it was initialized. */
	private static NestedNodeRenamer init(NestedNodeRenamer parent, String text) {
		NestedNodeRenamer child = new NestedNodeRenamer(parent, null, null, text, 0, text, text, text, text, text, text,
				text, text);
		child.init(new MultiEntityBayesianNetwork("mebn"), null);
		return child;
	}

}
