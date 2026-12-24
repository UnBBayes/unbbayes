package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static unbbayes.io.mebn.ConditionModel.and;
import static unbbayes.io.mebn.ConditionModel.entity;
import static unbbayes.io.mebn.ConditionModel.equal;
import static unbbayes.io.mebn.ConditionModel.exists;
import static unbbayes.io.mebn.ConditionModel.forAll;
import static unbbayes.io.mebn.ConditionModel.iff;
import static unbbayes.io.mebn.ConditionModel.implies;
import static unbbayes.io.mebn.ConditionModel.not;
import static unbbayes.io.mebn.ConditionModel.or;
import static unbbayes.io.mebn.ConditionModel.variable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.SearchResult;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * Conditions with a state, an entity, &#8704; or &#8707; are answered (#3548). The expected answers are worked out by hand from
 * these facts, with s = ST0 and st = ST1:
 *
 * <pre>
 *        IsOwnStarship   OperatorSpecies
 * ST0    true            Absurd_Reading
 * ST1    false           Klingon
 * ST2    not known       not known          (only in the tests that add it)
 * </pre>
 */
public class ConditionsAskedTest {

	private static final Boolean UNKNOWN = null;

	private ConditionModel model;
	private PowerLoomKB kb;
	private int conditions;
	/** Escort(s), another starship, in the tests that need a node whose value is an entity: ST1 for ST0 and ST1, not known for ST2. */
	private ResidentNode escort;

	@Before
	public void facts() throws Exception {
		model = new ConditionModel();
		fact(model.own, "ST0", "true");
		fact(model.own, "ST1", "false");
		fact(model.species, "ST0", "Absurd_Reading");
		fact(model.species, "ST1", "Klingon");
		kb = PowerLoomKB.getNewInstanceKB();
		kb.setMaximumQueryAttemptCount(1);
	}

