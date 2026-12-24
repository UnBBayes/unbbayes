package unbbayes.prs.mebn.compiler.chain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdChecker;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;

/** The warning for an "any" or "all" that never matches a parent (#3181), against the tables that the compiler fills. */
public class UnmatchedParentTableTest {

	private static final int LARGEST_TABLE = 3000;

	private int applied;
	private int neverApplied;

	private static MultiEntityBayesianNetwork load(String model) throws Exception {
		return UbfIO.getInstance().loadMebn(new File("../../examples/mebn", model));
	}

	/**
	 * For every node of three models, every parent and every variable after "any" or "all": there is a warning exactly when the comparison
	 * is false in every column of the table. With two parents, "&" needs both, "|" needs one, and a negated one is then always true.
	 */
	@Test
	public void warnsExactlyWhenTheComparisonIsAlwaysFalse() throws Exception {
		for (String model : new String[] { "StarTrek/StarTrek.ubf", "CGU/Licitacao.ubf", "CGU/versao 2/Licitacao05.ubf" }) {
			for (MFrag mfrag : load(model).getMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					everyCondition(node);
				}
			}
		}
		assertTrue("the test must see many of each sort: " + applied + ", " + neverApplied, applied > 50 && neverApplied > 50);
	}

	private void everyCondition(ResidentNode node) throws Exception {
		if (node.getParents().isEmpty() || node.getTableFunction() == null || node.getPossibleValueListIncludingEntityInstances().size() < 2) {
			return;
		}
		GroundNode ground = new GroundNode(node, 1);
		long cells = ground.input.states.size();
		Set<String> conditions = new LinkedHashSet<String>();
		for (ChainInput.Parent parent : ground.input.parents) {
			cells *= Math.max(1, parent.states.size());
			if (!parent.states.isEmpty()) {
				conditions.add(parent.name + " = " + parent.states.get(0));
			}
		}
		if (cells > LARGEST_TABLE) {
			return;
		}
		List<String> single = new ArrayList<String>(conditions);
		for (OrdinaryVariable variable : node.getMFrag().getOrdinaryVariableList()) {
			for (String kind : new String[] { "any ", "all " }) {
				String script = "if " + kind + variable.getName() + " have ( %s ) " + row(node, 0) + " else " + row(node, 1);
				boolean before = false;
				for (int i = 0; i < single.size(); i++) {
					boolean matches = check(node, String.format(script, single.get(i)));
					if (!matches) {
						assertFalse("always true: " + script, applies(node, String.format(script.replace("[ " + state(node, 0), "[ " + state(node, 1))
								.replaceFirst("else .*", "else " + row(node, 0)), "~ " + single.get(i))));
					}
					if (i > 0) {
						assertEquals(before && matches, applies(node, String.format(script, single.get(i - 1) + " & " + single.get(i))));
						assertEquals(before || matches, applies(node, String.format(script, single.get(i - 1) + " | " + single.get(i))));
					}
					before = matches;
				}
			}
		}
	}

	private static String state(ResidentNode node, int state) {
		return node.getPossibleValueListIncludingEntityInstances().get(state).getName();
	}

	private static String row(ResidentNode node, int state) {
		return "[ " + state(node, state) + " = 1 ]";
	}

	/** Checks a script whose "if" gives the node's first state, and whose other rows don't. @return whether the "if" can apply */
	private boolean check(ResidentNode node, String script) throws Exception {
		boolean warned = false;
		for (LpdDiagnostic warning : LpdChecker.warnings(script, node)) {
			warned |= warning.getCode() == Code.UNMATCHED_PARENT;
		}
		boolean applies = applies(node, script);
		assertEquals(node + ": " + script, applies, !warned);
		if (applies) {
			applied++;
		} else {
			neverApplied++;
		}
		return applies;
	}

	/** @return whether a column of the table gives the node's first state */
	private static boolean applies(ResidentNode node, String script) throws Exception {
		String before = node.getTableFunction();
		node.setTableFunction(script);
		try {
			GroundNode ground = new GroundNode(node, 1);
			double[] cells = ground.compile();
			for (int i = 0; i < cells.length; i += ground.input.states.size()) {
				if (cells[i] > .5) {
					return true;
				}
			}
			return false;
		} finally {
			node.setTableFunction(before);
		}
	}

	/** Only the names after the nested "any" count: the ones around it don't help. */
	@Test
	public void aNestedIfNeedsTheVariableItself() throws Exception {
		ResidentNode node = load("StarTrek/StarTrek.ubf").getDomainResidentNode("DangerToSelf");
		String nested = "if any st have ( HarmPotential = true ) [ if any %s have ( OperatorSpecies = Klingon ) %s else %s ] else %s";
		String first = row(node, 0);
		String other = row(node, 1);
		check(node, String.format(nested, "t", first, other, other));
		check(node, String.format(nested, "st", first, other, other));
		assertEquals(1, applied);
		assertEquals(1, neverApplied);
	}

	/** A variable of the MFrag in a condition is matched in the same way. */
	@Test
	public void aVariableInAConditionIsMatchedToo() throws Exception {
		MultiEntityBayesianNetwork mebn = load("StarTrek/StarTrek.ubf");
		ResidentNode node = mebn.getDomainResidentNode("DangerToSelf");
		OrdinaryVariable s = node.getMFrag().getOrdinaryVariableByName("s");
		mebn.getObjectEntityContainer().getObjectEntityByType(s.getValueType()).addInstance("own_s");
		String script = "if any %s have ( s = s ) " + row(node, 0) + " else " + row(node, 1);
		assertTrue(LpdChecker.warnings(String.format(script, "s"), node).isEmpty());
		assertTrue(applies(node, String.format(script, "s")));
		assertEquals(1, LpdChecker.warnings(String.format(script, "st"), node).size());
		assertFalse(applies(node, String.format(script, "st")));
	}

	/** A parent without arguments is matched by any name, so it has no warning. */
	@Test
	public void aParentWithoutArgumentsIsAlwaysMatched() throws Exception {
		ResidentNode node = load("StarTrek/StarTrek.ubf").getDomainResidentNode("DangerToSelf");
		MFrag mfrag = node.getMFrag();
		ResidentNode alert = new ResidentNode("Alert", mfrag);
		alert.addPossibleValueLink(mfrag.getMultiEntityBayesianNetwork().getBooleanStatesEntityContainer().getTrueStateEntity());
		alert.addPossibleValueLink(mfrag.getMultiEntityBayesianNetwork().getBooleanStatesEntityContainer().getFalseStateEntity());
		mfrag.addResidentNode(alert);
		mfrag.addEdge(new Edge(alert, node));
		assertTrue(check(node, "if any t have ( Alert = true ) " + row(node, 0) + " else " + row(node, 1)));
	}
}
