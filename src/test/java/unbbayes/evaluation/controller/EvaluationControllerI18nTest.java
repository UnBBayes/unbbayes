package unbbayes.evaluation.controller;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * #74: the validation messages of the evaluation dialog are in the language of the dialog.
 */
public class EvaluationControllerI18nTest {

	/**
	 * With nothing filled in (no sample size, no target, no evidence), the three validation
	 * messages are given in the dialog's language.
	 */
	@Test
	public void testValidationMessagesAreTranslated() throws Exception {
		assertValidationMessages(new GuiResources_pt(), "O tamanho da amostra deve ser maior que 0.",
				"Selecione pelo menos um nó alvo.", "Selecione pelo menos um nó de evidência.");
		assertValidationMessages(new GuiResources(), "Sample size has to be greater than 0.",
				"There must be at least one target node selected.",
				"There must be at least one evidence node selected.");
	}

	private static void assertValidationMessages(ResourceBundle resource, String... expected) throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(
				new File("src/test/resources/testCases/evaluation/WetGrass.xml"));
		EvaluationController controller = new EvaluationController(net, resource);
		try {
			controller.validateData();
			fail("expected an EvaluationException");
		} catch (EvaluationException e) {
			for (String message : expected) {
				assertTrue(e.getMessage(), e.getMessage().contains(message));
			}
		}
	}
}
