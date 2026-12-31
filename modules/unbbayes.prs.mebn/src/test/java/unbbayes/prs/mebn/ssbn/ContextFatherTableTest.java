package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.cptgeneration.CPTForSSBNNodeGenerator;

/**
 * The table of a node under an uncertain context node: which T the node reads depends on the value of z. The generator makes a temporary
 * node for each value of z and takes it off its parents again (#37).
 */
public class ContextFatherTableTest extends NumberTestModel {

	@Test
	public void eachValueOfTheContextNodeReadsItsOwnParentAndTheParentsKeepTheirChild() throws Exception {
		check("if any z have ( T = a ) [ yes = .9, no = .1 ] else [ yes = .1, no = .9 ]", "s");
	}

	/**
	 * A script's temporary node gets the node's arguments, so it has the node's name too: while nodes of one name were equal, the parents
	 * lost their real child (#37).
	 */
	@Test
	public void theSameWithTheTableWrittenAsAScript() throws Exception {
		check("lpd2 case { any { z : T(s, z) = a } -> { yes: 0.9, rest }; else -> { yes: 0.1, rest } }", "s");
	}

	/**
	 * A temporary node is named without entities. So is a node that has no arguments, and only then were the two equal while a name was
	 * enough: the parents lost their real child and kept the temporary one (#37).
	 */
	@Test
	public void aNodeWithoutArgumentsStaysAChildOfItsParents() throws Exception {
		check("if any z have ( T = a ) [ yes = .9, no = .1 ] else [ yes = .1, no = .9 ]");
	}

	private void check(String script, String... own) throws Exception {
		String[] none = new String[0];
		String[] declared = own.length == 0 ? none : new String[] { "s:S" }, withParentVariable = own.length == 0 ? new String[] { "z:X" } : new String[] { "s:S", "z:X" };
		String[] parentArguments = own.length == 0 ? new String[] { "z" } : new String[] { "s", "z" };
		clear();
		type("S", "s0");
		type("X", "x0", "x1");
		// its variable is z as in the child: the generator tells the parents apart by it
		ResidentNode t = mfrag("TFrag", withParentVariable).states("T", Arrays.asList("a", "b"), parentArguments);
		t.setTableFunction("[ a = .5, b = .5 ]");
		mfrag("FFrag", declared).entity("F", "X", own);
		MFragOf c = mfrag("CFrag", withParentVariable);
		ResidentNode child = c.states("C", Arrays.asList("yes", "no"), own);
		c.input("T", parentArguments);
		c.link("z", "F", own);
		child.setTableFunction(script);

		OrdinaryVariable s = child.getMFrag().getOrdinaryVariableByName("s"), z = child.getMFrag().getOrdinaryVariableByName("z");
		ContextNode context = child.getMFrag().getContextNodeList().get(0);
		ProbabilisticNetwork net = new ProbabilisticNetwork("context father");
		SSBNNode node = SSBNNode.getInstance(net, child);
		List<OVInstance> known = new ArrayList<OVInstance>();
		if (own.length > 0) {
			known.add(value(s, "s0"));
			node.addArgument(value(s, "s0"));
		}
		List<SSBNNode> parents = new ArrayList<SSBNNode>();
		for (String entity : Arrays.asList("x0", "x1")) {
			SSBNNode parent = SSBNNode.getInstance(net, t);
			if (own.length > 0) {
				parent.addArgument(value(t.getMFrag().getOrdinaryVariableByName("s"), "s0"));
			}
			parent.addArgument(value(t.getMFrag().getOrdinaryVariableByName("z"), entity));
			List<OVInstance> inChild = new ArrayList<OVInstance>(known);
			inChild.add(value(z, entity));
			parent.addArgumentsForMFrag(child.getMFrag(), inChild);
			node.addParent(parent, false);
			parents.add(parent);
		}
		ContextFatherSSBNNode father = new ContextFatherSSBNNode(net, context, new ProbabilisticNode(), z, known);
		father.addPossibleValue(value(z, "x0").getEntity());
		father.addPossibleValue(value(z, "x1").getEntity());
		node.setContextFatherSSBNNode(father);

		class Generator extends CPTForSSBNNodeGenerator { // the method is protected
			Generator() {
				super(null);
			}

			void table(SSBNNode of) throws Exception {
				generateCPTForNodeWithContextFather(of);
			}
		}
		new Generator().table(node);

		for (SSBNNode parent : parents) {
			// by identity: the temporary node has the name of the real one
			assertEquals(1, parent.getProbNode().getChildren().size());
			assertTrue(parent.getProbNode().getChildren().get(0) == node.getProbNode());
		}
		PotentialTable table = node.getProbNode().getProbabilityFunction();
		assertEquals(16, table.tableSize());
		int[] at = new int[table.getVariablesSize()];
		int self = index(table, node.getProbNode()), first = index(table, parents.get(0).getProbNode()),
				second = index(table, parents.get(1).getProbNode()), which = index(table, father.getProbNode());
		for (int i = 0; i < 8; i++) {
			at[first] = i & 1;
			at[second] = (i >> 1) & 1;
			at[which] = (i >> 2) & 1;
			boolean isA = at[at[which] == 0 ? first : second] == 0;
			for (int state = 0; state < 2; state++) {
				at[self] = state;
				boolean yes = node.getProbNode().getStateAt(state).equals("yes");
				assertEquals(yes == isA ? .9f : .1f, table.getValue(at), 1e-6f);
			}
		}
	}

	private static int index(PotentialTable table, INode node) {
		for (int i = 0; i < table.getVariablesSize(); i++) {
			if (table.getVariableAt(i) == node) {
				return i;
			}
		}
		throw new AssertionError("not in the table: " + node);
	}

	private static OVInstance value(OrdinaryVariable variable, String entity) {
		return OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(entity, variable.getValueType()));
	}
}
