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

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ContextNode;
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

	/** Each MFrag of the example, deleted from a fresh copy. */
	@Test
	public void forAnMFragItIsAskedExactlyWhenTheModelCouldNotBeSaved() throws Exception {
		int asked = 0;
		int mfrags = model.getDomainMFragList().size();
		for (int i = 0; i < mfrags; i++) {
			open();
			MFrag mfrag = model.getDomainMFragList().get(i);
			String question = FormulaQuestion.about(Collections.singleton(mfrag));
			new ModelController(model).removeMFrag(mfrag);
			assertEquals(mfrag.getName() + ": " + question, question == null, canBeSaved());
			asked += question == null ? 0 : 1;
		}
		assertTrue(asked + " of " + mfrags, asked > 0 && asked < mfrags);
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
