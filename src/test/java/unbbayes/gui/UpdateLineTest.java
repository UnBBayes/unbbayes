package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;

import org.junit.Test;

/** The band that <i>Beliefs</i> and the canvas of <i>Model</i> share: each of the two has only its own buttons. */
public class UpdateLineTest {

	private final ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final StringBuilder done = new StringBuilder();

	@Test
	public void theLineOfBeliefsHasUpdateACopyAndNothingThatTakesItAway() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			UpdateLine line = new UpdateLine(words, () -> done.append("here"), () -> done.append("copy"));
			line.setText("The beliefs are old.", "", "Update here", false);
			line.offerCopy(null);
			assertTrue(named(line, "updateCopy").isVisible());
			assertNull(named(line, "updateLineClose"));
			((AbstractButton) named(line, "updateCopy")).doClick(0);
			assertEquals("copy", done.toString());
		});
	}

	@Test
	public void theLineAboveTheCanvasHasItsCloseAndNeverUpdateACopy() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			UpdateLine line = UpdateLine.closable(words, () -> done.append("repair"), () -> done.append("close"));
			line.setNames("modelRefusal");
			line.offerCopy(null); // whatever was shown before
			line.setSentence("Not compiled", "Repair", "Repairs");
			assertNull(named(line, "updateCopy"));
			assertNull(named(line, "updateKeys"));
			((AbstractButton) named(line, "modelRefusalClose")).doClick(0);
			((AbstractButton) named(line, "modelRefusalButton")).doClick(0);
			assertEquals("closerepair", done.toString());
		});
	}

	private static Component named(Component in, String name) {
		if (name.equals(in.getName())) {
			return in;
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				Component found = named(child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
