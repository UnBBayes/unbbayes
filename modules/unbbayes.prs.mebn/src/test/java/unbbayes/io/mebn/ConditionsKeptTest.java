package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.mebn.ConditionModel.and;
import static unbbayes.io.mebn.ConditionModel.entity;
import static unbbayes.io.mebn.ConditionModel.equal;
import static unbbayes.io.mebn.ConditionModel.exists;
import static unbbayes.io.mebn.ConditionModel.forAll;
import static unbbayes.io.mebn.ConditionModel.gap;
import static unbbayes.io.mebn.ConditionModel.iff;
import static unbbayes.io.mebn.ConditionModel.implies;
import static unbbayes.io.mebn.ConditionModel.not;
import static unbbayes.io.mebn.ConditionModel.or;
import static unbbayes.io.mebn.ConditionModel.variable;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.IncompleteConditions;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.exception.IncompleteConditionException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * A condition says the same after the model is saved and opened (#3545). States, entities and the variables of &#8704; and &#8707;
 * were lost, and a model with a quantifier didn't open any more.
 */
public class ConditionsKeptTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private ConditionModel model;

	@Before
	public void make() throws Exception {
		model = new ConditionModel();
	}

	/** One condition of each kind. New objects each time, because a formula belongs to one context node. */
	private List<NodeFormulaTree> kinds() throws Exception {
		return Arrays.asList(
				model.is(model.own, model.s),
				equal(variable(model.s), variable(model.st)),
				equal(model.is(model.species, model.st), entity(model.state(model.species, "Absurd_Reading"))),
				equal(variable(model.s), entity(model.st0)),
				equal(model.is(model.own, model.s), entity(model.state(model.own, "true"))),
				exists(model.is(model.own, model.st), model.st),
				forAll(implies(model.is(model.own, model.s), equal(variable(model.s), variable(model.st))), model.s, model.st));
	}

	/** Every kind alone and inside every operator, on both sides, and under a quantifier with two variables. */
	@Test
	public void everyConditionIsTheSame() throws Exception {
		int kinds = kinds().size();
		for (int i = 0; i < kinds; i++) {
			model.condition("Alone" + i, kinds().get(i));
			model.condition("Not" + i, not(kinds().get(i)));
			model.condition("And" + i, and(kinds().get(i), kinds().get((i + 1) % kinds)));
			model.condition("Or" + i, or(kinds().get((i + 2) % kinds), kinds().get(i)));
			model.condition("Implies" + i, implies(kinds().get(i), kinds().get((i + 3) % kinds)));
			model.condition("Iff" + i, iff(kinds().get((i + 4) % kinds), kinds().get(i)));
			model.condition("ForAll" + i, forAll(kinds().get(i), model.s, model.st));
			model.condition("Exists" + i, not(exists(and(kinds().get(i), model.is(model.own, model.s)), model.st, model.s)));
		}
		MultiEntityBayesianNetwork opened = saveAndOpen(model.mebn);
		assertEquals(8 * kinds, formulas(opened).size());
		assertEquals(formulas(model.mebn), formulas(opened));
		assertNull(IncompleteConditions.message(opened));
		assertEquals(formulas(model.mebn), formulas(saveAndOpen(opened))); // and once more
	}

	/** A state that two nodes have is each node's own, not a copy with the same name. */
	@Test
	public void aStateOfTwoNodesIsTheRightOne() throws Exception {
		model.condition("Species", equal(model.is(model.species, model.s), entity(model.state(model.species, "Absurd_Reading"))));
		model.condition("Report", equal(model.is(model.report, model.s), entity(model.state(model.report, "Absurd_Reading"))));
		statesAreTheNodes(saveAndOpen(model.mebn), "Species", "Report");
	}

	private static void statesAreTheNodes(MultiEntityBayesianNetwork opened, String species, String report) {
		assertSame(opened.getDomainResidentNode("OperatorSpecies").getPossibleValueByName("Absurd_Reading").getState(),
				context(opened, species).getFormulaTree().getChildren().get(1).getEntity());
		NodeFormulaTree formula = context(opened, report).getFormulaTree();
		formula = formula.getSubTypeNode() == EnumSubType.NOT ? formula.getChildren().get(0) : formula;
		assertSame(opened.getDomainResidentNode("SensorReport").getPossibleValueByName("Absurd_Reading").getState(),
				formula.getChildren().get(1).getEntity());
	}

	/** Entities with an order are made again after the formulas were read. A formula has the model's entity, so it follows a new name. */
	@Test
	public void anEntityWithAnOrderIsTheModelsOwn() throws Exception {
		ModelController edits = new ModelController(model.mebn);
		ObjectEntity time = model.mebn.getObjectEntityContainer().createObjectEntity("TimeStep");
		time.setOrdereable(true);
		ObjectEntityInstanceOrdereable last = null;
		for (String name : Arrays.asList("T1", "T2", "T3")) {
			edits.createOrderableEntityInstance(time, name, last);
			last = (ObjectEntityInstanceOrdereable) model.mebn.getObjectEntityContainer().getEntityInstanceByName(name);
		}
		OrdinaryVariable t = new OrdinaryVariable("t", time.getType(), model.mFrag);
		model.mFrag.addOrdinaryVariable(t);
		model.condition("Time", not(equal(variable(t), entity(model.mebn.getObjectEntityContainer().getEntityInstanceByName("T3")))));
		model.condition("Ship", equal(variable(model.s), entity(model.st0)));

		MultiEntityBayesianNetwork opened = saveAndOpen(model.mebn);
		for (String[] names : new String[][] { { "T3", "T9" }, { "ST0", "ST9" } }) {
			ObjectEntityInstance instance = opened.getObjectEntityContainer().getEntityInstanceByName(names[0]);
			NodeFormulaTree formula = context(opened, names[0].equals("T3") ? "Time" : "Ship").getFormulaTree();
			formula = names[0].equals("T3") ? formula.getChildren().get(0) : formula;
			assertSame(instance, formula.getChildren().get(1).getEntity());
			assertTrue(opened.getObjectEntityContainer().getListEntity().stream()
					.anyMatch(one -> one.getInstanceList().stream().anyMatch(each -> each == instance)));
			new ModelController(opened).renameEntityInstance(instance, names[1]);
		}
		MultiEntityBayesianNetwork renamed = saveAndOpen(opened);
		assertEquals("( \u00ac ( t = T9 ) )", text(renamed, "Time"));
		assertEquals("( s = ST9 )", text(renamed, "Ship"));
	}

	/** The classic formula editor puts a node's link to its state in the formula, and a bound variable as the part that binds it. */
	@Test
	public void whatTheClassicEditorPutsInAFormulaIsKept() throws Exception {
		NodeFormulaTree link = new NodeFormulaTree("Klingon", EnumType.OPERAND, EnumSubType.ENTITY,
				model.species.getPossibleValueByName("Klingon"));
		model.condition("Link", equal(model.is(model.species, model.s), link));
		NodeFormulaTree quantified = exists(equal(gap(), variable(model.s)), model.st);
		NodeFormulaTree binds = quantified.getChildren().get(0).getChildren().get(0);
		quantified.getChildren().get(1).getChildren().set(0, new NodeFormulaTree("st", EnumType.OPERAND, EnumSubType.VARIABLE, binds));
		model.condition("Bound", quantified);

		MultiEntityBayesianNetwork opened = saveAndOpen(model.mebn);
		assertEquals("( OperatorSpecies(s) = Klingon )", context(opened, "Link").getFormulaTree().getFormulaViewText());
		assertEquals("( \u2203( st )( st = s ))", context(opened, "Bound").getFormulaTree().getFormulaViewText());
		assertNull(IncompleteConditions.message(opened));
	}

	/**
	 * A file that version 1.23.0 wrote. It has the states, so they show again. It lacks the entity ST0 and the variables of the
	 * quantifiers: those conditions open with a gap, and the message says which ones to write again.
	 */
	@Test
	public void anEarlierFileOpensAndSaysWhatIsMissing() throws Exception {
		MultiEntityBayesianNetwork opened = UbfIO.getInstance().loadMebn(new File("src/test/resources/ConditionsBefore1_24.ubf"));
		assertEquals("( OperatorSpecies(s) = Absurd_Reading )", text(opened, "CX_species"));
		assertEquals("( \u00ac ( SensorReport(st) = Absurd_Reading ) )", text(opened, "CX_report"));
		statesAreTheNodes(opened, "CX_species", "CX_report");
		assertEquals("( IsOwnStarship(s) = true )", text(opened, "CX_true"));
		assertEquals("( IsOwnStarship(s) \u2227 ( \u00ac ( s = st ) ) )", text(opened, "CX_kept"));

		assertEquals("( s = \u2026 )", text(opened, "CX_ship"));
		assertEquals("( \u2203( \u2026 )IsOwnStarship(st))", text(opened, "CX_exists"));
		assertEquals("( \u00ac ( \u2200( \u2026 )( IsOwnStarship(s) \u2228 IsOwnStarship(st) )) )", text(opened, "CX_forall"));
		List<String> incomplete = new ArrayList<String>();
		for (ContextNode context : IncompleteConditions.in(opened)) {
			incomplete.add(context.getName());
		}
		assertEquals(Arrays.asList("CX_ship", "CX_exists", "CX_forall"), sorted(incomplete, "CX_ship", "CX_exists", "CX_forall"));
		String message = IncompleteConditions.message(opened);
		for (String name : incomplete) {
			assertTrue(message, message.contains(name) && message.contains("Ship_MFrag"));
		}
		assertFalse(message, message.contains("CX_kept"));
		assertTrue(message, message.contains("\n\n\u2022 CX_") && message.contains(": (s = \u2026)\n"));

		assertEquals(formulas(opened), formulas(saveAndOpen(opened))); // it stays incomplete; saving makes nothing up
	}

	/** The message in both languages. A long condition is cut with words, because the three dots mean that something is missing. */
	@Test
	public void theMessageIsInBothLanguages() throws Exception {
		NodeFormulaTree formula = equal(variable(model.s), gap());
		while (formula.getFormulaViewText().length() < 400) {
			formula = and(formula, model.is(model.own, model.s));
		}
		model.condition("Long", formula);
		Locale before = Locale.getDefault();
		try {
			Locale.setDefault(Locale.ENGLISH);
			String message = IncompleteConditions.message(model.mebn);
			assertTrue(message, message.startsWith("In this model, parts of conditions are missing.")
					&& message.contains("Long in Ship_MFrag: ((((") && message.contains(" (and more)\n\nWrite what is missing"));
			assertEquals("Incomplete conditions", IncompleteConditions.title());
			Locale.setDefault(new Locale("pt"));
			message = IncompleteConditions.message(model.mebn);
			assertTrue(message, message.startsWith("Neste modelo, faltam partes de condi\u00e7\u00f5es.")
					&& message.contains("Long em Ship_MFrag: ((((") && message.contains(" (e mais)\n\nEscreva o que falta"));
		} finally {
			Locale.setDefault(before);
		}
	}

	private static List<String> sorted(List<String> names, String... order) {
		List<String> ret = new ArrayList<String>(Arrays.asList(order));
		ret.retainAll(names);
		assertEquals(names.size(), ret.size());
		return ret;
	}

	/** A file of another program can have one variable and lack the second: the gap stays visible. */
	@Test
	public void aQuantifierThatLacksOneOfItsVariablesIsIncomplete() throws Exception {
		NodeFormulaTree formula = forAll(model.is(model.own, model.s), model.s, model.st);
		formula.getChildren().get(0).getChildren().get(1).setNodeVariable(null);
		model.condition("Half", formula);
		MultiEntityBayesianNetwork opened = saveAndOpen(model.mebn);
		assertEquals("( \u2200( s,\u2026 )IsOwnStarship(s))", text(opened, "Half"));
		assertEquals(1, IncompleteConditions.in(opened).size());
	}

	/** A condition that the user hasn't finished keeps what is there, each part in its place. */
	@Test
	public void anUnfinishedConditionKeepsItsParts() throws Exception {
		model.condition("Left", implies(gap(), model.is(model.own, model.s)));
		model.condition("Argument", model.is(model.own, null));
		model.condition("Blank", new NodeFormulaTree("formula", EnumType.FORMULA, EnumSubType.NOTHING, null));
		model.condition("NoFormula", exists(gap(), model.st));
		MultiEntityBayesianNetwork opened = saveAndOpen(model.mebn);
		assertEquals("( \u2026 \u2192 IsOwnStarship(s) )", text(opened, "Left"));
		assertEquals("IsOwnStarship(\u2026)", text(opened, "Argument"));
		assertEquals("( \u2203( st )\u2026)", text(opened, "NoFormula"));
		assertEquals(4, IncompleteConditions.in(opened).size());
	}

	/** Nothing is left out in silence: the save stops, says what and where, and the file is as it was. */
	@Test
	public void whatTheFileCannotHaveStopsTheSave() throws Exception {
		File file = new File(temporary.getRoot(), "Model.ubf");
		ContextNode context = model.condition("CX_bad", equal(variable(model.s), entity(model.st0)));
		UbfIO.getInstance().save(file, model.mebn);
		Map<String, String> before = contents(file.getParentFile());

		context.setFormulaTree(not(equal(variable(model.s), entity(model.ship)))); // an entity, not one of its instances
		assertRefused(file, "Starship");
		context.setFormulaTree(variable(model.s)); // a variable alone is no condition
		assertRefused(file, "Part: s.");
		context.setFormulaTree(equal(variable(model.s), entity(model.st0)));
		model.ship.removeInstance(model.st0);
		model.mebn.getObjectEntityContainer().removeEntityInstance(model.st0);
		assertRefused(file, "ST0");
		context.setFormulaTree(exists(model.is(model.own, model.s), model.st));
		model.mFrag.removeOrdinaryVariable(model.st);
		assertRefused(file, "st");
		assertEquals(before, contents(file.getParentFile()));
	}

	private void assertRefused(File file, String part) {
		try {
			UbfIO.getInstance().save(file, model.mebn);
			fail("saved without " + part);
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("CX_bad") && e.getMessage().contains("Ship_MFrag")
					&& e.getMessage().contains(part));
		}
	}

	/** An incomplete condition is neither true nor false: the question stops, and the message says which condition it is. */
	@Test
	public void anIncompleteConditionIsNeverAsked() throws Exception {
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		List<OVInstance> none = new ArrayList<OVInstance>();
		ContextNode blank = model.condition("CX_blank", new NodeFormulaTree("formula", EnumType.FORMULA, EnumSubType.NOTHING, null));
		ContextNode half = model.condition("CX_half", equal(variable(model.s), gap()));
		for (ContextNode context : new ContextNode[] { blank, half, new ContextNode("CX_new", model.mFrag) }) {
			for (int way = 0; way < 4; way++) {
				try {
					Object answer = way == 0 ? kb.evaluateContextNodeFormula(context, none)
							: way == 1 ? kb.evaluateSearchContextNodeFormula(context, none)
									: way == 2 ? kb.evaluateSingleSearchContextNodeFormula(context, none)
											: kb.evaluateMultipleSearchContextNodeFormula(Arrays.asList(context), none);
					fail(context.getName() + " was asked: " + answer);
				} catch (IncompleteConditionException e) {
					assertTrue(e.getMessage(), e.getMessage().contains(context.getName()) && e.getMessage().contains("Ship_MFrag"));
				}
			}
		}
	}

	/** The same with a real question and the default algorithm, for a condition about known variables and for one that needs a search. */
	@Test
	public void aQuestionStopsAtAnIncompleteCondition() throws Exception {
		ContextNode context = model.condition("CX_asked", not(equal(variable(model.s), variable(model.s))));
		assertNotNull(ask()); // a complete condition doesn't stop it, not even a false one
		for (NodeFormulaTree formula : Arrays.asList(equal(variable(model.s), gap()), equal(variable(model.st), gap()),
				or(model.is(model.own, model.s), gap()), exists(model.is(model.own, model.st)))) {
			context.setFormulaTree(formula);
			try {
				ask();
				fail("answered with " + formula.getFormulaViewText());
			} catch (IncompleteConditionException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("CX_asked") && e.getMessage().contains("Ship_MFrag"));
			}
		}
	}

	/** Asks for OperatorSpecies(ST0). */
	private SSBN ask() throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		MEBNQueryService service = new MEBNQueryService();
		return service.executeQuery(model.mebn, PowerLoomKB.getNewInstanceKB(), generator,
				Arrays.asList(service.createQuery(model.mebn, "OperatorSpecies", "ST0")));
	}

	private MultiEntityBayesianNetwork saveAndOpen(MultiEntityBayesianNetwork mebn) throws Exception {
		File file = new File(temporary.newFolder(), "Model.ubf");
		UbfIO.getInstance().save(file, mebn);
		return UbfIO.getInstance().loadMebn(file);
	}

	private static ContextNode context(MultiEntityBayesianNetwork mebn, String name) {
		return mebn.getMFragByName("Ship_MFrag").getContextNodeByName(name);
	}

	private static String text(MultiEntityBayesianNetwork mebn, String name) {
		return context(mebn, name).getFormulaTree().getFormulaViewText();
	}

	/** Every condition of the model by its context node, with the kind of each part and where it comes from. */
	private static Map<String, String> formulas(MultiEntityBayesianNetwork mebn) {
		Map<String, String> formulas = new TreeMap<String, String>();
		for (ContextNode context : mebn.getMFragByName("Ship_MFrag").getContextNodeList()) {
			formulas.put(context.getName(), describe(mebn, context.getFormulaTree()));
		}
		return formulas;
	}

	private static String describe(MultiEntityBayesianNetwork mebn, NodeFormulaTree part) {
		StringBuilder text = new StringBuilder(part.getTypeNode() + ":" + part.getSubTypeNode());
		Object value = part.getNodeVariable();
		if (value instanceof ResidentNodePointer) {
			assertSame(mebn.getDomainResidentNode(part.getName()), ((ResidentNodePointer) value).getResidentNode());
			text.append(' ').append(part.getName());
			for (OrdinaryVariable argument : ((ResidentNodePointer) value).getOrdinaryVariableArray()) {
				text.append(' ').append(argument == null ? null : name(mebn, argument));
			}
		} else if (part.getVariable() != null) {
			text.append(' ').append(name(mebn, part.getVariable()));
		} else if (part.getEntity() != null) {
			text.append(' ').append(value.getClass().getSimpleName()).append(' ').append(part.getEntity().getName());
		} else if (part.getMnemonic() != null) {
			text.append(' ').append(part.getMnemonic());
		}
		for (NodeFormulaTree child : part.getChildren()) {
			text.append(" [").append(describe(mebn, child)).append(']');
		}
		return text.toString();
	}

	private static String name(MultiEntityBayesianNetwork mebn, OrdinaryVariable variable) {
		assertTrue(mebn.getMFragByName("Ship_MFrag").getOrdinaryVariableList().contains(variable));
		return variable.getName();
	}

	private static Map<String, String> contents(File folder) throws IOException {
		Map<String, String> contents = new TreeMap<String, String>();
		for (File file : folder.listFiles()) {
			if (file.isFile()) {
				contents.put(file.getName(), new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
			}
		}
		return contents;
	}
}
