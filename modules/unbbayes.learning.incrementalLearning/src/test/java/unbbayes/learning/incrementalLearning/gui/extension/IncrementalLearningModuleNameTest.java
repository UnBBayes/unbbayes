package unbbayes.learning.incrementalLearning.gui.extension;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The Tools menu item of the plug-in is the module's name, so it must follow the interface language (#545).
 */
public class IncrementalLearningModuleNameTest {

	private Locale saved;

	@Before
	public void portuguese() {
		saved = Locale.getDefault();
		// the module reads its resources when its class is first used, here
		Locale.setDefault(new Locale("pt", "BR"));
	}

	@After
	public void restore() {
		Locale.setDefault(saved);
	}

	@Test
	public void nameIsTranslated() {
		assertEquals("Aprendizagem Incremental", new IncrementalLearningModule().getName());
	}
}
