package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.mln.resources.Resources;
import unbbayes.prs.mln.resources.Resources_pt;

/**
 * The MLN window follows the interface language and its English is correct (issue #512). Before, every text
 * was hard-coded in English, with "Evidency File:", tabs called "tree" and "tree2", buttons such as
 * "Add Pred", and Parameters tool tips half in Portuguese. The window tests pin the default locale to
 * Portuguese or English and build the window on the event dispatch thread; on main they fail.
 */
public class MlnWindowTextsTest {

	private Locale saved;

	@Before
	public void saveLocale() {
		saved = Locale.getDefault();
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(saved);
	}

	@Test
	public void windowIsInPortuguese() throws Exception {
		Locale.setDefault(new Locale("pt", "BR"));
		List<String> texts = texts(build());
		for (String expected : new String[] { "Inferência", "Parâmetros", "Modelo", "Texto", "Arquivo de evidências: ",
				"Adicionar predicado", "Remover evidência", "Tipo de inferência: ", "Inferência MAP" }) {
			assertTrue(expected + " in " + texts, texts.contains(expected));
		}
	}

	@Test
	public void englishIsCorrectAndClear() throws Exception {
		Locale.setDefault(Locale.US);
		Janela window = build();
		List<String> texts = texts(window);
		for (String wrong : new String[] { "Evidency File: ", "tree", "tree2", "Add Pred", "Rmv Evid" }) {
			assertFalse(wrong + " in " + texts, texts.contains(wrong));
		}
		assertTrue(texts.contains("Evidence file: "));
		assertTrue(texts.contains("Add predicate"));
		assertTrue(texts.contains("Model"));
	}

	/** The Parameters tab's tool tips are all in the user's language, not half in Portuguese. */
	@Test
	public void parameterToolTipsFollowTheLanguage() throws Exception {
		Locale.setDefault(Locale.US);
		assertEquals("Maximum number of tries in WalkSAT.", toolTip(build(), "-maxTries"));
		Locale.setDefault(new Locale("pt", "BR"));
		assertEquals("Número máximo de tentativas no WalkSAT.", toolTip(build(), "-maxTries"));
	}

	/** Every English key has a Portuguese text. */
	@Test
	public void portugueseHasEveryKey() {
		assertEquals(new Resources().keySet(), new Resources_pt().keySet());
	}

	private static Janela build() throws Exception {
		Janela[] window = new Janela[1];
		SwingUtilities.invokeAndWait(() -> window[0] = new Janela());
		return window[0];
	}

	/** @return the texts of the labels, buttons, tabs and combo box items under {@code root} */
	private static List<String> texts(Container root) {
		List<String> texts = new ArrayList<>();
		for (Component c : root.getComponents()) {
			if (c instanceof JLabel) {
				texts.add(((JLabel) c).getText());
			} else if (c instanceof AbstractButton) {
				texts.add(((AbstractButton) c).getText());
			} else if (c instanceof JTabbedPane) {
				JTabbedPane tabs = (JTabbedPane) c;
				for (int i = 0; i < tabs.getTabCount(); i++) {
					texts.add(tabs.getTitleAt(i));
				}
			} else if (c instanceof JComboBox) {
				JComboBox<?> box = (JComboBox<?>) c;
				for (int i = 0; i < box.getItemCount(); i++) {
					texts.add(String.valueOf(box.getItemAt(i)));
				}
			}
			if (c instanceof Container) {
				texts.addAll(texts((Container) c));
			}
		}
		return texts;
	}

	private static String toolTip(Container root, String label) {
		for (Component c : root.getComponents()) {
			if (c instanceof JLabel && label.equals(((JLabel) c).getText())) {
				return ((JLabel) c).getToolTipText();
			}
			if (c instanceof Container) {
				String tip = toolTip((Container) c, label);
				if (tip != null) {
					return tip;
				}
			}
		}
		return null;
	}
}
