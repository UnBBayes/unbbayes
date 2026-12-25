package unbbayes.evaluation.controller;

import static org.junit.Assert.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFormattedTextField;
import javax.swing.JTable;
import javax.swing.table.TableModel;

import org.junit.Test;

import unbbayes.evaluation.gui.EvaluationPane;
import unbbayes.gui.EdtTestSupport;
import unbbayes.gui.resources.GuiResources;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The evaluation dialog names the target states that a condition rules out (#3846). In Asia, E is "yes" whenever L (lung cancer)
 * is, so with the condition L = yes the state "no" of E can't happen.
 */
public class EvaluationImpossibleStatesTest {

	@Test
	public void namesTheStateThatAConditionRulesOut() throws Throwable {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/testCases/asia.net").toURI()));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		EvaluationController[] controller = new EvaluationController[1];
		EdtTestSupport.runOnEdt(() -> controller[0] = new EvaluationController(net, new GuiResources()));

		assertEquals("Target states that can't happen: no. Left out of the PCC.", noteAfterARun(controller[0], "yes"));
		assertEquals("the line goes with the next results", "", noteAfterARun(controller[0], ""));
	}

	/** Runs the evaluation of E with the evidence X, and {@code condition} on L, as the Run button does. */
	private static String noteAfterARun(EvaluationController controller, String condition) throws Throwable {
		EvaluationPane pane = (EvaluationPane) controller.getView();
		EdtTestSupport.runOnEdt(() -> {
			TableModel input = all(pane, JTable.class).get(0).getModel();
			for (int row = 0; row < input.getRowCount(); row++) {
				if ("E".equals(input.getValueAt(row, 0))) {
					input.setValueAt(Boolean.TRUE, row, 1);
				} else if ("X".equals(input.getValueAt(row, 0))) {
					input.setValueAt(Boolean.TRUE, row, 2);
				} else if ("L".equals(input.getValueAt(row, 0))) {
					input.setValueAt(condition, row, 4);
				}
			}
			all(pane, JFormattedTextField.class).get(0).setValue(20000L);
		});
		controller.runEvaluation();
		EdtTestSupport.settle();
		String[] note = new String[1];
		EdtTestSupport.runOnEdt(() -> note[0] = pane.getImpossibleTargetStatesNote());
		return note[0];
	}

	private static <T> List<T> all(Container root, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component child : root.getComponents()) {
			if (type.isInstance(child)) {
				found.add(type.cast(child));
			} else if (child instanceof Container) {
				found.addAll(all((Container) child, type));
			}
		}
		return found;
	}
}
