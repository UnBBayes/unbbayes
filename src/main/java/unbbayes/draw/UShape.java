package unbbayes.draw;

import unbbayes.gui.util.Shortcuts;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import unbbayes.controller.NetworkController;
import unbbayes.gui.GraphPane;
import unbbayes.gui.WindowStyle;
import unbbayes.prs.Node;
import unbbayes.util.Debug;

/*
 * CROSSHAIR_CURSOR, DEFAULT_CURSOR, E_RESIZE_CURSOR, HAND_CURSOR, ICONIFIED, MAXIMIZED_BOTH, 
 * MAXIMIZED_HORIZ, MAXIMIZED_VERT, MOVE_CURSOR, N_RESIZE_CURSOR, NE_RESIZE_CURSOR, NORMAL, 
 * NW_RESIZE_CURSOR, S_RESIZE_CURSOR, SE_RESIZE_CURSOR, SW_RESIZE_CURSOR, TEXT_CURSOR, 
 * W_RESIZE_CURSOR, WAIT_CURSOR
 * 
 */

public class UShape extends JComponent implements ActionListener,
		FocusListener, MouseMotionListener, MouseListener, Cloneable,
		ComponentListener {
	/**
	 * 
	 */
	private static final long serialVersionUID = 2906022266659227068L;

	public Point pressedPoint;

	public String m_state;

	public String m_shapeType;

	public String m_label;

	public UCanvas m_canvas;

	protected Color backColor;

	protected Color lineColor;

	protected Color drawColor;

	protected int m_cursor;

	protected BasicStroke stroke;

	protected boolean bUseSelection;

	protected Node node = null;

	public static final int GAP = 10;

	public static final String STATE_NONE = "None";

	public static final String STATE_SELECTED = "Selected";

	public static final String STATE_WAIT_EDIT = "WaitEdit";

	public static final String STATE_RESIZED = "Resized";

	public static final String STATE_MOVE = "Move";

	public static final String STATE_UPDATE = "Update";

	public static final String STATE_CHANGECURSOR = "ChangeCursor";

	public static final String STYPE_NONE = "None";

	public static final String TTYPE_NONE = "None";

	public static final String TTYPE_CENTER = "Center Text";

	public static final String TTYPE_LEFT = "Left Text";

	public static final String TTYPE_RIGHT = "Right Texte";

	public static final String TTYPE_TOP = "Top Text";

	public static final String TTYPE_BOTTOM = "Bottom Text";

	protected UShapeSizeBtn shape1;

	protected UShapeSizeBtn shape2;

	protected UShapeSizeBtn shape3;

	protected UShapeSizeBtn shape4;

	protected UShapeSizeBtn shape5;

	protected UShapeSizeBtn shape6;

	protected UShapeSizeBtn shape7;

	protected UShapeSizeBtn shape8;

	protected JTextField textInput;

	protected Rectangle rectText;

	protected Rectangle rectTitle;

	public JPopupMenu popup = new JPopupMenu();

	//
	protected String ID;

	protected static int nextId = 0;

	/**
	 * The shapes told when this one moves or resizes (for example the edges attached to a node).
	 * A {@link CopyOnWriteArrayList}, so {@link #sendMessageToFriends(String)} iterates a snapshot:
	 * a friend added or removed meanwhile, by another thread or by a friend reacting to the
	 * message, no longer throws {@code ConcurrentModificationException} (issue #1289). Friends
	 * change rarely and are few, so copying on each change is cheap.
	 */
	private List<UShape> friends;

	protected static Color m_tRed = new Color(255, 0, 0, 150);

	protected static Color m_tGreen = new Color(0, 255, 0, 150);

	protected static Color m_tBlue = new Color(0, 0, 255, 150);

	protected static Color m_tBlue2 = new Color(0, 0, 255, 50);

	protected static Color m_tYellow = new Color(255, 255, 50, 150);

	protected static Font m_biFont = new Font("Monospaced", Font.BOLD
			| Font.ITALIC, 36);

	protected static Font m_pFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

	protected static Font m_bFont = new Font("Serif", Font.BOLD, 24);

	final static BasicStroke stroke1 = new BasicStroke(1.0f);

	final static BasicStroke stroke2 = new BasicStroke(2.0f);

	final static BasicStroke stroke3 = new BasicStroke(3.0f);

	final static float dash1[] = { 10.0f };

	final static BasicStroke dashed = new BasicStroke(1.0f,
			BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, dash1, 0.0f);

	final static float dash2[] = { 15.0f, 3.0f };

	final static BasicStroke dashed2 = new BasicStroke(1.0f,
			BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, dash2, 0.0f);

	/** Load resource file from this package */
	public static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName());

	static public int iUpdate = 0;
	
	
	private Pattern nodeNamePattern = Node.DEFAULT_NODE_NAME_PATTERN;

	public UShape(UCanvas c, Node pNode, int x, int y, int w, int h) {

		super();
		createID();
		setName(this.ID);
		setLabel(this.ID);
		setCanvas(c);
		setState(STATE_NONE, null);
		setShapeType(STYPE_NONE);
		setLineColor(Color.blue);
		setBackColor(Color.white);
		setStroke(stroke1);

		// Debug.println("create Shape  = " + this.ID + " " + iUpdate++ );

		if (pNode != null) {
			setNode(pNode);
			// by young3
			updateNodeInformation();
		}

		addMouseMotionListener(this);
		addMouseListener(this);
		addComponentListener(this);

		// by young 1/23/2010
		// setCursor(Cursor.MOVE_CURSOR);
		setUseSelection(true);

		setBounds(x, y, w, h);
		setOpaque(false);

		rectText = new Rectangle(0, 0, w, h);
		rectTitle = new Rectangle(0, 0, w, h);

		friends = new CopyOnWriteArrayList<UShape>();
		pressedPoint = new Point();

	}

	/**
	 * Called when this shape leaves the canvas, so that no other shape keeps a reference to it. There is nothing to let go
	 * here; an arc overrides it. It replaces {@code finalize()}, which a later Java removes (#3122).
	 */
	public void detach() {

	}

	/**
	 * @see unbbayes.gui.GraphPane#setLabelUpdaterChain(List)
	 * @see unbbayes.gui.GraphPane#getLabelUpdaterChain()
	 */
	public void updateNodeInformation() {
		if (getNode() != null) {
			setName(getNode().getName());

			if (getNode().getLabel() == null
					|| getNode().getLabel().equals("")) {
				setLabel(getNode().getName());
			} else {
				setLabel(getNode().getLabel());
			}

			// following code was re-implemented by a command object
			// with a chain of responsibility design pattern.
			// See GraphPane#setLabelUpdaterChain(List)
//			if (getCanvas().getTextOutputMode() == UCanvas.TEXTOUTPUTMODEMODE_USE_NAME)
//				setLabel(getNode().getName());
//			else if (getCanvas().getTextOutputMode() == UCanvas.TEXTOUTPUTMODEMODE_USE_DESC)
//				setLabel(getNode().getDescription());

			setBackColor(getNode().getColor());
		}
	}

	public void update() {

	}

	public void shapeTypeChange(String s) {

	}

	/** The name of the new window's <i>Distribute</i> submenu, to find it again. */
	private static final String DISTRIBUTE_MENU = "distributeNodes";

	/**
	 * Resets the menu and fills it with the "resize" and "color change" menu.
	 */
	public void createBasicPopupMenu() {
		popup.removeAll();
		if (WindowStyle.current() == WindowStyle.NEW) {
			popup.add(menuItem("popupSizeToName", () -> getCanvas().onResizeToFitText()));
			popup.add(menuItem("popupColour", this::createColorChooser));
			JMenu distribute = distributeMenu();
			distribute.add(menuItem("popupDistributeHorizontally", () -> getCanvas().redistributeUShapeProbabilisticNode()));
			distribute.add(menuItem("popupDistributeVertically",
					() -> getCanvas().redistributeUShapeProbabilisticNodeVertically()));
			popup.add(distribute);
			return;
		}

		JMenuItem item = new JMenuItem(resource.getString("popupResizeToFitText"));
		item.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				getCanvas().onResizeToFitText();
			}
		});

		JMenuItem item1 = new JMenuItem(resource.getString("popupColorChange"));
		item1.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				createColorChooser();
			}
		});

		popup.add(item);
		popup.add(item1);

		item = new JMenuItem(resource.getString("popupDistributeHorizontally"));
		item.addActionListener(
				// ignore this ActionEvent parameter
				ae ->
				// this lambda expression is equivalent to an ActionListener
				// with "actionPerformed(ActionEvent ae)" implemented as
				// follows:
				getCanvas().redistributeUShapeProbabilisticNode());
		popup.add(item);

		item = new JMenuItem(resource.getString("popupDistributeVertically"));
		item.addActionListener(
				// ignore this ActionEvent parameter
				ae ->
				// this lambda expression is equivalent to an ActionListener
				// with "actionPerformed(ActionEvent ae)" implemented as
				// follows:
				getCanvas().redistributeUShapeProbabilisticNodeVertically());
		popup.add(item);
	}

	/**
	 * Fills the popup menu with the "align" options and basic options
	 */
	public void createPopupMenu() {
		this.createBasicPopupMenu();
		if (WindowStyle.current() == WindowStyle.NEW) {
			addGroups();
			return;
		}

		JMenuItem item2 = new JMenuItem(resource.getString("popupAlignLeft"));
		item2.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_LEFT);
			}
		});

		JMenuItem item3 = new JMenuItem(resource.getString("popupAlignRight"));
		item3.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_RIGHT);
			}
		});

		JMenuItem item4 = new JMenuItem(resource.getString("popupAlignTop"));
		item4.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {

				getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_TOP);
			}
		});

		JMenuItem item5 = new JMenuItem(resource.getString("popupAlignBottom"));
		item5.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_BOTTOM);
			}
		});
		
		//////////////////////////////////////////////////////////////////////////////
		// for vertical/ horizontal align in a same gap
		JMenuItem item6 = new JMenuItem(resource.getString("popupNodeDistributionVertical"));
		item6.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_VERTICAL);
			}
		});
		
		JMenuItem item7 = new JMenuItem(resource.getString("popupNodeDistributionHorizontal"));
		item7.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_HORIZONTAL);
			}
		});

		popup.add(item2);
		popup.add(item3);
		popup.add(item4);
		popup.add(item5);
		popup.add(item6);
		popup.add(item7);
	}

	/**
	 * The new window's <i>Align</i> and <i>Distribute</i> (#2986), put around what {@link #createBasicPopupMenu()} filled, so
	 * that a node with entries of its own keeps them.
	 */
	private void addGroups() {
		JMenu align = new JMenu(resource.getString("popupAlign"));
		align.add(menuItem("popupLeft", () -> getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_LEFT)));
		align.add(menuItem("popupRight", () -> getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_RIGHT)));
		align.add(menuItem("popupTop", () -> getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_TOP)));
		align.add(menuItem("popupBottom", () -> getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_BOTTOM)));
		JMenu distribute = null;
		int at = 0;
		for (; at < popup.getComponentCount(); at++) {
			Component each = popup.getComponent(at);
			if (each instanceof JMenu && DISTRIBUTE_MENU.equals(each.getName())) {
				distribute = (JMenu) each;
				break;
			}
		}
		popup.insert(align, at); // before Distribute, or at the end
		if (distribute == null) {
			distribute = distributeMenu();
			popup.add(distribute);
		} else {
			distribute.insertSeparator(0);
		}
		JMenuItem down = menuItem("popupDown", () -> getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_VERTICAL));
		JMenuItem across = menuItem("popupAcross", () -> getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_HORIZONTAL));
		distribute.insert(down, 0);
		distribute.insert(across, 0);
		// what can't do anything is grey: one node has nothing to line up with, and equal gaps need three
		int selected = selectedNodes();
		align.setEnabled(selected != 1);
		distribute.setEnabled(selected != 1);
		across.setEnabled(selected != 2);
		down.setEnabled(selected != 2);
	}

	/** @return how many nodes are selected; 0 for a shape that is on no canvas */
	private int selectedNodes() {
		int count = 0;
		if (getCanvas() != null) {
			for (Component each : getCanvas().getComponents()) {
				if (each instanceof UShape && !(each instanceof UShapeLine)
						&& STATE_SELECTED.equals(((UShape) each).getState())) {
					count++;
				}
			}
		}
		return count;
	}

	private static JMenu distributeMenu() {
		JMenu distribute = new JMenu(resource.getString("popupDistribute"));
		distribute.setName(DISTRIBUTE_MENU);
		return distribute;
	}

	private static JMenuItem menuItem(String key, Runnable action) {
		JMenuItem item = new JMenuItem(resource.getString(key));
		item.addActionListener(e -> action.run());
		return item;
	}

	public void createColorChooser() {
		final JColorChooser colorChooser = new JColorChooser();
		final JLabel previewLabel = new JLabel("Color", JLabel.CENTER);
		previewLabel.setFont(new Font("Serif", Font.BOLD | Font.ITALIC, 48));
		previewLabel.setSize(previewLabel.getPreferredSize());
		previewLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 1, 0));
		colorChooser.setPreviewPanel(previewLabel);

		ActionListener okActionListener = new ActionListener() {
			public void actionPerformed(ActionEvent actionEvent) {
//				Debug.println("OK Button");
				Debug.println(colorChooser.getColor().toString());

				getCanvas().onShapeColorChanged(colorChooser.getColor());
				repaint();
			}
		};

		ActionListener cancelActionListener = new ActionListener() {
			public void actionPerformed(ActionEvent actionEvent) {
//				Debug.println("Cancel Button");
			}
		};

		final JDialog dialog = JColorChooser.createDialog(null,
				"Change Button Background", true, colorChooser,
				okActionListener, cancelActionListener);

		dialog.setVisible(true);

	}

	/**
	 * 
	 * @param str
	 */
	public void setLabel(String str) {
		m_label = str;
	}

	public String getLabel() {
		return m_label;
	}

	/**
	 * @return the name to paint: the user's choice of full or short names where the canvas follows it
	 *         ({@link UCanvas#setNamesPreferred(boolean)}), else {@link #getLabel()}
	 */
	protected String getShownName() {
		return getNode() != null && getCanvas() != null && getCanvas().isNamesPreferred()
				? NamesPreference.nameOf(getNode()) : getLabel();
	}

	public void setUseSelection(boolean b) {
		bUseSelection = b;
	}

	public boolean getUseSelection() {
		return bUseSelection;
	}

	public void setState(String s, Object o) {
		if (STATE_CHANGECURSOR.equals(s) && getCanvas() != null && getCanvas().isSelectedArcsShown()) {
			if (getUseSelection()) {
				setCursor((Cursor) o);
			}
			return; // only the cursor: in the new window a selected node stays selected when the tool changes (#2985)
		}
		if (STATE_SELECTED.equals(s) != isSelectedState() && getCanvas() != null
				&& (getCanvas().isSelectedArcsShown() || getCanvas().hasArcLabels())) {
			getCanvas().repaint(); // the node's arcs, or the box of an arc's text, change with it
		}
		boolean arcSelection = this instanceof UShapeLine && getCanvas() != null && getCanvas().getArcKeys() != null;
		m_state = s;
		if (arcSelection) {
			getCanvas().repaint(); // the selected arc has its own colour
			getCanvas().arcSelectionChanged();
		}

		if (getUseSelection() == true) {
			if (STATE_WAIT_EDIT.equals(s)) {
				createTextBox();
			} else if (STATE_UPDATE.equals(s)) {
				update();
				m_state = STATE_NONE;
			} else if (STATE_SELECTED.equals(s)) {
				moveResizeBtn();
				removeTextBox();
				if (arcSelection) {
					requestFocusInWindow(); // the arc has it, so that a screen reader says which one
				} else {
					getCanvas().requestFocus();
				}
			} else if (STATE_RESIZED.equals(s)) {
				moveResizeBtn();
				removeTextBox();
				update();
				m_state = STATE_SELECTED;
			} else if (STATE_CHANGECURSOR.equals(s)) {
				Cursor customCursor = (Cursor) o;
				setCursor(customCursor);
			} else if (STATE_NONE.equals(s)) {
				hideResizeBtn();
				removeTextBox();
			}

		}
	}

	/**
	 * The outline colour, with the legacy blue mapped to the current theme
	 * (see {@link CanvasPalette}).
	 */
	public Color getLineColor() {
		return themeLine(lineColor);
	}

	public void setLineColor(Color c) {
		lineColor = c;
		setDrawColor(c);
	}

	public Color getBackColor() {
		return backColor;
	}

	public void setBackColor(Color c) {
		if (node != null)
			node.setColor(c);

		backColor = c;
	}

	/**
	 * Maps a raw line colour to the current theme. Subclasses can change the mapping
	 * (arcs use the palette's arc colour instead of the node border).
	 */
	protected Color themeLine(Color raw) {
		return CanvasPalette.current().themed(raw, CanvasPalette.Role.LINE);
	}

	/**
	 * The fill colour to paint with: {@link #getBackColor()} mapped to the current theme.
	 * {@link #getBackColor()} itself stays the raw colour, because it is also the model
	 * node's colour and must not change with the theme.
	 */
	protected Color getPaintBackColor() {
		return CanvasPalette.current().themed(getBackColor(), CanvasPalette.Role.FILL);
	}

	/** The light end of a node's vertical gradient fill, for the current theme. */
	protected Color getPaintFillTop() {
		return CanvasPalette.current().nodeFillTop();
	}

	public void setBackColorWithoutNode(Color c) {
		backColor = c;
	}

	/** The colour outlines and labels are drawn with now, mapped to the current theme. */
	public Color getDrawColor() {
		return themeLine(drawColor);
	}

	public void setDrawColor(Color c) {
		drawColor = c;
	}

	public BasicStroke getStroke() {
		return stroke;
	}

	public void setStroke(BasicStroke c) {
		stroke = c;
	}

	public String getState() {
		return m_state;
	}

	public void setShapeType(String s) {
		m_shapeType = s;
	}

	public String getShapeType() {
		return m_shapeType;
	}

	public void setNode(Node n) {
		node = n;
	}

	public Node getNode() {
		return node;
	}

	public void setCanvas(UCanvas s) {
		m_canvas = s;
	}

	public UCanvas getCanvas() {
		return m_canvas;
	}

	public int getCursorStyle() {
		return m_cursor;
	}

	public void setCursor(int s) {
		m_cursor = s;
	}

	public void paint(Graphics2D graphics) {
		super.paintComponent(graphics);

	}

	public void paintComponent(Graphics g) {
		super.paintComponent(g);

		g.setColor(getDrawColor());
	}

	/**
	 * The font of this shape's label. The base class keeps the historical 12 pt SansSerif
	 * ({@link #m_pFont}) so plug-in shapes look as before; the built-in node shapes use
	 * {@link NodeStyle#labelFont()}. Text is measured and drawn with this font.
	 */
	protected Font getLabelFont() {
		return m_pFont;
	}

	/** True while the mouse is over this shape (it then draws with the legacy hover red). */
	protected boolean isHovered() {
		// a picture for a file or the printer shows no mark of the mouse
		return CanvasPalette.LEGACY_HOVER.equals(drawColor) && !isPaintingFile();
	}

	/** @return whether the shape is painted for a picture, see {@link UCanvas#isPaintingFile()} */
	protected boolean isPaintingFile() {
		return getCanvas() != null && getCanvas().isPaintingFile();
	}

	/** True if this shape is selected ({@link #STATE_SELECTED}). */
	protected boolean isSelectedState() {
		return STATE_SELECTED.equals(getState());
	}

	/** @return whether to draw the marks of the selection now: a picture to save or print doesn't have them */
	protected boolean isShownSelected() {
		return getUseSelection() && isSelectedState() && !isPaintingFile();
	}

	/**
	 * Paints this shape as a modern node of the given kind (see {@link NodeStyle}): soft
	 * shadow, flat fill in the themed node colour, hairline border that turns to the accent
	 * on hover or selection (with a halo when selected), a type badge on the left and the
	 * label centred in the rest of the node, in a colour that reads on the fill.
	 * Used by the built-in node shapes in their default (non-bar) form.
	 */
	protected void paintNodeCard(Graphics g, NodeStyle.Kind kind) {
		if (isModelStyle()) {
			paintModelNode((Graphics2D) g, kind);
			return;
		}
		CanvasPalette p = CanvasPalette.current();
		Graphics2D g2 = (Graphics2D) g;
		java.awt.geom.Rectangle2D.Double b = NodeStyle.body(getWidth(), getHeight());
		java.awt.Shape outline = NodeStyle.outline(kind, b.x, b.y, b.width, b.height);
		boolean selected = isShownSelected();
		boolean hovered = isHovered();
		Color fill = getPaintBackColor();
		if (fill == null) {
			fill = p.nodeFill();
		}
		NodeStyle.paintBody(g2, outline, p, fill,
				NodeStyle.borderColor(p, getLineColor(), hovered, selected, false),
				NodeStyle.borderWidth(hovered, selected, false), selected);
		NodeStyle.paintBadge(g2, b.x + NodeStyle.BADGE_INSET, b.getCenterY(), p.badge(kind));
		if (STATE_WAIT_EDIT.equals(getState())) {
			return; // the in-place editor shows the name
		}
		String label = getShownName();
		if (label == null || label.isEmpty()) {
			label = getName();
		}
		if (label == null || label.isEmpty()) {
			return;
		}
		if (getCanvas() != null && getCanvas().isNamesPreferred()) {
			paintName(g, label, kind, b, p.textOn(fill));
			return;
		}
		// The label is fitted exactly (with an ellipsis) to the space right of the badge,
		// and centred on the node when it clears the badge.
		g.setFont(getLabelFont());
		FontMetrics fm = g.getFontMetrics();
		label = NodeStyle.fit(fm, label,
				(int) b.width - NodeStyle.LABEL_INSET_LEFT - NodeStyle.LABEL_INSET_RIGHT);
		int textWidth = fm.stringWidth(label);
		int x = NodeStyle.labelX(b.x, b.width, textWidth);
		int baseline = (int) Math.round(b.getCenterY() + (fm.getAscent() - fm.getDescent()) / 2.0);
		g.setColor(p.textOn(fill));
		g.drawString(label, x, baseline);
		// where the in-place editor goes (see createTextBox)
		rectText = new Rectangle(x, baseline - fm.getAscent(), textWidth, fm.getAscent());
	}

	/** The least room on each side of the text in a box of <i>Model</i>'s look, which has no badge. */
	static final int MODEL_INSET = 4;

	/** The room beside the second line that a box grows for, where it can. */
	static final int ROOMY_INSET = 8;

	private boolean isModelStyle() {
		return getCanvas() != null && getCanvas().isModelStyle();
	}

	/** Paints a node as <i>Model</i> shows it (#4514): see {@link UCanvas#setSecondLines}. */
	private void paintModelNode(Graphics2D g2, NodeStyle.Kind kind) {
		CanvasPalette p = CanvasPalette.current();
		java.awt.geom.Rectangle2D.Double b = NodeStyle.body(getWidth(), getHeight());
		java.awt.Shape outline = kind == NodeStyle.Kind.CHANCE ? NodeStyle.card(b.x, b.y, b.width, b.height)
				: NodeStyle.outline(kind, b.x, b.y, b.width, b.height);
		boolean selected = isShownSelected();
		boolean emphasised = selected || isHovered();
		boolean explanation = node != null && node.getInformationType() == Node.EXPLANATION_TYPE;
		CanvasPalette.MFragNode pair = explanation ? CanvasPalette.MFragNode.INPUT
				: kind == NodeStyle.Kind.DECISION ? CanvasPalette.MFragNode.DECISION
						: kind == NodeStyle.Kind.UTILITY ? CanvasPalette.MFragNode.UTILITY : CanvasPalette.MFragNode.RESIDENT;
		Color chosen = chosenColor(kind);
		Color fill = chosen != null ? chosen : p.fill(pair);
		NodeStyle.paintBody(g2, outline, p, fill,
				emphasised ? p.accent() : explanation ? p.mutedText() : p.line(pair),
				emphasised ? NodeStyle.EMPHASIS_WIDTH : NodeStyle.OUTLINE_WIDTH, selected);
		if (STATE_WAIT_EDIT.equals(getState())) {
			return; // the in-place editor shows the name
		}
		ModelText text = modelText(kind, b);
		Font bold = text.font;
		String[] lines = text.name;
		String second = text.second;
		FontMetrics nameMetrics = getFontMetrics(bold);
		FontMetrics lineMetrics = getFontMetrics(getLabelFont());
		double height = lines.length * nameMetrics.getHeight() + (second == null ? 0 : lineMetrics.getHeight());
		double top = b.getCenterY() - height / 2;
		int widest = 0;
		g2.setFont(bold);
		g2.setColor(chosen != null ? p.textOn(fill) : p.text());
		for (int i = 0; i < lines.length; i++) {
			int width = nameMetrics.stringWidth(lines[i]);
			widest = Math.max(widest, width);
			g2.drawString(lines[i], (int) Math.round(b.getCenterX() - width / 2.0),
					(int) Math.round(top + i * nameMetrics.getHeight() + nameMetrics.getAscent()));
		}
		// where the in-place editor goes (see createTextBox)
		rectText = new Rectangle((int) Math.round(b.getCenterX() - widest / 2.0), (int) Math.round(top), widest, nameMetrics.getAscent());
		if (second != null) {
			g2.setFont(getLabelFont());
			g2.setColor(chosen != null ? p.textOn(fill) : p.mutedText()); // the muted one can be too weak on a chosen colour
			g2.drawString(second, (int) Math.round(b.getCenterX() - lineMetrics.stringWidth(second) / 2.0),
					(int) Math.round(top + lines.length * nameMetrics.getHeight() + lineMetrics.getAscent()));
		}
	}

	/** What a node of <i>Model</i>'s look says in its box, as it is drawn now. */
	static final class ModelText {
		/** The bold font, or the plain one where only bold letters would cut the name. */
		final Font font;
		/** One line or two. */
		final String[] name;
		/** The line under the name; null if there is none. */
		final String second;

		private ModelText(Font font, String[] name, String second) {
			this.font = font;
			this.name = name;
			this.second = second;
		}
	}

	/** @return what this shape says in a box of its present size */
	ModelText modelText() {
		return modelText(kindOfNode(), NodeStyle.body(getWidth(), getHeight()));
	}

	private ModelText modelText(NodeStyle.Kind kind, java.awt.geom.Rectangle2D.Double body) {
		String name = getShownName();
		if (name == null || name.isEmpty()) {
			name = getName();
		}
		if (name == null) {
			name = "";
		}
		Font font = nameFont(name, kind, body);
		String[] lines = nameLines(getFontMetrics(font), name, kind);
		return new ModelText(font, lines,
				secondLine(getFontMetrics(getLabelFont()), getFontMetrics(font), lines.length, kind, body));
	}

	/** @return the colour that the user gave the node; null if it has the one of its kind, which files store too */
	private Color chosenColor(NodeStyle.Kind kind) {
		Color colour = node == null ? null : node.getColor();
		boolean ofKind = colour == null || CanvasPalette.LEGACY_BACKGROUND.equals(colour)
				|| (kind == NodeStyle.Kind.DECISION ? CanvasPalette.LEGACY_DECISION.equals(colour)
						: kind == NodeStyle.Kind.UTILITY ? CanvasPalette.LEGACY_UTILITY.equals(colour)
								: CanvasPalette.LEGACY_NODE.equals(colour) || CanvasPalette.LEGACY_EXPLANATION.equals(colour));
		return ofKind ? null : colour;
	}

	/** @return the bold font for the name, or the plain one if only bold letters would cut it */
	private Font nameFont(String name, NodeStyle.Kind kind, java.awt.geom.Rectangle2D.Double body) {
		Font bold = getLabelFont().deriveFont(Font.BOLD);
		if (kind == NodeStyle.Kind.UTILITY) {
			return isInDiamond(getFontMetrics(bold), name, body) ? bold : getLabelFont();
		}
		return isCut(getFontMetrics(bold), name, kind) && !isCut(getFontMetrics(getLabelFont()), name, kind) ? getLabelFont() : bold;
	}

	/** @return whether every line of the whole name, in these letters, lies inside the diamond that a body of this size holds */
	private boolean isInDiamond(FontMetrics fm, String name, java.awt.geom.Rectangle2D.Double body) {
		String[] lines = NameBox.lines(fm, name, NameBox.lineWidth(NodeStyle.Kind.UTILITY, body.width),
				NameBox.mostLines(fm, body.height));
		if (lines[lines.length - 1].endsWith("\u2026") && !name.endsWith(lines[lines.length - 1])) {
			return false;
		}
		// the diamond narrows away from its middle: this is its width at the top and the bottom of the lines
		double free = body.width * (1 - lines.length * fm.getHeight() / body.height);
		for (String line : lines) {
			if (fm.stringWidth(line) > free) {
				return false;
			}
		}
		return true;
	}

	/**
	 * @param narrow as in {@link #getBoundsForName(boolean)}
	 * @return where a utility node's box of <i>Model</i>'s look has to be for its name in bold letters inside the diamond; null
	 *         for any other shape, and where no box can do it
	 */
	Rectangle getBoundsForBoldName(boolean narrow) {
		String name = getShownName();
		if (!isModelStyle() || kindOfNode() != NodeStyle.Kind.UTILITY || UShapeProbabilisticNode.STYPE_BAR.equals(getShapeType())
				|| name == null || name.isEmpty()) {
			return null;
		}
		Rectangle own = getOwnBounds();
		if (holdsBoldName(own)) {
			return own;
		}
		Dimension wanted = NameBox.sizeFor(getFontMetrics(getLabelFont().deriveFont(Font.BOLD)), name, NodeStyle.Kind.UTILITY, narrow);
		int width = Math.max(own.width, wanted.width);
		int height = Math.max(own.height, wanted.height);
		Rectangle grown = new Rectangle(Math.max(0, own.x - (width - own.width) / 2), Math.max(0, own.y - (height - own.height) / 2),
				width, height);
		return holdsBoldName(grown) ? grown : null;
	}

	/** @return whether a box of this size has the whole name in bold letters inside its diamond */
	boolean holdsBoldName(Rectangle box) {
		return isInDiamond(getFontMetrics(getLabelFont().deriveFont(Font.BOLD)), getShownName(),
				NodeStyle.body(box.width, box.height));
	}

	private boolean isCut(FontMetrics fm, String name, NodeStyle.Kind kind) {
		String[] lines = nameLines(fm, name, kind);
		return lines[lines.length - 1].endsWith("\u2026") && !name.endsWith(lines[lines.length - 1]);
	}

	/** @return the first of the node's second lines that fits under a name of this many lines; null if none does */
	private String secondLine(FontMetrics fm, FontMetrics nameMetrics, int nameLines, NodeStyle.Kind kind,
			java.awt.geom.Rectangle2D.Double body) {
		if (nameLines * nameMetrics.getHeight() + fm.getHeight() + NameBox.ROOM / 2 > body.height) {
			return null;
		}
		for (String line : getCanvas().secondLines(node)) {
			if (fm.stringWidth(line) <= lineWidth(kind, body.width)) {
				return line;
			}
		}
		return null;
	}

	private int lineWidth(NodeStyle.Kind kind, double bodyWidth) {
		return isModelStyle() && kind != NodeStyle.Kind.UTILITY ? (int) bodyWidth - 2 * MODEL_INSET
				: NameBox.lineWidth(kind, bodyWidth);
	}

	/**
	 * @param line    what should stand under the name
	 * @param current where the box is drawn so far
	 * @param inset   the room to leave on each side of the line
	 * @return where it has to be drawn for the line, around the middle of the node, which is {@code current} if the line fits
	 *         there; null if no box can show it
	 */
	Rectangle getBoundsForSecondLine(String line, Rectangle current, int inset) {
		NodeStyle.Kind kind = kindOfNode();
		String name = getShownName();
		if (kind == null || kind == NodeStyle.Kind.UTILITY || UShapeProbabilisticNode.STYPE_BAR.equals(getShapeType())
				|| name == null) {
			return null;
		}
		FontMetrics fm = getFontMetrics(getLabelFont());
		FontMetrics bold = getFontMetrics(getLabelFont().deriveFont(Font.BOLD));
		int margin = 2 * GAP + 1;
		int width = Math.max(current.width, fm.stringWidth(line) + 2 * inset + margin);
		if (width > Math.max(current.width, NameBox.LARGEST_WIDTH)) {
			return null;
		}
		java.awt.geom.Rectangle2D.Double body = NodeStyle.body(width, current.height);
		int most = NameBox.mostLines(bold, body.height);
		int nameLines = NameBox.lines(bold, name, lineWidth(kind, body.width), Math.max(1, most)).length;
		int height = Math.max(current.height, nameLines * bold.getHeight() + fm.getHeight() + NameBox.ROOM / 2 + 1 + margin);
		if (width == current.width && height == current.height) {
			return current;
		}
		Rectangle own = getOwnBounds();
		return new Rectangle(Math.max(0, own.x - (width - own.width) / 2), Math.max(0, own.y - (height - own.height) / 2), width,
				height);
	}

	/** Paints the name on one line or two (#2985). */
	private void paintName(Graphics g, String name, NodeStyle.Kind kind, java.awt.geom.Rectangle2D.Double body, Color colour) {
		g.setFont(getLabelFont());
		FontMetrics fm = g.getFontMetrics();
		String[] lines = nameLines(fm, name, kind);
		int widest = 0;
		for (String line : lines) {
			widest = Math.max(widest, fm.stringWidth(line));
		}
		int left = kind == NodeStyle.Kind.UTILITY ? (int) Math.round(body.getCenterX() - widest / 2.0)
				: NodeStyle.labelX(body.x, body.width, widest);
		int baseline = (int) Math.round(body.getCenterY() + (fm.getAscent() - fm.getDescent()) / 2.0
				- (lines.length - 1) * fm.getHeight() / 2.0);
		g.setColor(colour);
		for (int i = 0; i < lines.length; i++) {
			g.drawString(lines[i], left + (widest - fm.stringWidth(lines[i])) / 2, baseline + i * fm.getHeight());
		}
		// where the in-place editor goes (see createTextBox)
		rectText = new Rectangle(left, baseline - fm.getAscent(), widest, fm.getAscent());
	}

	private String[] nameLines(FontMetrics fm, String name, NodeStyle.Kind kind) {
		java.awt.geom.Rectangle2D.Double body = NodeStyle.body(getWidth(), getHeight());
		return NameBox.lines(fm, name, lineWidth(kind, body.width), NameBox.mostLines(fm, body.height));
	}

	/** By how much the box is drawn larger than the node, for its name: left, top, width and height; null if it isn't (#2985). */
	private Rectangle larger;

	/**
	 * @return the place and size of the node itself. The box on the screen can be larger, see {@link #drawAt(Rectangle)}; only this
	 *         goes into the node, and so into files
	 */
	Rectangle getOwnBounds() {
		return larger == null ? getBounds() : new Rectangle(getX() + larger.x, getY() + larger.y, getWidth() - larger.width,
				getHeight() - larger.height);
	}

	/**
	 * @param narrow whether to make the box as narrow as the name allows, on two lines
	 * @return where the box would have to be to show the node's name, around the middle of the node and never smaller than it; the
	 *         node's own bounds for a shape that isn't a box with a name
	 */
	Rectangle getBoundsForName(boolean narrow) {
		Rectangle own = getOwnBounds();
		NodeStyle.Kind kind = kindOfNode();
		String name = getShownName();
		if (kind == null || UShapeProbabilisticNode.STYPE_BAR.equals(getShapeType()) || name == null || name.isEmpty()) {
			return own;
		}
		FontMetrics fm = getFontMetrics(getLabelFont());
		java.awt.geom.Rectangle2D.Double body = NodeStyle.body(own.width, own.height);
		if (NameBox.lines(fm, name, NameBox.lineWidth(kind, body.width), 1)[0].equals(name)) {
			return own;
		}
		Dimension wanted = NameBox.sizeFor(fm, name, kind, narrow);
		int width = Math.max(own.width, wanted.width);
		int height = Math.max(own.height, wanted.height);
		return new Rectangle(Math.max(0, own.x - (width - own.width) / 2), Math.max(0, own.y - (height - own.height) / 2), width,
				height);
	}

	private NodeStyle.Kind kindOfNode() {
		return node instanceof unbbayes.prs.id.UtilityNode ? NodeStyle.Kind.UTILITY
				: node instanceof unbbayes.prs.id.DecisionNode ? NodeStyle.Kind.DECISION
						: node instanceof unbbayes.prs.INode ? NodeStyle.Kind.CHANCE : null;
	}

	/**
	 * Draws the box here without changing the node: its position and size stay as they are.
	 *
	 * @param bounds where to draw it; {@link #getOwnBounds()} for the node's own place and size
	 */
	void drawAt(Rectangle bounds) {
		Rectangle own = getOwnBounds();
		larger = bounds.equals(own) ? null
				: new Rectangle(own.x - bounds.x, own.y - bounds.y, bounds.width - own.width, bounds.height - own.height);
		if (!bounds.equals(getBounds())) {
			setBounds(bounds);
			update();
			if (isSelectedState()) {
				moveResizeBtn();
			}
			sendMessageToFriends(STATE_MOVE);
		}
	}

	/** The tooltip has the whole name when the box doesn't. */
	void updateNameTip() {
		NodeStyle.Kind kind = kindOfNode();
		String name = getShownName();
		boolean whole = kind == null || UShapeProbabilisticNode.STYPE_BAR.equals(getShapeType()) || name == null || name.isEmpty();
		if (!whole) {
			String[] lines = nameLines(getFontMetrics(getLabelFont()), name, kind);
			whole = !lines[lines.length - 1].endsWith("\u2026") || name.endsWith(lines[lines.length - 1]);
		}
		setToolTipText(whole ? null : name);
	}

	/** A name is text, never markup. */
	@Override
	public javax.swing.JToolTip createToolTip() {
		javax.swing.JToolTip tip = super.createToolTip();
		tip.putClientProperty("html.disable", true);
		return tip;
	}

	public Rectangle getTextRect(String str) {
		Rectangle rect;
		int w = 30;
		int h = 20;

		if (str != null) {
			FontMetrics fm = this.getFontMetrics(getLabelFont());

			w = fm.stringWidth(str);
			h = fm.getAscent();
		}

		return rect = new Rectangle(0, 0, w, h);
	}

	public void resizeToFitText() {
		String strName = getShownName();

		if (strName.equals(""))
			strName = getName();

		Rectangle rect = getTextRect(strName);

		keepSize(NodeStyle.widthToFitLabel((int) rect.getWidth()), Node.DEFAULT_SIZE.y);
		// as wide as the node card needs to draw the whole label (#481)
		setNewSize(getX(), getY(), NodeStyle.widthToFitLabel((int) rect.getWidth()),
				Node.DEFAULT_SIZE.y);
	}

	public String checkLimitedTextSize(Graphics g, Rectangle rect, String str) {
		return this.checkLimitedTextSize(g, rect, str, getLabelFont());
	}
	
	public String checkLimitedTextSize(Graphics g, Rectangle rect, String str, Font font) {
		int w = 0;
		int h = 0;
		int l;

		if (font == null) {
			font = getLabelFont();
		}
		
		g.setFont(font);
		FontMetrics fm = g.getFontMetrics();

		w = fm.stringWidth(str + "#####");
		h = fm.getAscent();
		l = str.length();

		if (w > rect.getWidth()) {
			if (l - 1 <= 0)
				return str;

			str = str.substring(0, l - 1);

			str = checkLimitedTextSize(g, rect, str, font);

		}

		return str;
	}

	public String getLimitedTextSize(Graphics g, Rectangle rect, String str) {
		return this.getLimitedTextSize(g, rect, str, getLabelFont());
	}
	
	public String getLimitedTextSize(Graphics g, Rectangle rect, String str, Font font) {
		String strNew;

		strNew = checkLimitedTextSize(g, rect, str, font);

		if (!strNew.equals(str))
			return strNew + "...";

		return str;
	}

	public void drawText(Graphics g) {
		String strName = getLabel();

		if (strName.equals(""))
			strName = getName();

		drawText(g, new Rectangle(0, 0, getBounds().width, getBounds().height),
				strName, TTYPE_CENTER);
	}

	public void drawText(Graphics g, Rectangle rect) {
		String strName = getLabel();

		if (strName.equals(""))
			strName = getName();

		drawText(g, rect, strName, TTYPE_CENTER);
	}

	public void drawText(Graphics g, Rectangle rect, String strName,
			String strType) {
		this.drawText(g, rect, strName, strType, getLabelFont());
	}
	
	public void drawText(Graphics g, Rectangle rect, String strName,
			String strType, Font font) {
		if (!strName.equals("") && getState() != STATE_WAIT_EDIT) {
			// Labels drawn in the default outline colour use the theme's text colour instead,
			// which reads better on the node fill (in dark mode the outline is amarelo).
			if (CanvasPalette.current().nodeBorder().equals(g.getColor())) {
				g.setColor(CanvasPalette.current().text());
			}
			String str;
			str = getLimitedTextSize(g, rect, strName, font);
			Rectangle rectStatic = getTextRect(str);

			java.awt.Point offset = textOffset(strType, rect.width, rect.height,
					rectStatic.width, rectStatic.height);
			int x = offset.x;
			int y = offset.y;

			rectStatic.setLocation((int) rect.getX() + x, (int) rect.getY() + y);

			// +----+
			// |Text|
			// o----+
			// Leftmost
			g.drawString(str, (int) rectStatic.getX(), (int) rectStatic.getY()
					+ (int) rectStatic.getHeight());

			// set text rectangle
			rectText = rectStatic;

			// by young 1/23/2010
			// if this shape is using selection mode, can use selecting line.
			if (getUseSelection() == true) {
				if (isShownSelected()) {
					paintSelectionFrame(g);
				}
			}
		}
	}

	/**
	 * Draws the frame that marks this shape as selected; called from
	 * {@link #drawText(Graphics, Rectangle, String, String, Font)}. The default is the
	 * historical rounded rectangle in the accent colour, which plug-in shapes still use.
	 * Shapes that draw their own selection (the built-in nodes, see {@link NodeStyle})
	 * override this to do nothing.
	 */
	protected void paintSelectionFrame(Graphics g) {
		g.setColor(CanvasPalette.current().accent());
		g.drawRoundRect(GAP / 2, GAP / 2, getWidth() - GAP - 1,
				getHeight() - GAP - 1, 5, 5);
	}

	/** Space between left- or right-aligned text and the edge of its area, in pixels. */
	static final int TEXT_SIDE_GAP = 4;

	/**
	 * Where to put a label inside its area: the top-left of the text box, relative to the
	 * area, for {@link #TTYPE_CENTER}, {@link #TTYPE_LEFT} or {@link #TTYPE_RIGHT}. The text
	 * is centred vertically in every case.
	 * <p>
	 * Right-aligned text (e.g. the "94.5%" next to a marginal bar) used to touch the area's
	 * right edge and sat 2 px low, so its descenders touched the row border (visual review).
	 * It now keeps {@link #TEXT_SIDE_GAP} from the edge, as left-aligned text does.
	 *
	 * @param type        one of the TTYPE_ constants; anything else gives (0, 0)
	 * @param areaWidth   width of the area the text goes in
	 * @param areaHeight  height of that area
	 * @param textWidth   width of the text
	 * @param textHeight  height of the text box (the font ascent, see getTextRect)
	 */
	static java.awt.Point textOffset(String type, int areaWidth, int areaHeight,
			int textWidth, int textHeight) {
		int y = areaHeight / 2 - textHeight / 2;
		if (TTYPE_CENTER.equals(type)) {
			return new java.awt.Point(areaWidth / 2 - textWidth / 2, y);
		}
		if (TTYPE_LEFT.equals(type)) {
			return new java.awt.Point(TEXT_SIDE_GAP / 2, y); // historical 2 px, kept
		}
		if (TTYPE_RIGHT.equals(type)) {
			return new java.awt.Point(areaWidth - textWidth - TEXT_SIDE_GAP, y);
		}
		return new java.awt.Point(0, 0);
	}

	public void createTextBox() {
		if (textInput != null)
			remove(textInput);

		int widthGap = 20;
		Rectangle rect = getTextRect(getName());
		textInput = new ZoomAwareTextField(getName(), 10);
		textInput.setBounds(widthGap, (int) rectText.getY(), (int) getWidth()
				- widthGap * 2, (int) rectText.getHeight() + 4);
		// let the look and feel colour the in-place editor (white was unreadable in dark mode)
		textInput.addActionListener(this);
		textInput.addFocusListener(this);
		add(textInput);
		textInput.requestFocusInWindow();
		repaint();
	}

	public void removeTextBox() {
		if (textInput != null) {
			boolean isValidName = true;
			boolean duplicateName = false;
			setName(textInput.getText());
//			Debug.println(textInput.getText());

			if (node != null) {
				// check if name matches with a pattern
				Matcher matcher = getNodeNamePattern().matcher(textInput.getText());
				if (getCanvas() instanceof GraphPane && ((GraphPane) getCanvas()).nameNewNode(node, textInput.getText())) {
					setName(node.getName());
				} else if (matcher.matches()) {
					NetworkController controller = null;
					if (getCanvas() instanceof GraphPane) {
							controller = ((GraphPane)getCanvas()).getController();
					}
					// if name was OK, then update node name
					if (controller != null) {
						final NetworkController renamer = controller;
						final String newName = textInput.getText();
						try {
							// one "Rename" undo step, as with the name field (issue #12)
							((GraphPane) getCanvas()).recordingNodeEdit(node, "renameEdit", new Runnable() {
								public void run() {
									renamer.setNodeName(node, newName);
								}
							});
						} catch (RuntimeException e) {
							e.printStackTrace();
							duplicateName = true;
							
						}
					} else {
						node.setName(textInput.getText());
					}
				} else {
					// revert changes to text field if new name did not match with valid pattern
					textInput.setText(node.getName());
					isValidName = false;
				}
				getCanvas().onShapeChanged(this);

			}

			remove(textInput);
			repaint();
			requestFocusInWindow();
			getCanvas().setState(STATE_UPDATE);
			getCanvas().onSelectionChanged();
			textInput = null;
			
			if (!isValidName) {
				JOptionPane.showMessageDialog(this.getParent(),
						resource.getString("nameError"),
						resource.getString("nameException"),
						JOptionPane.ERROR_MESSAGE);
			}
			
			if (duplicateName) {
				JOptionPane.showMessageDialog(this.getParent(),
						resource.getString("nameDuplicated"),
						resource.getString("nameException"),
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	public boolean createResizeBtn() {
		// by young 1/23/2010
		// if this shape is not to use selection mode, don't create resize
		// buttons.
		if (getUseSelection() == false)
			return false;

		// the below if was added because somehow those shapes were being
		// instantiated more than twice and
		// they were not being hidden or removed...
		if (shape1 != null || shape2 != null || shape3 != null
				|| shape4 != null || shape5 != null || shape6 != null
				|| shape7 != null || shape8 != null) {
			removeResizeBtn();
		}
		shape1 = new UShapeSizeBtn(this, 0, 0, Cursor.NW_RESIZE_CURSOR);
		shape2 = new UShapeSizeBtn(this, (getWidth() - GAP) / 2, 0,
				Cursor.N_RESIZE_CURSOR);
		shape3 = new UShapeSizeBtn(this, getWidth() - GAP, 0,
				Cursor.NE_RESIZE_CURSOR);
		shape4 = new UShapeSizeBtn(this, 0, (getHeight() - GAP) / 2,
				Cursor.E_RESIZE_CURSOR);
		shape5 = new UShapeSizeBtn(this, 0, getHeight() - GAP,
				Cursor.SW_RESIZE_CURSOR);
		shape6 = new UShapeSizeBtn(this, (getWidth() - GAP) / 2, getHeight()
				- GAP, Cursor.S_RESIZE_CURSOR);
		shape7 = new UShapeSizeBtn(this, getWidth() - GAP,
				(getHeight() - GAP) / 2, Cursor.W_RESIZE_CURSOR);
		shape8 = new UShapeSizeBtn(this, getWidth() - GAP, getHeight() - GAP,
				Cursor.SE_RESIZE_CURSOR);

		return true;
	}

	public void moveResizeBtn() {
		if (getCanvas() != null && !getCanvas().isShowingHandles(this)) {
			hideResizeBtn();
			return;
		}
		synchronized (this) { // ensure all these vertices are instantiated before running next lines
			if (shape1 == null) {	
				createResizeBtn();
			}
		}	// no need to sync the other lines
			
		if (shape1.isVisible() == false) {
			showResizeBtn();
		}

		shape1.move(0, 0);
		shape2.move((getWidth() - GAP) / 2, 0);
		shape3.move(getWidth() - GAP, 0);
		shape4.move(0, (getHeight() - GAP) / 2);
		shape5.move(0, getHeight() - GAP);
		shape6.move((getWidth() - GAP) / 2, getHeight() - GAP);
		shape7.move(getWidth() - GAP, (getHeight() - GAP) / 2);
		shape8.move(getWidth() - GAP, getHeight() - GAP);
	}

	public void showResizeBtn() {
		if (shape1 != null)
			shape1.setVisible(true);
		if (shape2 != null)
			shape2.setVisible(true);
		if (shape3 != null)
			shape3.setVisible(true);
		if (shape4 != null)
			shape4.setVisible(true);
		if (shape5 != null)
			shape5.setVisible(true);
		if (shape6 != null)
			shape6.setVisible(true);
		if (shape7 != null)
			shape7.setVisible(true);
		if (shape8 != null)
			shape8.setVisible(true);
	}

	public void hideResizeBtn() {
		if (shape1 != null)
			shape1.setVisible(false);
		if (shape2 != null)
			shape2.setVisible(false);
		if (shape3 != null)
			shape3.setVisible(false);
		if (shape4 != null)
			shape4.setVisible(false);
		if (shape5 != null)
			shape5.setVisible(false);
		if (shape6 != null)
			shape6.setVisible(false);
		if (shape7 != null)
			shape7.setVisible(false);
		if (shape8 != null)
			shape8.setVisible(false);
	}

	public void removeResizeBtn() {
		if (shape1 != null)
			this.remove(shape1);
		if (shape2 != null)
			this.remove(shape2);
		if (shape3 != null)
			this.remove(shape3);
		if (shape4 != null)
			this.remove(shape4);
		if (shape5 != null)
			this.remove(shape5);
		if (shape6 != null)
			this.remove(shape6);
		if (shape7 != null)
			this.remove(shape7);
		if (shape8 != null)
			this.remove(shape8);
	}

	public int getGlobalX() {
		int xParent = 0;

		// check Container
		if (this.getParent() instanceof UShapeFrame)
			xParent = this.getParent().getX();

		return xParent + getX();
	}

	public int getGlobalY() {
		int yParent = 0;

		// check Container
		if (this.getParent() instanceof UShapeFrame)
			yParent = this.getParent().getY();

		return yParent + getY();
	}

	public int getCenterX() {
		return getGlobalX() + getWidth() / 2;
	}

	public int getCenterY() {
		return getGlobalY() + getHeight() / 2;
	}

	// by young2
	public Rectangle getShapeRect() {
		Rectangle rc = this.getBounds();
		return new Rectangle(rc.x + GAP, rc.y + GAP, rc.width - GAP * 2,
				rc.height - GAP * 2);
	}

	public boolean checkLimitSize(Rectangle rc) {
		Rectangle rcCheck = new Rectangle(getX() + rc.x, getY() + rc.y,
				getWidth() + rc.width, getHeight() + rc.height);

		if (rcCheck.height < 15 || rcCheck.width < 45) {
			return false;
		}

		return true;
	}

	public boolean contain(double x, double y) {
		return false;
	}

	public boolean isContained(Rectangle rc) {
		// by young2
		if (rc.contains(getShapeRect()))
			return true;

		return false;
	}

	public UShape checkContainer() {
		int n = getCanvas().getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) getCanvas().getComponent(i);

			if (shape != this)
				if (shape instanceof UShapeFrame) {
					if (this.isContained(shape.getBounds())) {
						return shape;
					}
				}
		}

		return null;
	}

	public boolean checkExactEdge(Graphics g, UShape shapeDes,
			Point2D.Double pSrcResult, Point2D.Double pDesResult) {

		double xSrc = getCenterX();
		double ySrc = getCenterY();

		double xDes = shapeDes.getCenterX();
		double yDes = shapeDes.getCenterY();

		double xOri = xSrc;
		double yOri = ySrc;

		double ratio = 0;
		double x = 0;
		double y = 0;
		double xPrev = 0;
		double yPrev = 0;

		// ScreenToQuadrant
		xSrc = xSrc - xOri;
		ySrc = ySrc - yOri;
		xDes = xDes - xOri;
		yDes = yDes - yOri;

		if (xSrc == xDes) {
			if (ySrc > yDes) {
				for (y = 0; y > yDes; y--) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;
				}
			} else if (ySrc < yDes) {
				for (y = 0; y < yDes; y++) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;
				}
			}
		} else if (ySrc == yDes) {
			if (xSrc > xDes) {
				for (x = 0; x > xDes; x--) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;
				}
			} else if (xSrc < xDes) {
				for (x = 0; x < xDes; x++) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;
				}
			}
		} else if (xSrc > xDes) {
			ratio = (double) ((double) (ySrc - yDes) / (double) (xSrc - xDes));

			if (ratio > 1) {
				ratio = (double) ((double) (xSrc - xDes) / (double) (ySrc - yDes));

				for (x = 0, y = 0; y > yDes; y--) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;

					x = (int) (ratio * y);
				}
			} else if (ratio < -1) {
				ratio = (double) ((double) (xSrc - xDes) / (double) (ySrc - yDes));

				for (x = 0, y = 0; y < yDes; y++) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;

					x = (int) (ratio * y);
				}
			} else {
				for (x = 0, y = 0; x > xDes; x--) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;

					y = (int) (ratio * x);
				}
			}
		} else if (xSrc < xDes) {
			ratio = (double) ((double) (yDes - ySrc) / (double) (xDes - xSrc));

			if (ratio < -1) {
				ratio = (double) ((double) (xSrc - xDes) / (double) (ySrc - yDes));

				for (x = 0, y = 0; y > yDes; y--) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;

					x = (int) (ratio * y);
				}
			} else if (ratio > 1) {
				ratio = (double) ((double) (xSrc - xDes) / (double) (ySrc - yDes));

				for (x = 0, y = 0; y < yDes; y++) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;

					x = (int) (ratio * y);
				}
			} else {
				for (x = 0, y = 0; x < xDes; x++) {
					if (!this.contain(xOri + x, yOri + y) && pSrcResult.x == 0
							&& pSrcResult.y == 0) {
						pSrcResult.x = (int) (xOri + x);
						pSrcResult.y = (int) (yOri + y);
					}
					if (shapeDes.contain(xOri + x, yOri + y)
							&& pDesResult.x == 0 && pDesResult.y == 0) {
						pDesResult.x = (int) (xOri + xPrev);
						pDesResult.y = (int) (yOri + yPrev);
					}

					xPrev = x;
					yPrev = y;

					y = (int) (ratio * x);
				}
			}
		}

		if ((pSrcResult.x == 0 && pSrcResult.y == 0)
				|| (pDesResult.x == 0 && pDesResult.y == 0))
			return false;

		return true;
	}

	public Object clone() {
		UShape clone = new UShape(m_canvas, null, 0, 0, 30, 30);

		return clone;
	}

	protected void createID() {
		ID = String.valueOf(nextId++);
	}

	protected void addFriend(UShape friend) {
		friends.add(friend);
	}

	protected void removeFriend(UShape friend) {
		friends.remove(friend);
	}

	public List<UShape> getFriends() {
		return friends;
	}

	public Object getChild(String id) {
		Object result = null;

		return result;
	}

	/**
	 * Passes a message (such as {@link #STATE_MOVE}) to every friend. Iterates the friends as they
	 * were when it started (see {@link #friends}), so it is safe while friends are added or removed.
	 *
	 * @param Msg the message
	 */
	public void sendMessageToFriends(String Msg) {
		for (UShape shape : friends) {
			if (shape != null)
				shape.receiveMessage(Msg);
		}
	}

	public void receiveMessage(String Msg) {
	}

	public void setNewSize(int x, int y, int w, int h) {
		if (w != getWidth() || h != getHeight()) {
			keepSize(w, h);
		}
		setBounds(x, y, w, h);
		setState(UShape.STATE_RESIZED, null);
		sendMessageToFriends(STATE_MOVE);

		int n = this.getComponentCount();

		for (int i = 0; i < n; i++) {
			UShape shape = (UShape) this.getComponent(i);

			shape.update();
			shape.sendMessageToFriends(STATE_MOVE);
		}
	}

	/** The user chose this size: it is the node's own from now on, and the box doesn't grow for the name any more. */
	private void keepSize(int w, int h) {
		larger = null;
		if (node != null && getCanvas() != null) {
			getCanvas().keepSize(node, w, h);
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see java.awt.Component#setBounds(int, int, int, int)
	 */
	@Override
	public void setBounds(int x, int y, int width, int height) {
		// adapting it in order to stop going "out" of canvas
		if (x < 0) {
			x = 0;
		}
		if (y < 0) {
			y = 0;
		}
		super.setBounds(x, y, width, height);
	}

	public Object[] cloneChildren(Object[] children, boolean includeChildren) {
		Map mapping = new Hashtable();
		Object[] clones = new Object[children.length];

		for (int i = 0; i < children.length; i++) {
			// clones[i] = cloneChild(children[i], mapping, includeChildren);
		}

		for (int i = 0; i < children.length; i++) {
			// restoreClone(clones[i], children[i], mapping);
		}

		return clones;
	}

	public void mouseDragged(MouseEvent arg0) {
		if (getUseSelection() == false) {
			getCanvas().mouseDragged(arg0.getX() + getGlobalX(),
					arg0.getY() + getGlobalY());
		} else if (getUseSelection() == true) {
			Point loc = this.getLocation();
			Rectangle rc = this.getBounds();

			/*
			 * Debug.println("mouseDragged . " + rc.x + "  " + rc.y + " " +
			 * loc.x + "  " + loc.y + " " + pressedPoint.x + "  " + arg0.getX()
			 * + "  " + pressedPoint.y + "  " + arg0.getY());
			 */

			if (contain(pressedPoint.x + loc.x, pressedPoint.y + loc.y) == true) {
				if (m_canvas.getState() == UCanvas.STATE_RESIZE_COMP
						|| m_canvas.getState() == UCanvas.STATE_NONE) {
					setNewSize(loc.x - pressedPoint.x + arg0.getX(), loc.y
							- pressedPoint.y + arg0.getY(), rc.width, rc.height);

					getCanvas().onShapeMoved(this,
							-pressedPoint.x + arg0.getX(),
							-pressedPoint.y + arg0.getY());
				} else if (m_canvas.getState() == UCanvas.STATE_CONNECT_COMP) {
					getCanvas().onDrawConnectLineEnter(loc.x + arg0.getX(),
							loc.y + arg0.getY());
				}

				getCanvas().repaint();
			}
		}

	}

	public void changeToLocalPosition(Point2D.Double p) {
		p.x = p.x - this.getLocation().x;
		p.y = p.y - this.getLocation().y;
	}

	public void changeToGlobalPosition(Point2D.Double p) {
		p.x = p.x + this.getLocation().x;
		p.y = p.y + this.getLocation().y;
	}

	public void mouseMoved(MouseEvent arg0) {
		Point2D.Double p = new Point2D.Double(arg0.getX(), arg0.getY());
		changeToGlobalPosition(p);

		// by young 1/23/2010
		if (contain(p.x, p.y)) {
			setDrawColor(Color.red); // legacy hover colour, mapped to the accent when painted
			repaint();
		} else {
			setDrawColor(lineColor); // raw, so a later theme switch still applies
			repaint();
		}
	}

	public void mouseClicked(MouseEvent arg0) {
		if (SwingUtilities.isLeftMouseButton(arg0)) {
			if (arg0.getClickCount() == 2 && !arg0.isConsumed()) {
//				Debug.println("handle double click.");

				arg0.consume();

				if (getCanvas() == null || !getCanvas().onShapeOpened(this)) {
					setState(STATE_WAIT_EDIT, null);
				}
			}
		}

		if (SwingUtilities.isMiddleMouseButton(arg0)) {
//			Debug.println("Middle button released.");
		}

		if (SwingUtilities.isRightMouseButton(arg0)) {
//			Debug.println("Right button released.");

			createPopupMenu();

			popup.setEnabled(true);
			// under the pointer at any zoom (#59)
			if (getCanvas() != null) {
				getCanvas().showPopup(popup, arg0.getComponent(), arg0.getX(), arg0.getY());
			} else {
				popup.show(arg0.getComponent(), arg0.getX(), arg0.getY());
			}
		}

	}

	public void mouseEntered(MouseEvent arg0) {
		Point2D.Double p = new Point2D.Double(arg0.getX(), arg0.getY());
		changeToGlobalPosition(p);
	}

	public void mouseExited(MouseEvent arg0) {
		setDrawColor(lineColor); // raw, so a later theme switch still applies
		repaint();
	}

	public void mousePressed(MouseEvent arg0) {
		// a move may start here: let the canvas note where everything is (undo, #12)
		if (getCanvas() != null) {
			getCanvas().onGestureStarted(this);
		}
		// set mouse pressed point
		pressedPoint.x = arg0.getX();
		pressedPoint.y = arg0.getY();

		// set this shape to TopLayer
		getCanvas().setLayer(this, getCanvas().DRAG_LAYER);

		// check Container
		if (this.getParent() instanceof UShapeFrame) {
			Point loc = this.getLocation();
			Point locFrame = this.getParent().getLocation();

			this.move(loc.x + locFrame.x, loc.y + locFrame.y);

			getCanvas().add(this);
		}

		// For selection. The click itself says whether ⌘ or Ctrl is down: the canvas forgets it when something changes above
		// it between two clicks, as the table that opens for the first node does (#4501)
		if (getCanvas().getState() == UCanvas.STATE_CTRL
				|| SwingUtilities.isLeftMouseButton(arg0) && Shortcuts.isMenuShortcutOrCtrlDown(arg0)) {
			if (getState() != STATE_SELECTED) {
				setState(STATE_SELECTED, null);
				getCanvas().onShapeChanged(this);
				getCanvas().onSelectionChanged();
			} else {
				setState(STATE_NONE, null);
				getCanvas().onShapeChanged(this);
				getCanvas().onSelectionChanged();
			}
		} else if (getState() != STATE_SELECTED) {
			// by young 1/23/2010
			Point2D.Double p = new Point2D.Double(arg0.getX(), arg0.getY());
			changeToGlobalPosition(p);

			if (contain(p.x, p.y) == true) {
				getCanvas().setShapeStateAll(STATE_NONE, null);
				setState(STATE_SELECTED, null);
				getCanvas().onShapeChanged(this);
				getCanvas().onSelectionChanged();
			}
		}

		repaint();

	}

	public void mouseReleased(MouseEvent arg0) {
		Point loc = this.getLocation();
		Rectangle rc = this.getBounds();

		// check Container
		UShape shapeFrame = checkContainer();
		if (shapeFrame != null) {
			Point locFrame = shapeFrame.getLocation();

			this.move(loc.x - locFrame.x, loc.y - locFrame.y);
			shapeFrame.add(this);
		}

		// connect line between nodes
		if (getCanvas().getState() == UCanvas.STATE_CONNECT_COMP) {
			getCanvas().onDrawConnectLineReleased(this,
					getGlobalX() + arg0.getX(), getGlobalY() + arg0.getY());
		}

		// release state
		if (shapeFrame != null)
			this.setState(STATE_NONE, null);

		// for right mouse button
		if (SwingUtilities.isRightMouseButton(arg0)) {
//			Debug.println("Right button released.");
		}

		if (getUseSelection() == false) {
			getCanvas().mouseReleased(arg0.getX() + getGlobalX(),
					arg0.getY() + getGlobalY());
		}

		// the drag (if any) is over: one undo step for the whole move (#12)
		if (getCanvas() != null) {
			getCanvas().onGestureEnded(this);
		}
	}

	public void actionPerformed(ActionEvent arg0) {
		removeTextBox();
		setState(STATE_SELECTED, null);
	}

	public void focusGained(FocusEvent arg0) {
//		Debug.println("focusGained");
	}

	public void focusLost(FocusEvent arg0) {
//		Debug.println("focusLost");

		removeTextBox();
	}

	public void componentHidden(ComponentEvent arg0) {

	}

	public void componentMoved(ComponentEvent arg0) {
		if (getParent() == null) {
			// a shape already taken off the canvas (e.g. update() after undo redrew every
			// shape): its late event must not move the node back to where it was drawn
			return;
		}
		if (node != null) {
			Rectangle own = getOwnBounds();
			node.setPosition(own.x, own.y);
		}

		getCanvas().onPositionChanged(this);
	}

	public void componentResized(ComponentEvent arg0) {
		if (getParent() == null) {
			return; // as in componentMoved: a removed shape no longer speaks for the node
		}
		if (node != null && isSizeStoredInNode()) {
			Rectangle own = getOwnBounds();
			node.setSize(own.width, own.height);
		}

		if (this.getCanvas() != null) {
			getCanvas().onResized(this);
		}
	}

	/**
	 * Whether a change of this shape's size is copied to its node
	 * ({@link Node#setSize(double, double)}), which is the size used to draw the node in
	 * edit mode and the size some formats save (XMLBIF). Shapes that draw a node with a
	 * size of their own, such as the compiled-mode belief cards, return false so that
	 * size does not leak into edit mode or into saved files (issue #104).
	 * 
	 * @return true by default
	 */
	protected boolean isSizeStoredInNode() {
		return true;
	}

	/**
	 * Copies this shape's location (and size, if {@link #isSizeStoredInNode()}) into its
	 * node now, as {@link #componentMoved} and {@link #componentResized} do when their
	 * events arrive. Those events are queued, so at the end of a drag they may not have
	 * run yet; undo calls this to read where the node really is (#482, #483). Does
	 * nothing for a shape without a node or already taken off the canvas.
	 */
	public void copyBoundsToNode() {
		if (node == null || getParent() == null) {
			return;
		}
		Rectangle own = getOwnBounds();
		node.setPosition(own.x, own.y);
		if (isSizeStoredInNode()) {
			node.setSize(own.width, own.height);
		}
	}

	public void componentShown(ComponentEvent arg0) {

	}

	/**
	 * @return the nodeNamePattern : the default pattern to be used to check node name validity.
	 * @see Node#DEFAULT_NODE_NAME_PATTERN
	 * @see #removeTextBox()
	 */
	public Pattern getNodeNamePattern() {
		return nodeNamePattern;
	}

	/**
	 * @param nodeNamePattern : the default pattern to be used to check node name validity.
	 * @see Node#DEFAULT_NODE_NAME_PATTERN
	 * @see #removeTextBox()
	 */
	public void setNodeNamePattern(Pattern nodeNamePattern) {
		this.nodeNamePattern = nodeNamePattern;
	}

	// -----------------------------------------------------------------------------------
	// Zoom support (issue #59): the canvas paints its shapes scaled, but Swing measures
	// mouse positions, hit tests and repaint areas as if it were not. These overrides put
	// them back in the shape's own (model) coordinates. See UCanvas.
	// -----------------------------------------------------------------------------------

	/**
	 * Hit test that takes the canvas zoom into account, so Swing sends the mouse events to
	 * the shape actually drawn under the pointer.
	 */
	@Override
	public boolean contains(int x, int y) {
		Point p = UCanvas.toModelHitPoint(this, x, y);
		return super.contains(p.x, p.y);
	}

	/** Lets the canvas pan first, then handles the event in model coordinates. */
	@Override
	protected void processMouseEvent(MouseEvent e) {
		if (UCanvas.interceptNavigation(this, e)) {
			e.consume();
			return;
		}
		MouseEvent model = UCanvas.toModelEvent(this, e);
		super.processMouseEvent(model);
		if (getCanvas() != null) {
			getCanvas().mouseSeen(this, model);
		}
		if (model != e && model.isConsumed()) {
			e.consume();
		}
	}

	/** Lets the canvas pan first, then handles the event in model coordinates. */
	@Override
	protected void processMouseMotionEvent(MouseEvent e) {
		if (UCanvas.interceptNavigation(this, e)) {
			e.consume();
			return;
		}
		MouseEvent model = UCanvas.toModelEvent(this, e);
		super.processMouseMotionEvent(model);
		if (getCanvas() != null) {
			getCanvas().mouseSeen(this, model);
		}
		if (model != e && model.isConsumed()) {
			e.consume();
		}
	}

	/** On a zoomed canvas, the canvas repaints the (scaled) area instead. */
	@Override
	public void repaint(long tm, int x, int y, int width, int height) {
		if (!UCanvas.repaintZoomed(this, tm, x, y, width, height)) {
			super.repaint(tm, x, y, width, height);
		}
	}

	/**
	 * The in-place rename field: a text field that, like the shapes, knows the canvas may
	 * be zoomed (clicks place the caret under the pointer, the caret repaints where it is).
	 */
	protected static class ZoomAwareTextField extends JTextField {

		private static final long serialVersionUID = 1L;

		/**
		 * @param text    initial text
		 * @param columns preferred width in columns
		 */
		public ZoomAwareTextField(String text, int columns) {
			super(text, columns);
		}

		@Override
		public boolean contains(int x, int y) {
			Point p = UCanvas.toModelHitPoint(this, x, y);
			return super.contains(p.x, p.y);
		}

		@Override
		protected void processMouseEvent(MouseEvent e) {
			if (UCanvas.interceptNavigation(this, e)) {
				e.consume();
				return;
			}
			MouseEvent model = UCanvas.toModelEvent(this, e);
			super.processMouseEvent(model);
			if (model != e && model.isConsumed()) {
				e.consume();
			}
		}

		@Override
		protected void processMouseMotionEvent(MouseEvent e) {
			if (UCanvas.interceptNavigation(this, e)) {
				e.consume();
				return;
			}
			MouseEvent model = UCanvas.toModelEvent(this, e);
			super.processMouseMotionEvent(model);
			if (model != e && model.isConsumed()) {
				e.consume();
			}
		}

		@Override
		public void repaint(long tm, int x, int y, int width, int height) {
			if (!UCanvas.repaintZoomed(this, tm, x, y, width, height)) {
				super.repaint(tm, x, y, width, height);
			}
		}
	}
}
