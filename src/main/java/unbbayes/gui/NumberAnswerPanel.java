package unbbayes.gui;

import java.awt.BorderLayout;

import javax.swing.JPanel;

import unbbayes.actions.NumericNodes;
import unbbayes.controller.SENController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * What is believed about one number of a compiled network, to look at only (#4203): its curve with the one from before any evidence, its average,
 * <i>9 of 10 cases</i>, the chance of a value or more, and, if the answer is close and not exact, \u2248 with the reason. It is the panel of
 * Core's own window about a number, without the question what the user knows about it: nothing can be observed here.
 * <p>
 * It is for a program that enters findings in its own way, as MEBN does. Put it where there is room, call {@link #showNumber} for the number to
 * show and {@link #refresh} after each calculation; a number that takes longer to calculate appears by itself. Use it on the event thread.
 *
 * @since 5.0
 */
public final class NumberAnswerPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient SENController controller;
	private final KnownPanel panel;

	/** @param controller of the network whose numbers are shown; its network is compiled before {@link #showNumber} */
	public NumberAnswerPanel(SENController controller) {
		super(new BorderLayout());
		this.controller = controller;
		this.panel = KnownPanel.toLookAt(controller, this::revalidate);
		setOpaque(false);
		panel.setVisible(false);
		add(panel, BorderLayout.PAGE_START);
		controller.getAnswer().addNumberListener(this::refresh); // a number that takes longer to calculate
	}

	/**
	 * Shows the answer about a number of the controller's network.
	 *
	 * @return false if the node isn't a number of the controller's network, or the controller didn't compile that network;
	 *         the panel then shows what it showed before
	 */
	public boolean showNumber(Node node) {
		if (!canShow(node)) {
			return false;
		}
		panel.show((ProbabilisticNode) node);
		panel.setVisible(true);
		revalidate();
		return true;
	}

	/** Shows the present answer about the same number. It hides the panel if that number isn't in the network any more. */
	public void refresh() {
		if (panel.getNode() == null) {
			return;
		}
		boolean there = canShow(panel.getNode());
		if (there) {
			panel.refresh();
		}
		panel.setVisible(there);
		revalidate();
	}

	private boolean canShow(Node node) {
		return NumericNodes.isNumber(node) && controller.hasCompiled(node) && ((ProbabilisticNode) node).getNumericPart().getEdges() != null;
	}
}
