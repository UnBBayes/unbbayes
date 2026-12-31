package unbbayes.gui.mebn.finding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.Test;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.resources.Resources;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;

/**
 * The classic form stays open after a finding was added. Typing other numbers there changed the finding that the node had, without a
 * word; now they are refused (#3873).
 */
public class SecondFindingWindowTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	/** What the timer types into the questions, and the messages that it read. */
	private final Deque<String> typed = new ArrayDeque<String>();
	private final List<String> messages = new ArrayList<String>();

	@Test(timeout = 60000)
	public void otherNumbersInTheSameFormAreRefused() throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		Throwable[] thrown = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> { // as the program does; see ImpossibleFindingsWindowTest
			Timer reader = new Timer(20, e -> answer());
			reader.start();
			try {
				addTwice();
			} catch (Throwable e) {
				thrown[0] = e;
			} finally {
				reader.stop();
			}
		});
		if (thrown[0] != null) {
			throw new AssertionError(thrown[0]);
		}
	}

	private void addTwice() throws Exception {
		MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		MEBNController controller = new MEBNController(model, new MEBNNetworkWindow(model));
		controller.setToIncludeSoftEvidences(true);
		ResidentNode node = model.getDomainResidentNode("StarshipClass");

		RandomVariableFindingEdtitionPane pane = new RandomVariableFindingEdtitionPane(controller);
		pane.showRandomVariableEditionPane(node);
		all(pane, JComboBox.class).get(0).setSelectedIndex(1); // the first entity, after an empty line
		JComboBox<?> values = all(pane, JComboBox.class).get(1);
		values.setSelectedIndex(values.getItemCount() - 1); // likelihood
		String tip = ResourceBundle.getBundle(Resources.class.getName()).getString("addFindingTip");
		JButton add = all(pane, JButton.class).stream().filter(one -> tip.equals(one.getToolTipText())).findFirst().get();

		typed.add("0.1,0.2,0.3,0.4,0.5,0.6");
		add.doClick();
		assertEquals("no message", Arrays.asList(), messages);
		typed.add("0.6,0.5,0.4,0.3,0.2,0.1");
		add.doClick();
		assertEquals(messages.toString(), 1, messages.size());
		String ship = node.getRandomVariableFindingList().get(0).getArguments()[0].getName();
		assertEquals(ship + " already has uncertain evidence. Remove it first.", messages.get(0));
		assertEquals(1, node.getRandomVariableFindingList().size());
		assertEquals("the first numbers stay", Arrays.asList(.1f, .2f, .3f, .4f, .5f, .6f),
				((SoftEvidenceEntity) node.getRandomVariableFindingList().get(0).getState()).getSoftEvidence());
	}

	/** Types into a question, or reads a message, and closes it. */
	private void answer() {
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog && window.isShowing()) {
				for (JOptionPane option : all((JDialog) window, JOptionPane.class)) {
					if (option.getWantsInput()) {
						option.setInputValue(typed.remove()); // what its OK button does with the text
					} else {
						messages.add(String.valueOf(option.getMessage()));
					}
					window.dispose();
				}
			}
		}
	}

	private static <T> List<T> all(Container parent, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component child : parent.getComponents()) {
			if (type.isInstance(child)) {
				found.add(type.cast(child));
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, type));
			}
		}
		return found;
	}
}
