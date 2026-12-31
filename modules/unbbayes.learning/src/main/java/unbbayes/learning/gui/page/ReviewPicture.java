package unbbayes.learning.gui.page;

import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JPopupMenu;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.ArcKeys;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The learned network on Core's canvas: each arc with its share of resamples, dashed where its direction is open. A click
 * or <i>Tab</i> selects an arc. Nothing can be edited here. {@link KnownLayout} decides where the nodes go.
 */
class ReviewPicture extends UCanvas {

	private static final long serialVersionUID = 1L;

	private final Runnable selection;
	private final List<Edge> edges = new ArrayList<Edge>();
	/** The index of the selected arc, -1 for none */
	int selected = -1;

	/** @param selection to run when another arc is selected */
	ReviewPicture(Runnable selection) {
		this.selection = selection;
		setName("reviewPicture");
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
		KnownLayout layout = new KnownLayout(variables, arcs, labels,
				text -> metrics.stringWidth(KnownPicture.shortened(text)), UIScale.scale(600));
		Map<String, UShape> shapes = new HashMap<String, UShape>();
		for (KnownLayout.Box box : layout.boxes) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(KnownPicture.shortened(box.text));
			Rectangle at = box.at;
			// wider than the box: a node of the canvas also has its dot
			int extra = UIScale.scale(32);
			UShape shape = new UShapeProbabilisticNode(this, node, at.x + UIScale.scale(32) - extra / 2, at.y,
					at.width + extra, at.height);
			shapes.put(box.text, shape);
			addShape(shape);
		}
		Map<Edge, Integer> index = new IdentityHashMap<Edge, Integer>();
		for (String[] arc : arcs) {
			UShape from = shapes.get(arc[0]), to = shapes.get(arc[1]);
			Edge edge = new Edge(from.getNode(), to.getNode());
			UShapeLine line = new UShapeLine(this, from, to);
			line.setEdge(edge);
			addShape(line);
			line.update();
			index.put(edge, edges.size());
			edges.add(edge);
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
