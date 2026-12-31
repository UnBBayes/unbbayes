package unbbayes.gui.oobn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.KeyboardFocusManager;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.oobn.impl.DefaultOOBNClass;

/** The panel of the new window has no fields for the nodes of an OOBN class, so their editor keeps the row (#4851). */
public class OobnRowInNewWindowTest {

	@Test
	public void theClassEditorKeepsTheRowWithTheName() throws Exception {
		String before = System.getProperty("unbbayes.window");
		System.setProperty("unbbayes.window", "new");
		try {
			SwingUtilities.invokeAndWait(() -> assertTrue("the row shows", OOBNClassWindow
					.newInstance(DefaultOOBNClass.newInstance("Test")).getNetWindowEdition().getJtbState().isVisible()));
		} finally {
			if (before == null) {
				System.clearProperty("unbbayes.window");
			} else {
				System.setProperty("unbbayes.window", before);
			}
		}
	}

	/** Save asks the class's window for what is typed, although that window keeps its pane to itself (#5054). */
	@Test
	public void whatIsTypedInTheRowIsAppliedBeforeSaving() throws Exception {
		String before = System.getProperty("unbbayes.window");
		System.setProperty("unbbayes.window", "new");
		KeyboardFocusManager old = KeyboardFocusManager.getCurrentKeyboardFocusManager();
		try {
			SwingUtilities.invokeAndWait(() -> {
				DefaultOOBNClass oobnClass = DefaultOOBNClass.newInstance("Test");
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("A");
				node.appendState("yes");
				node.getProbabilityFunction().addVariable(node);
				oobnClass.addNode(node);
				OOBNClassWindow window = OOBNClassWindow.newInstance(oobnClass);
				final JTextField description = window.getTxtDescription();
				window.getGraphPane().showCPT(node);
				// a test gets no keyboard, so the field is told that it has it
				KeyboardFocusManager.setCurrentKeyboardFocusManager(new DefaultKeyboardFocusManager() {
					@Override
					public Component getFocusOwner() {
						return description;
					}
				});
				description.setText("Typed");
				try { // the step Save takes first
					java.lang.reflect.Method apply = unbbayes.gui.NetworkWindow.class.getDeclaredMethod("applyTypedText");
					apply.setAccessible(true);
					apply.invoke(window);
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
				assertEquals("Typed", node.getDescription());
			});
		} finally {
			KeyboardFocusManager.setCurrentKeyboardFocusManager(old);
			if (before == null) {
				System.clearProperty("unbbayes.window");
			} else {
				System.setProperty("unbbayes.window", before);
			}
		}
	}
}
