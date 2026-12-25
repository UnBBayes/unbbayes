package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVExists;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * How many questions a condition with &#8707; asks (#3548), without PowerLoom. The answers themselves are in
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
}
