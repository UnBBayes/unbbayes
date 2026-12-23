package unbbayes.learning;

import java.awt.AWTEvent;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Container;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.WindowEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import unbbayes.draw.UShapeLine;
import unbbayes.prs.Edge;

/**
 * Draws dashed, with a tooltip, the arcs of the structure step (the core's Edit the Learned Network dialog) that
 * the learned equivalence class leaves undirected (#1906).
 * <p>
 * {@link ProbabilisticController} gives those edges a direction before the dialog opens
 * ({@link ClassOrientation#orientMutualParents}), so the dialog no longer refuses them; this marker keeps them
 * recognisable. The dialog belongs to the core and builds its lines itself, then blocks while it is shown
 * (it is modal), so the plug-in cannot reach the lines through it. Instead the marker listens to every window
 * that opens while it is installed and dashes, in a window that opens, the lines that draw one of its edges.
 * The edges are compared by identity, so only the dialog showing this network is changed. A click on a line
 * still reverses it, as before (the dialog's own behaviour); the dash stays with the line.
 * <p>
 * Use: {@link #install()} before the dialog is created, {@link #uninstall()} once it has closed.
 */
final class ReversibleArcMarker implements AWTEventListener {

	/** The stroke of a reversible arc: dashed, a little wider than a plain arc so the dash shows. */
	static final BasicStroke REVERSIBLE_STROKE = new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
			10.0f, new float[] { 6.0f, 4.0f }, 0.0f);

	private final Set<Edge> edges = Collections.newSetFromMap(new IdentityHashMap<Edge, Boolean>());

	/**
	 * @param edges the edges to mark: those of the network about to be shown whose direction the class leaves
	 *              open
	 */
	ReversibleArcMarker(Collection<Edge> edges) {
		this.edges.addAll(edges);
	}

	/** Starts listening for windows that open. Does nothing when there is nothing to mark. */
	void install() {
		if (!edges.isEmpty()) {
			Toolkit.getDefaultToolkit().addAWTEventListener(this, AWTEvent.WINDOW_EVENT_MASK);
		}
	}

	/** Stops listening; safe to call when {@link #install()} added nothing. */
	void uninstall() {
		Toolkit.getDefaultToolkit().removeAWTEventListener(this);
	}

	/** Marks the lines of a window that has just opened. Runs on the event thread. */
	@Override
	public void eventDispatched(AWTEvent event) {
		if (event.getID() == WindowEvent.WINDOW_OPENED && event.getSource() instanceof Window) {
			mark((Window) event.getSource(), edges);
		}
	}

	/**
	 * Dashes every line under {@code root} that draws one of {@code edges}, and gives it the tooltip that says why.
	 *
	 * @param root  a window or any container of {@link UShapeLine}s
	 * @param edges the edges to mark, compared by identity
	 * @return how many lines were marked
	 */
	static int mark(Container root, Set<Edge> edges) {
		int marked = 0;
		for (Component child : root.getComponents()) {
			if (child instanceof UShapeLine && edges.contains(((UShapeLine) child).getEdge())) {
				UShapeLine line = (UShapeLine) child;
				line.setStroke(REVERSIBLE_STROKE);
				line.setToolTipText(LearningWindows.text("reversibleArcTooltip"));
				line.repaint();
				marked++;
			}
			if (child instanceof Container) {
				marked += mark((Container) child, edges);
			}
		}
		return marked;
	}

	/**
	 * @param line a line of the structure step
	 * @return whether it is drawn as a reversible arc
	 */
	static boolean isMarked(UShapeLine line) {
		return line.getStroke() == REVERSIBLE_STROKE;
	}
}
