package unbbayes.prs.mebn.compiler.lpd;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** The new name of a resident node or variable reaches the tables, formulas and input nodes that name it (#3253, #3472). */
public class LpdRenameTest {

	private static final File EXAMPLES = new File("../../examples/mebn");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static MultiEntityBayesianNetwork open(String example) throws Exception {
		return UbfIO.getInstance().loadMebn(new File(EXAMPLES, example + ".ubf"));
	}

	private static List<ResidentNode> residents(MultiEntityBayesianNetwork model) {
		List<ResidentNode> all = new ArrayList<ResidentNode>();
		for (MFrag mfrag : model.getDomainMFragList()) {
			all.addAll(mfrag.getResidentNodeList());
		}
		return all;
	}

	/** @return the errors of each table, by its node's place in the model */
	private static Map<Integer, Integer> errors(MultiEntityBayesianNetwork model) {
		Map<Integer, Integer> errors = new TreeMap<Integer, Integer>();
		List<ResidentNode> all = residents(model);
		for (int i = 0; i < all.size(); i++) {
			errors.put(i, LpdChecker.check(all.get(i).getTableFunction(), all.get(i), Collections.<String>emptyList()).size());
		}
		return errors;
	}

	private static List<String> tables(MultiEntityBayesianNetwork model) {
		List<String> tables = new ArrayList<String>();
		residents(model).forEach(node -> tables.add(String.valueOf(node.getTableFunction())));
		return tables;
	}

	/** Each node in turn. Its name is a word that these models use for nothing else, so a plain replacement is the right answer. */
	@Test
	public void everyNodeOfStarTrek() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		ModelController controller = new ModelController(model);
		Map<Integer, Integer> errors = errors(model);
		int changed = 0;
		for (ResidentNode node : residents(model)) {
			String old = node.getName();
			List<String> before = tables(model);
			assertEquals(old, Collections.emptyList(), controller.renameResidentNodeAndTables(node, "New" + old).getLeft());
			List<String> after = tables(model);
			for (int i = 0; i < before.size(); i++) {
				assertEquals(before.get(i).replaceAll("\\b" + old + "\\b", "New" + old), after.get(i));
				changed += before.get(i).equals(after.get(i)) ? 0 : 1;
			}
			assertEquals(old, errors, errors(model));
			assertShown(model, old, node);
		}
		assertTrue("tables changed: " + changed, changed >= 10);
	}

	/** The conditions and the input nodes show the new name at once, and the same after saving. */
	private void assertShown(MultiEntityBayesianNetwork model, String old, ResidentNode node) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				assertFalse(context.getLabel(), context.getLabel().matches(".*\\b" + old + "\\b.*"));
				if (context.getFormulaTree().getNamedNodes().contains(node)) {
					assertTrue(context.getLabel(), context.getLabel().contains(node.getName() + "("));
				}
			}
			for (InputNode input : mfrag.getInputNodeList()) {
				assertFalse(input.getLabel(), input.getLabel().matches(".*\\b" + old + "\\b.*"));
			}
		}
	}

	@Test
	public void savedAndOpenedAgain() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		ModelController controller = new ModelController(model);
		controller.renameResidentNodeAndTables(model.getDomainResidentNode("OperatorSpecies"), "OperatorKind");
		controller.renameResidentNodeAndTables(model.getDomainResidentNode("IsOwnStarship"), "IsOurs");
		File file = new File(folder.getRoot(), "My.ubf");
		UbfIO.getInstance().saveMebn(file, model);
		MultiEntityBayesianNetwork opened = UbfIO.getInstance().loadMebn(file);
		for (String name : Arrays.asList("DangerToSelf", "CloakMode", "StarshipClass")) {
			ResidentNode node = opened.getDomainResidentNode(name);
			assertTrue(name, node.getTableFunction().contains("OperatorKind"));
			assertEquals(name, Collections.emptyList(), LpdChecker.check(node.getTableFunction(), node, Collections.<String>emptyList()));
		}
		for (MFrag mfrag : opened.getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				assertEquals(context.getLabel(), model.getMFragByName(mfrag.getName()).getContextNodeByName(context.getName()).getLabel());
			}
		}
	}

	/** The answers stay the ones derived by hand in {@code HeadlessMebnTest}. */
	@Test
	public void theAnswersStay() throws Exception {
		MultiEntityBayesianNetwork model = open("VehicleIdentification/VehicleIdentification");
		new ModelController(model).renameResidentNodeAndTables(model.getDomainResidentNode("Speed"), "Velocity");
		new ModelController(model).renameResidentNodeAndTables(model.getDomainResidentNode("ObjectType"), "Kind");
		assertAnswers("Kind", model);
	}

	private void assertAnswers(String node, MultiEntityBayesianNetwork model) throws Exception {
		File file = new File(folder.getRoot(), "My.ubf");
		UbfIO.getInstance().saveMebn(file, model);
		Result result = HeadlessMebn.query(
				HeadlessMebn.load(file, new File(EXAMPLES, "VehicleIdentification/VehicleIdentification.plm")),
				Collections.<Finding>emptyList(), Arrays.asList(new Question(node, "Obj1"), new Question(node, "Obj2")));
		assertArrayEquals(new double[] { 0.0328238254, 0.949104701, 0.0180714737 }, result.getAnswers().get(0).getMarginals(), 1e-6);
		assertArrayEquals(new double[] { 0.119121565, 0.0118849092, 0.868993526 }, result.getAnswers().get(1).getMarginals(), 1e-6);
	}

	/** Only the node's name changes: not a state, a longer name or a text with the same letters, nor the author's spaces. */
	@Test
	public void onlyTheName() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		ResidentNode table = model.getDomainResidentNode("CloakMode");
		ResidentNode species = model.getDomainResidentNode("OperatorSpecies");
		String text = "if  any st have( OperatorSpecies=Romulan|~OperatorSpecies(st) = OperatorSpecies )\n\t[ OperatorSpecies = .5,"
				+ " MyOperatorSpecies = f(\"OperatorSpecies\") ]\r\nelse if all st have (OperatorSpeciesToo = OperatorSpecies) [ True = 1 ]"
				+ " else [ x = .1, if any st have ( OperatorSpecies = Klingon ) [ True = x ] else [ False = 1 ] ]";
		table.setTableFunction(text);
		assertEquals(Collections.emptyList(), new ModelController(model).renameResidentNodeAndTables(species, "Kind").getLeft());
		assertEquals("if  any st have( Kind=Romulan|~Kind(st) = Kind )\n\t[ OperatorSpecies = .5,"
				+ " MyOperatorSpecies = f(\"OperatorSpecies\") ]\r\nelse if all st have (OperatorSpeciesToo = Kind) [ True = 1 ]"
				+ " else [ x = .1, if any st have ( Kind = Klingon ) [ True = x ] else [ False = 1 ] ]", table.getTableFunction());
	}

	/** On the right of a condition, a value of the left side goes before a node with the same name. */
	@Test
	public void aStateWithTheNameStays() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		ResidentNode table = model.getDomainResidentNode("CloakMode");
		ResidentNode species = model.getDomainResidentNode("OperatorSpecies");
		species.addPossibleValueLink(model.getCategoricalStatesEntityContainer().createCategoricalEntity("OperatorSpecies"));
		table.setTableFunction("if any st have ( OperatorSpecies = OperatorSpecies ) [ True = 1 ] else [ False = 1 ]");
		new ModelController(model).renameResidentNodeAndTables(species, "Kind");
		assertEquals("if any st have ( Kind = OperatorSpecies ) [ True = 1 ] else [ False = 1 ]", table.getTableFunction());
	}

	/** The language has no comments, so a table with one can't be read, like one with an error. The others still change. */
	@Test
	public void aTableThatCannotBeReadIsLeftAndTold() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		ResidentNode broken = model.getDomainResidentNode("CloakMode");
		ResidentNode other = model.getDomainResidentNode("StarshipClass");
		String comment = "% OperatorSpecies decides\n" + broken.getTableFunction();
		broken.setTableFunction(comment);
		List<ResidentNode> left = new ModelController(model).renameResidentNodeAndTables(model.getDomainResidentNode("OperatorSpecies"), "Kind").getLeft();
		assertEquals(1, left.size());
		assertTrue(left.get(0) == broken);
		assertEquals(comment, broken.getTableFunction());
		assertTrue(other.getTableFunction(), other.getTableFunction().contains("Kind"));
	}

	/** A broken table that doesn't have the name isn't told. */
	@Test
	public void aBrokenTableWithoutTheNameIsNotTold() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		model.getDomainResidentNode("ZoneNature").setTableFunction("if any z have ( MyOperatorSpecies");
		assertEquals(Collections.emptyList(),
				new ModelController(model).renameResidentNodeAndTables(model.getDomainResidentNode("OperatorSpecies"), "Kind").getLeft());
	}

	/** A variable of the table's MFrag has the new name, or the language uses the word: a table with it would say something else. */
	@Test
	public void aNameThatMeansSomethingElseThereIsLeftAndTold() throws Exception {
		for (String name : Arrays.asList("st", "have")) {
			MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
			ResidentNode table = model.getDomainResidentNode("CloakMode");
			String before = table.getTableFunction();
			List<ResidentNode> left = new ModelController(model).renameResidentNodeAndTables(model.getDomainResidentNode("OperatorSpecies"), name).getLeft();
			assertTrue(name, left.stream().anyMatch(node -> node == table));
			assertEquals(before, table.getTableFunction());
		}
	}

	/** Each variable in turn, in each MFrag. The scripts keep their meaning: no new error, and no new warning about a name. */
	@Test
	public void everyVariableOfStarTrek() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		ModelController controller = new ModelController(model);
		Map<Integer, Integer> errors = errors(model);
		int changed = 0;
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (OrdinaryVariable variable : new ArrayList<OrdinaryVariable>(mfrag.getOrdinaryVariableList())) {
				String old = variable.getName();
				List<String> before = tables(model);
				assertEquals(old, Collections.emptyList(), controller.renameOrdinaryVariableAndTables(variable, "new" + old).getLeft());
				List<String> after = tables(model);
				List<ResidentNode> all = residents(model);
				for (int i = 0; i < before.size(); i++) {
					String expected = all.get(i).getMFrag() == mfrag ? before.get(i).replaceAll("\\b" + old + "\\b", "new" + old)
							: before.get(i);
					assertEquals(expected, after.get(i));
					changed += before.get(i).equals(after.get(i)) ? 0 : 1;
				}
				assertEquals(old, errors, errors(model));
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					assertEquals(node.getName(), Collections.emptyList(), LpdChecker.warnings(node.getTableFunction(), node));
				}
				for (ContextNode context : mfrag.getContextNodeList()) {
					assertFalse(context.getLabel(), context.getLabel().matches(".*\\b" + old + "\\b.*"));
				}
				for (InputNode input : mfrag.getInputNodeList()) {
					assertFalse(input.getLabel(), input.getLabel().matches(".*\\b" + old + "\\b.*"));
				}
			}
		}
		assertTrue("tables changed: " + changed, changed >= 10);
	}

	/** Without the change in the table, the reports count for nothing, and the answers are the priors 0.1, 0.8 and 0.1 (#3472). */
	@Test
	public void theAnswersStayWhenAVariableIsRenamed() throws Exception {
		MultiEntityBayesianNetwork model = open("VehicleIdentification/VehicleIdentification");
		MFrag mfrag = model.getDomainResidentNode("Speed").getMFrag();
		new ModelController(model).renameOrdinaryVariable(mfrag.getOrdinaryVariableByName("obj"), "abc");
		assertAnswers("ObjectType", model);
	}

	/** The places where a table names a variable, and the same letters where it doesn't. */
	@Test
	public void onlyTheVariable() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		ResidentNode table = model.getDomainResidentNode("CloakMode");
		OrdinaryVariable st = table.getMFrag().getOrdinaryVariableByName("st");
		table.setTableFunction("if any st.t have( OperatorSpecies(st) = st & st = ST1 ) [ st = CARDINALITY( st.t ), st2 = f(\"st\") ]"
				+ " else if all t,st have ( st2(t,st) = x | ~ ( st=t ) ) [ True = CARDINALITY(st) + MIN(1; -CARDINALITY(st)) ]"
				+ " else [ st = .1, if any st2 have ( x = y ) [ True = st ] else [ False = 1 ] ]");
		assertEquals(Collections.emptyList(), new ModelController(model).renameOrdinaryVariableAndTables(st, "ship").getLeft());
		assertEquals("if any ship.t have( OperatorSpecies(ship) = ship & ship = ST1 ) [ st = CARDINALITY( ship.t ), st2 = f(\"st\") ]"
				+ " else if all t,ship have ( st2(t,ship) = x | ~ ( ship=t ) ) [ True = CARDINALITY(ship) + MIN(1; -CARDINALITY(ship)) ]"
				+ " else [ st = .1, if any st2 have ( x = y ) [ True = st ] else [ False = 1 ] ]", table.getTableFunction());
	}

	/** In this old file, DangerToOthers_MFrag has a variable st, but the arguments in it are the st of SensorReport_MFrag. */
	@Test
	public void theArgumentsSayWhichVariableATableMeans() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(
				new File("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf"));
		ModelController controller = new ModelController(model);
		ResidentNode table = model.getDomainResidentNode("DangerToOthers");
		List<String> before = tables(model);
		controller.renameOrdinaryVariable(table.getMFrag().getOrdinaryVariableByName("st"), "unused");
		assertEquals("no argument uses it", before, tables(model));
		controller.renameOrdinaryVariable(model.getMFragByName("SensorReport_MFrag").getOrdinaryVariableByName("st"), "ship");
		assertTrue(table.getTableFunction(), table.getTableFunction().contains("ship"));
		assertFalse(table.getTableFunction(), table.getTableFunction().matches("(?s).*\\bst\\b.*"));
	}

	/** The new name is a word of the language or a parent that the condition could mean instead. */
	@Test
	public void aVariableNameThatMeansSomethingElseThereIsLeftAndTold() throws Exception {
		for (String name : Arrays.asList("have", "OperatorSpecies")) {
			MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
			ResidentNode table = model.getDomainResidentNode("CloakMode");
			String before = "if any st have ( st = ST1 ) [ True = 1 ] else [ False = 1 ]";
			table.setTableFunction(before);
			List<ResidentNode> left = new ModelController(model).renameOrdinaryVariableAndTables(
					table.getMFrag().getOrdinaryVariableByName("st"), name).getLeft();
			assertTrue(name, left.stream().anyMatch(node -> node == table));
			assertEquals(before, table.getTableFunction());
		}
	}

	@Test
	public void aTakenNameChangesNothing() throws Exception {
		MultiEntityBayesianNetwork model = open("StarTrek/StarTrek");
		List<String> before = tables(model);
		try {
			new ModelController(model).renameResidentNodeAndTables(model.getDomainResidentNode("OperatorSpecies"), "CloakMode");
			fail("the name is taken");
		} catch (DuplicatedNameException e) {
			assertEquals(before, tables(model));
			assertEquals("OperatorSpecies", model.getDomainResidentNode("OperatorSpecies").getName());
		}
	}
}
