package unbbayes.draw;

import java.awt.Color;
import unbbayes.gui.util.Shortcuts;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;

import unbbayes.controller.NetworkController;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.SameName;
import unbbayes.util.Debug;

/**
 * @author Cheol Young Park
 * @author Shou Matsumoto
 */
public class UCanvas extends JLayeredPane implements MouseMotionListener,
		MouseListener, ComponentListener, KeyListener {

	private static final long serialVersionUID = 3124079297866124183L;

	/** @deprecated use {@link #add(java.awt.Component, int)} with -1 in 2nd parameter rather than explicitly specifying layer with thread unsafe attribute.*/
	protected int layerID = 0;

	UShape rootShape;

	protected NetworkController controller;

	public static final String STATE_NONE = "None";

	public static final String STATE_RESIZE_COMP = "ResizeComponents";

	public static final String STATE_CONNECT_COMP = "ConnectComponents";

	public static final String STATE_UPDATE = "Update";

	public static final String STATE_CTRL = "Ctrl";

	public static final String NODE_ALIGN_BOTTOM = "NodeAlignBottom";

	public static final String NODE_ALIGN_TOP = "NodeAlignTop";

	public static final String NODE_ALIGN_LEFT = "NodeAlignLeft";

	public static final String NODE_ALIGN_RIGHT = "NodeAlignRight";
	
	public static final String NODE_ALIGN_VERTICAL = "NodeAlignVERTICAL";
	
	public static final String NODE_ALIGN_HORIZONTAL = "NodeAlignHORIZONTAL";

	public String m_state;

	public Rectangle resizeRect;

	public Rectangle dragRect;

	public Rectangle selectRect;

	public Point dragPoint;

	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)} instead.
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_NAME
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_DESCRIPTION
	 */
	public String strTextOutputMode;

	// by young4
	public List<UShape> selectedShapes;

	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(List)} instead.
	 * @see {@link unbbayes.gui.GraphPane#DEFAULT_LABEL_UPDATER}
	 */
	public static final String TEXTOUTPUTMODEMODE_NONE = "None";

	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(List)} instead.
	 * @see {@link unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_NAME}
	 */
	public static final String TEXTOUTPUTMODEMODE_USE_NAME = "UseName";

	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(List)} instead.
	 * @see {@link unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_DESCRIPTION}
	 */
	public static final String TEXTOUTPUTMODEMODE_USE_DESC = "UseDescription";

	// Test
	public UShape shapeTest;

	protected int mouseX;

	protected int mouseY;

	private boolean isAssumingNormalDistMarginal = true;
	

	private float confidenceIntervalSpecification = .95f;	// 95% -> upperPercentile = .975; lowerPercentile = .025

	private boolean redistributeByBNDependency = true;

	public UCanvas() {
		super();
		// white is the legacy default; getBackground() turns it into the theme's canvas colour

		this.setBackground(Color.white);
		this.setOpaque(true);

		addMouseMotionListener(this);
		addMouseListener(this);
		addComponentListener(this);
		addKeyListener(this);
		// zoom with ⌘/Ctrl + wheel and pinch, pan with Space/middle drag (issue #59)
		navigator.install();

		setFocusable(true);

		setState(STATE_NONE);

		// by young4
		selectedShapes = new ArrayList<UShape>();
		dragPoint = new Point(0, 0);
		dragRect = new Rectangle();
		selectRect = new Rectangle();

	}

	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)} instead.
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_NAME
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_DESCRIPTION
	 */
	public void setTextOutputMode(String str) {
		strTextOutputMode = str;
	}

	/**
	 * @deprecated use {@link unbbayes.gui.GraphPane#setLabelUpdaterChain(java.util.List)} instead.
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_NAME
	 * @see unbbayes.gui.GraphPane#UPDATE_LABEL_WITH_DESCRIPTION
	 */
	public String getTextOutputMode() {
		return strTextOutputMode;
	}

	public void setState(String s) {
		m_state = s;
	}

	public String getState() {
		return m_state;
	}

	/**
	 * Does a linear search for a UShape instance containing a node n
	 * 
	 * @param n
	 *            : node to look for
	 * @return the shape of this very node; if it has none here, of a node with its name, because after a network is read or
	 *         copied again the caller can still have the node of before; if there is none either, null
	 */
	public UShape getNodeUShape(Node n) {
		UShape own = findNodeUShape(n, false);
		return own != null ? own : findNodeUShape(n, true);
	}

	/** The search of {@link #getNodeUShape(Node)}: for the node itself, or for a node with its name. */
	private UShape findNodeUShape(Node n, boolean byName) {
		int size = this.getComponentCount();
		for (int i = 0; i < size; i++) {
			UShape shape = (UShape) this.getComponent(i);
			if (shape == null) {
				continue;
			}
			UShape inside = findNodeUShape(shape, n, byName);
			if (inside != null) {
				return inside;
			}
			if (isShapeOf(shape, n, byName)) {
				return shape;
			}
		}
		return null;
	}

	/**
	 * The same as {@link #getNodeUShape(Node)}, among the shapes inside another one.
	 * @param parent the shape to look into, or null
	 * @param n the node to look for
	 * @return its shape, or null
	 */
	public UShape getNodeUShape(UShape parent, Node n) {
		UShape own = findNodeUShape(parent, n, false);
		return own != null ? own : findNodeUShape(parent, n, true);
	}

	private static UShape findNodeUShape(UShape parent, Node n, boolean byName) {
		if (parent == null) {
			return null;
		}
		int size = parent.getComponentCount();
		for (int i = 0; i < size; i++) {
			UShape shape = (UShape) parent.getComponent(i);
			if (shape != null && isShapeOf(shape, n, byName)) {
				return shape;
			}
		}
		return null;
	}

	private static boolean isShapeOf(UShape shape, Node n, boolean byName) {
		Node own = shape.getNode();
		return own != null && (own == n || (byName && SameName.same(own, n)));
	}

	/**
	 * Grows the canvas so every shape fits in it; it never shrinks. Sizes are in model
	 * coordinates: at a zoom other than 100% the component is scaled accordingly (#59).
	 */
	public void fitCanvasSizeToAllUShapes() {
		Dimension s;
		Rectangle rc;
		UShape shape;
		int size;

		// what the canvas is meant to hold, not the extra room the viewport adds to fill
		// the window when zoomed out (that would grow the canvas at every zoom change)
		s = isPreferredSizeSet() ? getModelPreferredSize() : getModelSize();
		size = this.getComponentCount();

		for (int i = 0; i < size; i++) {
			shape = (UShape) this.getComponent(i);

			rc = shape.getBounds();

			s.width = Math.max(s.width, rc.x + rc.width);
			s.height = Math.max(s.height, rc.y + rc.height);
		}

		setModelPreferredSize(s);
		Dimension view = toViewSize(s);
		setSize(Math.max(getWidth(), view.width), Math.max(getHeight(), view.height));
	}
	
	// by young4
	public List<UShape> getSelectedShapes() {
		selectedShapes.clear();

		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED) {
				if (shape instanceof INodeHolderShape
						&& (((INodeHolderShape) shape).getNode() != null)) {
					selectedShapes.add(shape);
				}
				if (shape instanceof IEdgeHolderShape
						&& (((IEdgeHolderShape) shape).getEdge() != null)) {
					selectedShapes.add(shape);
				}
			}
		}

		return selectedShapes;
	}

	public void DeleteSelectedShape() {
		getSelectedShapes();

		for (int i = 0; i < selectedShapes.size(); i++) {
			UShape shape = selectedShapes.get(i);

			if (shape instanceof UShape) {
//				Debug.println("DeleteSelectedShape  =" + i + " " + shape.ID);
				onShapeDeleted(shape);
				this.remove(shape);
			}
		}

		update();
	}

	public void update() {

	}

	public void onResized(UShape s) {

	}

	/**
	 * Called when the user double-clicks a shape, before its name can be edited in place.
	 *
	 * @param s the shape
	 * @return true if something else was opened, so that the name isn't edited
	 */
	protected boolean onShapeOpened(UShape s) {
		return false;
	}

	/**
	 * Called when the user presses the mouse on a shape or a resize handle, i.e. a drag
	 * (move or resize) may start. Does nothing here; the network editor overrides it to
	 * remember where every node is, so the whole drag becomes one undo step.
	 *
	 * @param s the shape pressed
	 */
	public void onGestureStarted(UShape s) {
	}

	/**
	 * Called when the mouse is released after {@link #onGestureStarted(UShape)}. Does
	 * nothing here; see the network editor's override.
	 *
	 * @param s the shape released
	 */
	public void onGestureEnded(UShape s) {
	}

	/**
	 * Grows the canvas when a shape is moved past its right or bottom edge. Sizes are in
	 * model coordinates (see {@link #getModelSize()}).
	 */
	public void onPositionChanged(UShape s) {
		Dimension dim;
		dim = getModelSize();

		if (!(s instanceof UShapeLine)) {
			if (s.getCenterX() + s.getWidth() > dim.width) {
//				Debug.println(s.ID + "getCenterX=" + s.getCenterX());
				Dimension grown = new Dimension(s.getCenterX() + s.getWidth(), dim.height);
				setModelPreferredSize(grown);
				setSize(toViewSize(grown));
			}

			if (s.getCenterY() + s.getHeight() > dim.height) {
//				Debug.println(s.ID + "getCenterY=" + s.getCenterY());
				Dimension grown = new Dimension(dim.width, s.getCenterY() + s.getHeight());
				setModelPreferredSize(grown);
				setSize(toViewSize(grown));
			}
		}
	}

	/**
	 * Resizes every selected shape to fit its text (the shapes' "Resize to fit text" menu
	 * item), as one undo step (#481): it is reported as a gesture, like a resize by drag.
	 */
	public void onResizeToFitText() {
		onGestureStarted(null);
		try {
			resizeSelectedToFitText();
		} finally {
			onGestureEnded(null);
		}
	}

	private void resizeSelectedToFitText() {
		int n = this.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED) {
				shape.resizeToFitText();
				shape.repaint();
			}
		}

		updateLines();
	}

	public void onShapeColorChanged(Color c) {
		int n = this.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED) {
				shape.setBackColor(c);
				shape.repaint();
			}
		}
	}

	public void onShapeTypeChanged(String s) {
		int n = this.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED) {
				shape.shapeTypeChange(s);
				shape.repaint();
			}
		}
	}

	public void onShapeDeleted(UShape s) {

	}

	public void onShapeChanged(UShape s) {

	}

	public void onSelectionChanged() {
	}

	public void onAlignNodes(String str) {
		int left = 1000;// this.getBounds().width;
		int right = 0;
		int top = this.getBounds().height;
		int bottom = 0;  
		
		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {

			UShape shape = (UShape) this.getComponent(i);

			if (UShape.STATE_SELECTED.equals(shape.getState())
					&& (NODE_ALIGN_LEFT.equals(str)
							|| NODE_ALIGN_RIGHT.equals(str)
							|| NODE_ALIGN_TOP.equals(str)
							|| NODE_ALIGN_BOTTOM.equals(str))) {
				left = Math.min(left, shape.getCenterX());
				right = Math.max(right, shape.getCenterX());
				top = Math.min(top, shape.getCenterY());
				bottom = Math.max(bottom, shape.getCenterY());
			}
		} 
		
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (UShape.STATE_SELECTED.equals(shape.getState())) {
				if (NODE_ALIGN_LEFT.equals(str))
					shape.setLocation(left - shape.getWidth() / 2, shape.getY());
				else if (NODE_ALIGN_RIGHT.equals(str))
					shape.setLocation(right - shape.getWidth() / 2, shape.getY());
				else if (NODE_ALIGN_TOP.equals(str))
					shape.setLocation(shape.getX(), top - shape.getHeight() / 2);
				else if (NODE_ALIGN_BOTTOM.equals(str))
					shape.setLocation(shape.getX(), bottom - shape.getHeight() / 2); 
			}
		}

		//////////////////////////////////////////////////////////////////////////////
		// for vertical/ horizontal align in a same gap
		onAlignNodes_HORIZONTAL(str);
		onAlignNodes_VERTICAL(str);
		
		updateLines();

	}
	
	public void onAlignNodes_VERTICAL(String str) {
		if (!NODE_ALIGN_VERTICAL.equals(str))
			return;
		int top = 0; 
		int topOld = 0; 
		int bottom = 0;  
		int totalH = 0; 
		int totalBoxH = 0;  
		int totalGapH = 0;
		int GapH = 0;
		int moveH = 0;  
		int n = this.getComponentCount();
		Map<Integer, UShape> ordered = new HashMap<Integer, UShape>();
		List<UShape> selected = new ArrayList<UShape>();
		
		// find selected
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);
			if (shape.getState() == UShape.STATE_SELECTED) 
				selected.add(shape);
		}
		
		if (selected.size() < 3) {
			return; // nothing lies between the first and the last (one node alone divided by zero)
		}

		// find order		
		for (int i = 0; i < selected.size(); i++){
			top = Integer.MAX_VALUE;
			topOld = Integer.MAX_VALUE;
			for (UShape shape : selected){
				if (!ordered.containsValue(shape)){ 
					top = Math.min(top, shape.getY()); 
					if (topOld != top){
						ordered.put(i, shape);
					}
					
					topOld = top;
				}
			}	
		}
		
		top = Integer.MAX_VALUE;
		bottom = Integer.MIN_VALUE;
		for (Integer i : ordered.keySet()){
			UShape shape = ordered.get(i);
			top = Math.min(top, shape.getCenterY() - shape.getHeight()/2); 
			bottom = Math.max(bottom, shape.getCenterY() + shape.getHeight()/2);  
			totalBoxH += shape.getHeight();
		}
		
		totalH = bottom - top; 
		totalGapH = totalH - totalBoxH;
		GapH = totalGapH/(ordered.size() - 1); 
				 
		for (Integer i : ordered.keySet()){
			UShape shape = ordered.get(i);
			 
			if( i == 0 || i == ordered.size() - 1 ){
				moveH = shape.getCenterY() + shape.getHeight()/2;
				continue;
			}
			
			moveH += GapH;
			shape.move(shape.getX(), moveH);
			moveH = shape.getCenterY() + shape.getHeight()/2;
		} 
	}
	

	public void onAlignNodes_HORIZONTAL(String str) {
		if (!NODE_ALIGN_HORIZONTAL.equals(str))
			return;
				
		int left = 0; 
		int leftOld = 0; 
		int right = 0;  
		int totalW = 0; 
		int totalBoxW = 0;  
		int totalGapW = 0;
		int gapW = 0;
		int moveW = 0;  
		int n = this.getComponentCount();
		Map<Integer, UShape> ordered = new HashMap<>();
		List<UShape> selected = new ArrayList<>();
		
		// find selected
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);
			if (UShape.STATE_SELECTED.equals(shape.getState())) 
				selected.add(shape);
		}
		
		if (selected.size() < 3) {
			return; // nothing lies between the first and the last (one node alone divided by zero)
		}

		// find order		
		for (int i = 0; i < selected.size(); i++){
			left = Integer.MAX_VALUE;
			leftOld = Integer.MAX_VALUE;
			for (UShape shape : selected){
				if (!ordered.containsValue(shape)){ 
					left = Math.min(left, shape.getX()); 
					if (leftOld != left){
						ordered.put(i, shape);
					}
					
					leftOld = left;
				}
			}	
		}
		
		left = Integer.MAX_VALUE;
		right = Integer.MIN_VALUE;
		for (Integer i : ordered.keySet()){
			UShape shape = ordered.get(i);
			left = Math.min(left, shape.getCenterX() - shape.getWidth()/2); 
			right = Math.max(right, shape.getCenterX() + shape.getWidth()/2);  
			totalBoxW += shape.getWidth();
		}
		
		totalW = right - left; 
		totalGapW = totalW - totalBoxW;
		gapW = totalGapW/(ordered.size() - 1); 
				 
		for (Integer i : ordered.keySet()){
			UShape shape = ordered.get(i);
			 
			if( i == 0 || i == ordered.size() - 1 ){
				moveW = shape.getCenterX() + shape.getWidth()/2;
				continue;
			}
			
			moveW += gapW;
			shape.move(moveW , shape.getY());
			moveW = shape.getCenterX() + shape.getWidth()/2;
		} 
	}

	public Node getSelectedShapesNode() {
		UShape shape = getSelectedShape();

		if (shape != null) {
			return shape.getNode();
		}

		return null;
	}

	public UShape getSelectedShape() {
		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED) {
				return shape;
			}
		}

		return null;
	}

	/**
	 * Returns the background, with the legacy white mapped to the current theme's canvas
	 * colour (see {@link CanvasPalette}). A background set to any other colour is kept.
	 */
	@Override
	public Color getBackground() {
		return CanvasPalette.current().themed(super.getBackground(), CanvasPalette.Role.BACKGROUND);
	}

	/**
	 * Turns on anti-aliasing for the canvas and, because child graphics are created from
	 * this one, for every node and arc painted on it. At a zoom other than 100% the whole
	 * canvas (grid, nodes, arcs, selection) is painted through a scale transform, so the
	 * shapes keep their model coordinates (issue #59).
	 */
	@Override
	public void paint(Graphics g) {
		paintScaled(g, zoom);
	}

	/**
	 * Paints the canvas at 100% whatever its zoom, e.g. to print it or save it as an image.
	 * Like {@link #paint(Graphics)}, {@code g} is in model coordinates; set its clip to the
	 * area wanted, since the component itself is sized for the current zoom.
	 *
	 * @param g where to paint
	 */
	public void paintAtActualSize(Graphics g) {
		boolean before = paintingAtActualSize;
		paintingAtActualSize = true;
		try {
			paintScaled(g, 1.0);
		} finally {
			paintingAtActualSize = before;
		}
	}

	/** True inside {@link #paintAtActualSize(Graphics)}: the network goes to a printer or a file, not to the screen. */
	private boolean paintingAtActualSize = false;

	/** Whether the arcs of the selected nodes are blue on the screen, see {@link #setSelectedArcsShown(boolean)}. */
	private boolean selectedArcsShown = false;

	/**
	 * Shows the arcs of the selected nodes in the accent colour (#2985). Only the screen has them: a printed page and a saved
	 * picture keep the arcs' own colours, and nothing in the network changes. Off unless a window switches it on.
	 *
	 * @param shown whether to show them
	 */
	public void setSelectedArcsShown(boolean shown) {
		this.selectedArcsShown = shown;
		repaint();
	}

	/** @return whether the arcs of the selected nodes are shown, see {@link #setSelectedArcsShown(boolean)} */
	public boolean isSelectedArcsShown() {
		return selectedArcsShown;
	}

	/** The text of each arc; null for none, as on every canvas until a window asks. */
	private Function<Edge, String> arcLabels;

	/**
	 * Writes text on the arcs (#3133), each in a rounded box above every node and arc, in the screen's and in printed and saved
	 * pictures. A click on a box selects its arc, and the box of a selected arc has the accent colour. Off unless a window
	 * switches it on. Call it again, or repaint the canvas, when the texts change.
	 *
	 * @param labels the text of an arc; null or blank for none on that arc; null for none at all
	 */
	public void setArcLabels(Function<Edge, String> labels) {
		this.arcLabels = labels;
		repaint();
	}

	/** @return whether arcs have text, see {@link #setArcLabels(Function)} */
	public boolean hasArcLabels() {
		return arcLabels != null;
	}

	@Override
	protected void paintChildren(Graphics g) {
		super.paintChildren(g);
		if (arcLabels != null) {
			Graphics2D copy = (Graphics2D) g.create();
			try {
				ArcLabels.paint(copy, this, arcLabels);
			} finally {
				copy.dispose();
			}
		} else {
			for (Component component : getComponents()) {
				if (component instanceof UShapeLine) {
					((UShapeLine) component).labelBox = null;
				}
			}
		}
	}

	/** Whether the nodes' names follow the user's choice, see {@link #setNamesPreferred(boolean)}. */
	private boolean namesPreferred = false;

	/**
	 * Shows the nodes' full or short names as the user chose in {@link NamesPreference} (#2985), instead of their labels.
	 * Off unless a window switches it on.
	 *
	 * @param preferred whether to follow the choice
	 */
	public void setNamesPreferred(boolean preferred) {
		this.namesPreferred = preferred;
		fitBoxesToNames();
		repaint();
	}

	/** What may stand under a node's name, the best first; null where nodes don't have the look of Core 5.0's <i>Model</i>. */
	private Function<Node, List<String>> secondLines;

	/**
	 * Draws the nodes as Core 5.0's <i>Model</i> shows them (#4514): a box, a rectangle or a diamond with the outline and fill of
	 * its kind, the name in bold and a second line under it. On the screen a box also grows for that line where it has the room.
	 * Off unless a window switches it on; the boxes only grow where the names follow the user's choice.
	 *
	 * @param lines what may stand under a node's name, the best first, of which the first that fits is drawn; an empty list for
	 *              nothing; null to draw the nodes as before
	 */
	public void setSecondLines(Function<Node, List<String>> lines) {
		this.secondLines = lines;
		fitBoxesToNames();
		repaint();
	}

	/** @return whether the nodes have the look of {@link #setSecondLines(Function)} */
	public boolean isModelStyle() {
		return secondLines != null;
	}

	/** @return what may stand under this node's name, the best first; never null */
	List<String> secondLines(Node node) {
		return secondLines == null || node == null ? Collections.<String>emptyList() : secondLines.apply(node);
	}

	/** The sizes that the user gave to nodes here, which their boxes keep; see {@link #fitBoxesToNames()}. */
	private final Map<Node, Dimension> sizesOfUser = new java.util.IdentityHashMap<Node, Dimension>();

	void keepSize(Node node, int width, int height) {
		if (namesPreferred) {
			sizesOfUser.put(node, new Dimension(width, height));
		}
	}

	/**
	 * Draws the box of each node large enough for its name, on the screen only: the nodes and the files keep their positions and
	 * sizes (#2985). A node whose larger box would touch another keeps its old size, and so does one whose size the user chose here.
	 * Does nothing where the names don't follow the user's choice ({@link #setNamesPreferred(boolean)}).
	 */
	public void fitBoxesToNames() {
		if (!namesPreferred) {
			return;
		}
		List<UShape> shapes = new ArrayList<UShape>();
		List<Rectangle> places = new ArrayList<Rectangle>();
		for (Component each : getComponents()) {
			if (each instanceof UShape && ((UShape) each).getNode() != null) {
				shapes.add((UShape) each);
				places.add(((UShape) each).getOwnBounds());
			}
		}
		// first a narrow box for each, so that neighbours both get one; then one line for those that still have the room
		for (boolean narrow : new boolean[] {true, false}) {
			for (int i = 0; i < shapes.size(); i++) {
				UShape shape = shapes.get(i);
				Rectangle own = shape.getOwnBounds();
				boolean sizeOfUser = own.getSize().equals(sizesOfUser.get(shape.getNode()));
				Rectangle bold = shape.getBoundsForBoldName(narrow); // a diamond's name is bold only where it stays inside
				if (bold != null && (bold.equals(own) || !sizeOfUser && isFree(bold, places, i))) {
					places.set(i, bold);
					continue;
				}
				if (bold != null && !places.get(i).equals(own) && shape.holdsBoldName(places.get(i))) {
					continue; // the narrow box has the bold name already
				}
				Rectangle wanted = shape.getBoundsForName(narrow);
				if (!wanted.equals(own) && !sizeOfUser && isFree(wanted, places, i)) {
					places.set(i, wanted);
				}
			}
		}
		if (secondLines != null) {
			growForSecondLines(shapes, places); // only now that every name has its box, so that none loses room (#4514)
		}
		for (int i = 0; i < shapes.size(); i++) {
			shapes.get(i).drawAt(places.get(i));
			shapes.get(i).updateNameTip();
		}
		repaint();
	}

	private void growForSecondLines(List<UShape> shapes, List<Rectangle> places) {
		for (int i = 0; i < shapes.size(); i++) {
			UShape shape = shapes.get(i);
			if (shape.getOwnBounds().getSize().equals(sizesOfUser.get(shape.getNode()))) {
				continue;
			}
			Rectangle grown = null;
			for (String line : secondLines(shape.getNode())) {
				// all of the states with little room beside them go before their number with more
				for (int inset : new int[] {UShape.ROOMY_INSET, UShape.MODEL_INSET}) {
					Rectangle wanted = shape.getBoundsForSecondLine(line, places.get(i), inset);
					if (wanted != null && (wanted.equals(places.get(i)) || isFree(wanted, places, i))) {
						grown = wanted;
						break;
					}
				}
				if (grown != null) {
					places.set(i, grown);
					break;
				}
			}
		}
	}

	private static boolean isFree(Rectangle wanted, List<Rectangle> places, int except) {
		for (int i = 0; i < places.size(); i++) {
			if (i != except && wanted.intersects(places.get(i))) {
				return false;
			}
		}
		return true;
	}

	/** @return whether the nodes' names follow the user's choice, see {@link #setNamesPreferred(boolean)} */
	public boolean isNamesPreferred() {
		return namesPreferred;
	}

	/** Whether only the node under the mouse shows its handles, see {@link #setHandlesUnderMouseOnly(boolean)}. */
	private boolean handlesUnderMouseOnly = false;

	/** The node that the mouse is over, where only that one shows its handles. */
	private Node nodeUnderMouse;

	/** Whether a handle is being dragged: its node keeps its handles wherever the mouse goes. */
	private boolean draggingHandle = false;

	/**
	 * Shows the handles of a selected node only while the mouse is over the node or one of them, and while its size is dragged, so
	 * that they don't cover the heads of its arrows; and none on a selected arc, where they do nothing (#2985). Off unless a window
	 * switches it on.
	 *
	 * @param only whether to do so
	 */
	public void setHandlesUnderMouseOnly(boolean only) {
		this.handlesUnderMouseOnly = only;
	}

	/** @return whether only the node under the mouse shows its handles, see {@link #setHandlesUnderMouseOnly(boolean)} */
	public boolean isHandlesUnderMouseOnly() {
		return handlesUnderMouseOnly;
	}

	/** @return whether this shape shows its handles when it is selected */
	boolean isShowingHandles(UShape shape) {
		return !handlesUnderMouseOnly || shape.getNode() != null && shape.getNode() == nodeUnderMouse;
	}

	/**
	 * Notes which node the mouse is over. A press counts too: a tap on a touch screen has no movement before it.
	 *
	 * @param shape the shape that got the event, a node's or one inside it; null for the canvas itself
	 * @param e     the event, relative to the shape
	 */
	void mouseSeen(UShape shape, MouseEvent e) {
		if (!handlesUnderMouseOnly) {
			return;
		}
		if (shape instanceof UShapeSizeBtn && e.getID() == MouseEvent.MOUSE_PRESSED) {
			draggingHandle = true;
		} else if (e.getID() == MouseEvent.MOUSE_RELEASED && draggingHandle) {
			draggingHandle = false;
			// the handle has moved, so only the place on the screen says where the mouse is
			Point at = e.getLocationOnScreen();
			SwingUtilities.convertPointFromScreen(at, this);
			if (getVisibleRect().contains(at)) {
				return; // the next event says over which node
			}
			shape = null; // beyond the edge, no next event comes
		}
		if (draggingHandle) {
			return;
		}
		Node over = null;
		if (shape != null) {
			// its whole rectangle, where the handles are too: going from the node to a handle isn't leaving it
			UShape whole = shape;
			int x = e.getX();
			int y = e.getY();
			while (whole.getParent() instanceof UShape) {
				x += whole.getX();
				y += whole.getY();
				whole = (UShape) whole.getParent();
			}
			if (x >= 0 && y >= 0 && x < whole.getWidth() && y < whole.getHeight()) {
				over = whole.getNode();
			}
		}
		if (over != nodeUnderMouse) {
			nodeUnderMouse = over;
			for (Component each : getComponents()) {
				if (each instanceof UShape && ((UShape) each).getNode() != null && ((UShape) each).isSelectedState()) {
					((UShape) each).moveResizeBtn();
				}
			}
		}
	}

	/** @return how large a pixel of the screen is on the canvas as it is painted now */
	double getScreenPixel() {
		return 1 / paintScale;
	}

	/** @return whether the canvas paints a picture to save or print, in which a selection doesn't show */
	boolean isPaintingPicture() {
		return paintingAtActualSize || isGridSuppressed() || isPaintingForPrint();
	}

	/**
	 * @return whether the canvas paints a picture for a file or for the printer's pages, in which the nodes show no marks of the
	 *         selection. Unlike {@link #isPaintingPicture()}, not for {@code printAll}, which paints what is on the screen.
	 */
	protected boolean isPaintingFile() {
		return paintingAtActualSize || isGridSuppressed();
	}

	/** Which arcs are drawn dashed, see {@link #setDashedArcs(Predicate)}. */
	private Predicate<Edge> dashedArcs;

	/**
	 * Draws some arcs dashed, such as those whose direction the data can't tell. It changes nothing in the arcs themselves, and
	 * a dashed arc is clicked like any other, also between its dashes.
	 *
	 * @param dashed whether an arc is dashed; null for none
	 */
	public void setDashedArcs(Predicate<Edge> dashed) {
		this.dashedArcs = dashed;
		repaint();
	}

	/** @return whether this arc is drawn dashed */
	boolean isDashed(Edge arc) {
		return dashedArcs != null && arc != null && dashedArcs.test(arc);
	}

	/** What the arcs do with the keyboard, see {@link #setArcKeys(ArcKeys)}. */
	private ArcKeys arcKeys;

	/** the arc that {@link ArcKeys#selected(Edge)} was last told */
	private Edge toldArc;

	/**
	 * Lets the arcs be used with the keyboard and read by a screen reader: Tab goes from arc to arc and selects it, Enter and
	 * Delete call the caller. A selected arc then has no handles at its ends. Without one, which is how every canvas starts, arcs take
	 * no focus.
	 *
	 * @param keys what the arcs do and say; null for nothing
	 */
	public void setArcKeys(ArcKeys keys) {
		this.arcKeys = keys;
		toldArc = null;
		for (Component component : getComponents()) {
			if (component instanceof UShapeLine) {
				((UShapeLine) component).setKeys(keys);
			}
		}
	}

	ArcKeys getArcKeys() {
		return arcKeys;
	}

	@Override
	protected void addImpl(Component component, Object constraints, int index) {
		super.addImpl(component, constraints, index);
		if (arcKeys != null && component instanceof UShapeLine) {
			((UShapeLine) component).setKeys(arcKeys);
		}
	}

	/** Delete: with arc keys the caller removes each selected arc, so that it can be undone, and the canvas the rest. */
	private void deleteSelection() {
		List<UShapeLine> arcs = new ArrayList<UShapeLine>();
		boolean others = false;
		if (arcKeys != null) {
			for (UShape shape : getSelectedShapes()) {
				if (shape instanceof UShapeLine) {
					arcs.add((UShapeLine) shape);
				} else {
					others = true;
				}
			}
		}
		if (arcs.isEmpty()) {
			DeleteSelectedShape();
			return;
		}
		for (UShapeLine arc : arcs) {
			arcKeys.remove(arc.getEdge());
		}
		if (others) {
			for (UShapeLine arc : arcs) {
				arc.setState(UShape.STATE_NONE, null); // one that the caller kept stays
			}
			DeleteSelectedShape();
		}
	}

	@Override
	public void remove(int index) {
		Component gone = getComponent(index);
		boolean focused = arcKeys != null && gone.isFocusOwner();
		super.remove(index);
		if (arcKeys != null && gone instanceof UShapeLine) {
			arcSelectionChanged(); // the selected one may be gone
			if (focused) {
				requestFocusInWindow(); // not on to the next arc, which would select it
			}
		}
	}

	@Override
	public void removeAll() {
		super.removeAll();
		if (arcKeys != null) {
			arcSelectionChanged();
		}
	}

	/** Tells the caller of the arcs which one is selected now, once the selection has settled, if that is another one. */
	void arcSelectionChanged() {
		SwingUtilities.invokeLater(() -> {
			Edge now = null;
			for (Component component : getComponents()) {
				if (component instanceof UShapeLine && ((UShapeLine) component).isSelectedState()) {
					now = ((UShapeLine) component).getEdge();
				}
			}
			if (arcKeys != null && now != toldArc) {
				toldArc = now;
				arcKeys.selected(now);
			}
		});
	}

	/** @return whether to paint the arcs of the selected nodes in the accent colour now */
	boolean isPaintingSelectedArcs() {
		return (selectedArcsShown || arcKeys != null) && !isPaintingPicture(); // with arc keys, the focus must show
	}

	/** The scale the canvas is being painted at, see {@link #paintGrid(Graphics)}. */
	private double paintScale = 1.0;

	private void paintScaled(Graphics g, double scale) {
		if (g instanceof Graphics2D) {
			Graphics2D g2 = (Graphics2D) g;
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			Object textHints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
			if (textHints instanceof java.util.Map) {
				g2.addRenderingHints((java.util.Map<?, ?>) textHints);
			} else {
				g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			}
		}
		if (scale == 1.0 || !(g instanceof Graphics2D)) {
			paintScale = 1.0;
			super.paint(g);
			return;
		}
		Graphics2D scaled = (Graphics2D) g.create();
		try {
			scaled.scale(scale, scale);
			paintScale = scale;
			super.paint(scaled);
		} finally {
			paintScale = 1.0;
			scaled.dispose();
		}
	}

	/**
	 * Whether {@link #paintComponent(Graphics)} draws the dot grid on this canvas, see
	 * {@link #setShowGrid(boolean)}; null to follow the user's choice in
	 * {@link GridPreference} (issue #32).
	 */
	private Boolean showGrid = null;

	/** True while the grid is left out temporarily, see {@link #setGridSuppressed(boolean)}. */
	private boolean gridSuppressed = false;

	/**
	 * @return true if the canvas paints a subtle dot grid behind the network: the value set
	 * with {@link #setShowGrid(boolean)}, else the user's choice from the View menu
	 * ({@link GridPreference}, on by default)
	 */
	public boolean isShowGrid() {
		return showGrid != null ? showGrid.booleanValue() : GridPreference.isShowGrid();
	}

	/**
	 * Shows or hides the grid on this canvas only, whatever the user chose in the View menu,
	 * until {@link #useGridPreference()} is called. It is never painted when printing.
	 *
	 * @param showGrid whether the canvas paints a subtle dot grid behind the network
	 */
	public void setShowGrid(boolean showGrid) {
		this.showGrid = Boolean.valueOf(showGrid);
		repaint();
	}

	/**
	 * Makes this canvas follow the user's choice in the View menu again (the default), after
	 * {@link #setShowGrid(boolean)}.
	 */
	public void useGridPreference() {
		this.showGrid = null;
		repaint();
	}

	/**
	 * @return true while the grid is left out temporarily, e.g. while the network is saved
	 * as an image
	 */
	public boolean isGridSuppressed() {
		return gridSuppressed;
	}

	/**
	 * Leaves the grid out temporarily without changing {@link #isShowGrid()}, e.g. while the
	 * network is saved as an image; set it back to false afterwards.
	 *
	 * @param suppressed true to leave the grid out
	 */
	public void setGridSuppressed(boolean suppressed) {
		this.gridSuppressed = suppressed;
		repaint();
	}

	/**
	 * Paints the dot grid of the canvas (one {@link NodeStyle#GRID_DOT} square every
	 * {@link NodeStyle#GRID_SPACING} model pixels, in {@link CanvasPalette#grid()}), only
	 * inside the clip so large canvases stay cheap. It only decorates: nothing snaps to it.
	 * <p>
	 * When zoomed, the dots follow the model (they move with the nodes) but stay
	 * {@link NodeStyle#GRID_DOT} screen pixels big; zoomed far out, every second (fourth...)
	 * dot is left out so the grid never becomes a dense texture.
	 *
	 * @param g graphics in model coordinates, as given to {@link #paintComponent(Graphics)}
	 */
	protected void paintGrid(Graphics g) {
		double scale = paintScale;
		Graphics2D view = (Graphics2D) g.create();
		try {
			if (scale != 1.0) {
				view.scale(1 / scale, 1 / scale); // back to screen pixels
			}
			Rectangle clip = view.getClipBounds();
			if (clip == null) {
				clip = new Rectangle(0, 0, getWidth(), getHeight());
			}
			int modelStep = gridStep(scale);
			int dot = NodeStyle.GRID_DOT;
			int offset = NodeStyle.GRID_SPACING / 2; // dots sit between grid lines, away from the canvas edge
			view.setColor(CanvasPalette.current().grid());
			// model grid positions offset + k * modelStep, shown at (offset + k * modelStep) * scale
			long firstX = (long) Math.floor((clip.x / scale - offset) / modelStep);
			long firstY = (long) Math.floor((clip.y / scale - offset) / modelStep);
			for (long j = firstY;; j++) {
				int y = (int) Math.round((offset + j * modelStep) * scale);
				if (y >= clip.y + clip.height) {
					break;
				}
				for (long i = firstX;; i++) {
					int x = (int) Math.round((offset + i * modelStep) * scale);
					if (x >= clip.x + clip.width) {
						break;
					}
					view.fillRect(x, y, dot, dot);
				}
			}
		} finally {
			view.dispose();
		}
	}

	/** Dots closer than this many screen pixels are thinned out, see {@link #gridStep(double)}. */
	static final int MIN_GRID_SCREEN_SPACING = 10;

	/**
	 * @param scale the zoom the grid is painted at
	 * @return the model distance between painted grid dots: {@link NodeStyle#GRID_SPACING},
	 *         doubled until the dots are at least {@link #MIN_GRID_SCREEN_SPACING} screen
	 *         pixels apart
	 */
	static int gridStep(double scale) {
		int step = NodeStyle.GRID_SPACING;
		while (step * scale < MIN_GRID_SCREEN_SPACING && step < (1 << 20)) {
			step *= 2;
		}
		return step;
	}

	public void paintComponent(Graphics g) {
		super.paintComponent(g);
		Graphics2D g2 = (Graphics2D) g;

		if (isShowGrid() && !isGridSuppressed() && !isPaintingForPrint()) {
			paintGrid(g);
		}

		// Test
		// g.drawString(getState(),10,10);
		//

		if (getState() == STATE_UPDATE) {
			update();
			setState(STATE_NONE);
		} else if (getState() == STATE_RESIZE_COMP) {
			int n = this.getComponentCount();
			for (int i = 0; i < n; i++) {
				UShape shape = (UShape) this.getComponent(i);

				if (shape.getState() == UShape.STATE_SELECTED) {
					if (shape.checkLimitSize(resizeRect)) {
						g.setColor(CanvasPalette.current().accent());
						g.fillRect(shape.getX() + resizeRect.x, shape.getY()
								+ resizeRect.y, shape.getWidth()
								+ resizeRect.width, shape.getHeight()
								+ resizeRect.height);
					}
				}
			}
		} else if (getState() == STATE_CONNECT_COMP) {
			int n = this.getComponentCount();

			for (int i = 0; i < n; i++) {
				UShape shape = (UShape) this.getComponent(i);

				if (shape.getState() == UShape.STATE_SELECTED
						&& dragPoint.x > 0 && dragPoint.y > 0) {
					Line2D line = new Line2D.Double(shape.getCenterX(),
							shape.getCenterY(), dragPoint.x, dragPoint.y);

					g2.setStroke(UShape.dashed);
					g2.setColor(CanvasPalette.current().accent());
					g2.draw(line);
					g2.setStroke(UShape.stroke1);

				}
			}
		} else if (getState() == STATE_NONE) {
			// Draw Drag Box
			if (dragRect.x != 0 && dragRect.y != 0) {
				selectRect.setBounds((int) dragRect.getX(),
						(int) dragRect.getY(), (int) dragRect.getWidth(),
						(int) dragRect.getHeight());

				if (dragRect.getWidth() < 0) {
					selectRect.x = (int) (dragRect.getX() + dragRect.getWidth());
					selectRect.width = (int) Math.abs(dragRect.getWidth());
				}
				if (dragRect.getHeight() < 0) {
					selectRect.y = (int) (dragRect.getY() + dragRect
							.getHeight());
					selectRect.height = (int) Math.abs(dragRect.getHeight());
				}

				// translucent fill, then outline, like a modern rubber-band selection
				g.setColor(CanvasPalette.current().selectionFill());
				g.fillRect((int) selectRect.getX(), (int) selectRect.getY(),
						(int) selectRect.getWidth(),
						(int) selectRect.getHeight());
				g.setColor(CanvasPalette.current().accent());
				g.drawRect((int) selectRect.getX(), (int) selectRect.getY(),
						(int) selectRect.getWidth(),
						(int) selectRect.getHeight());
			}

		}
	}

	public void setShapeStateAll(String s, Object o) {
		for (int i = 0; i < getComponentCount(); i++) {
			UShape shape = (UShape)getComponent(i);
			shape.setState(s, o);

			setShapeStateAll(shape, s, o);
		}

		repaint();
	}

	public void setShapeStateAll(UShape parent, String s, Object o) {
		for (int i = 0; i < parent.getComponentCount(); i++) {
			UShape shape = (UShape) parent.getComponent(i);
			shape.setState(s, o);
		}

		repaint();
	}

	public void drawResizeRectEnter(Rectangle rc) {
		resizeRect = rc;

		setState(STATE_RESIZE_COMP);

		repaint();
	}

	public void drawResizeRectReleased(Rectangle rc) {
		resizeRect = rc;

		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED) {
				if (shape.checkLimitSize(resizeRect)) {
					shape.setNewSize(shape.getX() + resizeRect.x, shape.getY()
							+ resizeRect.y,
							shape.getWidth() + resizeRect.width,
							shape.getHeight() + resizeRect.height);
				}
			}
		}

		setState(STATE_NONE);

		repaint();
	}

	public void onShapeMoved(UShape shapeMoved, int x, int y) {
		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_SELECTED) {

				if (shapeMoved != shape) {
					Point loc = shape.getLocation();

					shape.setNewSize(loc.x + x, loc.y + y, shape.getWidth(),
							shape.getHeight());
				}
			}
		}
	}

	public void onDrawConnectLineEnter(int x, int y) {
		if (getState() == STATE_CONNECT_COMP) {
			dragPoint.x = x;
			dragPoint.y = y;
			repaint();
		}
	}

	public UShapeLine onDrawConnectLineReleased(UShape shapeParent, int x, int y) {
		UShapeLine line = null;

		if (getState() == STATE_CONNECT_COMP) {
			UShape shapeTarget;

			shapeTarget = GetShape(x, y);

			if (shapeTarget != null) {
				line = connectLinesForAllSelectedShape(null, shapeTarget);
			}

			dragPoint.x = 0;
			dragPoint.y = 0;
		}

		repaint();

		return line;
	}

	public UShapeLine connectLinesForAllSelectedShape(UShape shapeParent,
			UShape shapeTarget) {
		UShapeLine line = null;

		int n;

		if (shapeParent != null)
			n = shapeParent.getComponentCount();
		else
			n = this.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape;

			if (shapeParent != null)
				shape = (UShape) shapeParent.getComponent(i);
			else
				shape = (UShape) this.getComponent(i);

			line = connectLinesForAllSelectedShape(shape, shapeTarget);

			if (line != null)
				return line;

			if (shape.getState() == UShape.STATE_SELECTED) {
				line = new UShapeLine(this, shape, shapeTarget);
				addShape(line);
				return line;
			}
		}

		return line;
	}

	public UShape GetShape(int x, int y) {
		UShape shapeResult;

		shapeResult = GetShape(null, x, y);

		if (shapeResult != null)
			return shapeResult;

		return null;
	}

	public UShape GetShape(UShape parent, int x, int y) {
		int n;

		if (parent == null)
			n = this.getComponentCount();
		else
			n = parent.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape;
			UShape shapeChild;

			if (parent == null)
				shape = (UShape) this.getComponent(i);
			else
				shape = (UShape) parent.getComponent(i);

			shapeChild = GetShape(shape, x, y);

			if (shapeChild != null)
				return shapeChild;

			if (shape.getState() == UShape.STATE_NONE) {
				if (shape.contain(x, y))
					return shape;
			}
		}

		return null;
	}

	public void checkSelectArea() {
		int n = this.getComponentCount();
		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if (shape.getState() == UShape.STATE_NONE) {
				if (shape.isContained(selectRect)) {
					shape.setState(UShape.STATE_SELECTED, null);
				}
			}
		}
	}

	public UShape setRect(int x, int y, int width, int height) {
		UShapeBox shape = new UShapeBox(this, x, y, width, height);

		addShape(shape);

		return shape;
	}

	public UShape setEllipse(int x, int y, int width, int height) {
		UShapeEllipse shape = new UShapeEllipse(this, x, y, width, height);

		addShape(shape);

		return shape;
	}

	public UShape setFrame(int x, int y, int width, int height) {
		UShapeFrame shape = new UShapeFrame(this, null, x, y, width, height);

		addShape(shape);

		return shape;
	}

	public UShape setRoundRect(int x, int y, int width, int height) {
		UShapeRoundRect shape = new UShapeRoundRect(this, x, y, width, height);

		addShape(shape);

		return shape;
	}

	public UShape setTrapezoid(int x, int y, int width, int height) {
		UShapeTrapezoid shape = new UShapeTrapezoid(this, x, y, width, height);

		addShape(shape);

		return shape;
	}

	public UShape setPentagon(int x, int y, int width, int height) {
		UShapePentagon shape = new UShapePentagon(this, x, y, width, height);

		addShape(shape);

		return shape;
	}

	public UShape setDiamond(int x, int y, int width, int height) {
		UShapeDiamond shape = new UShapeDiamond(this, x, y, width, height);

		addShape(shape);

		return shape;
	}

	public void addShape(UShape shape) {
//		add(shape, layerID++);
		add(shape, -1);
	}

	public void delShape(UShape shape) {
		shape.detach();
		this.remove(shape);
	}

	// by young4
	public void mouseDragged(int x, int y) {
		if (dragRect.x != 0 && dragRect.y != 0) {
			dragRect.width = (x - dragRect.x);
			dragRect.height = (y - dragRect.y);

			repaint();
		}
	}

	public void mouseDragged(MouseEvent e) {
		mouseDragged(e.getX(), e.getY());
	}

	public void mouseMoved(MouseEvent e) {
		mouseX = e.getX();
		mouseY = e.getY();
	}

	public void mouseClicked(MouseEvent e) {
		if (isFocusable()) {
//			Debug.println("isFocusable ");

		}
	}

	public void mouseEntered(MouseEvent e) {

	}

	public void mouseExited(MouseEvent e) {

	}

	// by young4
	public void mousePressed(int x, int y) {
		if (dragRect.x == 0 && dragRect.y == 0) {
			dragRect.x = x;
			dragRect.y = y;
		}

		setShapeStateAll(UShape.STATE_NONE, null);
		repaint();
	}

	public void mousePressed(MouseEvent e) {
		mousePressed(e.getX(), e.getY());
	}

	// by young4
	public void mouseReleased(int x, int y) {
		if (dragRect.x != 0 && dragRect.y != 0) {
			checkSelectArea();
			dragRect.setBounds(0, 0, 0, 0);
			selectRect.setBounds(0, 0, 0, 0);
			// the rubber band may have selected shapes: tell the listeners (#95)
			onSelectionChanged();

			repaint();
		}
	}

	public void mouseReleased(MouseEvent e) {
		mouseReleased(e.getX(), e.getY());
	}

	public void componentHidden(ComponentEvent arg0) {
		// by young4
		setShapeStateAll(UShape.STATE_NONE, null);
//		Debug.println("componentHidden ");

	}

	public void componentMoved(ComponentEvent arg0) {
		setShapeStateAll(UShape.STATE_NONE, null);
//		Debug.println("componentMoved ");

	}

	public void componentResized(ComponentEvent arg0) {
//		Debug.println("componentResized ");
	}

	public void componentShown(ComponentEvent arg0) {
		setShapeStateAll(UShape.STATE_NONE, null);
//		Debug.println("componentShown ");
	}

	public void keyPressed(KeyEvent arg0) {
		// ⌘ (macOS) or Ctrl held: clicks add to the selection
		if (Shortcuts.isMenuShortcutOrCtrlDown(arg0)) {
			setState(STATE_CTRL);
		}

		// Delete, or Backspace (the "delete" key on Mac keyboards), removes the selection
		if (Shortcuts.isDeleteKey(arg0.getKeyCode())) {
			deleteSelection();
//			Debug.println("Delete");
		}
	}

	public void keyReleased(KeyEvent arg0) {
		setState(STATE_NONE);
//		Debug.println("keyReleased");
	}

	public void keyTyped(KeyEvent arg0) {
	}

	/**
	 * Turns an arc: the parent becomes the child. This canvas has no undo history and checks nothing; the network editor
	 * overrides it (issue #3483).
	 *
	 * @param edge the arc to turn
	 */
	public void turnArc(Edge edge) {
		edge.changeDirection();
		update();
	}

	/** True if arcs can be turned now; the network editor says no while the network is compiled. */
	public boolean isArcTurnEnabled() {
		return true;
	}

	/**
	 * @return the controller
	 */
	public NetworkController getController() {
		return controller;
	}

	/**
	 * @param controller
	 *            the controller to set
	 */
	public void setController(NetworkController controller) {
		this.controller = controller;
	}

	// by young 1/23/2010
	// update all lines
	protected void updateLines() {
		int n = this.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			if ((shape instanceof UShapeLine)) {
				shape.update();
				shape.repaint();
			}
		}
	}

	/**
	 * Redistributes the selected nodes HORIZONTALLY.
	 * 
	 * @see UShape#getState()
	 * @see UShape#STATE_SELECTED
	 * @see #redistributeUShapeProbabilisticNode(List)
	 */
	public void redistributeUShapeProbabilisticNode() {
		List<UShape> nodeShapeList = new ArrayList<>();
		for (int i = 0; i < this.getComponentCount(); i++) {
			Component comp = this.getComponent(i);
			if (!(comp instanceof UShape)) {
				continue;
			}
			if (!((UShape) comp).getState().equals(UShape.STATE_SELECTED)) {
				// only consider selected nodes
				continue;
			}
			if (comp instanceof INodeHolderShape) {
				nodeShapeList.add((UShape) comp);
			}
		}
		this.redistributeUShapeProbabilisticNode(nodeShapeList);
	}

	/**
	 * This method will reorganize the HORIZONTAL position of the
	 * {@link INodeHolderShape} in order to avoid overlapping shapes.
	 * 
	 * @param nodeShapeList
	 *            : the position of the nodes specified by the {@link UShape} in
	 *            this list will be updated. If this list is null/empty, then
	 *            all {@link INodeHolderShape} in {@link #getComponent(int)}
	 *            will be included.
	 * 
	 * @see #redistributeUShapeProbabilisticNode()
	 * @see #redistributeUShapeProbabilisticNodeVertically(List)
	 */
	public void redistributeUShapeProbabilisticNode(
			List<UShape> nodeShapeList) {

		// if list is null or empty, choose all nodes
		if (nodeShapeList == null || nodeShapeList.isEmpty()) {
			// make sure we use a new instance,
			// so that we don't change the original instance (if any)
			nodeShapeList = new ArrayList<>();
			for (int i = 0; i < this.getComponentCount(); i++) {
				Component comp = this.getComponent(i);
				if (!(comp instanceof UShape)) {
					continue;
				}
				if (comp instanceof INodeHolderShape) {
					nodeShapeList.add((UShape) comp);
				}
			}
		}
		

		// if flag is on, redistribute by the parent/child partial order
		if (isRedistributeByBNDependency()) {
			// get the nodes associated to the respective shapes
			Map<INode, UShape> nodeToShapeMap = new HashMap<>();
			for (UShape shape : nodeShapeList) {
				if (shape == null) {
					continue;
				}
				Node node = shape.getNode();
				if (node != null) {
					nodeToShapeMap.put(node, shape);
				}
			}

			// move the leaf nodes to the left,
			// their parents next (right) to them, and so on.
			// Extract the leaf nodes
			Set<INode> currentNodes = nodeToShapeMap.keySet().stream().filter(
					// leaf nodes have no children
					node -> node.getChildNodes().isEmpty())
					.collect(Collectors.toSet());
			// horizontal position of the leaf
			int positionX = nodeShapeList.stream()
					// use the smallest X position within the provided nodes
					.map(JComponent::getX).reduce(Math::min)
					// or else use anything above zero
					// (here we use default width of 1 node)
					.orElse((int) (Node.DEFAULT_SIZE.getX()));
			// parents will be placed this amount at the right of their children
			int incrementX = (int) Math.round(Node.DEFAULT_SIZE.getX() / 2d);
			while (!currentNodes.isEmpty()) {
				Set<INode> nextNodes = new HashSet<>();
				for (INode node : currentNodes) {
					// the shape associated with current node
					UShape shape = nodeToShapeMap.get(node);
					// move the node to its respective position
					shape.setLocation(positionX, shape.getY());
					// add parent to next iteration
					for (INode parent : node.getParentNodes()) {
						// only consider those associated with the shapes
						// provided in the parameter
						if (nodeToShapeMap.containsKey(parent)) {
							nextNodes.add(parent);
						}
					}
				}
				// use the parents in the next iteration
				currentNodes = nextNodes;
				// the parent shall be placed next 
				// (right) to their children
				positionX += incrementX;
			}
		} // else just use their current positions

		// sort by its horizontal position
		Collections.sort(nodeShapeList,
				// this lambda is equivalent to a Comparator<UShape>
				// whose the method compare(UShape shape1, UShape shape2)
				// is defined as: return shape1.getX() - shape2.getX()
				(shape1, shape2) -> shape1.getX() - shape2.getX());

		// move the shapes horizontally if they overlap.
		// NOTE: the list is sorted by horizontal position already
		for (int s1 = 0; s1 < (nodeShapeList.size() - 1); s1++) {
			// check if the current node overlap with the next
			if (((nodeShapeList.get(s1).getX()
					+ nodeShapeList.get(s1).getWidth()) >= nodeShapeList
							.get(s1 + 1).getX())
					&& (((nodeShapeList.get(s1).getY() + nodeShapeList.get(s1)
							.getHeight()) >= nodeShapeList.get(s1 + 1).getY())
							|| (nodeShapeList.get(s1 + 1).getY() + nodeShapeList
									.get(s1 + 1).getHeight()) >= nodeShapeList
											.get(s1).getY())) {
				// if they overlap, move the next nodes
				// (the ones with larger X) to the "right"
				int s2 = s1;
				for (; s2 < nodeShapeList.size() - 1; s2++) {
					nodeShapeList.get(s2 + 1)
							.setLocation(nodeShapeList.get(s2).getX()
									// move accordingly to the width
									+ nodeShapeList.get(s2).getWidth() + 10,
									// keep the vertical position the same
									nodeShapeList.get(s2 + 1).getY());
					nodeShapeList.get(s2 + 1).repaint();
				}
			}
		}

		// make sure the arcs are still connected to the nodes
		updateLines();

		// resize the canvas accordingly to the new position of the nodes
		this.fitCanvasSizeToAllUShapes();

	}

	/**
	 * Redistributes the selected nodes VERTICALLY.
	 * 
	 * @see UShape#getState()
	 * @see UShape#STATE_SELECTED
	 * @see #redistributeUShapeProbabilisticNodeVertically(List)
	 * @see #redistributeUShapeProbabilisticNode()
	 */
	public void redistributeUShapeProbabilisticNodeVertically() {
		List<UShape> nodeShapeList = new ArrayList<>();
		for (int i = 0; i < this.getComponentCount(); i++) {
			Component comp = this.getComponent(i);
			if (!(comp instanceof UShape)
					// only consider selected nodes
					|| !((UShape) comp).getState()
							.equals(UShape.STATE_SELECTED)) {
				continue;
			}
			if (comp instanceof INodeHolderShape) {
				nodeShapeList.add((UShape) comp);
			}
		}
		this.redistributeUShapeProbabilisticNodeVertically(nodeShapeList);
	}

	/**
	 * This method will reorganize the VERTICAL position of the
	 * {@link INodeHolderShape} in order to avoid overlapping shapes.
	 * 
	 * @param nodeShapeList
	 *            : the position of the nodes specified by the {@link UShape} in
	 *            this list will be updated. If this list is null/empty, then
	 *            all {@link INodeHolderShape} in {@link #getComponent(int)}
	 *            will be included.
	 * 
	 * @see #isRedistributeByBNDependency()
	 * @see #redistributeUShapeProbabilisticNodeVertically()
	 * @see #redistributeUShapeProbabilisticNode(List)
	 */
	public void redistributeUShapeProbabilisticNodeVertically(
			List<UShape> nodeShapeList) {

		// if list is null or empty, choose all nodes
		if (nodeShapeList == null || nodeShapeList.isEmpty()) {
			// make sure we use a new instance,
			// so that we don't change the original instance (if any)
			nodeShapeList = new ArrayList<>();
			for (int i = 0; i < this.getComponentCount(); i++) {
				Component comp = this.getComponent(i);
				if (!(comp instanceof UShape)) {
					continue;
				}
				if (comp instanceof INodeHolderShape) {
					nodeShapeList.add((UShape) comp);
				}
			}
		}

		// if flag is on, redistribute by the parent/child partial order
		if (isRedistributeByBNDependency()) {
			// get the nodes associated to the respective shapes
			Map<INode, UShape> nodeToShapeMap = new HashMap<>();
			for (UShape shape : nodeShapeList) {
				if (shape == null) {
					continue;
				}
				Node node = shape.getNode();
				if (node != null) {
					nodeToShapeMap.put(node, shape);
				}
			}

			// move the root nodes to the top,
			// their children below, and so on.
			// Extract the root nodes
			Set<INode> currentNodes = nodeToShapeMap.keySet().stream().filter(
					// root nodes have no parents
					node -> node.getParentNodes().isEmpty())
					.collect(Collectors.toSet());
			// horizontal position of the root
			int positionY = nodeShapeList.stream()
					// use the smallest Y position within the provided nodes
					.map(JComponent::getY).reduce(Math::min)
					// or else use anything above zero
					// (here we use default height of 1 node)
					.orElse((int) (Node.DEFAULT_SIZE.getY()));
			// children will be placed this amount below the parent
			int incrementY = (int) Math.round(Node.DEFAULT_SIZE.getY() / 2d);
			while (!currentNodes.isEmpty()) {
				Set<INode> nextNodes = new HashSet<>();
				for (INode node : currentNodes) {
					// the shape associated with current node
					UShape shape = nodeToShapeMap.get(node);
					// move the node to its respective position
					shape.setLocation(shape.getX(), positionY);
					// add child to next iteration
					for (INode child : node.getChildNodes()) {
						// only consider those associated with the shapes
						// provided in the parameter
						if (nodeToShapeMap.containsKey(child)) {
							nextNodes.add(child);
						}
					}
				}
				// use the children in the next iteration
				currentNodes = nextNodes;
				// the children shall be placed below their parents
				positionY += incrementY;
			}
		} // else just use their current Y positions

		// sort the list by their current horizontal position
		Collections.sort(nodeShapeList, (shape1, shape2) -> {
			return shape1.getY() - shape2.getY();
		});
		// adjust their horizontal positions if nodes overlap.
		for (int s1 = 0; s1 < (nodeShapeList.size() - 1); s1++) {
			// check if the current node overlap with the next
			if (((nodeShapeList.get(s1).getX()
					+ nodeShapeList.get(s1).getWidth()) >= nodeShapeList
							.get(s1 + 1).getX())
					&& (((nodeShapeList.get(s1).getY() + nodeShapeList.get(s1)
							.getHeight()) >= nodeShapeList.get(s1 + 1).getY())
							|| (nodeShapeList.get(s1 + 1).getY() + nodeShapeList
									.get(s1 + 1).getHeight()) >= nodeShapeList
											.get(s1).getY())) {
				// if they overlap, move the next nodes
				// (the ones with larger Y) to the "bottom"
				int s2 = s1;
				for (; s2 < nodeShapeList.size() - 1; s2++) {
					nodeShapeList.get(s2 + 1).setLocation(
							// keep the horizontal position the same
							nodeShapeList.get(s2 + 1).getX(),
							nodeShapeList.get(s2).getY()
									// move accordingly to the height
									+ nodeShapeList.get(s2).getHeight() + 10);
					nodeShapeList.get(s2 + 1).repaint();
				}
			}
		}

		// make sure the arcs are still connected to the nodes
		updateLines();

		// resize the canvas accordingly to the new position of the nodes
		this.fitCanvasSizeToAllUShapes();

	}
	
	/**
	 * Adds dotted between the source and the destination node
	 * @param source source node
	 * @param destination destination node
	 * @return added line
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	public Component addUShapeDashedLineBetweenFilteredNode(Node source, Node destination) {
		UShapeLine line = new UShapeLine(this, getNodeUShape(source), getNodeUShape(destination));
		line.setEdge(new Edge(source, destination));
		Component c= add(line, -1);
		line.setStroke(UShapeLine.dashed);
		
		//graphics will be null in the unit test cases when the view is not visible
		try {
			line.paintComponent(line.getGraphics());
		} catch(Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		return c;
	
	}
	
	/**
	 * Disable filtered out nodes and the edges between filtered out nodes
	 * @param filteredNodes 
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	public void disableFilteredOutNodes(List<Node> filteredNodes) {
		int totalComponent = this.getComponentCount();
		for (int component = 0; component < totalComponent; component++) {
			UShape shape = (UShape) this.getComponent(component);
			
				if (shape instanceof INodeHolderShape
						&& (((INodeHolderShape) shape).getNode() != null) && !filteredNodes.contains(((INodeHolderShape) shape).getNode())) {
					shape.setVisible(false);
				}
				if (shape instanceof IEdgeHolderShape
						&& (((IEdgeHolderShape) shape).getEdge() != null)) {
					Edge edge = ((IEdgeHolderShape) shape).getEdge();
					if (!(filteredNodes.contains(edge.getOriginNode()) && filteredNodes.contains(edge.getDestinationNode()))) {
						shape.setVisible(false);
					}
				}
		}
		
	}
	
	/**
	 * Enable all the nodes before starting filter node functionality
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	public void enableFilteredOutNodes() {
		int totalComponent = this.getComponentCount();
		for (int component = 0; component < totalComponent; component++) {
			UShape shape = (UShape) this.getComponent(component);
			
			if (shape instanceof INodeHolderShape
					&& (((INodeHolderShape) shape).getNode() != null)) {
				shape.setVisible(true);
			} else if (shape instanceof IEdgeHolderShape
					&& (((IEdgeHolderShape) shape).getEdge() != null)) {
				shape.setVisible(true);
			}
		}
	}
	
	/**
	 * Deletes added edge while filtering nodes
	 * @param componentList list of added edges
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	public void deleteAddedEdges(List<Component> componentList) {
		for (int component = 0; component < componentList.size(); component++) {
			UShape shape = (UShape) componentList.get(component);
			shape.setVisible(false);
		}
	}
	
	/**
	 * @return if true, {@link #paintComponent(Graphics)} of {@link UShapeState}
	 *         associated with nodes in this canvas will assume that marginal
	 *         probabilities of hierarchical (second order) BN are near normally
	 *         distributed, so interval will have the mean at the center, and
	 *         half of its length will be a multiple of the standard deviation
	 *         (just like normal distribution). If false, then
	 *         {@link StatisticalSummary#getMax()} and
	 *         {@link StatisticalSummary#getMin()} shall be used instead. If
	 *         percentiles are supported, percentiles at p =
	 *         {@link #getUpperPercentile()} and p =
	 *         {@link #getLowerPercentile()} shall be used.
	 * @see UShapeState#isAssumingNormalDistMarginal()
	 * @see #getUpperPercentile()
	 * @see #getLowerPercentile()
	 */
	public boolean isAssumingNormalDistMarginal() {
		return isAssumingNormalDistMarginal;
	}

	/**
	 * @param isAssumingNormalDistMarginal
	 *            : if true, {@link #paintComponent(Graphics)} of
	 *            {@link UShapeState} associated with nodes in this canvas will
	 *            assume that marginal probabilities of hierarchical (second
	 *            order) BN are near normally distributed, so interval will have
	 *            the mean at the center, and half of its length will be a
	 *            multiple of the standard deviation (just like normal
	 *            distribution). If false, then
	 *            {@link StatisticalSummary#getMax()} and
	 *            {@link StatisticalSummary#getMin()} shall be used instead.If
	 *            percentiles are supported, percentiles at p =
	 *            {@link #getUpperPercentile()} and p =
	 *            {@link #getLowerPercentile()} shall be used.
	 * @see UShapeState#isAssumingNormalDistMarginal()
	 * @see #getUpperPercentile()
	 * @see #getLowerPercentile()
	 */
	public void setAssumingNormalDistMarginal(
			boolean isAssumingNormalDistMarginal) {
		this.isAssumingNormalDistMarginal = isAssumingNormalDistMarginal;
	}
	

	/**
	 * @return a confidence interval of this value will be considered when
	 *         rendering probability intervals. For instance, implementations
	 *         may consider setting this to .95 in order to use .975th
	 *         percentile and .025-th percentile.
	 * @see #isAssumingNormalDistMarginal()
	 */
	public float getConfidenceIntervalSpecification() {
		return confidenceIntervalSpecification;
	}

	/**
	 * @param ci
	 *            : a confidence interval of this value will be considered when
	 *            rendering probability intervals. For instance, implementations
	 *            may consider setting this to .95 in order to use .975th
	 *            percentile and .025-th percentile.
	 * @see #isAssumingNormalDistMarginal()
	 */
	public void setConfidenceIntervalSpecification(float ci) {
		this.confidenceIntervalSpecification = ci;
	}

	/**
	 * @return if true,
	 *         {@link #redistributeUShapeProbabilisticNodeVertically(List)} and
	 *         {@link #redistributeUShapeProbabilisticNode(List)} will use the
	 *         parent/child partial order for the vertical redistribution of the
	 *         nodes.
	 */
	public boolean isRedistributeByBNDependency() {
		return redistributeByBNDependency;
	}

	/**
	 * @param useBNDependency
	 *            : if true,
	 *            {@link #redistributeUShapeProbabilisticNodeVertically(List)}
	 *            and {@link #redistributeUShapeProbabilisticNode(List)} will
	 *            use the parent/child partial order for the vertical
	 *            redistribution of the nodes.
	 */
	public void setRedistributeByBNDependency(boolean useBNDependency) {
		this.redistributeByBNDependency = useBNDependency;
	}

	// -----------------------------------------------------------------------------------
	// Zoom and pan (issue #59)
	//
	// The shapes keep their model coordinates (the ones saved in the file) whatever the
	// zoom: only painting is scaled (paint), and what Swing measures in unscaled
	// coordinates is corrected where it enters the canvas: mouse events and hit tests
	// (toModelEvent, contains in UShape), repaint areas (repaint), popup and scroll
	// positions. The component itself is sized in view pixels, so the scroll pane scrolls
	// over the zoomed network.
	// -----------------------------------------------------------------------------------

	/** Name of the bound property fired when the zoom changes (old and new factor). */
	public static final String ZOOM_PROPERTY = "zoom";

	/** The zoom factor: 1 is 100%, see {@link #setZoom(double)}. */
	private double zoom = 1.0;

	/** The model size last given to {@link #setModelPreferredSize(Dimension)}. */
	private Dimension modelPreferredSize;

	/** The view (preferred) size {@link #modelPreferredSize} was scaled to. */
	private Dimension scaledPreferredSize;

	/**
	 * How far (model coordinates) the canvas reaches beyond {@link #modelPreferredSize} so
	 * the last zoom could keep the point under the pointer still; null for no extra room.
	 */
	private Dimension modelReach;

	/** Whether Swing's drag autoscrolling was asked for, see {@link #setAutoscrolls(boolean)}. */
	private boolean autoscrollsWanted = false;

	/** Wheel zoom, pinch, and Space/middle-button panning of this canvas. */
	private final CanvasNavigator navigator = new CanvasNavigator(this);

	/** Greater than 0 while the canvas itself scrolls its viewport, see {@link #isNavigating()}. */
	private int navigating = 0;

	/**
	 * @return true while the canvas is zooming or being panned, i.e. while it moves its own
	 *         scroll bars. Scroll bar listeners that rebuild the canvas must wait: a rebuild
	 *         in the middle of a pan would remove the shape the drag started on, and Swing
	 *         would stop sending it the drag.
	 */
	public boolean isNavigating() {
		return navigating > 0 || navigator.isPanning();
	}

	/**
	 * Runs {@code task}, which scrolls or zooms the canvas, with {@link #isNavigating()}
	 * true.
	 *
	 * @param task the navigation
	 */
	void navigate(Runnable task) {
		navigating++;
		try {
			task.run();
		} finally {
			navigating--;
		}
	}

	/**
	 * @return the zoom factor: 1 is 100%, 0.5 is 50%, 2 is 200%
	 */
	public double getZoom() {
		return zoom;
	}

	/**
	 * @return the navigator handling this canvas's wheel zoom, pinch and panning
	 */
	public CanvasNavigator getNavigator() {
		return navigator;
	}

	/**
	 * Zooms around the middle of the visible area.
	 *
	 * @param newZoom the zoom factor, kept within [{@link CanvasZoom#MIN_ZOOM},
	 *                {@link CanvasZoom#MAX_ZOOM}]
	 * @see #setZoom(double, Point)
	 */
	public void setZoom(double newZoom) {
		setZoom(newZoom, null);
	}

	/**
	 * Changes the zoom, keeping the network point under {@code anchor} where it is on the
	 * screen: zooming with the wheel keeps the point under the mouse pointer still.
	 * Node positions do not change. Fires {@link #ZOOM_PROPERTY}.
	 *
	 * @param newZoom the zoom factor, kept within [{@link CanvasZoom#MIN_ZOOM},
	 *                {@link CanvasZoom#MAX_ZOOM}]
	 * @param anchor  the fixed point, relative to the scroll pane's viewport (see
	 *                {@link #toViewportPoint(Point)}); null for the middle of the viewport
	 */
	public void setZoom(final double newZoom, final Point anchor) {
		navigate(new Runnable() {
			public void run() {
				applyZoom(newZoom, anchor);
			}
		});
	}

	private void applyZoom(double newZoom, Point anchor) {
		newZoom = CanvasZoom.clamp(newZoom);
		if (Math.abs(newZoom - 1.0) < 0.005) {
			newZoom = 1.0; // wheel zooming passes near 100%: land on the crisp, unscaled view
		}
		double oldZoom = zoom;
		if (CanvasZoom.same(oldZoom, newZoom)) {
			return;
		}
		JViewport viewport = getScrollViewport();
		Point canvasOrigin = null;
		Point viewPosition = null;
		if (viewport != null) {
			canvasOrigin = canvasOriginInView(viewport);
			Point p = viewport.getViewPosition();
			viewPosition = new Point(p.x - canvasOrigin.x, p.y - canvasOrigin.y);
			if (anchor == null) {
				Dimension extent = viewport.getExtentSize();
				anchor = new Point(extent.width / 2, extent.height / 2);
			}
		}

		// the model area the canvas must cover does not depend on the zoom
		Dimension model = getModelPreferredSize();
		Rectangle content = getContentBounds();
		if (content != null) {
			model.width = Math.max(model.width, content.x + content.width);
			model.height = Math.max(model.height, content.y + content.height);
		}

		// keep the point under the anchor still: the canvas must reach as far as the area
		// shown after zooming, even if the network does not (the canvas cannot scroll left
		// of or above its origin, so near the origin the point may still move)
		Point wanted = null;
		Dimension reach = new Dimension(model);
		if (viewport != null) {
			wanted = CanvasZoom.anchoredViewPosition(viewPosition, anchor, oldZoom, newZoom);
			Dimension extent = viewport.getExtentSize();
			reach.width = Math.max(reach.width,
					(int) Math.ceil((Math.max(0, wanted.x) + extent.width) / newZoom));
			reach.height = Math.max(reach.height,
					(int) Math.ceil((Math.max(0, wanted.y) + extent.height) / newZoom));
		}

		zoom = newZoom;
		super.setAutoscrolls(autoscrollsWanted && zoom == 1.0);
		setModelPreferredSize(model, reach);
		setSize(toViewSize(reach));
		revalidate();

		if (viewport != null) {
			// lay the scroll pane out now, so the new position is not clamped to the old size
			Component root = SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
			(root != null ? root : viewport).validate();
			wanted.translate(canvasOrigin.x, canvasOrigin.y);
			viewport.setViewPosition(
					CanvasZoom.clampViewPosition(wanted, viewport.getViewSize(), viewport.getExtentSize()));
		}
		repaint();
		firePropertyChange(ZOOM_PROPERTY, oldZoom, newZoom);
	}

	/** Zooms in one step (⌘+), around the middle of the visible area. */
	public void zoomIn() {
		setZoom(CanvasZoom.zoomIn(zoom));
	}

	/** Zooms out one step (⌘−), around the middle of the visible area. */
	public void zoomOut() {
		setZoom(CanvasZoom.zoomOut(zoom));
	}

	/** Back to 100% (⌘0), around the middle of the visible area. */
	public void resetZoom() {
		setZoom(1.0);
	}

	/**
	 * Zooms so the whole network fits in the visible area (⇧⌘1), centred, never above
	 * {@link CanvasZoom#MAX_FIT_ZOOM}. Does nothing on an empty canvas but return to 100%.
	 */
	public void zoomToFit() {
		zoomToFit(CanvasZoom.MAX_FIT_ZOOM);
	}

	/**
	 * As {@link #zoomToFit()}, but never above a zoom of the caller's, such as 1 for a file that opens.
	 *
	 * @param largest the largest zoom to use; 1 is 100%
	 */
	public void zoomToFit(final double largest) {
		navigate(new Runnable() {
			public void run() {
				applyZoomToFit(largest);
			}
		});
	}

	/**
	 * As {@code zoomToFit(1)}, for a file that opens or a view that is shown for the first time (#2994). In a window so small
	 * that the whole network couldn't be read, although it could in one of {@link CanvasZoom#ROOMY}, the network shows at
	 * 100% with scroll bars instead, from its top left.
	 *
	 * @param keepInView where on the canvas something is that has to be in view, asked at the new zoom; it may give null
	 */
	public void zoomToOpen(final Supplier<Rectangle> keepInView) {
		navigate(new Runnable() {
			public void run() {
				Rectangle content = getContentBounds();
				JViewport viewport = getScrollViewport();
				if (content == null || viewport == null || CanvasZoom.fitZoom(content, roomToFit(viewport)) >= CanvasZoom.READABLE
						|| CanvasZoom.fitZoom(content, CanvasZoom.ROOMY) < CanvasZoom.READABLE) {
					applyZoomToFit(1);
					return;
				}
				applyZoom(1.0, null);
				JScrollPane pane = paneWithBarsAsNeeded();
				if (pane != null) {
					coverOnly(content, pane);
				}
				Point origin = canvasOriginInView(viewport);
				Point topLeft = new Point(content.x - CanvasZoom.FIT_MARGIN + origin.x, content.y - CanvasZoom.FIT_MARGIN + origin.y);
				viewport.setViewPosition(CanvasZoom.clampViewPosition(topLeft, viewport.getViewSize(), viewport.getExtentSize()));
				Rectangle kept = keepInView.get();
				if (kept != null) {
					kept = new Rectangle(kept); // with the same room around it as the topmost node gets
					kept.grow(CanvasZoom.FIT_MARGIN, CanvasZoom.FIT_MARGIN);
				} else {
					kept = firstNodeIfNoneIsSeen(viewport.getViewRect(), origin);
				}
				if (kept != null) {
					bringIntoView(viewport, kept, origin);
				}
			}
		});
	}

	/**
	 * Scrolls no further than it takes to see {@code room}, or its top left if it is larger than the view. The viewport is
	 * moved itself: {@link #scrollRectToVisible} would stop at one that is between the canvas and the scroll pane.
	 */
	private static void bringIntoView(JViewport viewport, Rectangle room, Point origin) {
		Point at = viewport.getViewPosition();
		Dimension extent = viewport.getExtentSize();
		int x = room.x + origin.x;
		int y = room.y + origin.y;
		Point wanted = new Point(Math.min(x, Math.max(at.x, x + room.width - extent.width)),
				Math.min(y, Math.max(at.y, y + room.height - extent.height)));
		viewport.setViewPosition(CanvasZoom.clampViewPosition(wanted, viewport.getViewSize(), extent));
	}

	/**
	 * The top left of a network can be empty.
	 *
	 * @return the room of the topmost node, the leftmost of several, if no node is whole in {@code view}; else null
	 */
	private Rectangle firstNodeIfNoneIsSeen(Rectangle view, Point origin) {
		Rectangle seen = new Rectangle(view);
		seen.translate(-origin.x, -origin.y);
		Rectangle first = null;
		for (Rectangle node : getNodeBounds()) {
			if (seen.contains(node)) {
				return null;
			}
			if (first == null || node.y < first.y || node.y == first.y && node.x < first.x) {
				first = node;
			}
		}
		if (first == null) {
			return null;
		}
		Rectangle around = new Rectangle(first);
		around.grow(CanvasZoom.FIT_MARGIN, CanvasZoom.FIT_MARGIN);
		return around;
	}

	/** @return where each node that can be seen is, at 100% */
	protected List<Rectangle> getNodeBounds() {
		List<Rectangle> nodes = new ArrayList<Rectangle>();
		for (Component c : getComponents()) {
			if (c instanceof INodeHolderShape && c.isVisible()) {
				nodes.add(c.getBounds());
			}
		}
		return nodes;
	}

	/** @return the size that a network has to fit into: with no scroll bars their room counts too */
	private Dimension roomToFit(JViewport viewport) {
		JScrollPane pane = paneWithBarsAsNeeded();
		if (pane == null) {
			return viewport != null ? viewport.getExtentSize() : getVisibleRect().getSize();
		}
		Insets border = pane.getInsets();
		return new Dimension(pane.getWidth() - border.left - border.right, pane.getHeight() - border.top - border.bottom);
	}

	private void applyZoomToFit(double largest) {
		Rectangle content = getContentBounds();
		JViewport viewport = getScrollViewport();
		if (content == null) {
			applyZoom(1.0, null);
			JScrollPane empty = paneWithBarsAsNeeded();
			if (empty != null) {
				coverOnly(new Rectangle(), empty);
			}
			return;
		}
		JScrollPane pane = paneWithBarsAsNeeded();
		Dimension extent = roomToFit(viewport);
		applyZoom(Math.min(largest, CanvasZoom.fitZoom(content, extent)), null);
		if (pane != null) {
			coverOnly(content, pane);
			extent = viewport.getExtentSize();
		}
		if (viewport != null) {
			Point origin = canvasOriginInView(viewport);
			Point wanted = new Point((int) Math.round(content.getCenterX() * zoom) - extent.width / 2 + origin.x,
					(int) Math.round(content.getCenterY() * zoom) - extent.height / 2 + origin.y);
			viewport.setViewPosition(CanvasZoom.clampViewPosition(wanted, viewport.getViewSize(), extent));
		}
	}

	/** Whether fitting leaves no scroll bars, see {@link #setFitWithoutScrollBars(boolean)}. */
	private boolean fitWithoutScrollBars = false;

	/**
	 * Lets {@link #zoomToFit()} make the canvas as small as the network, so that a scroll pane with bars only as needed shows
	 * none (#2985). Off unless a window switches it on.
	 *
	 * @param without whether to do so
	 */
	public void setFitWithoutScrollBars(boolean without) {
		this.fitWithoutScrollBars = without;
	}

	/** @return the scroll pane around this canvas if fitting has to leave it without scroll bars, else null */
	private JScrollPane paneWithBarsAsNeeded() {
		if (!fitWithoutScrollBars) {
			return null;
		}
		JScrollPane pane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
		return pane != null && pane.getViewport() == getScrollViewport() ? pane : null;
	}

	/** Forgets the room the canvas had for an earlier zoom or a larger window, so that it needs no scroll bars for it. */
	private void coverOnly(Rectangle content, JScrollPane pane) {
		Dimension network = new Dimension(content.x + content.width, content.y + content.height);
		setModelPreferredSize(network, network);
		setSize(toViewSize(network));
		revalidate();
		pane.validate();
	}

	/**
	 * @return the smallest model rectangle holding every visible shape (nodes and arcs), or
	 *         null if there is none
	 */
	public Rectangle getContentBounds() {
		if (arcLabels != null) {
			ArcLabels.layout(this, arcLabels); // the boxes count too: a long text may reach beyond every node
		}
		Rectangle bounds = null;
		for (int i = 0; i < getComponentCount(); i++) {
			Component c = getComponent(i);
			if (!(c instanceof UShape) || !c.isVisible() || c.getWidth() <= 0 || c.getHeight() <= 0) {
				continue;
			}
			bounds = bounds == null ? c.getBounds() : bounds.union(c.getBounds());
			if (arcLabels != null && c instanceof UShapeLine && ((UShapeLine) c).labelBox != null) {
				bounds = bounds.union(((UShapeLine) c).labelBox.getBounds());
			}
		}
		return bounds;
	}

	/**
	 * @return the viewport of the scroll pane the canvas is shown in (the outermost one
	 *         that scrolls it), or null if it is not in one
	 */
	public JViewport getScrollViewport() {
		JScrollPane scrollPane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
		if (scrollPane != null && scrollPane.getViewport() != null) {
			return scrollPane.getViewport();
		}
		return getParent() instanceof JViewport ? (JViewport) getParent() : null;
	}

	/**
	 * @param viewport the scroll viewport
	 * @return where this canvas's (0,0) is in the viewport's view (usually (0,0); the
	 *         network window nests the canvas in a second viewport)
	 */
	private Point canvasOriginInView(JViewport viewport) {
		Component view = viewport.getView();
		if (view == null || view == this) {
			return new Point();
		}
		return SwingUtilities.convertPoint(this, 0, 0, view);
	}

	/**
	 * @param canvasPoint a point relative to this component, as Swing reports it (view
	 *                    coordinates, e.g. a wheel event's position)
	 * @return the same point relative to the scroll viewport, for
	 *         {@link #setZoom(double, Point)}; the point itself if there is no viewport
	 */
	public Point toViewportPoint(Point canvasPoint) {
		JViewport viewport = getScrollViewport();
		return viewport == null ? new Point(canvasPoint) : SwingUtilities.convertPoint(this, canvasPoint, viewport);
	}

	/**
	 * @param model a point in model coordinates (where nodes are)
	 * @return the point on the canvas component, in view pixels
	 */
	public Point2D toView(Point2D model) {
		return CanvasZoom.toView(model, zoom);
	}

	/**
	 * @param view a point on the canvas component, in view pixels
	 * @return the point in model coordinates
	 */
	public Point2D toModel(Point2D view) {
		return CanvasZoom.toModel(view, zoom);
	}

	/**
	 * @param model a size in model coordinates
	 * @return the size in view pixels (rounded up)
	 */
	public Dimension toViewSize(Dimension model) {
		return new Dimension((int) Math.ceil(model.width * zoom - 1e-9), (int) Math.ceil(model.height * zoom - 1e-9));
	}

	/**
	 * @return the size of the canvas in model coordinates: the component's size divided by
	 *         the zoom
	 */
	public Dimension getModelSize() {
		return new Dimension((int) Math.ceil(getWidth() / zoom - 1e-9), (int) Math.ceil(getHeight() / zoom - 1e-9));
	}

	/**
	 * @return the preferred size of the canvas in model coordinates, i.e. the area of the
	 *         network it must let the user scroll to
	 */
	public Dimension getModelPreferredSize() {
		Dimension preferred = getPreferredSize();
		if (modelPreferredSize != null && preferred.equals(scaledPreferredSize)) {
			return new Dimension(modelPreferredSize); // exact, no rounding drift
		}
		return new Dimension((int) Math.ceil(preferred.width / zoom - 1e-9),
				(int) Math.ceil(preferred.height / zoom - 1e-9));
	}

	/**
	 * Sets the preferred size from a model size: use this rather than
	 * {@link #setPreferredSize(Dimension)}, which takes view pixels.
	 *
	 * @param model the area of the network the canvas must cover, in model coordinates
	 */
	public void setModelPreferredSize(Dimension model) {
		setModelPreferredSize(model, modelReach != null ? modelReach : model);
	}

	/**
	 * Sets the preferred size from a model size, letting the canvas reach further (e.g. so
	 * a zoom can keep the point under the pointer still) without counting the extra room
	 * as part of the network area: {@link #getModelPreferredSize()} still returns
	 * {@code model}. The extra room stays until the next zoom change.
	 *
	 * @param model the area of the network the canvas must cover, in model coordinates
	 * @param reach the area it covers for now (at least {@code model} on each axis)
	 */
	protected void setModelPreferredSize(Dimension model, Dimension reach) {
		modelPreferredSize = new Dimension(model);
		modelReach = new Dimension(reach);
		scaledPreferredSize = toViewSize(
				new Dimension(Math.max(model.width, reach.width), Math.max(model.height, reach.height)));
		setPreferredSize(new Dimension(scaledPreferredSize));
	}

	/**
	 * Remembers the request and lets Swing autoscroll while dragging only at 100%: Swing
	 * compares mouse positions with the visible area without knowing about the zoom.
	 * Zoomed, {@link #processMouseMotionEvent(MouseEvent)} scrolls instead.
	 */
	@Override
	public void setAutoscrolls(boolean autoscrolls) {
		autoscrollsWanted = autoscrolls;
		super.setAutoscrolls(autoscrolls && zoom == 1.0);
	}

	/**
	 * Scrolls so that a model rectangle is visible. Children call this through
	 * {@link JComponent#scrollRectToVisible(Rectangle)} with their own (model) bounds
	 * added, e.g. the in-place rename field.
	 *
	 * @param modelRect the rectangle, in model coordinates
	 */
	@Override
	public void scrollRectToVisible(Rectangle modelRect) {
		super.scrollRectToVisible(zoom == 1.0 ? modelRect : CanvasZoom.toView(modelRect, zoom));
	}

	/** Repaints the whole canvas (its size is already in view pixels). */
	@Override
	public void repaint() {
		super.repaint(0, 0, 0, getWidth(), getHeight());
	}

	/**
	 * Repaints a model area. Swing calls this with model coordinates when a shape moves,
	 * is removed or changes, and {@link UShape#repaint(long, int, int, int, int)} sends
	 * shape repaints here; the area is scaled to the pixels it covers on screen.
	 */
	@Override
	public void repaint(long tm, int x, int y, int width, int height) {
		if (zoom == 1.0) {
			super.repaint(tm, x, y, width, height);
			return;
		}
		Rectangle view = CanvasZoom.toView(new Rectangle(x, y, width, height), zoom);
		view.grow(1, 1); // anti-aliased edges
		super.repaint(tm, view.x, view.y, view.width, view.height);
	}

	/**
	 * Shows a context menu at a point given in the coordinates a (zoom-corrected) mouse
	 * event reported, so the menu opens under the pointer at any zoom.
	 *
	 * @param popup   the menu
	 * @param invoker this canvas or one of its shapes (the event's component)
	 * @param x       x relative to {@code invoker}, model units
	 * @param y       y relative to {@code invoker}, model units
	 */
	public void showPopup(JPopupMenu popup, Component invoker, int x, int y) {
		if (zoom == 1.0 || invoker == null || (invoker != this && !SwingUtilities.isDescendingFrom(invoker, this))) {
			popup.show(invoker, x, y);
			return;
		}
		Point offset = invoker == this ? new Point() : offsetInCanvas(invoker, this);
		popup.show(this, (int) Math.round((x + offset.x) * zoom), (int) Math.round((y + offset.y) * zoom));
	}

	/**
	 * Space was pressed and let go on the canvas, which has the focus, and it didn't move the canvas in between. The key itself never arrives
	 * here while the pointer is over the canvas. Does nothing; a canvas with something to choose can use it.
	 */
	protected void spaceTapped() {
		// nothing to choose
	}

	/** Pan gestures first, then the event in model coordinates. */
	@Override
	protected void processMouseEvent(MouseEvent e) {
		if (navigator.interceptMouse(e)) {
			e.consume();
			return;
		}
		MouseEvent model = toModelEvent(this, e);
		super.processMouseEvent(model);
		mouseSeen(null, model);
		if (model != e && model.isConsumed()) {
			e.consume();
		}
	}

	/** Pan gestures first, then the event in model coordinates (and drag scrolling when zoomed). */
	@Override
	protected void processMouseMotionEvent(MouseEvent e) {
		if (navigator.interceptMouse(e)) {
			e.consume();
			return;
		}
		MouseEvent model = toModelEvent(this, e);
		super.processMouseMotionEvent(model);
		mouseSeen(null, model);
		if (model != e && model.isConsumed()) {
			e.consume();
		}
		if (autoscrollsWanted && zoom != 1.0 && e.getID() == MouseEvent.MOUSE_DRAGGED) {
			final Rectangle pointer = new Rectangle(e.getX(), e.getY(), 1, 1);
			navigate(new Runnable() {
				public void run() {
					UCanvas.super.scrollRectToVisible(pointer);
				}
			});
		}
	}

	@Override
	public void addNotify() {
		super.addNotify();
		navigator.attach();
	}

	@Override
	public void removeNotify() {
		navigator.detach();
		super.removeNotify();
	}

	/**
	 * @param c a component
	 * @return the closest {@link UCanvas} containing {@code c} (not {@code c} itself), or
	 *         null
	 */
	static UCanvas canvasOf(Component c) {
		for (Component p = c == null ? null : c.getParent(); p != null; p = p.getParent()) {
			if (p instanceof UCanvas) {
				return (UCanvas) p;
			}
		}
		return null;
	}

	/**
	 * @param c a component
	 * @return the canvas containing {@code c} if it is zoomed (not at 100%), else null
	 */
	public static UCanvas zoomedCanvasOf(Component c) {
		UCanvas canvas = canvasOf(c);
		return canvas != null && canvas.zoom != 1.0 ? canvas : null;
	}

	/**
	 * @param c      a component inside {@code canvas}
	 * @param canvas the canvas
	 * @return where {@code c}'s (0,0) is in the canvas, in model coordinates: the sum of
	 *         the locations of {@code c} and its ancestors below the canvas
	 */
	static Point offsetInCanvas(Component c, UCanvas canvas) {
		Point offset = new Point();
		for (Component p = c; p != null && p != canvas; p = p.getParent()) {
			offset.translate(p.getX(), p.getY());
		}
		return offset;
	}

	/**
	 * Lets the canvas use a mouse event for panning before the component on it gets it.
	 *
	 * @param c the canvas or a component on it, receiving {@code e}
	 * @param e the event, as Swing delivers it
	 * @return true if the event panned the canvas and must be dropped
	 */
	public static boolean interceptNavigation(Component c, MouseEvent e) {
		UCanvas canvas = c instanceof UCanvas ? (UCanvas) c : canvasOf(c);
		return canvas != null && canvas.navigator.interceptMouse(e);
	}

	/**
	 * Corrects a mouse position Swing measured on a zoomed canvas: see
	 * {@link CanvasZoom#unzoomLocal(double, double, double)}.
	 *
	 * @param c the canvas or a component on it
	 * @param x x relative to {@code c}, as Swing reports it
	 * @param y y relative to {@code c}, as Swing reports it
	 * @return the point relative to {@code c} in model units, or null if {@code c} is not
	 *         on a zoomed canvas (the point is right as it is)
	 */
	public static Point2D toModelLocal(Component c, double x, double y) {
		UCanvas canvas = c instanceof UCanvas ? (UCanvas) c : zoomedCanvasOf(c);
		if (canvas == null || canvas.zoom == 1.0) {
			return null;
		}
		Point offset = c == canvas ? new Point() : offsetInCanvas(c, canvas);
		return new Point2D.Double(CanvasZoom.unzoomLocal(x, offset.x, canvas.zoom),
				CanvasZoom.unzoomLocal(y, offset.y, canvas.zoom));
	}

	/**
	 * Hit test for components on a zoomed canvas: whether the point Swing asks about
	 * (unscaled) falls inside {@code c} once the zoom is taken into account.
	 *
	 * @param c the component
	 * @param x x relative to {@code c}, as Swing measures it
	 * @param y y relative to {@code c}, as Swing measures it
	 * @return the point to test relative to {@code c}, in model units (the given point if
	 *         {@code c} is not on a zoomed canvas)
	 */
	public static Point toModelHitPoint(Component c, int x, int y) {
		Point2D model = toModelLocal(c, x, y);
		return model == null ? new Point(x, y)
				: new Point((int) Math.floor(model.getX()), (int) Math.floor(model.getY()));
	}

	/**
	 * @param c the canvas or a component on it, receiving {@code e}
	 * @param e a mouse event as Swing delivers it
	 * @return {@code e} itself at 100% or off a canvas, otherwise a copy with the position
	 *         in model coordinates relative to {@code c} (screen position unchanged)
	 */
	public static MouseEvent toModelEvent(Component c, MouseEvent e) {
		if (e instanceof java.awt.event.MouseWheelEvent) {
			return e; // the wheel zooms or scrolls in view pixels
		}
		Point2D model = toModelLocal(c, e.getX(), e.getY());
		if (model == null) {
			return e;
		}
		return new MouseEvent(e.getComponent(), e.getID(), e.getWhen(), e.getModifiers() | e.getModifiersEx(),
				(int) Math.floor(model.getX()), (int) Math.floor(model.getY()), e.getXOnScreen(), e.getYOnScreen(),
				e.getClickCount(), e.isPopupTrigger(), e.getButton());
	}

	/**
	 * Sends a repaint request of a component on a zoomed canvas to the canvas, scaled.
	 * Swing would otherwise repaint the unscaled area, leaving stale pixels.
	 *
	 * @param c      the component asking for a repaint
	 * @param tm     as in {@link JComponent#repaint(long, int, int, int, int)}
	 * @param x      x of the area, relative to {@code c}
	 * @param y      y of the area, relative to {@code c}
	 * @param width  width of the area
	 * @param height height of the area
	 * @return true if it was redirected; false if {@code c} is not on a zoomed canvas and
	 *         must repaint itself
	 */
	public static boolean repaintZoomed(Component c, long tm, int x, int y, int width, int height) {
		UCanvas canvas = zoomedCanvasOf(c);
		if (canvas == null) {
			return false;
		}
		if (!c.isShowing()) {
			return true; // nothing on screen to refresh
		}
		Point offset = offsetInCanvas(c, canvas);
		canvas.repaint(tm, x + offset.x, y + offset.y, width, height);
		return true;
	}

	/**
	 * Runs {@code task} with the canvas at 100% and restores the zoom and scroll position
	 * afterwards, e.g. to save the network as an image of its real size.
	 *
	 * @param task what to do at 100%
	 */
	public void runAtActualSize(Runnable task) {
		if (zoom == 1.0) {
			task.run();
			return;
		}
		double before = zoom;
		JViewport viewport = getScrollViewport();
		Point position = viewport == null ? null : viewport.getViewPosition();
		setZoom(1.0);
		try {
			task.run();
		} finally {
			setZoom(before);
			if (viewport != null) {
				navigate(new Runnable() {
					public void run() {
						viewport.setViewPosition(CanvasZoom.clampViewPosition(position, viewport.getViewSize(),
								viewport.getExtentSize()));
					}
				});
			}
		}
	}
}
