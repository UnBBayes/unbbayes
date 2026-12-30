package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.Type;

/** Conditions that are typed (#2878): what they become in the model, and what is wrong with the others. */
public class ConditionsTest {

	private final Words words = new Words(Locale.ENGLISH);
	private MultiEntityBayesianNetwork model;
	private Conditions conditions;
	private MFrag mfrag;
	private ContextNode node;

	@Before
	public void open() throws Exception {
		read("StarTrek/StarTrek.ubf");
		mfrag = model.getMFragByName("DangerToSelf_MFrag");
		node = mfrag.getContextNodeList().get(0);
	}

	private void read(String example) throws Exception {
		model = new UbfIO().loadMebn(new File("examples/mebn/" + example));
		ModelController commands = new ModelController(model);
		conditions = new Conditions(commands, new Entities(commands, words), words);
	}

	/** Types a condition into the node. @return the text the node shows then */
	private String type(String text) {
		Conditions.Checked checked = conditions.check(text, mfrag);
		assertNull(text, checked.problem);
		conditions.set(node, checked);
		assertEquals("said before it is set", conditions.textOf(node), conditions.textOfChecked(checked));
		return conditions.textOf(node);
	}

	/** @param part the part of the text that must be marked */
	private void wrong(String text, String part, String problem) {
		Conditions.Checked checked = conditions.check(text, mfrag);
		assertFalse(text, checked.isCondition());
		assertEquals(text, problem, checked.problem);
		assertEquals(text, part, text.substring(checked.start, checked.end));
	}

	/** Each condition of the examples can be typed again as it is shown, and is the same formula then. */
	@Test
	public void theExamplesCanBeTyped() throws Exception {
		int found = 0;
		for (String example : new String[] {"StarTrek/StarTrek.ubf", "VehicleIdentification/VehicleIdentification.ubf",
				"LahoreBombing/LahoreBombing.ubf"}) {
			read(example);
			for (MFrag one : model.getDomainMFragList()) {
				mfrag = one;
				for (ContextNode context : one.getContextNodeList()) {
					node = context;
					String shown = conditions.textOf(node), formula = describe(node.getFormulaTree());
					assertEquals(example, shown, type(shown));
					assertEquals(example + " " + shown, formula, describe(node.getFormulaTree()));
					found++;
				}
			}
		}
		assertTrue("conditions: " + found, found > 20);
	}

	/** Everything a formula has, as the classic editor and the files know it. */
	private static String describe(NodeFormulaTree tree) {
		StringBuilder text = new StringBuilder(tree.getTypeNode() + "/" + tree.getSubTypeNode() + "/" + tree.getName());
		if (tree.getNodeVariable() instanceof ResidentNodePointer) {
			text.append(((ResidentNodePointer) tree.getNodeVariable()).getOrdinaryVariableList());
		}
		for (NodeFormulaTree child : tree.getChildren()) {
			text.append(" {").append(describe(child)).append('}');
		}
		return text.toString();
	}

	@Test
	public void whatBindsStrongerComesFirst() {
		assertEquals("(s = s) \u2228 ((t = t) \u2227 (\u00ac (st = st)))", type("s = s | t = t & !st = st"));
		assertEquals("((s = s) \u2228 (t = t)) \u2227 (st = st)", type("(s = s or t = t) and st = st"));
	}

	@Test
	public void operatorsAsWordsAndAsSignsOfTheKeyboard() {
		String shown = type("\u00ac (s = st) \u2192 t = t \u2194 s = s");
		assertEquals(shown, type("not s = st implies t = t iff s = s"));
		assertEquals(shown, type("!(s=st)->t=t<->s=s"));
	}

	@Test
	public void quantifiersKeepTheirVariablesApart() {
		type("\u2200(s, t) s = st");
		NodeFormulaTree tree = node.getFormulaTree();
		assertEquals(EnumType.QUANTIFIER_OPERATOR, tree.getTypeNode());
		assertEquals(EnumSubType.FORALL, tree.getSubTypeNode());
		assertEquals(EnumType.VARIABLE_SEQUENCE, tree.getChildren().get(0).getTypeNode());
		assertEquals(2, tree.getChildren().get(0).getChildren().size());
		assertEquals(EnumSubType.EQUALTO, tree.getChildren().get(1).getSubTypeNode());
	}

