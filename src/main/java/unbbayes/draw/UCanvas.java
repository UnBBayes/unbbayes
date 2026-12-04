package unbbayes.draw;

import java.awt.Color;
import unbbayes.gui.util.Shortcuts;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;

import unbbayes.controller.NetworkController;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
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
	 * @return an instance of UShape representing the parameter n.
	 */
	public UShape getNodeUShape(Node n) {
		int size = this.getComponentCount();
		for (int i = 0; i < size; i++) {
			UShape shapeResult = null;
			UShape shape = (UShape) this.getComponent(i);
			if (shape == null) {
				continue;
			}

			shapeResult = getNodeUShape(shape, n);
			if (shapeResult != null)
				return shapeResult;

			if (shape.getNode() != null
					&& (shape.getNode() == n || shape.getNode().equals(n)))
				return shape;
		}

		return null;
	}

	public UShape getNodeUShape(UShape parent, Node n) {
		if (parent == null)
			return null;

		int size = parent.getComponentCount();
		for (int i = 0; i < size; i++) {
			UShape shape = (UShape) parent.getComponent(i);

			if (shape != null)
				if (shape.getNode() != null
						&& (shape.getNode() == n || shape.getNode().equals(n)))
					return shape;
		}

		return null;
	}

	public void fitCanvasSizeToAllUShapes() {
		Dimension s;
		Rectangle rc;
		UShape shape;
		int size;

		s = getSize();
		size = this.getComponentCount();

		for (int i = 0; i < size; i++) {
			shape = (UShape) this.getComponent(i);

			rc = shape.getBounds();

			s.width = Math.max(s.width, rc.x + rc.width);
			s.height = Math.max(s.height, rc.y + rc.height);
		}

		setPreferredSize(s);
		setSize(s);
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

	public void onPositionChanged(UShape s) {
		Dimension dim;
		dim = getSize();

		if (!(s instanceof UShapeLine)) {
			if (s.getCenterX() + s.getWidth() > dim.width) {
//				Debug.println(s.ID + "getCenterX=" + s.getCenterX());
				setPreferredSize(new Dimension(s.getCenterX() + s.getWidth(),
						dim.height));
				setSize(new Dimension(s.getCenterX() + s.getWidth(), dim.height));
			}

			if (s.getCenterY() + s.getHeight() > dim.height) {
//				Debug.println(s.ID + "getCenterY=" + s.getCenterY());
				setPreferredSize(new Dimension(dim.width, s.getCenterY()
						+ s.getHeight()));
				setSize(new Dimension(dim.width, s.getCenterY() + s.getHeight()));
			}
		}
	}

	public void onResizeToFitText() {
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
	 * this one, for every node and arc painted on it.
	 */
	@Override
	public void paint(Graphics g) {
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
		super.paint(g);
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
	 * {@link NodeStyle#GRID_SPACING} pixels, in {@link CanvasPalette#grid()}), only inside
	 * the clip so large canvases stay cheap. It only decorates: nothing snaps to it.
	 */
	protected void paintGrid(Graphics g) {
		Rectangle clip = g.getClipBounds();
		if (clip == null) {
			clip = new Rectangle(0, 0, getWidth(), getHeight());
		}
		int step = NodeStyle.GRID_SPACING;
		int dot = NodeStyle.GRID_DOT;
		int offset = step / 2; // dots sit between grid lines, away from the canvas edge
		g.setColor(CanvasPalette.current().grid());
		int startX = Math.floorDiv(clip.x - offset, step) * step + offset;
		int startY = Math.floorDiv(clip.y - offset, step) * step + offset;
		for (int y = startY; y < clip.y + clip.height; y += step) {
			for (int x = startX; x < clip.x + clip.width; x += step) {
				g.fillRect(x, y, dot, dot);
			}
		}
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
		shape.finalize();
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
			DeleteSelectedShape();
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

}