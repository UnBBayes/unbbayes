package unbbayes.io.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.LoadWarning;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * A condition says the same after a model is saved in text mode and opened, or the save stops and the old files stay (#3564). Before,
 * parts of conditions were lost without a word, and a model with &#8707; didn't open any more.
 */
public class ConditionsKeptOrNotSavedTextModeTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private ConditionModel model;
	private Locale locale;

	@Before
	public void make() throws Exception {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		model = new ConditionModel();
	}

	@After
	public void restore() {
		Locale.setDefault(locale);
	}

	private static UbfIO io() {
		return unbbayes.io.mebn.prowl2.UbfIO2Simple.getInstance();
	}

	/** What the files can hold is the same after opening, also deep inside, where the two sides could change places. */
	@Test
	public void whatTheFilesCanHoldIsTheSame() throws Exception {
		List<NodeFormulaTree> parts = new ArrayList<NodeFormulaTree>();
		for (int round = 0; round < 6; round++) { // a part belongs to one formula
			parts.add(model.is(model.own, model.s));
			parts.add(not(equal(variable(model.s), variable(model.st))));
		}
		model.condition("Node", model.is(model.own, model.st));
		model.condition("Equal", equal(variable(model.s), variable(model.st)));
		model.condition("Implies", implies(parts.get(1), parts.get(0)));
		model.condition("Turned", implies(parts.get(2), parts.get(3)));
		model.condition("Deep", not(and(or(parts.get(5), parts.get(4)), iff(parts.get(7), parts.get(6)))));
		model.condition("Deeper", iff(not(implies(not(parts.get(9)), parts.get(8))), implies(parts.get(10), not(parts.get(11)))));
		model.condition("State", equal(model.is(model.species, model.s), entity(model.state(model.species, "Klingon"))));
		NodeFormulaTree chosen = new NodeFormulaTree("Klingon", EnumType.OPERAND, EnumSubType.ENTITY,
				new StateLink(model.state(model.species, "Klingon"))); // as the formula editor makes it
		model.condition("Chosen", equal(model.is(model.species, model.s), chosen));
		model.condition("Ship", equal(variable(model.s), entity(model.st0)));
		model.condition("NoArgument", not(model.is(model.own, null)));
		model.condition("NothingYet", gap());
		model.condition("GapRight", implies(model.is(model.own, model.s), gap()));
		model.condition("GapLeft", implies(gap(), model.is(model.own, model.s))); // the empty place stays on its side
		Map<String, String> before = formulas(model.mebn);
		File file = new File(temporary.newFolder(), "My.ubf");
		io().saveMebn(file, model.mebn);
		UbfIO io = io();
		MultiEntityBayesianNetwork opened = io.loadMebn(file);
		assertEquals(before, formulas(opened));
		List<String> warnings = messages(io);
		assertEquals(warnings.toString(), 4, warnings.size()); // these were like that before the save
		for (String name : new String[] {"NoArgument", "NothingYet", "GapRight", "GapLeft"}) {
			assertTrue(name + warnings, warnings.toString().contains(name + " in Ship_MFrag"));
		}
		// the opened model can be saved again, over its own file and to a new one
		for (File again : new File[] {file, new File(temporary.newFolder(), "Again.ubf")}) {
			io.saveMebn(again, opened);
			assertEquals(again.getName(), before, formulas(io().loadMebn(again)));
		}
	}

	/** Each of these would lose something. No part of the files changes, and the message names the node and its MFrag. */
	@Test
	public void whatWouldBeLostStopsTheSave() throws Exception {
		File file = new File(temporary.newFolder(), "My.ubf");
		io().saveMebn(file, model.mebn);
		Map<String, byte[]> old = files(file.getParentFile());
		assertEquals(old.keySet().toString(), 2, old.size());
		Map<String, NodeFormulaTree> lost = new TreeMap<String, NodeFormulaTree>();
		lost.put("IsTrue", equal(model.is(model.own, model.s), entity(model.state(model.own, "true"))));
		lost.put("Exists", exists(model.is(model.own, model.st), model.st));
		lost.put("ForAll", forAll(implies(model.is(model.own, model.s), equal(variable(model.s), variable(model.st))), model.s, model.st));
		lost.put("Inside", not(and(model.is(model.own, model.s), exists(model.is(model.own, model.st), model.st))));
		lost.put("OnlyAVariable", variable(model.s));
		for (Map.Entry<String, NodeFormulaTree> condition : lost.entrySet()) {
			ContextNode context = model.condition(condition.getKey(), condition.getValue());
			String message = failingSave(file);
			assertTrue(message, message.contains(condition.getKey() + " in Ship_MFrag"));
			assertTrue(message, message.contains("The old file is as it was."));
			boolean isCondition = !condition.getKey().equals("OnlyAVariable"); // a variable alone can't be in a .ubf either
			assertEquals(message, isCondition, message.contains(".ubf"));
			if (isCondition) {
				assertUbfKeepsTheConditions();
			}
			assertSame(old, files(file.getParentFile()));
			model.mFrag.removeContextNode(context);
		}
		for (Map.Entry<String, NodeFormulaTree> condition : lost.entrySet()) {
			model.condition(condition.getKey(), condition.getValue());
		}
		String all = failingSave(file);
		for (String name : lost.keySet()) {
			assertTrue(all, all.contains(name + " in Ship_MFrag"));
		}
		for (ContextNode context : new ArrayList<ContextNode>(model.mFrag.getContextNodeList())) {
			if (context.getName().equals("OnlyAVariable")) {
				model.mFrag.removeContextNode(context);
			}
		}
		Locale.setDefault(new Locale("pt", "BR"));
		String portuguese = failingSave(file);
		assertTrue(portuguese, portuguese.contains("Exists em Ship_MFrag") && portuguese.contains("n\u00e3o foi salvo"));
		assertTrue(portuguese, portuguese.contains("O arquivo antigo est\u00e1 como estava.") && portuguese.contains("extens\u00e3o .ubf"));
		assertSame(old, files(file.getParentFile()));
	}

	/**
	 * PR-OWL 2, then a copy as UnBBayes' own .ubf, then PR-OWL 2 again over the first file. The copy takes the ontology from the
	 * model, and the new one has the same address: the saver took it for the old one, and the file couldn't be opened.
	 */
	@Test
	public void aCopyAsUbfDoesNotHarmTheNextSave() throws Exception {
		for (boolean withCondition : new boolean[] {false, true}) {
			if (withCondition) {
				model.condition("Implies", implies(model.is(model.own, model.s), model.is(model.own, model.st)));
			}
			Map<String, String> before = formulas(model.mebn);
			File file = new File(temporary.newFolder(), "My.ubf");
			UbfIO io = io(); // a window keeps one for all its saves
			io.saveMebn(file, model.mebn);
			File copy = new File(temporary.newFolder(), "Copy.ubf");
			UbfIO.getInstance().saveMebn(copy, model.mebn);
			assertEquals(before, formulas(UbfIO.getInstance().loadMebn(copy)));
			io.saveMebn(file, model.mebn);
			MultiEntityBayesianNetwork opened = io().loadMebn(file);
			assertEquals(before, formulas(opened));
			assertEquals(2, opened.getMFragByName("Ship_MFrag").getOrdinaryVariableList().size());
			assertEquals(3, opened.getMFragByName("Ship_MFrag").getResidentNodeList().size());
		}
	}

	/** After a save that stopped, the user repairs the condition, and the same model is saved. */
	@Test
	public void aRepairedModelIsSaved() throws Exception {
		File file = new File(temporary.newFolder(), "My.ubf");
		ContextNode context = model.condition("Repaired", exists(model.is(model.own, model.st), model.st));
		String message = failingSave(file);
		assertFalse(message, message.contains("old file")); // there is none
		assertEquals(0, file.getParentFile().list().length);
		context.setFormulaTree(implies(model.is(model.own, model.s), model.is(model.own, model.st)));
		io().saveMebn(file, model.mebn);
		assertEquals(formulas(model.mebn), formulas(io().loadMebn(file)));
	}

	/** A file that an earlier version wrote (conditions that lost parts): it opens, and each part that is missing keeps its place. */
	@Test
	public void anOldFileOpensAndNamesWhatIsMissing() throws Exception {
		File folder = temporary.newFolder();
		for (String name : new String[] {"OldConditions.ubf", "OldConditions.owl"}) {
			Files.copy(getClass().getResourceAsStream("/conditions/" + name), folder.toPath().resolve(name));
		}
		UbfIO io = io();
		Map<String, String> formulas = formulas(io.loadMebn(new File(folder, "OldConditions.ubf")));
		assertEquals("( \u2203( \u2026 )IsOwnStarship(st))", formulas.get("Exists"));
		assertEquals("( IsOwnStarship(s) = \u2026 )", formulas.get("IsTrue"));
		assertEquals("( IsOwnStarship(s) \u2192 \u2026 )", formulas.get("GapRight"));
		assertEquals("( \u2026 \u2192 IsOwnStarship(s) )", formulas.get("GapLeft"));
		assertEquals("( \u00ac ( IsOwnStarship(s) \u2227 ( \u2203( \u2026 )IsOwnStarship(st)) ) )", formulas.get("Inside"));
		assertEquals("( ( \u00ac ( s = st ) ) \u2192 IsOwnStarship(st) )", formulas.get("Whole"));
		List<String> warnings = messages(io);
		for (String name : new String[] {"Exists", "IsTrue", "GapRight", "GapLeft", "Inside", "NoArgument"}) {
			assertTrue(name + warnings, warnings.toString().contains(name + " in Ship_MFrag"));
		}
		assertFalse(warnings.toString(), warnings.toString().contains("Whole"));
		assertEquals(warnings.toString(), 6, warnings.size());
		assertTrue(warnings.get(0), warnings.get(0).contains("before you ask a question"));
	}

	/** The instances of an ordered type are made again after the conditions were read; a condition has the model's own (#3545). */
	@Test
	public void anInstanceWithAnOrderFollowsItsNewName() throws Exception {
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
		model.condition("Time", equal(variable(t), entity(last)));
		File file = new File(temporary.newFolder(), "My.ubf");
		io().saveMebn(file, model.mebn);
		MultiEntityBayesianNetwork opened = io().loadMebn(file);
		Object inCondition = opened.getDomainMFragList().get(0).getContextNodeList().get(0).getFormulaTree().getChildren().get(1)
				.getNodeVariable();
		org.junit.Assert.assertSame(opened.getObjectEntityContainer().getEntityInstanceByName("T3"), inCondition);
	}

	/** What the message advises is true: UnBBayes' own format has the same conditions after it is opened again. */
	private void assertUbfKeepsTheConditions() throws Exception {
		File ubf = new File(temporary.newFolder(), "Own.ubf");
		UbfIO.getInstance().saveMebn(ubf, model.mebn);
		assertEquals(formulas(model.mebn), formulas(UbfIO.getInstance().loadMebn(ubf)));
	}

	private String failingSave(File file) throws Exception {
		try {
			io().saveMebn(file, model.mebn);
		} catch (IOException e) {
			return e.getMessage();
		}
		fail("a part of a condition was lost without a word: " + formulas(model.mebn));
		return null;
	}

	private static List<String> messages(UbfIO io) {
		List<String> messages = new ArrayList<String>();
		for (LoadWarning warning : io.getLoadWarnings()) {
			messages.add(warning.getMessage());
		}
		return messages;
	}

	private static Map<String, String> formulas(MultiEntityBayesianNetwork mebn) {
		Map<String, String> formulas = new TreeMap<String, String>();
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			for (ContextNode context : mFrag.getContextNodeList()) {
				NodeFormulaTree formula = context.getFormulaTree();
				boolean isNothing = formula.getNodeVariable() == null && formula.getChildren().isEmpty();
				formulas.put(context.getName(), isNothing ? "" : formula.getFormulaViewText().replace("op_1", "\u2026"));
			}
		}
		return formulas;
	}

	private static Map<String, byte[]> files(File folder) throws IOException {
		Map<String, byte[]> files = new TreeMap<String, byte[]>();
		for (File file : folder.listFiles()) {
			files.put(file.getName(), Files.readAllBytes(file.toPath()));
		}
		return files;
	}

	private static void assertSame(Map<String, byte[]> expected, Map<String, byte[]> actual) {
		assertEquals(expected.keySet(), actual.keySet());
		for (Map.Entry<String, byte[]> file : expected.entrySet()) {
			assertArrayEquals(file.getKey(), file.getValue(), actual.get(file.getKey()));
		}
	}
}