	/** The nodes and variables forget the formula that is gone, or they couldn't be changed freely after it. */
	@Test
	public void theFormulaBeforeIsForgotten() {
		ResidentNode danger = model.getDomainResidentNode("DangerToSelf");
		int before = danger.getAllResidentNodePointers().size();
		String state = danger.getPossibleValueList().get(0).getName();
		type("DangerToSelf(s, t) = " + state);
		assertEquals(before + 1, danger.getAllResidentNodePointers().size());
		assertSame(danger.getPossibleValueList().get(0), node.getFormulaTree().getChildren().get(1).getNodeVariable());
		type("s = s");
		assertEquals(before, danger.getAllResidentNodePointers().size());
	}

	/** The types of a resident node's arguments know each formula that names it, and only while it is in the model (#3580). */
	@Test
	public void theTypesForgetTheFormulaToo() throws Exception {
		ResidentNode danger = model.getDomainResidentNode("DangerToSelf");
		String named = "DangerToSelf(s, t) = " + danger.getPossibleValueList().get(0).getName();
		type("s = s");
		List<Integer> before = uses();
		for (int i = 0; i < 5; i++) {
			type(named);
			type("s = s");
		}
		assertEquals("replaced", before, uses());
		type(named);
		new EditorController(model, () -> { }).deleteSelected(node);
		assertEquals("its context node deleted", before, uses());

		ContextNode other = model.getMFragByName("DangerToSelf_MFrag").getContextNodeList().get(0);
		int pointers = danger.getAllResidentNodePointers().size();
		conditions.set(other, conditions.check(named, mfrag));
		assertEquals(pointers + 1, danger.getAllResidentNodePointers().size());
		new EditorController(model, () -> { }).deleteMFrag(mfrag);
		assertEquals("its MFrag deleted", pointers, danger.getAllResidentNodePointers().size());
	}

	/** @return how many formulas, among other things, each type has in its list */
	private List<Integer> uses() {
		List<Integer> found = new ArrayList<Integer>();
		for (Type type : model.getTypeContainer().getListOfTypes()) {
			int pointers = 0;
			for (Object user : type.getIsTypeOfList()) {
				pointers += user instanceof ResidentNodePointer ? 1 : 0;
			}
			found.add(pointers);
		}
		return found;
	}

	/** Reading a text is safe: the model stays as it is until the condition is set. */
	@Test
	public void checkingChangesNothing() {
		ResidentNode danger = model.getDomainResidentNode("DangerToSelf");
		int before = danger.getAllResidentNodePointers().size();
		String shown = conditions.textOf(node);
		assertTrue(conditions.check("DangerToSelf(s, t) = " + danger.getPossibleValueList().get(0).getName(), mfrag).isCondition());
		assertEquals(before, danger.getAllResidentNodePointers().size());
		assertEquals(shown, conditions.textOf(node));
	}

	@Test
	public void theWrongPartIsNamed() {
		wrong("s = x", "x", words.get("conditionUnknown", "x"));
		wrong("s = t", "t", words.get("conditionOtherType", mfrag.getOrdinaryVariableByName("s").getValueType(),
				mfrag.getOrdinaryVariableByName("t").getValueType()));
		wrong("s", "s", words.get("conditionAlone", "s"));
		wrong("s = s s = s", "s", words.get("conditionNoOperator", "s"));
		wrong("s =", "", words.get("conditionMissing", "="));
		wrong("(s = s", "", words.get("conditionNotClosed"));
		wrong("s = s)", ")", words.get("conditionNotOpened"));
		wrong("s = s = s", "=", words.get("conditionTwoEqual"));
		wrong("= s", "=", words.get("conditionBegin", ""));
		wrong("\u2203 s = s", "s", words.get("conditionBound", "\u2203"));
		wrong("\u2203(x) s = s", "x", words.get("conditionNoVariable", "x"));
		wrong("Nothing(s) = s", "Nothing", words.get("conditionNoNode", "Nothing"));
		wrong("DangerToSelf(s, t) = Never", "Never", words.get("conditionNoState", "Never", "DangerToSelf"));
		wrong("DangerToSelf(s, t)", "DangerToSelf(s, t)", words.get("conditionNotTrueFalse", "DangerToSelf"));
		wrong("DangerToSelf(s, t, t)", "t", words.get("conditionTooMany", "DangerToSelf", 2));
		wrong("DangerToSelf(s, _) = Never", "_", words.get("conditionNoArgument", 2, "DangerToSelf",
				mfrag.getOrdinaryVariableByName("t").getValueType()));
		wrong("", "", words.get("conditionEmpty"));
	}

