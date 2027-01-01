package unbbayes.gui.mebn.extension.kb.triplestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTextField;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources;
import unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources_pt;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBase;

/** The settings of the triplestore, in the options (#2217). */
public class TriplestoreOptionPanelBuilderTest {

	private final Locale before = Locale.getDefault();

	@Before
	public void inEnglish() {
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void leaveTheLanguageAlone() {
		Locale.setDefault(before);
	}

	private static TriplestoreOptionPanelBuilder options() {
		TriplestoreOptionPanelBuilder options = new TriplestoreOptionPanelBuilder();
		options.setKB(new TriplestoreKnowledgeBase());
		return options;
	}

	/** A change of theme used to clear the address. */
	@Test
	public void aChangeOfThemeKeepsTheAddress() {
		TriplestoreOptionPanelBuilder options = options();
		JTextField address = (JTextField) find(options, "DatabaseURL");
		address.setText("http://localhost:7200/");
		options.updateUI();
		assertSame(address, find(options, "DatabaseURL"));
		assertEquals("http://localhost:7200/", address.getText());
	}

	/** <i>Connect…</i> of the <i>Ask</i> panel goes to the field that the failure names (#5024). */
	@Test
	public void theFieldThatConnectGoesToIsThere() {
		String field = new unbbayes.prs.mebn.kb.extension.triplestore.NotConnectedException().getOptionsField();
		assertTrue(find(options(), field) instanceof JTextField);
	}

	@Test
	public void theStateIsInWords() {
		TriplestoreOptionPanelBuilder options = options();
		JLabel status = (JLabel) find(options, "Status");
		assertEquals("Triplestore: not connected", status.getText());
		options.update(true);
		assertEquals("Triplestore: connected", status.getText());
		options.update(false);
		assertEquals("Triplestore: not connected", status.getText());
	}

	/** The window showed only the error's own text, which can be empty. */
	@Test
	public void aFailedConnectionSaysWhatToDo() {
		String whatToDo = "Couldn't connect to the triplestore. Check the URL and the repository name.";
		assertEquals(whatToDo, options().connectionError(new Exception()));
		assertEquals(whatToDo, options().connectionError(new Exception(" ")));
		assertEquals(whatToDo + "\nThe system says: it's {closed}", options().connectionError(new Exception("it's {closed}")));
	}

	@Test
	public void theWordsAreInBothLanguages() {
		assertEquals(new Resources().keySet(), new Resources_pt().keySet());
		assertFalse(new Resources().getString("ConnectionSuccessfull").contains("sucess"));
		Locale.setDefault(new Locale("pt"));
		assertEquals("Conectar", ((AbstractButton) find(options(), "Connect")).getText());
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
