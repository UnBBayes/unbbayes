package unbbayes.gui;

import java.beans.PropertyChangeListener;
import java.text.MessageFormat;
import java.util.Collection;
import java.util.ResourceBundle;

import javax.swing.Timer;

import unbbayes.util.ResourceController;
import unbbayes.controller.resources.ControllerResources;
import unbbayes.controller.NetworkController;
import unbbayes.draw.CanvasZoom;
import unbbayes.draw.UCanvas;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;

/**
 * The line at the bottom of a network window with the window of Core 5.0 (#2983): how large the network is, or what the
 * last action did, and the zoom.
 */
final class NetworkStatusLine extends StatusLine {

	private static final long serialVersionUID = 1L;

	/** Nothing says that a node or an arc was added, so the line looks while it is on screen. */
	private static final int LOOK_EVERY_MS = 200;

	private final ResourceBundle words;
	private final GraphPane canvas;
	/** The canvas that shows, whose zoom the line gives. */
	private UCanvas zoomed;
	private final transient PropertyChangeListener zoomListener = e -> showZoom();
	private final Timer look = new Timer(LOOK_EVERY_MS, e -> refresh());
	/** Whether there is no message, so that the line gives the size of the network. */
	private boolean ready = true;
	/** What says the last message again, for when the program has calculated. */
	private transient Runnable last = () -> say(null);
	/** Whether the line says that the program calculates; and the explanation of a message that came meanwhile, or null. */
	private boolean waiting;
	private String heldExplanation;
	/** Whether the message is about something to do. */
	private boolean offering;

	NetworkStatusLine(GraphPane canvas, ResourceBundle words) {
		super(words);
		this.canvas = canvas;
		this.words = words;
		showZoomOf(canvas);
		refresh();
	}

	/** Shows what the last action did; the program's word for "nothing going on" gives way to the size of the network. */
	void say(String message) {
		last = () -> say(message);
		heldExplanation = null;
		if (waiting) {
			return;
		}
		offering = false;
		ready = message == null || message.equals(words.getString("statusReadyLabel"))
				|| message.equals(ResourceController.newInstance().getBundle(ControllerResources.class.getName()).getString("statusReady"));
		if (ready) {
			refresh();
		} else {
			setText(message);
		}
	}

	/** Shows a message with one thing to do about it, <i>Show</i>, until the next message. */
	void say(String message, Runnable show) {
		last = () -> say(message, show);
		heldExplanation = null;
		if (waiting) {
			return;
		}
		ready = false;
		offering = true;
		setText(message, words.getString("statusShow"), () -> {
			show.run();
			if (offering && message.equals(getText())) {
				say(message, show); // the line takes an offer away once it is taken, but there is still something to show
			}
		});
	}

	/** @param text says that the program calculates, with a bar, until it is called with null; the messages wait meanwhile */
	void setWait(String text) {
		waiting = false;
		setBusy(text != null);
		if (text != null) {
			setText(text);
			waiting = true;
			return;
		}
		String explanation = heldExplanation;
		last.run();
		if (explanation != null) {
			explain(explanation);
		}
	}

	@Override
	public void explain(String explanation) {
		if (waiting) {
			heldExplanation = explanation;
		} else {
			super.explain(explanation);
		}
	}

	/** @return whether the message is about something to do */
	boolean isOffering() {
		return offering;
	}

	/** @param shown the canvas that shows now, such as the cards of <i>Beliefs</i>: the line gives its zoom */
	void showZoomOf(UCanvas shown) {
		if (zoomed != null) {
			zoomed.removePropertyChangeListener(UCanvas.ZOOM_PROPERTY, zoomListener);
		}
		zoomed = shown;
		zoomed.addPropertyChangeListener(UCanvas.ZOOM_PROPERTY, zoomListener);
		showZoom();
	}

	private void showZoom() {
		setValue(CanvasZoom.format(zoomed.getZoom()));
	}

	/**
	 * Gives the size that the network has now, unless there is a message. While the program calculates, the network can
	 * change on another thread, so the line waits.
	 */
	void refresh() {
		NetworkController controller = canvas.getController();
		Network network = ready && !waiting && controller != null ? controller.getNetwork() : null;
		if (network != null && !(controller.getScreen() != null && controller.getScreen().isCompiling())) {
			Collection<? extends INode> helpers = NetworkWindow.helpers(controller.getInferenceAlgorithm());
			int nodes = 0;
			for (Node node : network.getNodes()) {
				nodes += helpers.contains(node) ? 0 : 1;
			}
			int arcs = 0;
			for (Edge arc : network.getEdges()) {
				arcs += helpers.contains(arc.getOriginNode()) || helpers.contains(arc.getDestinationNode()) ? 0 : 1;
			}
			String size = MessageFormat.format(words.getString("networkSize"), nodes, arcs);
			if (!size.equals(getText())) {
				setText(size);
			}
		}
	}

	@Override
	public void addNotify() {
		super.addNotify();
		look.start();
	}

	@Override
	public void removeNotify() {
		look.stop();
		super.removeNotify();
	}
}
