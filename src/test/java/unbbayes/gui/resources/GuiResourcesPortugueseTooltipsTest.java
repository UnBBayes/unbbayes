package unbbayes.gui.resources;

import static org.junit.Assert.assertEquals;

import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

/**
 * Portuguese tooltips of the edit and compilation tool bars (issue #630, found by the influence diagrams
 * tutorial, #413): the decision node button lacked an accent ("variavel") and the button that removes the
 * evidence of the selected node used the third person ("Remove") instead of the infinitive of the others.
 */
public class GuiResourcesPortugueseTooltipsTest {

	/** @return the core's GUI resources in Portuguese */
	private static ResourceBundle portuguese() {
		return ResourceBundle.getBundle(GuiResources.class.getName(), new Locale("pt"));
	}

	/** The three "insert node" tooltips read alike: "Inserir variável de ...". */
	@Test
	public void insertDecisionVariableHasItsAccent() {
		ResourceBundle pt = portuguese();
		assertEquals("Inserir variável de decisão", pt.getString("decisionNodeInsertToolTip"));
		assertEquals("Inserir variável de utilidade", pt.getString("utilityNodeInsertToolTip"));
		assertEquals("Inserir variável de probabilidade", pt.getString("probabilisticNodeInsertToolTip"));
	}

	/** The remove-evidence tooltip uses the infinitive, as "Reiniciar as crenças" next to it does. */
	@Test
	public void removeEvidenceUsesTheInfinitive() {
		assertEquals("Remover a evidência do nó selecionado", portuguese().getString("removeEvidenceToolTip"));
	}
}