	private void fact(ResidentNode node, String ship, String state) {
		ObjectEntityInstance instance = model.mebn.getObjectEntityContainer().getEntityInstanceByName(ship);
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { instance }, model.state(node, state),
				model.mebn));
	}

	private void addST2() throws Exception {
		new ModelController(model.mebn).createEntityInstance(model.ship, "ST2");
	}

	private void addEscort() throws Exception {
		ModelController edits = new ModelController(model.mebn);
		escort = new ResidentNode("Escort", model.mFrag);
		model.mFrag.addResidentNode(escort);
		escort.addArgument(model.s, true);
		edits.addPossibleValue(escort, model.ship);
		escort.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
		ObjectEntityInstance st1 = model.mebn.getObjectEntityContainer().getEntityInstanceByName("ST1");
		for (ObjectEntityInstance one : Arrays.asList(model.st0, st1)) {
			escort.addRandomVariableFinding(new RandomVariableFinding(escort, new ObjectEntityInstance[] { one }, st1, model.mebn));
		}
	}

	private void fill() {
		new MEBNQueryService().fillKnowledgeBase(model.mebn, kb);
	}

	private static OVInstance is(OrdinaryVariable variable, String entity) {
		return OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(entity, variable.getValueType()));
	}

	private void assertAnswer(Boolean expected, NodeFormulaTree formula) {
		ContextNode context = model.condition("C" + ++conditions, formula);
		assertEquals(formula.getFormulaViewText(), expected,
				kb.evaluateContextNodeFormula(context, Arrays.asList(is(model.s, "ST0"), is(model.st, "ST1"))));
	}

	/** The entities that PowerLoom finds for the one variable of the formula that has none. */
	private Set<String> found(NodeFormulaTree formula, OVInstance... known) {
		ContextNode context = model.condition("C" + ++conditions, formula);
		SearchResult result = kb.evaluateSearchContextNodeFormula(context, Arrays.asList(known));
		Set<String> found = new TreeSet<String>();
		if (result != null) {
			assertEquals(1, result.getOrdinaryVariableSequence().length);
			for (String[] line : result.getValuesResultList()) {
				found.add(line[0].toUpperCase());
			}
		}
		return found;
	}

	private static Set<String> ships(String... names) {
		return new TreeSet<String>(Arrays.asList(names));
	}

	private NodeFormulaTree own(OrdinaryVariable variable) throws Exception {
		return model.is(model.own, variable);
	}

	private NodeFormulaTree species(OrdinaryVariable variable, String state) throws Exception {
		return equal(model.is(model.species, variable), entity(model.state(model.species, state)));
	}

	private NodeFormulaTree ownIs(OrdinaryVariable variable, String state) throws Exception {
		return equal(own(variable), entity(model.state(model.own, state)));
	}

	@Test
	public void aState() throws Exception {
		fill();
		assertAnswer(true, species(model.st, "Klingon"));
		assertAnswer(false, species(model.st, "Absurd_Reading"));
		assertAnswer(false, species(model.s, "Klingon"));
		assertAnswer(true, equal(entity(model.state(model.species, "Klingon")), model.is(model.species, model.st)));
		assertAnswer(true, not(species(model.st, "Absurd_Reading")));
	}

	@Test
	public void trueAndFalse() throws Exception {
		fill();
		assertAnswer(true, ownIs(model.s, "true"));
		assertAnswer(false, ownIs(model.s, "false"));
		assertAnswer(false, ownIs(model.st, "true"));
		assertAnswer(true, ownIs(model.st, "false"));
		assertAnswer(true, equal(entity(model.state(model.own, "false")), own(model.st)));
		assertAnswer(false, ownIs(model.s, "absurd"));
		assertAnswer(false, ownIs(model.st, "absurd"));
		assertAnswer(false, equal(own(model.s), own(model.st)));
		assertAnswer(true, equal(own(model.s), own(model.s)));
	}

	@Test
	public void anEntity() throws Exception {
		fill();
		assertAnswer(true, equal(variable(model.s), entity(model.st0)));
		assertAnswer(false, equal(variable(model.st), entity(model.st0)));
		assertAnswer(true, equal(entity(model.st0), variable(model.s)));
	}

	/** The other operators, whose words changed place in the code. */
	@Test
	public void theOtherOperators() throws Exception {
		fill();
		assertAnswer(true, own(model.s));
		assertAnswer(false, own(model.st));
		assertAnswer(false, equal(variable(model.s), variable(model.st)));
		assertAnswer(false, and(own(model.s), own(model.st)));
		assertAnswer(true, or(own(model.s), own(model.st)));
		assertAnswer(false, implies(own(model.s), own(model.st)));
		assertAnswer(true, implies(own(model.st), own(model.s)));
		assertAnswer(false, iff(own(model.s), own(model.st)));
		assertAnswer(true, iff(own(model.s), not(own(model.st))));
	}

	@Test
	public void quantifiers() throws Exception {
		fill();
		assertAnswer(true, exists(own(model.st), model.st));
		assertAnswer(false, forAll(own(model.st), model.st));
		assertAnswer(true, forAll(iff(own(model.st), species(model.st, "Absurd_Reading")), model.st));
		assertAnswer(false, exists(and(own(model.st), species(model.st, "Klingon")), model.st));
		assertAnswer(false, not(exists(own(model.st), model.st)));
		assertAnswer(true, not(forAll(own(model.st), model.st)));
		// two variables: ST0 is the own ship and ST1 isn't, so not every ship is like every other
		assertAnswer(false, forAll(iff(own(model.s), own(model.st)), model.s, model.st));
		assertAnswer(true, exists(and(own(model.s), not(own(model.st))), model.s, model.st));
		// each ship has one that is different; no ship is different from all, itself among them
		NodeFormulaTree different = not(iff(own(model.s), own(model.st)));
		assertAnswer(true, forAll(exists(different, model.st), model.s));
		assertAnswer(false, exists(forAll(different, model.st), model.s));
	}

	/** With s = ST0 outside, the s inside is every ship, and the s after the quantifier is ST0 again. */
	@Test
	public void theSameNameInsideAndOutside() throws Exception {
		fill();
		assertAnswer(true, and(own(model.s), exists(not(own(model.s)), model.s)));
		assertAnswer(true, and(exists(not(own(model.s)), model.s), own(model.s)));
		assertAnswer(false, and(forAll(own(model.s), model.s), own(model.s)));
		assertAnswer(true, exists(and(not(own(model.s)), exists(own(model.s), model.s)), model.s));
	}

	/** What isn't known about ST2 counts only where it could change the answer. */
	@Test
	public void factsThatAreNotKnown() throws Exception {
		addST2();
		fill();
		assertAnswer(true, exists(own(model.st), model.st));
		assertAnswer(false, forAll(own(model.st), model.st));
		assertAnswer(UNKNOWN, exists(and(own(model.st), species(model.st, "Klingon")), model.st));
		assertAnswer(UNKNOWN, forAll(or(own(model.st), species(model.st, "Klingon")), model.st));
		assertAnswer(false, exists(and(equal(variable(model.st), variable(model.s)), not(own(model.st))), model.st));
	}

	@Test
	public void aTypeWithoutEntities() throws Exception {
		ObjectEntity planet = model.mebn.getObjectEntityContainer().createObjectEntity("Planet");
		OrdinaryVariable p = new OrdinaryVariable("p", planet.getType(), model.mFrag);
		model.mFrag.addOrdinaryVariable(p);
		fill();
		assertAnswer(true, forAll(own(model.st), p));
		assertAnswer(false, exists(own(model.s), p));
		// the search still knows what s is
		assertEquals(ships("ST0", "ST1"), found(forAll(own(model.s), p)));
		assertEquals(ships(), found(exists(own(model.s), p)));
	}

	/** A Warship is a Starship too, so a variable for a Starship goes over it as well, and one for a Warship over nothing else. */
	@Test
	public void aTypeBelowAnother() throws Exception {
		ObjectEntity warship = model.mebn.getObjectEntityContainer().createObjectEntity("Warship", model.ship);
		new ModelController(model.mebn).createEntityInstance(warship, "WS0");
		OrdinaryVariable w = new OrdinaryVariable("w", warship.getType(), model.mFrag);
		model.mFrag.addOrdinaryVariable(w);
		fact(model.own, "WS0", "true");
		fact(model.species, "WS0", "Klingon");
		fill();
		// WS0 is the only own ship with Klingons, so these two would have the other answer without it
		assertAnswer(true, exists(and(own(model.st), species(model.st, "Klingon")), model.st));
		assertAnswer(false, forAll(implies(own(model.st), species(model.st, "Absurd_Reading")), model.st));
		assertAnswer(true, forAll(own(w), w));
		assertAnswer(false, exists(species(w, "Absurd_Reading"), w));

		assertEquals("facts", ships("ST0", "WS0"), found(own(model.s)));
		assertEquals("a state", ships("ST1", "WS0"), found(species(model.s, "Klingon")));
		assertEquals("more than facts", ships("ST0", "ST1", "WS0"), found(or(own(model.s), not(own(model.s)))));
		assertEquals("facts", ships("WS0"), found(own(w)));
		assertEquals("a state", ships("WS0"), found(species(w, "Klingon")));
		assertEquals("more than facts", ships(), found(not(own(w))));
	}

	@Test
	public void searches() throws Exception {
		addST2();
		fill();
		assertEquals(ships("ST0"), found(equal(variable(model.s), entity(model.st0))));
		assertEquals(ships("ST1"), found(species(model.s, "Klingon")));
		assertEquals(ships("ST0"), found(ownIs(model.s, "true")));
		assertEquals(ships("ST1"), found(ownIs(model.s, "false")));
		// st is bound, so only s is searched for: the ships that aren't the own one, while there is one
		assertEquals(ships("ST1"), found(and(not(own(model.s)), exists(own(model.st), model.st))));
		assertEquals(ships("ST1"), found(not(own(model.s)), is(model.st, "ST0")));
	}

	/** An entity whose name PowerLoom writes between bars (#342). */
	@Test
	public void anEntityWithASpecialName() throws Exception {
		new ModelController(model.mebn).createEntityInstance(model.ship, "USS a/b (old)");
		fact(model.own, "USS a/b (old)", "true");
		fact(model.species, "USS a/b (old)", "Klingon");
		fill();
		assertAnswer(true, exists(and(own(model.st), species(model.st, "Klingon")), model.st));
	}

	@Test
	public void boundVariablesAreNotFree() throws Exception {
		assertEquals(Collections.emptySet(), exists(own(model.st), model.st).getVariableList());
		assertEquals(set(model.s), forAll(iff(own(model.s), own(model.st)), model.st).getVariableList());
		assertEquals(set(model.s), and(own(model.s), exists(own(model.s), model.s)).getVariableList());
		assertEquals(set(model.s, model.st), and(own(model.s), own(model.st)).getVariableList());

		ContextNode context = model.condition("C", exists(own(model.st), model.st));
		assertEquals(Collections.emptyList(), context.getOVFaultForOVInstanceSet(new ArrayList<OVInstance>()));
	}

	/** The classic formula editor makes an operand of a bound variable by pointing at the part that binds it. */
	@Test
	public void aBoundVariableOfTheClassicEditor() throws Exception {
		fill();
		NodeFormulaTree formula = exists(null, model.st);
		formula.getChildren().remove(1);
		NodeFormulaTree binding = formula.getChildren().get(0).getChildren().get(0);
		formula.addChild(equal(new NodeFormulaTree("st", EnumType.OPERAND, EnumSubType.OVARIABLE, binding), entity(model.st0)));
		assertEquals(Collections.emptySet(), formula.getVariableList());
		assertAnswer(true, formula);
	}

	private static Set<OrdinaryVariable> set(OrdinaryVariable... variables) {
		return new HashSet<OrdinaryVariable>(Arrays.asList(variables));
	}

	/** The order of the parts doesn't count: PowerLoom by itself says "unknown" for the first one. */
	@Test
	public void unknownAndFalseIsFalse() throws Exception {
		addST2();
		fill();
		ContextNode context = model.condition("C", and(own(model.s), own(model.st)));
		assertEquals(false, kb.evaluateContextNodeFormula(context, Arrays.asList(is(model.s, "ST2"), is(model.st, "ST1"))));
		assertEquals(false, kb.evaluateContextNodeFormula(context, Arrays.asList(is(model.s, "ST1"), is(model.st, "ST2"))));
		assertEquals(UNKNOWN, kb.evaluateContextNodeFormula(context, Arrays.asList(is(model.s, "ST2"), is(model.st, "ST0"))));
	}

	/** 300 random conditions, always the same ones, against {@link #value}. PowerLoom by itself fails on five of them and answers one wrong. */
	@Test
	public void randomConditions() throws Exception {
		addST2();
		fill();
		Random random = new Random(3548);
		int[] answers = new int[3];
		for (int i = 0; i < 300; i++) {
			NodeFormulaTree formula = random(random, 3);
			int value = value(formula, 0, 1);
			answers[value + 1]++;
			assertAnswer(value == 0 ? UNKNOWN : Boolean.valueOf(value > 0), formula);
		}
		assertTrue(Arrays.toString(answers), answers[0] > 50 && answers[1] > 5 && answers[2] > 50);
	}

	/**
	 * 500 random searches for one ship or two, against {@link #value}. As one question, PowerLoom finds other ships for some of them
	 * (#3595).
	 */
	@Test
	public void randomSearches() throws Exception {
		addST2();
		addEscort();
		fill();
		Random random = new Random(3595);
		int some = 0;
		for (int i = 0; i < 500;) {
			NodeFormulaTree formula = random(random, 3);
			List<OrdinaryVariable> searched = new ArrayList<OrdinaryVariable>(formula.getVariableList());
			if (searched.isEmpty()) {
				continue;
			}
			i++;
			Set<String> expected = new TreeSet<String>();
			for (int s = 0; s < 3; s++) {
				for (int st = 0; st < 3; st++) {
					if (value(formula, s, st) > 0) {
						expected.add((searched.contains(model.s) ? "s=ST" + s : "") + (searched.contains(model.st) ? " st=ST" + st : ""));
					}
				}
			}
			SearchResult result = kb.evaluateSearchContextNodeFormula(model.condition("C" + ++conditions, formula),
					new ArrayList<OVInstance>());
			Set<String> found = new TreeSet<String>();
			for (String[] line : result == null ? new ArrayList<String[]>() : result.getValuesResultList()) {
				String s = "";
				String st = "";
				for (int at = 0; at < line.length; at++) {
					if (result.getOrdinaryVariableSequence()[at] == model.s) {
						s = "s=" + line[at].toUpperCase();
					} else {
						st = " st=" + line[at].toUpperCase();
					}
				}
				found.add(s + st);
			}
			assertEquals(formula.getFormulaViewText(), expected, found);
			some += found.isEmpty() ? 0 : 1;
		}
		assertTrue(some + " find something", some > 100);
	}

	/** With one of two ships given: facts, and what PowerLoom refuses as one question. */
	@Test
	public void searchesWithAGivenShip() throws Exception {
		fill();
		assertEquals(ships("ST0"), found(equal(own(model.s), own(model.st)), is(model.st, "ST0")));
		assertEquals(ships("ST1"), found(equal(not(own(model.s)), own(model.st)), is(model.st, "ST0")));
		assertEquals(ships("ST0"), found(own(model.s)));
		assertEquals(ships("ST1"), found(equal(variable(model.s), variable(model.st)), is(model.st, "ST1")));
	}

	/** As one question, PowerLoom finds nothing for the first two and only ST0 ST0, ST1 ST1 and ST2 ST2 for the third one (#3595). */
	@Test
	public void aNodeWithAnEntityAsItsValue() throws Exception {
		addST2();
		addEscort();
		fill();
		// ST1 escorts ST0 and itself; nobody knows who escorts ST2
		assertPairs("ST0 ST0, ST0 ST2, ST1 ST0, ST1 ST2", not(equal(model.is(escort, model.s), variable(model.st))));
		assertPairs("ST0 ST0, ST0 ST2", and(own(model.s), not(equal(variable(model.st), model.is(escort, model.s)))));
		assertPairs("ST0 ST0, ST0 ST2, ST1 ST0, ST1 ST1, ST1 ST2, ST2 ST2",
				implies(equal(variable(model.st), model.is(escort, model.s)), equal(variable(model.s), variable(model.st))));
		assertPairs("ST0 ST1, ST1 ST1", equal(variable(model.st), model.is(escort, model.s)));
		assertPairs("ST0 ST1", and(equal(model.is(escort, model.s), variable(model.st)), not(equal(variable(model.s), variable(model.st)))));
	}

	/** @param expected the pairs of an s and an st that the search has to find */
	private void assertPairs(String expected, NodeFormulaTree formula) {
		SearchResult result = kb.evaluateSearchContextNodeFormula(model.condition("C" + ++conditions, formula),
				new ArrayList<OVInstance>());
		assertNotNull(formula.getFormulaViewText(), result);
		int s = result.getOrdinaryVariableSequence()[0] == model.s ? 0 : 1;
		Set<String> found = new TreeSet<String>();
		for (String[] line : result.getValuesResultList()) {
			found.add((line[s] + " " + line[1 - s]).toUpperCase());
		}
		assertEquals(formula.getFormulaViewText(), expected, String.join(", ", found));
	}

	/** With "s = s" among the facts, PowerLoom finds every st here, and not only the one that is s. */
	@Test
	public void aVariableComparedWithItself() throws Exception {
		fill();
		ContextNode context = model.condition("C", and(own(model.s), and(equal(variable(model.s), variable(model.s)),
				equal(variable(model.s), variable(model.st)))));
		List<String[]> found = kb.evaluateSearchContextNodeFormula(context, new ArrayList<OVInstance>()).getValuesResultList();
		assertEquals(1, found.size());
		assertEquals("[st0, st0]", Arrays.toString(found.get(0)));
	}

	/** As one question, this one stops with an error inside PowerLoom. */
	@Test
	public void notOverAVariableComparedWithItself() throws Exception {
		fill();
		assertPairs("ST0 ST1, ST1 ST0", not(and(equal(variable(model.s), variable(model.st)), equal(variable(model.s), variable(model.s)))));
	}

	private NodeFormulaTree random(Random random, int depth) throws Exception {
		OrdinaryVariable variable = random.nextBoolean() ? model.s : model.st;
		if (depth == 0 && escort != null && random.nextBoolean()) {
			return equal(variable(variable), model.is(escort, random.nextBoolean() ? model.s : model.st));
		}
		switch (depth == 0 ? random.nextInt(4) : 4 + random.nextInt(8)) {
		case 0:
			return own(variable);
		case 1:
			return ownIs(variable, random.nextBoolean() ? "true" : "false");
		case 2:
			return species(variable, random.nextBoolean() ? "Klingon" : "Absurd_Reading");
		case 3:
			return equal(variable(variable), random.nextBoolean() ? entity(model.st0) : variable(model.st));
		case 4:
			return not(random(random, depth - 1));
		case 5:
			return and(random(random, depth - 1), random(random, depth - 1));
		case 6:
			return or(random(random, depth - 1), random(random, depth - 1));
		case 7:
			return implies(random(random, depth - 1), random(random, depth - 1));
		case 8:
			return iff(random(random, depth - 1), random(random, depth - 1));
		case 9:
			return exists(random(random, depth - 1), variable);
		case 10:
			return forAll(random(random, depth - 1), variable);
		default:
			return exists(random(random, depth - 1), model.s, model.st);
		}
	}

	/**
	 * The value of a condition worked out from the facts above, without PowerLoom: 1 for true, -1 for false, 0 for not known.
	 * Then "and" is the smallest value, "or" the largest and "not" the opposite one.
	 *
	 * @param s the number of the ship that s stands for
	 * @param st the number of the ship that st stands for
	 */
	private int value(NodeFormulaTree formula, int s, int st) {
		List<NodeFormulaTree> parts = formula.getChildren();
		switch (formula.getSubTypeNode()) {
		case NODE:
			return new int[] { 1, -1, 0 }[ship(formula, s, st)];
		case NOT:
			return -value(parts.get(0), s, st);
		case AND:
			return Math.min(value(parts.get(0), s, st), value(parts.get(1), s, st));
		case OR:
			return Math.max(value(parts.get(0), s, st), value(parts.get(1), s, st));
		case IMPLIES:
			return Math.max(-value(parts.get(0), s, st), value(parts.get(1), s, st));
		case IFF:
			return value(parts.get(0), s, st) * value(parts.get(1), s, st);
		case EQUALTO:
			NodeFormulaTree right = parts.get(1);
			if (right.getSubTypeNode() == EnumSubType.NODE) { // the escort is ST1, or not known for ST2
				return ship(right, s, st) == 2 ? 0 : ship(parts.get(0), s, st) == 1 ? 1 : -1;
			}
			if (parts.get(0).getSubTypeNode() == EnumSubType.OVARIABLE) {
				int other = right.getSubTypeNode() == EnumSubType.OVARIABLE ? ship(right, s, st) : 0; // else it is ST0
				return ship(parts.get(0), s, st) == other ? 1 : -1;
			}
			int ship = ship(parts.get(0), s, st);
			boolean first = ship == 0; // ST0 is the own ship, and the one with an absurd reading
			String state = right.getEntity().getName();
			return ship == 2 ? 0 : first == (state.equals("true") || state.equals("Absurd_Reading")) ? 1 : -1;
		default: // a quantifier
			boolean all = formula.getSubTypeNode() == EnumSubType.FORALL;
			int result = all ? 1 : -1;
			boolean overS = false;
			boolean overSt = false;
			for (NodeFormulaTree bound : parts.get(0).getChildren()) {
				overS |= bound.getVariable() == model.s;
				overSt |= bound.getVariable() == model.st;
			}
			for (int i = overS ? 0 : s; i <= (overS ? 2 : s); i++) {
				for (int j = overSt ? 0 : st; j <= (overSt ? 2 : st); j++) {
					int one = value(parts.get(1), i, j);
					result = all ? Math.min(result, one) : Math.max(result, one);
				}
			}
			return result;
		}
	}

	private int ship(NodeFormulaTree part, int s, int st) {
		OrdinaryVariable variable = part.getVariable() != null ? part.getVariable()
				: ((ResidentNodePointer) part.getNodeVariable()).getOrdinaryVariableList().get(0);
		return variable == model.s ? s : st;
	}

	/**
	 * SensorReport(ST0) with the default algorithm. Its parent IsOwnStarship(ST0) is true, so <i>Nothing</i> has 0.9 when the
	 * condition is fulfilled. When it isn't, the node gets its default distribution, which is the one without parents: 0.2.
	 */
	private double probability(NodeFormulaTree formula) throws Exception {
		ContextNode context = model.condition("Asked", formula);
		MEBNQueryService service = new MEBNQueryService();
		SSBN ssbn = service.executeQuery(model.mebn, kb, new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()),
				Arrays.asList(service.createQuery(model.mebn, "SensorReport", "ST0")));
		model.mFrag.removeContextNode(context);
		for (Node node : ssbn.getNetwork().getNodes()) {
			for (int i = 0; node.getName().startsWith("SensorReport") && i < node.getStatesSize(); i++) {
				if ("Nothing".equals(node.getStateAt(i))) {
					return ((ProbabilisticNode) node).getMarginalAt(i);
				}
			}
		}
		throw new AssertionError("no answer");
	}

	/** The conditions of the issue's table, each once fulfilled and once not. */
	@Test
	public void theDefaultAlgorithm() throws Exception {
		model.mFrag.addEdge(new Edge(model.own, model.report));
		model.report.setTableFunction("if any s have ( IsOwnStarship = true ) [ Nothing = 0.9, Absurd_Reading = 0.1 ] "
				+ "else [ Nothing = 0.2, Absurd_Reading = 0.8 ]");
		NodeFormulaTree[] fulfilled = { species(model.s, "Absurd_Reading"), equal(variable(model.s), entity(model.st0)),
				ownIs(model.s, "true"), exists(own(model.st), model.st), forAll(or(own(model.st), not(own(model.st))), model.st),
				and(own(model.s), exists(not(own(model.s)), model.s)) };
		NodeFormulaTree[] broken = { species(model.s, "Klingon"), not(equal(variable(model.s), entity(model.st0))),
				ownIs(model.s, "false"), not(exists(own(model.st), model.st)), forAll(own(model.st), model.st),
				and(own(model.s), forAll(own(model.s), model.s)) };
		for (NodeFormulaTree formula : fulfilled) {
			assertEquals(formula.getFormulaViewText(), 0.9, probability(formula), 1e-4);
		}
		for (NodeFormulaTree formula : broken) {
			assertEquals(formula.getFormulaViewText(), 0.2, probability(formula), 1e-4);
		}
	}
}
