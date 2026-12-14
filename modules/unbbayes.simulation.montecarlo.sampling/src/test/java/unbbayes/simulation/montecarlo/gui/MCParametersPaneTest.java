package unbbayes.simulation.montecarlo.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Dialog;
import java.awt.GraphicsEnvironment;
import java.util.ResourceBundle;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.simulation.montecarlo.resources.MCResources;

/**
 * The sample size window of the three sampling plug-ins (#552): a small modal dialog owned by the UnBBayes window,
 * which its controller shows after adding its listener, and whose label has no space before the colon.
 */
public class MCParametersPaneTest {

	@Test
	public void isAModalDialogOwnedByTheMainWindow() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		final Object[] result = new Object[3];
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				JFrame owner = new JFrame("owner");
				MCParametersPane pane = new MCParametersPane(owner);
				result[0] = pane.getOwner() == owner;
				result[1] = pane.getModalityType();
				result[2] = pane.isVisible(); // the constructor no longer shows it
				pane.dispose();
				owner.dispose();
			}
		});
		assertTrue("owned by the UnBBayes window", (Boolean) result[0]);
		assertSame(Dialog.ModalityType.APPLICATION_MODAL, result[1]);
		assertFalse("not shown before its controller adds the OK listener", (Boolean) result[2]);
	}

	@Test
	public void sampleSizeLabelHasNoSpaceBeforeTheColon() {
		for (String language : new String[] { "en", "pt" }) {
			ResourceBundle bundle = ResourceBundle.getBundle(MCResources.class.getName(),
					new java.util.Locale(language), ResourceBundle.Control.getNoFallbackControl(
							ResourceBundle.Control.FORMAT_DEFAULT));
			String label = bundle.getString("sampleSizeLbl");
			assertTrue(language + ": " + label, label.endsWith(":"));
			assertFalse(language + ": " + label, label.endsWith(" :"));
		}
		assertEquals("Sample size:", ResourceBundle.getBundle(MCResources.class.getName(), java.util.Locale.ROOT,
				ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT))
				.getString("sampleSizeLbl"));
	}
}
