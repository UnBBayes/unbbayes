package unbbayes.gui;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;

import javax.swing.JDialog;
import javax.swing.SwingUtilities;

import org.junit.Test;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

/** {@link WindowTimeLimit}: a test that waits for a window nobody answers ends, and says which window (#5119). */
public class WindowTimeLimitTest {

	@Test(timeout = 60000)
	public void closesAWindowThatNobodyAnswersAndNamesIt() throws Throwable {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		Statement waits = new Statement() {
			@Override
			public void evaluate() throws Throwable {
				SwingUtilities.invokeAndWait(() -> {
					JDialog dialog = new JDialog();
					dialog.setTitle("Nobody answers");
					dialog.setModal(true);
					dialog.setSize(200, 100);
					dialog.setVisible(true); // returns when it is closed
				});
			}
		};
		try {
			new WindowTimeLimit(2000).apply(waits, Description.createTestDescription(getClass(), "waits")).evaluate();
			fail("the test was to fail");
		} catch (AssertionError expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("\"Nobody answers\""));
		}
	}
}
