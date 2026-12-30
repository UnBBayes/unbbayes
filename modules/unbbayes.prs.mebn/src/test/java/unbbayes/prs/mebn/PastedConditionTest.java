package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;

/** A condition that was cut and is pasted after the model changed (#3580): it is copied as the classic editor's paste does. */
public class PastedConditionTest {

	private ResidentNode node;
	private ContextNode cut;
	private OrdinaryVariable first;
	private OrdinaryVariable second;

	@Before
	public void cutACondition() throws Exception {
		MultiEntityBayesianNetwork starTrek = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		node = starTrek.getDomainResidentNode("DangerToOthers");
		MFrag mfrag = node.getMFrag();
		first = node.getOrdinaryVariableList().get(0);
		second = node.getOrdinaryVariableList().get(1);
		cut = new ContextNode("cut", mfrag);
		mfrag.addContextNode(cut);
		ResidentNodePointer pointer = new ResidentNodePointer(node, cut);
		pointer.addOrdinaryVariable(first, 0);
		pointer.addOrdinaryVariable(second, 1);
		cut.setFormulaTree(new NodeFormulaTree(node.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer));
		cut.delete();
	}

	private List<OrdinaryVariable> pasted() throws Exception {
		ContextNode paste = new ContextNode("pasted", node.getMFrag());
		ResidentNodePointer pointer = (ResidentNodePointer) cut.getFormulaTree().copy(paste).getNodeVariable();
		List<OrdinaryVariable> arguments = new ArrayList<OrdinaryVariable>();
		for (int i = 0; i < pointer.getNumberArguments(); i++) {
			arguments.add((OrdinaryVariable) pointer.getArgument(i));
		}
		return arguments;
	}

	private void assertPasted(OrdinaryVariable... expected) throws Exception {
		List<OrdinaryVariable> found = pasted();
		assertEquals(expected.length, found.size());
		for (int i = 0; i < expected.length; i++) {
			assertEquals("argument " + i, expected[i], found.get(i));
		}
	}

	@Test
	public void asItWas() throws Exception {
		assertPasted(first, second);
	}

	@Test
	public void theArgumentsMoveWithTheNodes() throws Exception {
		node.moveArgument(0, 1);
		assertPasted(second, first);
	}

	@Test
	public void anArgumentTheNodeLostIsGone() throws Exception {
		node.removeArgument(first);
		assertPasted(second);
	}

	@Test
	public void aDeletedVariableDoesNotComeBack() throws Exception {
		second.delete(); // the node loses that argument too
		assertPasted(first);
	}

	@Test
	public void aDeletedVariableThatTheNodeDoesNotHaveLeavesItsPlaceEmpty() throws Exception {
		OrdinaryVariable other = new OrdinaryVariable("zz", second.getValueType(), node.getMFrag());
		node.getMFrag().addOrdinaryVariable(other);
		ResidentNodePointer pointer = new ResidentNodePointer(node, cut);
		pointer.addOrdinaryVariable(first, 0);
		pointer.addOrdinaryVariable(other, 1);
		cut.setFormulaTree(new NodeFormulaTree(node.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer));
		cut.getFormulaTree().forget();
		other.delete();
		assertPasted(first, null);
	}
}
