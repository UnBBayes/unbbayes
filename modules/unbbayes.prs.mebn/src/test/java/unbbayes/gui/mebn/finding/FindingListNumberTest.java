package unbbayes.gui.mebn.finding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** The list of findings writes a number as the field and the answer do (#4206). */
public class FindingListNumberTest {

	@Test(timeout = 60000)
	public void aNumberInTheListFollowsTheLanguage() throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		Locale before = Locale.getDefault();
		Throwable[] thrown = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				list();
			} catch (Throwable e) {
				thrown[0] = e;
			} finally {
				Locale.setDefault(before);
			}
		});
		if (thrown[0] != null) {
			throw new AssertionError(thrown[0]);
		}
	}

	private void list() throws Exception {
		MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("Rooms");
		MEBNController controller = new MEBNController(model, new MEBNNetworkWindow(model));
		controller.getModelController().insertMFrag();
		ResidentNode node = controller.getModelController().insertResidentNode(10, 20);
		controller.getModelController().renameResidentNode(node, "Temperature");
		node.removeAllPossibleValues(); // a new node is boolean
		node.setNumber(new NodeNumber(NumericType.REAL));
		RandomVariableFinding finding = new RandomVariableFinding(node, new ObjectEntityInstance[0], NumberEntity.of(27.1), model);
		node.addRandomVariableFinding(finding);
		String text = finding.toString();

		RandomVariableFindingEdtitionPane pane = new RandomVariableFindingEdtitionPane(controller);
		pane.showRandomVariableInstanceListPane(node);
		JList<?> list = findings(pane);

		Locale.setDefault(Locale.US);
		assertEquals("Temperature()=27.1", written(list));
		Locale.setDefault(new Locale("pt", "BR"));
		assertEquals("Temperature()=27,1", written(list));
		assertEquals("what findings are compared by stays", text, finding.toString());
	}

	@SuppressWarnings("unchecked")
	private static <T> String written(JList<T> list) {
		return ((JLabel) list.getCellRenderer().getListCellRendererComponent(list, list.getModel().getElementAt(0), 0, false, false))
				.getText();
	}

	private static JList<?> findings(Container parent) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JList && ((JList<?>) child).getModel().getSize() > 0
					&& ((JList<?>) child).getModel().getElementAt(0) instanceof RandomVariableFinding) {
				return (JList<?>) child;
			}
			JList<?> found = child instanceof Container ? findings((Container) child) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