	/** A formula shows &hellip; where a part is missing (#3545). It isn't a name, so the problem is what is missing there. */
	@Test
	public void aMissingPartIsNamed() {
		String gap = "\u2026";
		wrong("DangerToSelf(s, " + gap + ") = Never", gap, words.get("conditionNoArgument", 2, "DangerToSelf",
				model.getDomainResidentNode("DangerToSelf").getOrdinaryVariableList().get(1).getValueType()));
		wrong("s = " + gap, gap, words.get("conditionMissing", "="));
		wrong("\u00ac (" + gap + " = s)", gap, words.get("conditionMissing", "("));
		wrong(gap + " = s", gap, words.get("conditionBegin"));
		wrong("\u2200(" + gap + ") (s = st)", gap, words.get("conditionBound", "\u2200"));
	}

	@Test
	public void anEntityCanBeCompared() {
		Entities entities = new Entities(new ModelController(model), words);
		assertNull(entities.addEntity(model.getObjectEntityContainer().getObjectEntityByName("Starship"), "Enterprise"));
		assertEquals("s = Enterprise", type("s = Enterprise"));
		assertTrue(node.getFormulaTree().getChildren().get(1).getNodeVariable() instanceof ObjectEntityInstance);
		assertFalse(conditions.check("t = Enterprise", mfrag).isCondition());
	}

	/** No text, however broken, may end in an error: it is checked at each key. */
	@Test
	public void eachBeginningOfATextIsChecked() {
		String text = "\u2200(s, t) (\u00ac (s = st) \u2227 DangerToSelf(s, t) = High <-> !(s=st))";
		for (int i = 0; i <= text.length(); i++) {
			for (int from = 0; from <= i; from += 3) {
				Conditions.Checked checked = conditions.check(text.substring(from, i), mfrag);
				assertTrue(checked.isCondition() != (checked.problem != null));
				assertTrue(checked.start <= checked.end && checked.end <= i - from);
				conditions.nodeBefore(text, i);
				Conditions.Change change = conditions.compareWith(text.substring(0, i), from, "Low");
				assertTrue(change.start <= change.end && change.end <= i);
			}
		}
	}

	@Test
	public void aNodeComesWithTheVariablesThatFit() {
		String call = conditions.callOf(model.getDomainResidentNode("DangerToSelf"), mfrag);
		List<?> all = mfrag.getOrdinaryVariableList();
		assertTrue(call + " with " + all, call.startsWith("DangerToSelf(") && call.contains("t)"));
	}

	/** @param text has | where the cursor is */
	private String withState(String text) {
		int at = text.indexOf('|');
		String all = text.replace("|", "");
		Conditions.Change change = conditions.compareWith(all, at, "Low");
		return all.substring(0, change.start) + change.text + all.substring(change.end);
	}

	/** Wherever the cursor is after the node, the state ends up on the other side of an equals sign, and only one. */
	@Test
	public void aStateIsComparedWithTheNodeBefore() {
		String right = "DangerToSelf(s, t) = Low";
		assertEquals(right, withState("DangerToSelf(s, t)|"));
		assertEquals(right, withState("DangerToSelf(s, t) =|"));
		assertEquals(right, withState("DangerToSelf(s, t) = Hi|"));
		assertEquals(right, withState("DangerToSelf(s|, t) = Hi"));
		assertEquals(right + " \u2227 s = s", withState("DangerToSelf(s, t) \u2227 s = s|"));
		assertEquals("(" + right + ")", withState("(DangerToSelf(s, t)|)"));
		assertEquals("Low = DangerToSelf(s, t)", withState("Hi = DangerToSelf(s, t)|"));
		assertEquals("Low = DangerToSelf(s, t)", withState("= DangerToSelf(s, t)|"));
		assertEquals("DangerToSelf(s, t) = Low HarmPotential(s, t)", withState("DangerToSelf(s, t) =| HarmPotential(s, t)"));
	}
}
