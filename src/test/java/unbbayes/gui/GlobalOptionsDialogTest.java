package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JRadioButton;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.io.NetIO;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * The Inference Algorithm tab of the Global Option dialog shows every algorithm name in
 * full and in the same order in every run (issue #532), as radio buttons (#552).
 */
public class GlobalOptionsDialogTest {

	@Test
	public void sortByNameListsAlgorithmsAlphabetically() {
		Map<JRadioButton, InferenceAlgorithmOptionPanel> unsorted =
				new HashMap<JRadioButton, InferenceAlgorithmOptionPanel>();
		for (String name : Arrays.asList("Junction tree", "bayes factor arc explanation", "Likelihood weighting",
				"Entropy-based arc explanation", "Gibbs sampling", "\u00c1rvore de Jun\u00e7\u00e3o")) {
			unsorted.put(new JRadioButton(name), null);
		}
		List<String> names = new ArrayList<String>();
		for (JRadioButton radio : GlobalOptionsDialog.sortByName(unsorted).keySet()) {
			names.add(radio.getText());
		}
		assertEquals("[\u00c1rvore de Jun\u00e7\u00e3o, bayes factor arc explanation, Entropy-based arc explanation, "
				+ "Gibbs sampling, Junction tree, Likelihood weighting]", names.toString());
	}

	@Test
	public void longAlgorithmNamesAreNotCut() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		final String[] failure = new String[1];
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(input));
				try {
					GlobalOptionsDialog dialog = new GlobalOptionsDialog(window.getNetworkController());
					for (String name : Arrays.asList("Junction tree (incremental)", "Junction tree with absortion",
							"Bayes factor arc explanation", "Entropy-based arc explanation")) {
						dialog.getAlgorithmRadioPanel().add(new JRadioButton(name));
					}
					dialog.setSize(550, 470);
					dialog.validate();
					dialog.doLayout();
					layoutAll(dialog);
					int firstX = dialog.getAlgorithmRadioPanel().getComponent(0).getX();
					for (Component c : dialog.getAlgorithmRadioPanel().getComponents()) {
						Dimension preferred = c.getPreferredSize();
						if (c.getX() != firstX) {
							failure[0] = "the algorithms are not in a single column";
							break;
						}
						if (c.getWidth() < preferred.width) {
							failure[0] = "'" + ((JRadioButton) c).getText() + "' is " + c.getWidth()
									+ " wide, needs " + preferred.width;
							break;
						}
					}
					dialog.dispose();
				} finally {
					EdtTestSupport.disposeAndSettle(window);
				}
			}
		});
		assertTrue(String.valueOf(failure[0]), failure[0] == null);
	}

	/**
	 * The algorithms are radio buttons, which show an empty circle when not selected: radio menu items showed only
	 * the selected one's dot, so the other choices looked like plain labels (#552).
	 */
	@Test
	public void algorithmsLookLikeChoices() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		final String[] failure = new String[1];
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(input));
				try {
					GlobalOptionsDialog dialog = new GlobalOptionsDialog(window.getNetworkController());
					Component[] choices = dialog.getAlgorithmRadioPanel().getComponents();
					if (choices.length == 0) {
						failure[0] = "no algorithm is listed";
					}
					for (Component c : choices) {
						if (!(c instanceof JRadioButton)) {
							failure[0] = c.getClass().getName() + " is not a radio button";
						}
					}
					dialog.dispose();
				} finally {
					EdtTestSupport.disposeAndSettle(window);
				}
			}
		});
		assertTrue(String.valueOf(failure[0]), failure[0] == null);
	}

	private static void layoutAll(Container container) {
		container.doLayout();
		for (Component c : container.getComponents()) {
			if (c instanceof Container) {
				layoutAll((Container) c);
			}
		}
	}
}
