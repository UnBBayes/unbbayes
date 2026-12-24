package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.NodeTable;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * The tables of LPD 2 scripts (#2594). The model is one MFrag with the variables s, st and st2 (ships) and p (a place), and the nodes that
 * {@link #model} makes; each test says which parents are in the network. What a table must be is worked out in Java, column by column.
 */
public class Lpd2CompilerTest {

	private static final double[] LOW = { 1, 0, 0 };
	private static final double[] MEDIUM = { 0, 1, 0 };
	private static final double[] HIGH = { 0, 0, 1 };

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Locale locale;
	private MultiEntityBayesianNetwork mebn;
	private MFrag mfrag;
	private final Map<String, OrdinaryVariable> variables = new LinkedHashMap<String, OrdinaryVariable>();
	private List<String> warnings;

	@Before
	public void model() throws Exception {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		mebn = new MultiEntityBayesianNetwork("Ships");
		mfrag = new MFrag("Danger_MFrag", mebn);
		mebn.addDomainMFrag(mfrag);
		ObjectEntity ship = type("Ship", "ST0", "ST1", "ST2", "ST3");
		ObjectEntity place = type("Place", "L2", "L3");
		for (String name : new String[] { "s", "st", "st2", "p" }) {
			OrdinaryVariable variable = new OrdinaryVariable(name, (name.equals("p") ? place : ship).getType(), mfrag);
			mfrag.addOrdinaryVariable(variable);
			variables.put(name, variable);
		}
		List<ResidentNode> parents = new ArrayList<ResidentNode>();
		parents.add(node("Alert", null, "s"));
		parents.add(node("Location", place, "s"));
		parents.add(node("A", null, "st"));
		parents.add(node("B", null, "st"));
		parents.add(node("At", place, "st"));
		parents.add(node("Near", null, "st", "st2"));
		parents.add(node("Watched", null, "p"));
		ResidentNode danger = node("Danger", null, "s");
		danger.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		danger.removeAllPossibleValues();
		for (String state : new String[] { "Low", "Medium", "High" }) {
			danger.addPossibleValueLink(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state));
		}
		ResidentNode next = node("Next", place, "s");
		for (ResidentNode parent : parents) {
			mfrag.addEdge(new Edge(parent, danger));
			mfrag.addEdge(new Edge(parent, next));
		}
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	private ObjectEntity type(String name, String... entities) throws Exception {
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity(name);
		for (String entity : entities) {
			add(name, entity);
		}
		return type;
	}

	private void add(String type, String entity) throws Exception {
		mebn.getObjectEntityContainer().addEntityInstance(mebn.getObjectEntityContainer().getObjectEntityByName(type).addInstance(entity));
	}

	/** @param place its type; null for a Boolean node without "absurd" */
	private ResidentNode node(String name, ObjectEntity place, String... arguments) throws Exception {
		ResidentNode node = new ResidentNode(name, mfrag);
		mfrag.addResidentNode(node);
		for (String argument : arguments) {
			node.addArgument(variables.get(argument), true);
		}
		if (place != null) {
			node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
			node.addPossibleValueLink(place);
		} else {
			node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		}
		return node;
	}

	// ---- helpers

	private SSBNNode ground(ProbabilisticNetwork net, String text) {
		ResidentNode resident = mebn.getDomainResidentNode(text.substring(0, text.indexOf('(')));
		SSBNNode node = SSBNNode.getInstance(net, resident);
		String[] entities = text.substring(text.indexOf('(') + 1, text.length() - 1).split(", *");
		List<OVInstance> arguments = new ArrayList<OVInstance>();
		for (int i = 0; i < entities.length; i++) {
			OrdinaryVariable variable = resident.getOrdinaryVariableList().get(i);
			OVInstance argument = OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(entities[i], variable.getValueType()));
			arguments.add(argument);
			node.addArgument(argument);
		}
		node.addArgumentsForMFrag(mfrag, arguments);
		node.getProbNode().setName(text.replace(", ", ","));
		return node;
	}

	private SSBNNode child(String name, String script, String... parents) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		SSBNNode child = ground(net, name + "(ST0)");
		child.getResident().setTableFunction(script);
		for (String parent : parents) {
			child.addParent(ground(net, parent), false);
		}
		return child;
	}

	private double[] fill(SSBNNode child) throws Exception {
		PotentialTable table = Compiler.getInstance(child.getResident(), child).generateCPT(child);
		warnings = LpdTableWarning.texts(child.getTableWarnings());
		double[] cells = new double[table.tableSize()];
		INode node = child.getProbNode();
		List<String> order = Arrays.asList("Low", "Medium", "High"); // the model sorts the states by name; the tests don't
		for (int i = 0; i < cells.length; i++) {
			int state = i % node.getStatesSize();
			int place = order.contains(node.getStateAt(state)) ? order.indexOf(node.getStateAt(state)) : state;
			cells[i - state + place] = table.getValue(i);
		}
		return cells;
	}

	private double[] table(String body, String... parents) throws Exception {
		return fill(child("Danger", "lpd2\n" + body, parents));
	}

	/** Checks each column of a table of Danger(ST0) against a function of the parents' states. */
	private void check(String body, Function<Map<String, String>, double[]> expected, String... parents) throws Exception {
		SSBNNode child = child("Danger", "lpd2\n" + body, parents);
		double[] cells = fill(child);
		PotentialTable table = child.getProbNode().getProbabilityFunction();
		assertEquals(parents.length + 1, table.getVariablesSize());
		for (int column = 0; column < cells.length / 3; column++) {
			Map<String, String> states = new LinkedHashMap<String, String>();
			int rest = column;
			for (int i = 1; i <= parents.length; i++) {
				INode parent = table.getVariableAt(i);
				states.put(parent.getName(), parent.getStateAt(rest % parent.getStatesSize()));
				rest /= parent.getStatesSize();
			}
			assertArrayEquals(body + "\n" + states, expected.apply(states), Arrays.copyOfRange(cells, 3 * column, 3 * column + 3), 1e-6);
		}
	}

	/** Checks when a condition holds. */
	private void holds(String condition, Predicate<Map<String, String>> expected, String... parents) throws Exception {
		check("case { " + condition + " -> Low; else -> High }", states -> expected.test(states) ? LOW : HIGH, parents);
	}

	private void never(String condition, String... parents) throws Exception {
		holds(condition, states -> false, parents);
	}

	private static boolean yes(Map<String, String> states, String... parents) {
		for (String parent : parents) {
			if (!states.get(parent).equals("true")) {
				return false;
			}
		}
		return true;
	}

	private static int count(Map<String, String> states, String... parents) {
		int count = 0;
		for (String parent : parents) {
			count += yes(states, parent) ? 1 : 0;
		}
		return count;
	}

	private String stops(String body, String... parents) throws Exception {
		try {
			table(body, parents);
		} catch (MEBNException e) {
			return e.getMessage();
		}
		fail("it gives a table: " + body);
		return null;
	}

	private void warned(String... expected) {
		assertEquals(Arrays.asList(expected), warnings);
	}

	private static final String[] TWO = { "A(ST1)", "A(ST2)", "B(ST1)", "B(ST2)" };

	// ---- distributions

	@Test
	public void rows() throws Exception {
		assertArrayEquals(new double[] { .2, .5, .3 }, table("{ Low: .2, High: .3, Medium: .5 }"), 1e-7);
		assertArrayEquals("a state left out has 0", new double[] { .2, 0, .8 }, table("{ Low: .2, High: .8 }"), 1e-7);
		assertArrayEquals("rest in equal shares", new double[] { .3, .4, .3 }, table("{ Medium: .4, rest }"), 1e-7);
		assertArrayEquals(new double[] { .25, .75, 0 }, table("normalize { Low: 1, Medium: 3 }"), 1e-7);
		assertArrayEquals(new double[] { .25, .75, 0 }, table("let a = 1 / 4; let b = 1 - a; { Low: a, Medium: b, High: 0 }"), 1e-7);
		assertArrayEquals(MEDIUM, table("Medium"), 0);
		assertArrayEquals("no parents, so no any", HIGH, table("case { any { st : A(st) } -> Low; else -> High }"), 0);
		assertArrayEquals(new double[] { 1f / 3, 1f / 3, 1f / 3 }, table("{ rest }"), 1e-7);
	}

	@Test
	public void functions() throws Exception {
		assertArrayEquals(new double[] { .5, .5, 0 }, table("{ Low: logistic(0), Medium: probit(0) }"), 1e-7);
		assertArrayEquals(new double[] { .3, .7, 0 }, table("{ Low: min(.3, .5, .4), Medium: max(.7, .1) }"), 1e-7);
		assertArrayEquals(new double[] { .25, .75, 0 }, table("{ Low: sqrt(1 / 16), Medium: abs(-3 / 4) }"), 1e-7);
		assertArrayEquals(new double[] { .5, .5, 0 }, table("{ Low: exp(log(.5)), Medium: -(-.5) }"), 1e-7);
		assertEquals(.8413447, table("{ Low: probit(1), rest }")[0], 1e-6);
	}

	/** The first arm that holds decides, also in a case inside an arm, and a let is known in the arms after it. */
	@Test
	public void cases() throws Exception {
		check("let n = count { st : A(st) }; case { n = 2 -> let half = n / 4; case { Alert(s) -> { Low: half, rest }; else -> Low };"
				+ " n >= 1 -> Medium; else -> High }",
				states -> count(states, "A(ST1)", "A(ST2)") == 2 ? yes(states, "Alert(ST0)") ? new double[] { .5, .25, .25 } : LOW
						: count(states, "A(ST1)", "A(ST2)") == 1 ? MEDIUM : HIGH,
				"A(ST1)", "Alert(ST0)", "A(ST2)");
	}

	@Test
	public void aNumberThatDependsOnTheParentsIsCheckedInEachColumn() throws Exception {
		check("{ Low: .3 * count { st : A(st) }, rest }", states -> {
			double low = .3 * count(states, "A(ST1)", "A(ST2)");
			return new double[] { low, (1 - low) / 2, (1 - low) / 2 };
		}, "A(ST1)", "A(ST2)");
		assertEquals("Table of 'Danger(ST0)', line 2, column 8: 1.2 is not a probability. It must be from 0 to 1.",
				stops("{ Low: .6 * count { st : A(st) }, rest }", "A(ST1)", "A(ST2)"));
		assertTrue(stops("{ Low: count { st : A(st) } / 2, Medium: .5 }", "A(ST1)").contains("the numbers add up to 0.5, not to 1"));
		assertTrue(stops("{ Low: .8, Medium: .2 + .5 * count { st : A(st) } }", "A(ST1)").contains("the numbers add up to 1.5, not to 1"));
		assertTrue(stops("normalize { Low: count { st : A(st) } }", "A(ST1)").contains("every number of this row is 0"));
		assertTrue(stops("normalize { Low: 1 - 2 * count { st : A(st) }, High: 3 }", "A(ST1)").contains("-1 is negative"));
		assertTrue(stops("{ Low: 1 / count { st : A(st) }, rest }", "A(ST1)").contains("'1 / count { st : A(st) }' can't be calculated with the values it has here"));
	}

	// ---- sets

	@Test
	public void anyAllAndCount() throws Exception {
		holds("any { st : A(st) and B(st) }", x -> yes(x, "A(ST1)", "B(ST1)") || yes(x, "A(ST2)", "B(ST2)"), TWO);
		holds("all { st : A(st) or not B(st) }", x -> (yes(x, "A(ST1)") || !yes(x, "B(ST1)")) && (yes(x, "A(ST2)") || !yes(x, "B(ST2)")), TWO);
		holds("all { st where A(st) : B(st) }", x -> (!yes(x, "A(ST1)") || yes(x, "B(ST1)")) && (!yes(x, "A(ST2)") || yes(x, "B(ST2)")), TWO);
		holds("any { st where A(st) : not B(st) }", x -> yes(x, "A(ST1)") && !yes(x, "B(ST1)") || yes(x, "A(ST2)") && !yes(x, "B(ST2)"), TWO);
		String[] a = { "A(ST1)", "A(ST2)", "A(ST3)" };
		for (String op : new String[] { "<", "<=", ">", ">=", "=", "!=" }) {
			holds("count { st : A(st) } " + op + " 2", x -> {
				int n = count(x, a);
				return op.equals("<") ? n < 2 : op.equals("<=") ? n <= 2 : op.equals(">") ? n > 2 : op.equals(">=") ? n >= 2 : (n == 2) == op.equals("=");
			}, a);
		}
		holds("count { st : A(st) } >= count { st : B(st) }", x -> count(x, "A(ST1)", "A(ST2)") >= count(x, "B(ST1)", "B(ST2)"), TWO);
		holds("count { st where A(st) : B(st) } = 1", x -> yes(x, "A(ST1)", "B(ST1)") != yes(x, "A(ST2)", "B(ST2)"), TWO);
	}

	/** The issue's test, and the law that "all" and "any" follow, on conditions with one, two and missing parents. */
	@Test
	public void equalScripts() throws Exception {
		for (String condition : new String[] { "A(st)", "not A(st)", "A(st) and B(st)", "A(st) or not B(st)", "At(st) = L2", "At(st) != L2 or B(st)" }) {
			for (String[] parents : new String[][] { TWO, { "A(ST1)", "A(ST2)", "B(ST2)", "At(ST2)" }, { "At(ST1)", "At(ST3)", "A(ST2)" }, { "Alert(ST0)" } }) {
				String arms = " -> { Low: .2, rest }; else -> High }";
				assertArrayEquals(condition, table("case { any { st : " + condition + " }" + arms, parents),
						table("case { count { st : " + condition + " } >= 1" + arms, parents), 0);
				assertArrayEquals(condition, table("case { all { st : " + condition + " }" + arms, parents),
						table("case { not any { st : not (" + condition + ") }" + arms, parents), 0);
			}
		}
	}

	/** A set has the instances for which every parent that it names is in the network. */
	@Test
	public void anInstanceWithoutOneOfTheParentsIsLeftOut() throws Exception {
		String[] parents = { "A(ST1)", "A(ST2)", "A(ST3)", "B(ST1)" };
		holds("all { st : A(st) and B(st) }", x -> yes(x, "A(ST1)", "B(ST1)"), parents);
		warned("Table of 'Danger(ST0)', line 2: 'all { st : A(st) and B(st) }' leaves out ST2 and ST3, because 'B(st)' is not in the network for them.");
		holds("any { st : A(st) or not B(st) }", x -> yes(x, "A(ST1)") || !yes(x, "B(ST1)"), parents);
		holds("any { st : A(st) }", x -> count(x, "A(ST1)", "A(ST2)", "A(ST3)") > 0, parents);
		warned();
		holds("any { st : A(st) and Alert(s) }", x -> false, "A(ST1)");
		warned("Table of 'Danger(ST0)', line 2: 'any { st : A(st) and Alert(s) }' leaves out ST1, because 'Alert(s)' is not in the network for them.");
	}

	@Test
	public void manyInstancesLeftOut() throws Exception {
		String[] parents = new String[9];
		for (int i = 0; i < 8; i++) {
			parents[i] = "A(X" + i + ")";
		}
		parents[8] = "B(X0)";
		never("any { st : A(st) and B(st) and false }", parents);
		assertTrue(warnings.get(0), warnings.get(0).contains("leaves out X1, X2, X3, X4, X5 and 2 more, because 'B(st)' is not in the network for them."));
	}

	@Test
	public void allOverNothingIsTrueAndReported() throws Exception {
		holds("all { st : B(st) }", x -> true, "A(ST1)");
		warned("Table of 'Danger(ST0)', line 2: 'all { st : B(st) }' is true because there is nothing to check.");
		assertArrayEquals("also without parents", LOW, table("case { all { st : B(st) } -> Low; else -> High }"), 0);
		holds("any { st } and all { st : B(st) }", x -> yes(x, "B(ST1)"), "B(ST1)");
		warned();
		holds("any { st : B(st) } and all { st : B(st) }", x -> false, "A(ST1)");
		warned(); // the "any" says what to do with nothing
		holds("all { st : B(st) } and any { st : B(st) } or all { st : B(st) }", x -> true, "A(ST1)");
		assertEquals(1, warnings.size());
	}

	/** A set without a parent has the instances that have some parent. */
	@Test
	public void setsWithoutParents() throws Exception {
		String[] parents = { "A(ST1)", "B(ST1)", "B(ST2)", "Near(ST3, ST1)", "Watched(L3)" };
		holds("count { st } = 3", x -> true, parents);
		holds("count { p } = 1", x -> true, parents);
		holds("count { st, st2 } = 1", x -> true, parents);
		holds("count { st, p } = 3", x -> true, parents); // no parent has both
		holds("count { st : st = st } = 3", x -> true, parents);
		holds("count { st : st = ST1 or st = ST2 } = 2", x -> true, parents);
		holds("count { x in Ship } = 3", x -> true, parents);
		holds("any { x in Place }", x -> true, parents);
		never("any { st }", "Watched(L3)");
		check("{ Low: parent_count / 10, High: 1 - parent_count / 10 }", x -> new double[] { .5, 0, .5 }, parents);
	}

	@Test
	public void severalVariables() throws Exception {
		String[] parents = { "Near(ST1, ST2)", "Near(ST2, ST1)", "Near(ST2, ST3)", "A(ST1)", "A(ST2)" };
		holds("any { st, st2 : Near(st, st2) and A(st) and A(st2) }",
				x -> yes(x, "A(ST1)", "A(ST2)") && count(x, "Near(ST1,ST2)", "Near(ST2,ST1)") > 0, parents);
		warned("Table of 'Danger(ST0)', line 2: 'any { st, st2 : Near(st, st2) and A(st) and A(st2) }' leaves out (ST2, ST3), because 'A(st2)' is"
				+ " not in the network for them.");
		holds("count { st : any { st2 : Near(st, st2) } and A(st) } = 2",
				x -> yes(x, "A(ST1)", "A(ST2)", "Near(ST1,ST2)") && count(x, "Near(ST2,ST1)", "Near(ST2,ST3)") > 0, parents);
		holds("any { st, st2 where st != st2 : A(st) and A(st2) }", x -> yes(x, "A(ST1)", "A(ST2)"), parents);
		holds("any { x in Ship : A(x) }", x -> yes(x, "A(ST1)") || yes(x, "A(ST2)"), parents);
	}

	@Test
	public void entitiesAsValues() throws Exception {
		holds("Location(s) = L2", x -> x.get("Location(ST0)").equals("L2"), "Location(ST0)");
		holds("Location(s) != L2", x -> !x.get("Location(ST0)").equals("L2"), "Location(ST0)");
		holds("any { st : At(st) = Location(s) }", x -> x.get("At(ST1)").equals(x.get("Location(ST0)")) || x.get("At(ST2)").equals(x.get("Location(ST0)")),
				"Location(ST0)", "At(ST1)", "At(ST2)");
		holds("any { p where Watched(p) : Location(s) = p }", x -> x.get("Location(ST0)").equals("L3") && yes(x, "Watched(L3)"), "Location(ST0)",
				"Watched(L3)");
		check("let here = Location(s); case { here = L3 -> Low; else -> High }", x -> x.get("Location(ST0)").equals("L3") ? LOW : HIGH, "Location(ST0)");
		assertArrayEquals(new double[] { .25, .75 }, fill(child("Next", "lpd2 { L3: .75, L2: .25 }")), 1e-7);
	}

	/** The engine takes ST1 and st1 as one entity, and a knowledge base can have it in another case than the model. */
	@Test
	public void theCaseOfAnEntityOfTheNetwork() throws Exception {
		String[] parents = { "A(st1)", "B(ST1)", "A(ST2)", "B(st2)" };
		holds("any { st where st != ST2 : A(st) and B(st) }", x -> yes(x, "A(st1)", "B(ST1)"), parents);
		warned();
		holds("count { st } = 2", x -> true, parents);
		holds("any { x in Ship : A(x) and B(x) }", x -> yes(x, "A(st1)", "B(ST1)") || yes(x, "A(ST2)", "B(st2)"), parents);
		holds("Alert(s)", x -> yes(x, "Alert(st0)"), "Alert(st0)");
	}

	// ---- a parent that isn't in the network

	@Test
	public void aConditionOutsideASetNeedsItsParents() throws Exception {
		String[] parents = { "A(ST1)" };
		for (String condition : new String[] { "Location(s) = L2", "Location(s) != L2", "not Location(s) = L2", "Alert(s)", "not Alert(s)",
				"Location(s) = L2 or any { st : A(st) or not A(st) }", "Alert(s) or true" }) {
			never(condition, parents);
			assertEquals(1, warnings.size());
		}
		warned("Table of 'Danger(ST0)', line 2: 'Alert(s)' is not in the network, so the whole condition doesn't hold.");
		check("case { Alert(s) -> Low; any { st : A(st) } -> Medium; else -> High }", x -> yes(x, "A(ST1)") ? MEDIUM : HIGH, parents);
	}

	/** Only a column that gets there stops the question. */
	@Test
	public void aNumberThatNeedsAMissingParent() throws Exception {
		String unguarded = "let here = Location(s); case { any { st : A(st) and here = L2 } -> Low; else -> High }";
		assertEquals("This question can't be answered: line 2 of the table of 'Danger(ST0)' needs 'Location(s)', which is not in the network. Put a"
				+ " condition on 'Location(s)' before it.", stops(unguarded, "A(ST1)"));
		check("let here = Location(s); case { Location(s) = L2 or Location(s) = L3 -> case { here = L2 -> Low; else -> High }; else -> Medium }",
				x -> MEDIUM, "A(ST1)");
		check("let here = Location(s); case { Location(s) = L2 or Location(s) = L3 -> case { here = L2 -> Low; else -> High }; else -> Medium }",
				x -> x.get("Location(ST0)").equals("L2") ? LOW : HIGH, "Location(ST0)");
	}

	// ---- an entity that the model doesn't have

	/** Each row of the design's table. */
	@Test
	public void aMissingEntity() throws Exception {
		String warning = "Table of 'Danger', line 2: the model has no entity 'L1' of the type 'Place', so 'Location(s)' is never 'L1' here.";
		never("Location(s) = L1", "Location(ST0)");
		warned(warning);
		holds("Location(s) != L1", x -> true, "Location(ST0)");
		warned(warning);
		holds("not Location(s) = L1", x -> true, "Location(ST0)");
		warned(warning);
		holds("Location(s) = L1 or Location(s) = L2", x -> x.get("Location(ST0)").equals("L2"), "Location(ST0)");
		warned(warning);
		for (String body : new String[] { "{ L1: 0, L2: 1 }", "L1", "case { Location(s) = L2 and Location(s) = L3 -> L1; else -> L2 }" }) {
			try {
				fill(child("Next", "lpd2\n" + body, "Location(ST0)"));
				fail(body);
			} catch (MEBNException e) {
				assertEquals("This question can't be answered: line 2 of the table of 'Next' gives a probability to 'L1', but the model has no entity 'L1'"
						+ " of the type 'Place'. Correct the name, add the entity, or load the knowledge base that has it.", e.getMessage());
			}
		}
		assertEquals("Table of 'Danger', line 2, column 22: 'ST1' is not an entity of the type 'Place'. It is an entity of the type 'Ship'.",
				stops("case { Location(s) = ST1 -> Low; else -> High }", "Location(ST0)"));
		assertTrue(stops("case { Location(s) = Alert -> Low; else -> High }", "Location(ST0)").contains("'Alert' needs"));
		assertTrue(stops("case { Location(s) = Next -> Low; else -> High }", "Location(ST0)").endsWith("It is a node."));
		assertTrue(stops("case { Location(s) = Danger_MFrag -> Low; else -> High }", "Location(ST0)").endsWith("It is an MFrag."));
		assertTrue(stops("case { Location(s) = Ship -> Low; else -> High }", "Location(ST0)").endsWith("It is an entity type."));
	}

	@Test
	public void whileWriting() throws Exception {
		ResidentNode danger = mebn.getDomainResidentNode("Danger");
		Lpd2Checker.Result found = Lpd2Compiler.check("lpd2 case { Location(s) = l2 -> Low; Location(s) != L9 -> Low; else -> High }", danger);
		assertEquals(Collections.emptyList(), found.getErrors());
		assertEquals("each place has its own", 2, found.getWarnings().size());
		assertEquals("Line 1, column 27: the model has no entity 'l2' of the type 'Place' at the moment. Did you mean 'L2'? If 'l2' is still missing when"
				+ " a question needs this table, the question goes on, and 'Location(s)' is never 'l2'.", found.getWarnings().get(0).getMessage());
		assertEquals("L2", found.getWarnings().get(0).getFix());
		assertEquals("Line 1, column 8: the model has no entity 'L9' of the type 'Place' at the moment. If 'L9' is still missing when a question needs"
				+ " this table, the question stops with an error, because this line gives it a probability.",
				Lpd2Compiler.check("lpd2 { L9: 1 }", mebn.getDomainResidentNode("Next")).getWarnings().get(0).getMessage());
	}

	/** The parent's rule decides: "!=" on a missing entity is true, but not without the parent. */
	@Test
	public void aMissingParentAndAMissingEntity() throws Exception {
		never("Location(s) != L1", "A(ST1)");
		assertEquals(warnings.toString(), 2, warnings.size());
		holds("any { st : At(st) != L1 }", x -> true, "At(ST1)", "A(ST2)");
		never("any { st : At(st) != L1 }", "A(ST2)");
	}

	/** An entity that comes between two questions is used at once, so the order of loading doesn't matter, and no old table is kept. */
	@Test
	public void theOrderOfLoadingDoesNotMatter() throws Exception {
		String body = "case { Location(s) = L1 -> Low; else -> High }";
		never("Location(s) = L1", "Location(ST0)");
		assertEquals(1, warnings.size());
		add("Place", "L1");
		holds("Location(s) = L1", x -> x.get("Location(ST0)").equals("L1"), "Location(ST0)");
		warned();
		double[] later = table(body, "Location(ST0)");
		assertEquals("a column for each place", 9, later.length);
		restoreLocale();
		variables.clear();
		model();
		add("Place", "L1");
		assertArrayEquals(table(body, "Location(ST0)"), later, 0);
		warned();
	}

	/** The question's entities are among the arguments of the network's nodes. */
	@Test
	public void anEntityOfTheQuestionIsThere() throws Exception {
		holds("any { p : p = L7 and Watched(p) }", x -> yes(x, "Watched(L7)"), "Watched(L7)");
		warned();
		holds("any { p : p = L8 and Watched(p) }", x -> false, "Watched(L7)");
		assertEquals(1, warnings.size());
	}

	// ---- the rest of the engine

	@Test
	public void whatIsNotBuiltIsRefused() throws Exception {
		Map<String, String> bodies = new LinkedHashMap<String, String>();
		bodies.put("categorical", "categorical([.2, .3, .5])");
		bodies.put("sum", "{ Low: sum { st : 1 } / 10, rest }");
		bodies.put("mean", "{ Low: mean { st where A(st) : .5 }, rest }");
		bodies.put("noisy_max", "noisy_max { leak: { Low: 1 }, Alert(s) -> { High: 1 } }");
		for (Map.Entry<String, String> each : bodies.entrySet()) {
			assertTrue(stops(each.getValue(), "A(ST1)").endsWith(": '" + each.getKey() + "' doesn't work in this version yet."));
			Lpd2Checker.Result found = Lpd2Compiler.check("lpd2 " + each.getValue(), mebn.getDomainResidentNode("Danger"));
			assertNull(found.getScript());
			LpdDiagnostic error = found.getErrors().get(0);
			assertEquals(LpdDiagnostic.Code.NOT_BUILT_YET, error.getCode());
			assertEquals(each.getKey(), ("lpd2 " + each.getValue()).substring(error.getStart(), error.getEnd()));
		}
		mebn.getDomainResidentNode("Alert").setTableFunction("lpd2 noisy_or { leak: .1 }");
		try {
			fill(ground(new ProbabilisticNetwork("test"), "Alert(ST0)"));
			fail("noisy_or isn't built");
		} catch (MEBNException e) {
			assertEquals("Table of 'Alert', line 1, column 6: 'noisy_or' doesn't work in this version yet.", e.getMessage());
		}
		ResidentNode alert = mebn.getDomainResidentNode("Alert");
		alert.setToLimitQuantityOfParentsInstances(true);
		assertEquals("a parent of another node isn't in the way", 6, table("case { Alert(s) -> Low; else -> High }", "Alert(ST0)").length);
		alert.setTableFunction("lpd2 { rest }");
		try {
			fill(child("Alert", "lpd2 { rest }", "Alert(ST1)", "A(ST1)"));
			fail("the node of a chain");
		} catch (MEBNException e) {
			assertTrue(e.getMessage(), e.getMessage().startsWith("The table of 'Alert' is written in LPD 2, which doesn't work yet with the option"));
		}
	}

	/** Where an uncertain context node isn't true, the last "else" is the distribution, with the definitions before it. */
	@Test
	public void theDefaultDistribution() throws Exception {
		String script = "lpd2 let a = .5; case { Alert(s) -> Low; else -> case { Alert(s) -> Low; else -> { High: a, rest } } }";
		double[] last = { .25, .25, .5 };
		SSBNNode child = child("Danger", script, "Alert(ST0)");
		child.setUsingDefaultCPT(true);
		assertArrayEquals(new double[] { .25, .25, .5, .25, .25, .5 }, fill(child), 1e-7);

		child = child("Danger", script, "Alert(ST0)", "A(ST1)");
		ResidentNodePointer context = new ResidentNodePointer(mebn.getDomainResidentNode("A"), mebn.getDomainResidentNode("Danger"));
		context.addOrdinaryVariable(variables.get("st"), 0);
		child.setPredicateContextNodeParents(Collections.singletonList(context));
		double[] cells = fill(child);
		assertEquals("true", child.getProbNode().getProbabilityFunction().getVariableAt(1).getStateAt(1));
		assertArrayEquals("both true", LOW, Arrays.copyOfRange(cells, 9, 12), 1e-7);
		for (int start = 0; start < 9; start += 3) {
			assertArrayEquals(last, Arrays.copyOfRange(cells, start, start + 3), 1e-7);
		}
	}

	@Test
	public void renaming() throws Exception {
		ResidentNode danger = mebn.getDomainResidentNode("Danger");
		String script = "lpd2 let A = 1; case { any { st where B(st) : A(st) and st != ST1 } -> { Low: A }; `Alert`(s) -> Low; else -> High }";
		assertEquals(Collections.emptyList(), Lpd2Checker.check(script, danger).getErrors());
		assertEquals(Collections.singletonList(script.indexOf("A(st)")), LpdRename.places(script, danger, mebn.getDomainResidentNode("A"), "Armed"));
		assertEquals(Collections.singletonList(script.indexOf("Alert")), LpdRename.places(script, danger, mebn.getDomainResidentNode("Alert"), "Alarm"));
		assertEquals(Arrays.asList(script.indexOf("st where"), script.indexOf("st) :"), script.indexOf("st) and"), script.indexOf("st !=")),
				LpdRename.places(script, danger, variables.get("st"), "ship"));
		assertNull("a definition has the name", LpdRename.places(script, danger, variables.get("st"), "A"));
		assertNull("a parent has the name", LpdRename.places(script, danger, mebn.getDomainResidentNode("A"), "B"));
		assertNull("a word of the language", LpdRename.places(script, danger, variables.get("st"), "where"));
		assertNull("an entity", LpdRename.places(script, danger, variables.get("st"), "ST2"));
		assertNull("a script with an error", LpdRename.places(script + "}", danger, variables.get("st"), "ship"));
	}

	@Test
	public void valuesThatAScriptNames() {
		Lpd2Checker.Result found = Lpd2Checker.check("lpd2 let x = Location(s); case { At(s) = L2 -> Low; x = L3 -> { Medium: 1 }; else -> { Medium: .5, rest } }",
				mebn.getDomainResidentNode("Danger"));
		assertTrue(found.names(null, "Low") && found.names(null, "Medium"));
		assertFalse(found.names(null, "High"));
		assertTrue("x can be any parent", found.names("Location", "L3") && found.names("Alert", "L3"));
		assertFalse(found.names(null, "L3"));
	}

	// ---- whole questions

	private static final File STAR_TREK = new File("../../examples/mebn/StarTrek/StarTrek.ubf");
	private static final File SITUATION = new File("../../examples/mebn/StarTrek/KnowledgeBase_Situation1.plm");

	private static HeadlessMebn.Result ask(String node, String script, Map<String, List<String>> entities, Question question) throws Exception {
		HeadlessMebn.Model model = HeadlessMebn.load(STAR_TREK, SITUATION);
		model.getMebn().getDomainResidentNode(node).setTableFunction(script);
		return HeadlessMebn.query(model, entities, null, Collections.singletonList(question), new HeadlessMebn.Options().nodeTables(true));
	}

	private static void same(String node, String today, String lpd2, Question question) throws Exception {
		Map<String, NodeTable> before = ask(node, today, null, question).getNodeTables();
		HeadlessMebn.Result result = ask(node, lpd2, null, question);
		Map<String, NodeTable> after = result.getNodeTables();
		assertEquals(before.keySet(), after.keySet());
		boolean seen = false;
		for (Map.Entry<String, NodeTable> each : before.entrySet()) {
			assertEquals(each.getValue().getVariables(), after.get(each.getKey()).getVariables());
			assertArrayEquals(each.getKey(), each.getValue().getCells(), after.get(each.getKey()).getCells(), 1e-6f);
			seen |= each.getKey().startsWith(node + "__") && each.getValue().getVariables().size() > 1;
		}
		assertTrue("the network has the table", seen);
		assertEquals(Collections.emptyList(), result.getWarnings());
	}

	/** Two scripts of StarTrek, in both languages: with a count, and with a parent of the step before. */
	@Test
	public void theSameTablesAsTodaysLanguage() throws Exception {
		same("DangerToSelf", "if any st have ( OperatorSpecies = Cardassian & HarmPotential = true ) [ Un = .90 + MIN( .10 ; .025 * CARDINALITY (st) ) ,"
				+ " Hi = ( 1 - Un ) * .80 , Medium = ( 1 - Un ) * .20 , Low = 0 ] else if any st have ( HarmPotential = true )"
				+ " [ Un = .1, Hi = .2, Medium = .35, Low = .35 ] else [ Un = 0, Hi = 0, Medium = 0, Low = 1 ]",
				"lpd2\nlet n = count { st : OperatorSpecies(st) = Cardassian and HarmPotential(st, t) };\nlet un = 0.90 + min(0.10, 0.025 * n);\ncase {\n"
						+ " n >= 1 -> { Un: un, Hi: (1 - un) * 0.8, Medium: (1 - un) * 0.2, Low: 0 };\n"
						+ " any { st : HarmPotential(st, t) } -> { Un: 0.1, Hi: 0.2, rest };\n else -> { Low: 1 }\n}",
				new Question("DangerToSelf", "ST0", "T0"));
		same("ZoneMD", "if any z have ( ZoneMD = Low ) [ Low = .7, Medium = .2, High = .1 ] else [ Low = .5, Medium = .3, High = .2 ]",
				"lpd2 case { any { tPrev : ZoneMD(z, tPrev) = Low } -> { Low: .7, Medium: .2, High: .1 }; else -> { Low: .5, Medium: .3, High: .2 } }",
				new Question("ZoneMD", "Z0", "T1"));
	}

	/** The warnings come with the answer, an error is the reason why there is none, and an entity that comes with the question is there. */
	@Test
	public void warningsAndErrorsOfAQuestion() throws Exception {
		Question question = new Question("ZoneMD", "Z0", "T1");
		String script = "lpd2 case { any { st : st = ST99 and CloakMode(st) } -> { High: 1 }; else -> { Low: 1 } }";
		List<String> warnings = ask("ZoneMD", script, null, question).getWarnings();
		assertEquals(warnings.toString(), 1, warnings.size());
		assertTrue(warnings.get(0), warnings.get(0).contains("the model has no entity 'ST99' of the type 'Starship', so 'st' is never 'ST99' here."));
		assertEquals(Collections.emptyList(), ask("ZoneMD", script,
				Collections.singletonMap("Starship", Collections.singletonList("ST99")), question).getWarnings());
		try {
			ask("ZoneMD", "lpd2 { Low: .2 * count { st : CloakMode(st) } }", null, question);
			fail("the numbers don't add up to 1");
		} catch (HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().startsWith("The SSBN could not be built: Table of 'ZoneMD(Z0, T0)', line 1, column 6: the numbers add up to"));
		}
	}

	private static final String[] SPECIES = { "Cardassian", "Friend", "Klingon", "Romulan", "Unknown" };

	/**
	 * Asks for a ship's species when no zone of a ship is known. The table is then made of one table for each zone that the ship can be in
	 * (an uncertain reference), and each of those is filled through a temporary node.
	 */
	private HeadlessMebn.Result whereNoZoneIsKnown(String script, String ship) throws Exception {
		File situation = folder.newFile();
		String text = new String(Files.readAllBytes(SITUATION.toPath()), StandardCharsets.UTF_8);
		String without = text.replaceAll("(?m)^.*STARSHIPZONE.*$", "");
		assertFalse(text.equals(without));
		Files.write(situation.toPath(), without.getBytes(StandardCharsets.UTF_8));
		HeadlessMebn.Model model = HeadlessMebn.load(STAR_TREK, situation);
		if (script != null) {
			model.getMebn().getDomainResidentNode("OperatorSpecies").setTableFunction(script);
		}
		return HeadlessMebn.query(model, null, null, Collections.singletonList(new Question("OperatorSpecies", ship)), new HeadlessMebn.Options().nodeTables(true));
	}

	/** Every column of the ship's table is this one. */
	private static void eachColumn(HeadlessMebn.Result result, String ship, double... expected) {
		List<String> states = result.getAnswers().get(0).getStates();
		float[] cells = result.getNodeTables().get("OperatorSpecies__" + ship).getCells();
		assertTrue("the zone and the parents of each zone are in the table", cells.length > states.size());
		for (int cell = 0; cell < cells.length; cell++) {
			int species = Arrays.asList(SPECIES).indexOf(states.get(cell % states.size()));
			assertEquals("cell " + cell, species < 0 ? 0 : expected[species], cells[cell], 1e-6);
		}
	}

	private static final String TWO_ROWS = " -> { Cardassian: .6, Friend: .1, Klingon: .1, Romulan: .1, Unknown: .1 }; else -> { Cardassian: .1, Friend: .5, Klingon: .2, Romulan: .1, Unknown: .1 } }";

	/** The table can use the node's own variable, outside a set and inside one. */
	@Test
	public void theNodesOwnVariableWithAnUncertainReference() throws Exception {
		String own = "lpd2 case { st = ST1" + TWO_ROWS;
		HeadlessMebn.Result result = whereNoZoneIsKnown(own, "ST1");
		boolean uncertain = false;
		for (Map.Entry<String, NodeTable> each : result.getNodeTables().entrySet()) {
			uncertain |= each.getKey().startsWith("OperatorSpecies__") && each.getValue().getVariables().toString().toLowerCase().contains("starshipzone");
		}
		assertTrue("the zone is a parent: " + result.getNodeTables().keySet(), uncertain);
		eachColumn(result, "ST1", .6, .1, .1, .1, .1);
		eachColumn(whereNoZoneIsKnown(own, "ST3"), "ST3", .1, .5, .2, .1, .1);
		String inASet = "lpd2 case { any { z : ZoneEShips(z) = C1 and st = ST1 }" + TWO_ROWS;
		assertArrayEquals(whereNoZoneIsKnown("lpd2 case { any { z : ZoneEShips(z) = C1 }" + TWO_ROWS, "ST1").getNodeTables().get("OperatorSpecies__ST1").getCells(),
				whereNoZoneIsKnown(inASet, "ST1").getNodeTables().get("OperatorSpecies__ST1").getCells(), 1e-6f);
		eachColumn(whereNoZoneIsKnown(inASet, "ST3"), "ST3", .1, .5, .2, .1, .1);
	}

	/** Its warnings come with the answer, once for the node and not once for each zone, and a message names the node with its entities. */
	@Test
	public void warningsAndErrorsWithAnUncertainReference() throws Exception {
		List<String> found = whereNoZoneIsKnown("lpd2 case { any { z : z = Z9 and ZoneEShips(z) = C1 }" + TWO_ROWS, "ST1").getWarnings();
		assertEquals(found.toString(), 1, found.size());
		assertEquals("one line for all zones: " + found.get(0), 2, found.get(0).split("Table of 'OperatorSpecies", -1).length);
		assertTrue(found.get(0), found.get(0).contains("the model has no entity 'Z9' of the type 'Zone'"));
		found = whereNoZoneIsKnown("lpd2 case { all { x in Starship : x = ST1 }" + TWO_ROWS, "ST1").getWarnings();
		assertEquals(found.toString(), 1, found.size());
		assertTrue(found.get(0), found.get(0).contains("OperatorSpecies(ST1)"));
		try {
			whereNoZoneIsKnown("lpd2 { Friend: .2 * count { z : z = Z9 } }", "ST1");
			fail("the numbers don't add up to 1");
		} catch (HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Table of 'OperatorSpecies(ST1)', line 1"));
		}
	}

	/** A script that names only parents gives the same tables in both languages. */
	@Test
	public void bothLanguagesWithAnUncertainReference() throws Exception {
		Map<String, NodeTable> today = whereNoZoneIsKnown("if any z have ( ZoneEShips = C1 ) [ Cardassian = .6, Friend = .1, Klingon = .1, Romulan = .1, Unknown = .1 ]"
				+ " else [ Cardassian = .1, Friend = .5, Klingon = .2, Romulan = .1, Unknown = .1 ]", "ST1").getNodeTables();
		Map<String, NodeTable> lpd2 = whereNoZoneIsKnown("lpd2 case { any { z : ZoneEShips(z) = C1 } -> { Cardassian: .6, Friend: .1, Klingon: .1, Romulan: .1, Unknown: .1 };"
				+ " else -> { Cardassian: .1, Friend: .5, Klingon: .2, Romulan: .1, Unknown: .1 } }", "ST1").getNodeTables();
		assertEquals(today.keySet(), lpd2.keySet());
		for (Map.Entry<String, NodeTable> each : today.entrySet()) {
			assertArrayEquals(each.getKey(), each.getValue().getCells(), lpd2.get(each.getKey()).getCells(), 1e-6f);
		}
	}
}
