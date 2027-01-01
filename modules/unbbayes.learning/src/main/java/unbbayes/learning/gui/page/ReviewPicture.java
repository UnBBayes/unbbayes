package unbbayes.learning.gui.page;

import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Point;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JPopupMenu;
import javax.swing.UIManager;
import javax.swing.undo.UndoManager;

import org.json.JSONObject;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.NetworkSession;
import unbbayes.draw.ArcKeys;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;

/**
 * The learned network on Core's canvas: each arc with its share of resamples, dashed where its direction is open. A click
 * or <i>Tab</i> selects an arc. Nothing can be edited here. The nodes are placed by Core's <i>Arrange</i>.
 */
class ReviewPicture extends UCanvas {

	private static final long serialVersionUID = 1L;

	private final Runnable selection;
	private final List<Edge> edges = new ArrayList<Edge>();
	/** The index of the selected arc, -1 for none */
	int selected = -1;

	/** Where the nodes go, in the order of the variables; null to have Core's <i>Arrange</i> place them. */
	List<Point> places;

	/** @param selection to run when another arc is selected */
	ReviewPicture(Runnable selection) {
		this.selection = selection;
		setName("reviewPicture");
		setSelectedArcsShown(true); // the panel speaks of the selected arc, with the focus or without
		setFitWithoutScrollBars(true); // the whole network in view needs none
		setSecondLines(node -> Collections.<String>emptyList()); // the nodes look as in the new window's Model
		setFocusable(true);
		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				requestFocusInWindow(); // or the arc that had the focus keeps it
			}
		});
	}

	/** What a screen reader says for an arc. */
	static String described(ResourceBundle words, String from, String to, String share, int resamples, boolean open) {
		String said = MessageFormat.format(words.getString("arcFromTo"), from, to);
		if (share != null) {
			said += "; " + MessageFormat.format(words.getString("arcShare"), share, resamples);
		}
		return open ? said + "; " + words.getString("arcOpen") : said;
	}

	/**
	 * @param variables the names of the variables
	 * @param arcs      the two ends of each arc
	 * @param labels    what is written on each arc
	 * @param dashed    for each arc, whether its direction is open
	 * @param said      what a screen reader says for each arc
	 */
	void show(List<String> variables, List<String[]> arcs, List<String> labels, List<Boolean> dashed, List<String> said) {
		setArcKeys(null);
		removeAll();
		edges.clear();
		selected = -1;
		Font font = UIManager.getFont("Label.font");
		FontMetrics metrics = getFontMetrics(font == null ? getFont() : font.deriveFont(Font.BOLD));
		ProbabilisticNetwork network = new ProbabilisticNetwork("review");
		Map<String, ProbabilisticNode> nodes = new HashMap<String, ProbabilisticNode>();
		for (String variable : variables) {
			ProbabilisticNode node = new ProbabilisticNode();
			// names that are cut can end up alike, and a network refuses two of one name
			String name = KnownPicture.shortened(variable);
			while (network.getNode(name) != null) {
				name += "'";
			}
			node.setName(name);
			// a box wide enough for the name
			node.setSize(Math.max(node.getWidth(), metrics.stringWidth(node.getName()) + UIScale.scale(56)),
					node.getHeight());
			nodes.put(variable, node);
			network.addNode(node);
		}
		Map<Edge, Integer> index = new IdentityHashMap<Edge, Integer>();
		for (String[] arc : arcs) {
			Edge edge = new Edge(nodes.get(arc[0]), nodes.get(arc[1]));
			try {
				network.addEdge(edge);
			} catch (InvalidParentException e) {
				throw new IllegalStateException(e); // what was learned has no such arc
			}
			index.put(edge, edges.size());
			edges.add(edge);
		}
		// Core's Arrange, which keeps arcs away from other nodes where it can
		if (places == null) {
			ActionRegistry.standard().run(new NetworkSession(network, new UndoManager(), () -> {
			}), "layout_network", new JSONObject());
		} else {
			for (int i = 0; i < variables.size(); i++) {
				nodes.get(variables.get(i)).setPosition(places.get(i).x, places.get(i).y);
			}
		}
		Map<Node, UShape> shapes = new IdentityHashMap<Node, UShape>();
		for (ProbabilisticNode node : nodes.values()) {
			UShape shape = new UShapeProbabilisticNode(this, node, (int) node.getPosition().getX(),
					(int) node.getPosition().getY(), node.getWidth(), node.getHeight());
			shapes.put(node, shape);
			addShape(shape);
		}
		for (Edge edge : edges) {
			UShapeLine line = new UShapeLine(this, shapes.get(edge.getOriginNode()),
					shapes.get(edge.getDestinationNode()));
			line.setEdge(edge);
			addShape(line);
			line.update();
		}
		setArcLabels(edge -> labels.get(index.get(edge)));
		setDashedArcs(edge -> dashed.get(index.get(edge)));
		setArcKeys(new ArcKeys() {
			@Override
			public String describe(Edge arc) {
				return said.get(index.get(arc));
			}

			@Override
			public void selected(Edge arc) {
				ReviewPicture.this.selected = arc == null ? -1 : index.get(arc);
				selection.run();
			}

			@Override
			public void open(Edge arc) {
				// the panel of the arc comes with the step
			}

			@Override
			public void remove(Edge arc) {
				// removing an arc, and undoing it, come with the next part of the step
			}
		});
		fitCanvasSizeToAllUShapes();
		repaint();
	}

	/** A canvas drops the selection when it moves; this one moves as it scrolls to the selected arc. */
	@Override
	public void componentMoved(ComponentEvent e) {
		// the selected arc stays
	}

	/** Closes the arc's panel: no arc is selected, and the focus is on the canvas. */
	void unselect() {
		setShapeStateAll(UShape.STATE_NONE, null);
		requestFocusInWindow(); // or the arc that had it keeps it
		selected = -1;
		selection.run();
		repaint();
	}

	/** @return the selected arc as it is drawn, or null */
	UShapeLine selectedArc() {
		for (Component each : getComponents()) {
			if (selected >= 0 && each instanceof UShapeLine && ((UShapeLine) each).getEdge() == edges.get(selected)) {
				return (UShapeLine) each;
			}
		}
		return null;
	}

	List<Edge> edges() {
		return edges;
	}

	@Override
	public boolean onShapeOpened(UShape shape) {
		return true; // a node is not renamed here
	}

	@Override
	public void showPopup(JPopupMenu popup, Component invoker, int x, int y) {
		// nothing here can be edited
	}

	@Override
	public void keyPressed(KeyEvent e) {
		if (!Shortcuts.isDeleteKey(e.getKeyCode())) {
			super.keyPressed(e);
		}
	}
}
