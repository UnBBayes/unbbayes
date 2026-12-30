package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Before;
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

/**
 * The question before a node is deleted that a formula names (#3245). For an MFrag it is asked exactly when the model couldn't
 * be saved; for a variable also when the save works and writes a formula with a gap.
 */
public class FormulaQuestionTest {

	private static final File STARTREK = new File("../../examples/mebn/StarTrek/StarTrek.ubf");
	private static final String LICITACAO = "../../examples/mebn/CGU/Licitacao.ubf";
	private static final String LAHORE = "../../examples/mebn/LahoreBombing/LahoreBombing33.ubf";
	private static final String FRAUD = "../../examples/mebn/CGU/FraudInPublicProcurement-v02.ubf";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;

	@Before
	public void open() throws Exception {
		model = UbfIO.getInstance().loadMebn(STARTREK);
	}

	private boolean canBeSaved() {
		try {
			UbfIO.getInstance().save(new File(folder.newFolder(), "My.ubf"), model);
			return true;
		} catch (Exception e) {
			assertTrue(String.valueOf(e.getMessage()), String.valueOf(e.getMessage()).contains("formula"));
			return false;
		}
	}

	@Test
	public void itNamesTheContextNodesToRepair() {
		ResidentNode zone = model.getDomainResidentNode("StarshipZone");
		List<ContextNode> naming = new ArrayList<ContextNode>();
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				if (context.getFormulaTree().getNamedNodes().contains(zone)) {
					naming.add(context);
				}
			}
		}
		assertFalse(naming.isEmpty());
		String question = FormulaQuestion.about(Collections.singleton(zone));
		assertEquals(question, naming.size() + 3, question.split("\n").length);
		for (ContextNode context : naming) {
			assertTrue(question, question.contains("- " + context.getName() + " in " + context.getMFrag().getName() + ": "));
		}
		List<Object> together = new ArrayList<Object>(naming);
		together.add(zone);
		assertNull("the formulas go too", FormulaQuestion.about(together));
		assertNull("nothing names a context node", FormulaQuestion.about(naming));
		assertNull(FormulaQuestion.about(Collections.emptyList()));
	}

	/**
	 * Each MFrag of the example, deleted from a fresh copy. The question says that the model may not be saved exactly when it can't
	 * be. Without a question, every input node that stays says what it said before (#3384).
	 */
	@Test
	public void forAnMFragItIsAskedWhenTheModelCouldNotBeSavedOrAnInputNodeIsEmptied() throws Exception {
		Map<String, String> before = texts(model);
		int asked = 0;
		int inputs = 0;
		int mfrags = model.getDomainMFragList().size();
		for (int i = 0; i < mfrags; i++) {
			open();
			MFrag mfrag = model.getDomainMFragList().get(i);
			String question = FormulaQuestion.about(Collections.singleton(mfrag));
			new ModelController(model).removeMFrag(mfrag);
			boolean stops = question != null && question.contains("may not be saved");
			assertEquals(mfrag.getName() + ": " + question, !stops, canBeSaved());
			asked += stops ? 1 : 0;
			boolean emptied = false;
			for (MFrag other : model.getDomainMFragList()) {
				for (InputNode input : other.getInputNodeList()) {
					emptied |= !before.get(other.getName() + "." + input.getName()).equals(input.getLabel());
				}
			}
			assertEquals(mfrag.getName() + ": " + question, emptied, question != null && question.contains("input nodes stand for"));
			inputs += emptied ? 1 : 0;
		}
		assertTrue(asked + " of " + mfrags, asked > 0 && asked < mfrags);
		assertTrue(inputs + " of " + mfrags, inputs > 0 && inputs < mfrags);
	}

	/** The save doesn't stop the user then, so the question is the only warning, and it can't say that the save will fail. */
	@Test
	public void itIsAskedForAVariableThoughTheModelCanBeSaved() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File(LICITACAO));
		MFrag mfrag = model.getMFragByName("SocioLaranjaMF");
		OrdinaryVariable company = mfrag.getOrdinaryVariableByName("emp");
		String question = FormulaQuestion.about(Collections.singleton(company));
		assertTrue(question, question.contains("Socio(emp) = soc"));
		assertTrue(question, question.contains("may not be saved"));
		new ModelController(model).delete(company);
		assertTrue(canBeSaved());
		boolean gap = false;
		for (ContextNode context : mfrag.getContextNodeList()) {
			gap |= context.getFormulaTree().getFormulaViewText().contains("Socio()");
		}
		assertTrue("the formula has lost its argument", gap);
	}

	/** What the window shows: each formula and each input node, by MFrag and name. */
	private static Map<String, String> texts(MultiEntityBayesianNetwork shown) {
		Map<String, String> texts = new TreeMap<String, String>();
		for (MFrag mfrag : shown.getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				texts.put(mfrag.getName() + "." + context.getName(), context.getLabel());
				assertEquals(context.getFormulaTree().getFormulaViewText(), context.getLabel());
			}
			for (InputNode input : mfrag.getInputNodeList()) {
				texts.put(mfrag.getName() + "." + input.getName(), input.getLabel());
			}
		}
		return texts;
	}

	private void theFileHasWhatTheWindowShows() throws Exception {
		File file = new File(folder.newFolder(), "My.ubf");
		UbfIO.getInstance().save(file, model);
		assertEquals(texts(model), texts(UbfIO.getInstance().loadMebn(file)));
	}

	/** The formulas of other MFrags don't name the variable, but they lose an argument with it (#3323). */
	@Test
	public void itIsAskedForAnArgumentThatOtherMFragsLose() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File(LAHORE));
		OrdinaryVariable plan = variable("IsTarget", "pln");
		String question = FormulaQuestion.about(Collections.singleton(plan));
		assertTrue(question, question.contains("pln is an argument of "));
		assertTrue(question, question.contains(" in PlanExecutionMFrag: ") && question.contains("IsTarget(vn,pln)"));
		assertTrue(texts(model).toString(), texts(model).toString().contains("IsTarget(vn,pln)"));
		new ModelController(model).delete(plan);
		String after = texts(model).toString();
		assertTrue(after, after.contains("IsTarget(vn)") && !after.contains("IsTarget(vn,pln)"));
		theFileHasWhatTheWindowShows();
	}

	/** The window went on showing the old text, and only the file had an empty node (#3384). */
	@Test
	public void anInputNodeIsEmptyWithoutTheMFragOfItsNode() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File(FRAUD));
		MFrag person = model.getMFragByName("PersonalInfo_MFrag");
		InputNode related = input("ChangeCommittee_MFrag", "IX4");
		assertEquals("AreRelated(member,person)", related.getLabel());
		String question = FormulaQuestion.about(Collections.singleton(person));
		assertTrue(question, question.contains("- IX4 in ChangeCommittee_MFrag: AreRelated(member,person)"));
		new ModelController(model).removeMFrag(person);
		assertNull(related.getInputInstanceOf());
		assertEquals(" ", related.getLabel());
		theFileHasWhatTheWindowShows();
	}

	@Test
	public void anInputNodeIsEmptyWithoutItsNode() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File(FRAUD));
		ResidentNode related = model.getDomainResidentNode("AreRelated");
		String question = FormulaQuestion.about(Collections.singleton(related));
		assertTrue(question, question.contains("AreRelated,\nand will be empty:\n"));
		assertTrue(question, question.contains("- IX4 in ChangeCommittee_MFrag: AreRelated(member,person)"));
		List<Object> together = new ArrayList<Object>(model.getMFragByName("ChangeCommittee_MFrag").getInputNodeList());
		together.add(related);
		question = FormulaQuestion.about(together);
		assertFalse("it goes too", question != null && question.contains("IX4 in ChangeCommittee_MFrag"));
		new ModelController(model).delete(related);
		assertEquals(" ", input("ChangeCommittee_MFrag", "IX4").getLabel());
		theFileHasWhatTheWindowShows();
	}

	/** Of two input nodes that say the same, one gets another node: deleting the first node must not forget that one. */
	@Test
	public void ofTwoTwinInputNodesTheRightOneIsForgotten() throws Exception {
		MFrag danger = model.getMFragByName("DangerToSelf_MFrag");
		ResidentNode species = model.getDomainResidentNode("OperatorSpecies");
		InputNode first = new InputNode("First", danger);
		InputNode second = new InputNode("Second", danger);
		for (InputNode input : Arrays.asList(first, second)) {
			danger.addInputNode(input);
			input.setInputInstanceOf(species);
		}
		assertEquals(first.getLabel(), second.getLabel());
		second.setInputInstanceOf(model.getDomainResidentNode("StarshipClass"));
		assertTrue(first.getLabel(), first.getLabel().startsWith("OperatorSpecies"));
		new ModelController(model).delete(species);
		assertNull(first.getInputInstanceOf());
		assertTrue(second.getLabel(), second.getLabel().startsWith("StarshipClass"));
	}

	private InputNode input(String mfrag, String name) {
		return model.getMFragByName(mfrag).getInputNodeList().stream().filter(input -> input.getName().equals(name)).findFirst().get();
	}

	/** The first of two arguments goes: the second one has to stay, not the first. Input nodes are cut in the same way. */
	@Test
	public void theArgumentThatGoesIsTheRightOne() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File(FRAUD));
		OrdinaryVariable person = variable("IsFrontFor", "person");
		String question = FormulaQuestion.about(Collections.singleton(person));
		assertTrue(question, question.contains(" in CompetitionCompromised_MFrag: IsFrontFor(person1,enterprise1)"));
		new ModelController(model).delete(person);
		assertTrue(texts(model).toString(), texts(model).containsValue("IsFrontFor(enterprise1)"));
		theFileHasWhatTheWindowShows();

		OrdinaryVariable enterprise = variable("IsParticipantIn", "enterprise");
		question = FormulaQuestion.about(Collections.singleton(enterprise));
		assertTrue(question, question.contains("The model can still be saved"));
		assertFalse(question, question.contains("may not be saved"));
		new ModelController(model).delete(enterprise);
		assertEquals("IsParticipantIn(procurement)", model.getMFragByName("DoFurtherInvestigation_MFrag").getContextNodeList()
				.stream().map(ContextNode::getLabel).filter(text -> text.startsWith("IsParticipantIn")).findFirst().get());
		theFileHasWhatTheWindowShows();
	}

	/** The panel's button takes the argument off one node; the variable stays in its MFrag (#3406). */
	@Test
	public void anArgumentTakenOffANodeGoesFromEveryFormula() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File(FRAUD));
		ResidentNode front = model.getDomainResidentNode("IsFrontFor");
		OrdinaryVariable person = variable("IsFrontFor", "person");
		String question = FormulaQuestion.aboutArgument(front, person);
		assertTrue(question, question.startsWith("person is an argument of IsFrontFor.\n"));
		assertTrue(question, question.contains(" in CompetitionCompromised_MFrag: IsFrontFor(person1,enterprise1)"));
		assertTrue(question, question.contains("The model can still be saved"));
		front.removeArgument(person);
		assertTrue(texts(model).toString(), texts(model).containsValue("IsFrontFor(enterprise1)"));
		assertTrue(front.getMFrag().getOrdinaryVariableList().contains(person));
		theFileHasWhatTheWindowShows();

		ResidentNode participant = model.getDomainResidentNode("IsParticipantIn");
		participant.removeArgument(variable("IsParticipantIn", "enterprise"));
		assertTrue(texts(model).toString(), texts(model).containsValue("IsParticipantIn(procurement)"));
		assertFalse(texts(model).toString(), texts(model).toString().contains("IsParticipantIn(enterprise"));
		theFileHasWhatTheWindowShows();
	}

	/** Input nodes lost all their arguments, and only the file showed the formula's empty place (#3406). */
	@Test
	public void aNewArgumentLeavesTheOthersInEveryFormula() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File(FRAUD));
		for (String name : Arrays.asList("IsFrontFor", "IsParticipantIn")) {
			ResidentNode node = model.getDomainResidentNode(name);
			OrdinaryVariable extra = new OrdinaryVariable("extra" + name, node.getOrdinaryVariableList().get(0).getValueType(),
					node.getMFrag());
			node.getMFrag().addOrdinaryVariable(extra);
			node.addArgument(extra, true);
		}
		String after = texts(model).toString();
		assertTrue(after, after.contains("IsFrontFor(person1,enterprise1, )"));
		assertTrue(after, after.contains("IsParticipantIn(enterprise1,procurement,\u2026)"));
		theFileHasWhatTheWindowShows();

		// taking it off again gives the model of before
		Map<String, String> whole = texts(UbfIO.getInstance().loadMebn(new File(FRAUD)));
		for (String name : Arrays.asList("IsFrontFor", "IsParticipantIn")) {
			model.getDomainResidentNode(name).removeArgument(variable(name, "extra" + name));
		}
		assertEquals(whole, texts(model));
		theFileHasWhatTheWindowShows();
	}

	/**
	 * For each variable of the example: without a question, no formula changes, and no input node that doesn't have the variable
	 * itself. One that has it gets a gap there, which isn't asked.
	 */
	@Test
	public void withoutAQuestionNothingElseChanges() throws Exception {
		int asked = 0;
		int variables = 0;
		for (int i = 0; i < model.getDomainMFragList().size(); i++) {
			for (int j = 0; j < model.getDomainMFragList().get(i).getOrdinaryVariableList().size(); j++) {
				MultiEntityBayesianNetwork whole = model;
				open();
				OrdinaryVariable variable = model.getDomainMFragList().get(i).getOrdinaryVariableList().get(j);
				boolean question = FormulaQuestion.about(Collections.singleton(variable)) != null;
				new ModelController(model).delete(variable);
				Map<String, String> before = texts(whole);
				Map<String, String> after = texts(model);
				for (InputNode input : whole.getDomainMFragList().get(i).getInputNodeList()) {
					if (input.getOrdinaryVariableList().contains(variable)) {
						before.remove(input.getMFrag().getName() + "." + input.getName());
						after.remove(input.getMFrag().getName() + "." + input.getName());
					}
				}
				assertTrue(variable.toString(), question || before.equals(after));
				asked += question ? 1 : 0;
				variables++;
				model = whole;
			}
		}
		assertTrue(asked + " of " + variables, asked > 0 && asked < variables);
		for (MFrag mfrag : model.getDomainMFragList()) {
			assertNull(FormulaQuestion.about(mfrag.getInputNodeList()));
		}
	}

	private OrdinaryVariable variable(String resident, String name) {
		return model.getDomainResidentNode(resident).getOrdinaryVariableByName(name);
	}

	@Test
	public void bothLanguagesHaveTheTexts() {
		List<Map<String, String>> languages = new ArrayList<Map<String, String>>();
		for (Object[][] contents : Arrays.asList(new unbbayes.gui.mebn.resources.Resources().getContents(),
				new unbbayes.gui.mebn.resources.Resources_pt().getContents())) {
			Map<String, String> texts = new HashMap<String, String>();
			for (Object[] entry : contents) {
				texts.put((String) entry[0], String.valueOf(entry[1]));
			}
			languages.add(texts);
		}
		for (String key : Arrays.asList("deletedNodeInFormulas", "formulaOfContextNode", "moreFormulas", "deleteAndRepair",
				"deletedArgument", "deleteAndShorten", "deletedNodeOfInputs",
				"deleteAnyway", "cancelDeleting")) {
			for (Map<String, String> texts : languages) {
				assertNotNull(key, texts.get(key));
			}
			assertEquals(key, languages.get(0).get(key).contains("{0}"), languages.get(1).get(key).contains("{0}"));
		}
		String line = MessageFormat.format(languages.get(1).get("formulaOfContextNode"), "CX1", "A_MFrag", "( a = b )");
		assertEquals("- CX1 em A_MFrag: ( a = b )", line);
	}
}
