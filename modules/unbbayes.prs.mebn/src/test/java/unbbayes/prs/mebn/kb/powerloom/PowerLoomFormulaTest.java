package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVExists;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * How many questions a condition with &#8707; asks (#3548), and what a search leaves to PowerLoom (#3595), without PowerLoom. The answers themselves are in
 * <code>ConditionsAskedTest</code>.
 */
public class PowerLoomFormulaTest {

	private final MFrag mFrag = new MFrag("F", new MultiEntityBayesianNetwork("Formulas"));
	private final OrdinaryVariable x = new OrdinaryVariable("x", TypeContainer.getDefaultType(), mFrag);
	private final OrdinaryVariable y = new OrdinaryVariable("y", TypeContainer.getDefaultType(), mFrag);
	private final List<String> asked = new ArrayList<String>();

	/** &#8707;(x, y) x = y */
	private NodeFormulaTree someAreEqual() {
		NodeFormulaTree equal = new NodeFormulaTree("=", EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, new BuiltInRVEqualTo());
		NodeFormulaTree bound = new NodeFormulaTree("Var", EnumType.VARIABLE_SEQUENCE, EnumSubType.NOTHING, null);
		for (OrdinaryVariable variable : Arrays.asList(x, y)) {
			equal.addChild(new NodeFormulaTree(variable.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, variable));
			bound.addChild(new NodeFormulaTree(variable.getName(), EnumType.VARIABLE, EnumSubType.VARIABLE, variable));
		}
		NodeFormulaTree exists = new NodeFormulaTree("E", EnumType.QUANTIFIER_OPERATOR, EnumSubType.EXISTS, new BuiltInRVExists());
		exists.addChild(bound);
		exists.addChild(equal);
		return exists;
	}

	private Boolean ask(boolean answer, int most) {
		return new PowerLoomFormula(variable -> Arrays.asList("A", "B", "C"), fact -> {
			asked.add(fact);
			return answer;
		}, most).answer(someAreEqual(), Collections.<OVInstance>emptyList());
	}

	/** The first pair settles it, so a large model isn't refused for its size alone. */
	@Test
	public void itStopsAtTheFirstOne() {
		assertEquals(true, ask(true, 1));
		assertEquals(Arrays.asList("(= A A)"), asked);
	}

	/** Three entities are nine pairs: nine are allowed, and with eight it has to say why it stops. */
	@Test
	public void tooManyCombinations() {
		assertEquals(false, ask(false, 9));
		assertEquals(9, asked.size());
		try {
			ask(false, 8);
			fail("nine pairs were tried");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("more than 8 combinations"));
		}
	}

	private static NodeFormulaTree operator(EnumSubType type, BuiltInRV operator, NodeFormulaTree... parts) {
		NodeFormulaTree formula = new NodeFormulaTree(operator.getName(), EnumType.SIMPLE_OPERATOR, type, operator);
		for (NodeFormulaTree part : parts) {
			formula.addChild(part);
		}
		return formula;
	}

	private NodeFormulaTree equal(OrdinaryVariable left, OrdinaryVariable right) {
		return operator(EnumSubType.EQUALTO, new BuiltInRVEqualTo(),
				new NodeFormulaTree(left.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, left),
				new NodeFormulaTree(right.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, right));
	}

	/** x = y &#8743; &#172;(x = z): PowerLoom finds x and y, each z is tried, and the facts say no for z = A only. */
	@Test
	public void aSearchAsksPowerLoomForTheFacts() {
		OrdinaryVariable z = new OrdinaryVariable("z", TypeContainer.getDefaultType(), mFrag);
		NodeFormulaTree formula = operator(EnumSubType.AND, new BuiltInRVAnd(), equal(x, y),
				operator(EnumSubType.NOT, new BuiltInRVNot(), equal(x, z)));
		List<String> found = new ArrayList<String>();
		for (String[] line : new PowerLoomFormula(variable -> Arrays.asList("A", "B", "C"), fact -> {
			asked.add(fact);
			return fact.equals("(= A A)");
		}).search(formula, Arrays.asList(z, y, x), Collections.<OVInstance>emptyList(), (variables, facts) -> {
			assertEquals(Arrays.asList(y, x), variables);
			assertEquals("(= ?x ?y)", facts.toLowerCase());
			return Collections.singletonList(new String[] { "A", "A" });
		})) {
			found.add(String.join(",", line));
		}
		assertEquals("in the order of the variables", Arrays.asList("B,A,A", "C,A,A"), found);
		assertEquals(Arrays.asList("(= A A)", "(= A B)", "(= A C)"), asked);
	}

	/** A part that is false for an entity spares the entities of the other variables: y isn't tried. */
	@Test
	public void aSearchStopsEarly() {
		NodeFormulaTree formula = operator(EnumSubType.AND, new BuiltInRVAnd(),
				operator(EnumSubType.NOT, new BuiltInRVNot(), equal(x, x)), operator(EnumSubType.NOT, new BuiltInRVNot(), equal(x, y)));
		assertEquals(0, new PowerLoomFormula(variable -> Arrays.asList("A", "B", "C"), fact -> true, 3).search(formula,
				Arrays.asList(x, y), Collections.<OVInstance>emptyList(), (variables, facts) -> {
					throw new AssertionError("no fact has to be true: " + facts);
				}).size());
	}
}
