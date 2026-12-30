package unbbayes.draw;

import java.awt.event.KeyListener;
import java.awt.event.KeyAdapter;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.KeyStroke;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import unbbayes.controller.NetworkController;
import unbbayes.gui.WindowStyle;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

public class UShapeLine extends UShape implements IEdgeHolderShape {
	/**
	 * 
	 */
	private static final long serialVersionUID = -783952885037303240L;

	protected Line2D line;

	protected UShape shapeSource;

	protected UShape shapeTarget;

	protected Point2D.Double pSource;

	protected Point2D.Double pTarget;

	protected boolean learningLineSelection;

	private int direction = 0;

	protected Edge edge;

	protected GeneralPath parallelogram;

	/** Where {@link ArcLabels} painted this arc's text, in the coordinates of the network; null while it has none. */
	Rectangle2D labelBox;

	private boolean isDisplayLabel = false;

	private Font lineLabelFont = m_pFont;

	public UShapeLine(UCanvas c, UShape source, UShape target) {
		super(c, null, 0, 0, 0, 0);

		// by young 1/23/2010
		learningLineSelection = false;

		shapeSource = source;
		shapeTarget = target;

		source.addFriend(this);
		target.addFriend(this);

		pSource = new Point2D.Double(0, 0);
		pTarget = new Point2D.Double(0, 0);

		line = new Line2D.Double(0, 0, 0, 0);

		update();


	}

	/** Takes this arc out of the two shapes that it joins, which would otherwise go on moving it. */
	@Override
	public void detach() {
		shapeSource.removeFriend(this);
		shapeTarget.removeFriend(this);
	}

	/** @return the point at {@code place} of the way from the arc's start to its end, in the coordinates of the network */
	Point2D pointAt(double place) {
		return new Point2D.Double(getX() + pSource.x + (pTarget.x - pSource.x) * place,
				getY() + pSource.y + (pTarget.y - pSource.y) * place);
	}

	public UShapeLine(UCanvas c, int x, int y, int w, int h) {
		super(c, null, x, y, w, h);
	}

	public void setEdge(Edge n) {
		edge = n;
	}

	public Edge getEdge() {
		return edge;
	}

	public UShape getSource() {
		return shapeSource;
	}

	public UShape getTarget() {
		return shapeTarget;
	}

	public void update() {
		// by young4
		super.update();

		pSource.x = 0;
		pSource.y = 0;
		pTarget.x = 0;
		pTarget.y = 0;

		if (shapeSource.checkExactEdge(null, shapeTarget, pSource, pTarget)) {
			setBounds((int) Math.min(pSource.x, pTarget.x) - GAP, (int) Math
					.min(pSource.y, pTarget.y)
					- GAP, (int) Math.abs(pTarget.x - pSource.x) + GAP * 2,
					(int) Math.abs(pTarget.y - pSource.y) + GAP * 2);

			changeToLocalPosition(pSource);
			changeToLocalPosition(pTarget);

			// by young4
			// create wrap of line
			double x1 = shapeSource.getCenterX() - getX();
			double y1 = shapeSource.getCenterY() - getY();
			double x2 = shapeTarget.getCenterX() - getX();
			double y2 = shapeTarget.getCenterY() - getY();

			double newX = 5 * Math.cos(Math.atan2(y2 - y1, x2 - x1)) + x1;
			double newY = 5 * Math.sin(Math.atan2(y2 - y1, x2 - x1)) + y1;

			double x4 = (-x1 + newX) * Math.cos(-Math.PI / 2) - (-y1 + newY)
					* Math.sin(-Math.PI / 2) + x1;
			double y4 = (-x1 + newX) * Math.sin(-Math.PI / 2) + (-y1 + newY)
					* Math.cos(-Math.PI / 2) + y1;
			double x5 = (-x1 + newX) * Math.cos(Math.PI / 2) - (-y1 + newY)
					* Math.sin(Math.PI / 2) + x1;
			double y5 = (-x1 + newX) * Math.sin(Math.PI / 2) + (-y1 + newY)
					* Math.cos(Math.PI / 2) + y1;

			newX = 5 * Math.cos(Math.atan2(y1 - y2, x1 - x2)) + x2;
			newY = 5 * Math.sin(Math.atan2(y1 - y2, x1 - x2)) + y2;

			double x6 = (-x2 + newX) * Math.cos(-Math.PI / 2) - (-y2 + newY)
					* Math.sin(-Math.PI / 2) + x2;
			double y6 = (-x2 + newX) * Math.sin(-Math.PI / 2) + (-y2 + newY)
					* Math.cos(-Math.PI / 2) + y2;
			double x7 = (-x2 + newX) * Math.cos(Math.PI / 2) - (-y2 + newY)
					* Math.sin(Math.PI / 2) + x2;
			double y7 = (-x2 + newX) * Math.sin(Math.PI / 2) + (-y2 + newY)
					* Math.cos(Math.PI / 2) + y2;

			parallelogram = new GeneralPath();
			parallelogram.moveTo((float) x4, (float) y4);
			parallelogram.lineTo((float) x5, (float) y5);
			parallelogram.lineTo((float) x6, (float) y6);
			parallelogram.lineTo((float) x7, (float) y7);
			parallelogram.closePath();

		}

		repaint();
	}

	@Override
	public void receiveMessage(String message) {
		if (STATE_MOVE.equals(message)) {
			update();
		}
	}

	/**
	 * Arcs use the palette's arc colour for the legacy blue, which is quieter than the
	 * node border so the nodes stand out (see {@link CanvasPalette}).
	 */
	@Override
	protected Color themeLine(Color raw) {
		if (CanvasPalette.LEGACY_LINE.equals(raw)) {
			return CanvasPalette.current().arc();
		}
		return super.themeLine(raw);
	}

	/**
	 * Paints the arc: a slightly heavier line with round ends (for the default 1 px
	 * stroke; other widths and dashes chosen in the arc's menu are kept) and a notched
	 * arrowhead whose tip touches the target's border (see {@link NodeStyle#arrowHead}).
	 */
	public void paintComponent(Graphics g) {
		super.paintComponent(g);

		Graphics2D g2 = (Graphics2D) g;

		// where the arcs of the selected nodes are blue, the mouse makes an arc thicker and doesn't colour it (#2985)
		double more = 0;
		if (getCanvas().isSelectedArcsShown() || getCanvas().getArcKeys() != null) {
			g2.setColor(getLineColor());
			if (getCanvas().isPaintingSelectedArcs()) {
				boolean selected = getUseSelection() && isSelectedState();
				if (selected || isOfSelectedNode()) {
					g2.setColor(CanvasPalette.current().accent());
				}
				more = ((selected ? 2 : 0) + (isHovered() ? 1 : 0)) * getCanvas().getScreenPixel();
			}
		}

		boolean arrow = getUseSelection() == false || this.getDirection() != 0;
		BasicStroke stroke = getStroke() == stroke1 ? NodeStyle.ARC_STROKE : getStroke();
		double head = Math.max(1, stroke.getLineWidth() / 1.5);
		// the head gets wider by as much as the line, and its tip stays where it is
		double headGrows = 1 + more / (2 * NodeStyle.ARROW_HALF_WIDTH * head);

		// with an arrowhead, stop the line inside the head so it does not show through the tip
		double endX = pTarget.x, endY = pTarget.y;
		double length = Math.hypot(pTarget.x - pSource.x, pTarget.y - pSource.y);
		if (arrow && length > 0) {
			double back = Math.min(length, NodeStyle.ARROW_LENGTH * head * headGrows * 0.7);
			endX -= (pTarget.x - pSource.x) / length * back;
			endY -= (pTarget.y - pSource.y) / length * back;
		}
		line.setLine(pSource.x, pSource.y, endX, endY);

		// g2.draw(parallelogram);

		boolean dash = getCanvas().isDashed(edge);
		g2.setStroke(more == 0 && !dash ? stroke : new BasicStroke((float) (stroke.getLineWidth() + more),
				dash ? BasicStroke.CAP_BUTT : stroke.getEndCap(), stroke.getLineJoin(), stroke.getMiterLimit(),
				dash ? DASHES : stroke.getDashArray(), stroke.getDashPhase()));
		g2.draw(line);
		// the line itself keeps the end point, for code that reads it
		line.setLine(pSource.x, pSource.y, pTarget.x, pTarget.y);

		if (arrow && more == 0) {
			drawArrow(g2);
		} else if (arrow) {
			java.awt.geom.AffineTransform before = g2.getTransform();
			g2.translate(pTarget.x, pTarget.y);
			g2.scale(headGrows, headGrows);
			g2.translate(-pTarget.x, -pTarget.y);
			drawArrow(g2);
			g2.setTransform(before);
		}

		if (isDisplayLabel()) {
			Color colorBackup = g2.getColor();
			try {
				g2.setColor(CanvasPalette.current().text());
				this.drawText(g2,
						new Rectangle(-10, -10, this.getBounds().width + 10,
								this.getBounds().height),
						getLabel(), TTYPE_CENTER,
						getLineLabelFont());
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to print label of arc: " + getLabel(), e);
			} finally {
				g2.setColor(colorBackup);
			}
		}
		
	}

	private boolean isOfSelectedNode() {
		return shapeSource != null && shapeSource.isSelectedState() || shapeTarget != null && shapeTarget.isSelectedState();
	}

	/**
	 * Draws the arrowhead at the target end of the arc, in the current colour: a notched
	 * triangle from {@link NodeStyle#arrowHead}, scaled with the stroke width.
	 */
	public void drawArrow(Graphics2D g) {
		float width = 1f;
		try {
			width = getStroke().getLineWidth();
		} catch (Exception e) {
			Debug.println(getClass(), "Could not extract width from stroke. UShapeLine = " + this, e);
		}
		if (pSource.x == pTarget.x && pSource.y == pTarget.y) {
			return; // no direction to point at
		}
		g.fill(NodeStyle.arrowHead(pSource.x, pSource.y, pTarget.x, pTarget.y, width));
		g.setStroke(new BasicStroke(1));
	}

	public boolean contain(double x, double y) {
		return parallelogram.contains((double) (x - getGlobalX()),
				(double) (y - getGlobalY()));

	}

	/** the dashes and gaps of a dashed arc */
	private static final float[] DASHES = { 8, 6 };

	/** what a screen reader reads of this arc */
	private AccessibleContext accessible;

	/** whether {@link #setKeys(ArcKeys)} added what it needs, which is done once */
	private boolean hasKeys;

	/**
	 * Lets this arc take the focus, or not any more.
	 *
	 * @param keys what Enter and Delete do, and what a screen reader says; null for an arc without the keyboard
	 */
	void setKeys(ArcKeys keys) {
		if (keys != null) {
			hideResizeBtn(); // of an arc that was selected before
		}
		if (keys != null && !hasKeys) {
			hasKeys = true;
			addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					ArcKeys now = getCanvas().getArcKeys();
					if (now == null) {
						return;
					}
					if (!isSelectedState()) {
						getCanvas().setShapeStateAll(STATE_NONE, null);
						UShapeLine.this.setState(STATE_SELECTED, null);
						getCanvas().onSelectionChanged();
						Point2D middle = pointAt(0.5);
						getCanvas().scrollRectToVisible(new Rectangle((int) middle.getX() - 40, (int) middle.getY() - 40, 80, 80));
					}
				}
			});
			getActionMap().put("open", new AbstractAction() {
				public void actionPerformed(ActionEvent e) {
					// the focus may stay on an arc that was deselected by a click elsewhere
					if (getCanvas().getArcKeys() != null && isSelectedState()) {
						getCanvas().getArcKeys().open(edge);
					}
				}
			});
			// the canvas's keys (Delete, copy and paste, find, Ctrl/Cmd-click) work also while an arc has the focus
			addKeyListener(new KeyAdapter() {
				@Override
				public void keyPressed(KeyEvent e) {
					for (KeyListener each : getCanvas().getKeyListeners()) {
						each.keyPressed(e);
					}
				}

				@Override
				public void keyReleased(KeyEvent e) {
					for (KeyListener each : getCanvas().getKeyListeners()) {
						each.keyReleased(e);
					}
				}

				@Override
				public void keyTyped(KeyEvent e) {
					for (KeyListener each : getCanvas().getKeyListeners()) {
						each.keyTyped(e);
					}
				}
			});
		}
		setFocusable(keys != null);
		// with keys bound, Tab finds the arc; without them it passes it by, as before
		InputMap bound = getInputMap(WHEN_FOCUSED);
		bound.clear();
		if (keys != null) {
			bound.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
		}
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (getCanvas() == null || getCanvas().getArcKeys() == null) {
			return super.getAccessibleContext(); // as before: none
		}
		if (accessible == null) {
			accessible = new AccessibleJComponent() {
				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.LABEL;
				}

				@Override
				public String getAccessibleName() {
					ArcKeys keys = getCanvas().getArcKeys();
					return keys == null || edge == null ? null : keys.describe(edge); // as the arc is now
				}
			};
		}
		return accessible;
	}

	/** So many pixels of the screen beside its line, an arc still gets the mouse, at every zoom: enough for an unsteady hand. */
	static final int REACH = 6;

	/**
	 * Only near the line, and not in the whole rectangle around it, where other arcs and empty canvas are too. Where several arcs are
	 * near, the mouse belongs to the nearest one, and not to the one that happens to be on top (issue #4369).
	 */
	@Override
	public boolean contains(int x, int y) {
		if (pSource == null || pTarget == null || getCanvas() == null) {
			return super.contains(x, y);
		}
		Point2D model = UCanvas.toModelLocal(this, x, y);
		// an arc's text is part of it, also where another arc runs under the box
		double boxX = getX() + (model == null ? x : model.getX()), boxY = getY() + (model == null ? y : model.getY());
		if (labelBox != null && labelBox.contains(boxX, boxY)) {
			return true;
		}
		for (Component other : getCanvas().getComponents()) {
			if (other != this && other instanceof UShapeLine && other.isVisible() && ((UShapeLine) other).labelBox != null
					&& ((UShapeLine) other).labelBox.contains(boxX, boxY)) {
				return false;
			}
		}
		double canvasX = getGlobalX() + (model == null ? x : model.getX());
		double canvasY = getGlobalY() + (model == null ? y : model.getY());
		double distance = distanceTo(canvasX, canvasY);
		// a line that was made very thick in the arc's menu can be wider than the reach
		if (distance > Math.max(REACH / getCanvas().getZoom(), getStroke().getLineWidth() / 2)) {
			return false;
		}
		for (Component other : getCanvas().getComponents()) {
			if (other != this && other instanceof UShapeLine && other.isVisible()
					&& ((UShapeLine) other).distanceTo(canvasX, canvasY) < distance) {
				return false;
			}
		}
		return true;
	}

	/** How far a place on the canvas is from the line, as long as the canvas isn't zoomed. */
	private double distanceTo(double canvasX, double canvasY) {
		if (pSource == null || pTarget == null) {
			return Double.MAX_VALUE;
		}
		return Line2D.ptSegDist(pSource.x, pSource.y, pTarget.x, pTarget.y, canvasX - getGlobalX(), canvasY - getGlobalY());
	}

	public void changeDirection() {
		UShape shapeTemp1;
		UShape shapeTemp2;
		shapeTemp1 = shapeSource;
		shapeTemp2 = shapeTarget;
		shapeSource = shapeTemp2;
		shapeTarget = shapeTemp1;

		update();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.draw.UShape#mousePressed(java.awt.event.MouseEvent)
	 */
	public void mousePressed(MouseEvent arg0) {
		super.mousePressed(arg0);
		this.getCanvas().setShapeStateAll(STATE_NONE, null);
		this.setState(STATE_SELECTED, null);
		this.getCanvas().onShapeChanged(this);
		this.getCanvas().onSelectionChanged();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.draw.UShape#mouseClicked(java.awt.event.MouseEvent)
	 */
	public void mouseClicked(MouseEvent arg0) {
//		Debug.println("Line mouseClicked");

		// this.setState(UShape.STATE_SELECTED, null);

		if (SwingUtilities.isLeftMouseButton(arg0)) {
			if (getLearningLineSelection() == true) {
				if (edge != null) {
					if ((this.getDirection() == 0)
							|| (this.getDirection() == 1)) {
						this.setDirection(this.getDirection() + 1);
						edge.setDirection(true);
						edge.changeDirection();
						changeDirection();
					} else if (this.getDirection() == 2) {
						this.setDirection(0);
						edge.setDirection(false);
						update();
					}
				}
			}
		}

		if (SwingUtilities.isRightMouseButton(arg0)) {
//			Debug.println("Right button released.");
			

			JMenuItem item = new JMenuItem(resource.getString("popupLineSize1"));
			item.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					setStroke(stroke1);
					repaint();
				}
			});

			JMenuItem item1 = new JMenuItem(resource.getString("popupLineSize2"));
			item1.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					setStroke(stroke2);
					repaint();
				}
			});

			JMenuItem item2 = new JMenuItem(resource.getString("popupLineSize3"));
			item2.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					setStroke(stroke3);
					repaint();
				}
			});

			JMenuItem item4 = new JMenuItem(resource.getString("popupLineShapeDash"));
			item4.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {

					setStroke(dashed);
					repaint();
				}
			});

			JMenuItem item5 = new JMenuItem(resource.getString("popupLineShapeDash2"));
			item5.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent ae) {
					setStroke(dashed2);
					repaint();
				}
			});
			
			JPopupMenu popupLine = new JPopupMenu();
			popupLine.add(item);
			popupLine.add(item1);
			popupLine.add(item2);
			popupLine.add(item4);
			popupLine.add(item5);
			
			// only allow arc inversion if supported
			NetworkController controller = getCanvas().getController();
			if (controller != null && (controller.getNetwork() instanceof ProbabilisticNetwork)
					&& getEdge() != null && getEdge().isChangeDirectionSupported()
					&& !getLearningLineSelection()) {
				JMenuItem invertEdgeItem = new JMenuItem(resource.getString(WindowStyle.current() == WindowStyle.NEW ? "popupInvertArc" : "popupInvertEdge"));
				invertEdgeItem.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent ae) {
						Edge edge = getEdge();
						if (edge == null) {
							Debug.println(getClass(), "Selected Edge == null.");
							return;
						}
						Debug.println(getClass(), "Inverting Edge " + edge);
						getCanvas().turnArc(edge);
						update();
					}
				});
				invertEdgeItem.setEnabled(getCanvas().isArcTurnEnabled());
				popupLine.add(invertEdgeItem);
			}

			popupLine.setEnabled(true);
			// popupLine.show(arg0.getComponent(),arg0.getX(),arg0.getY());
			popupLine.show(this.getCanvas(), arg0.getX(), arg0.getY());
		}
	}

	/**
	 * @return the direction
	 */
	public int getDirection() {
		// force sincronization of UShapeLine's direction and edge's direction,
		// since it was not being done at TAN...
		if (this.edge == null || !this.edge.hasDirection()) {
			direction = 0;
		} else {
			// there is direction, force sincronization
			direction = 1;
		}
		return direction;
	}

	// by young 1/23/2010
	public boolean createResizeBtn() {
		// if this shape is not to use selection mode, don't create resize
		// buttons.
		if (getUseSelection() == false)
			return false;

		// the below if was added because somehow those shapes were being
		// instantiated more than twice and
		// they were not being hidden or removed...
		if (shape1 != null || shape2 != null) {
			removeResizeBtn();
		}

		shape1 = new UShapeSizeBtn(this, (int) pSource.x - GAP / 2,
				(int) pSource.y - GAP / 2, Cursor.MOVE_CURSOR);
		shape2 = new UShapeSizeBtn(this, (int) pTarget.x - GAP / 2,
				(int) pTarget.y - GAP / 2, Cursor.MOVE_CURSOR);

		return true;
	}

	// by young 1/23/2010
	public void moveResizeBtn() {
		// with arc keys an arc has no handles: the dots at its ends would cover its arrowhead (core-5.md, a selected arc)
		if (getCanvas().getArcKeys() != null || !getCanvas().isShowingHandles(this)) {
			hideResizeBtn();
			return;
		}
		if (shape1 == null)
			if (createResizeBtn() == false)
				return;

		if (shape1.isVisible() == false)
			showResizeBtn();

		shape1.setLocation((int) pSource.x - GAP / 2, (int) pSource.y - GAP / 2);
		shape2.setLocation((int) pTarget.x - GAP / 2, (int) pTarget.y - GAP / 2);
	}

	public void setLearningLineSelection(boolean b) {
		learningLineSelection = b;
	}

	public boolean getLearningLineSelection() {
		return learningLineSelection;
	}

	/**
	 * @param direction
	 *            the direction to set
	 */
	public void setDirection(int direction) {
		this.direction = direction;
	}

	/**
	 * @return if true, {@link #paintComponent(Graphics)} will display the
	 *         {@link #getLabel()}.
	 */
	public boolean isDisplayLabel() {
		return isDisplayLabel;
	}

	/**
	 * @param isDisplayLabel
	 *            : if true, {@link #paintComponent(Graphics)} will display the
	 *            {@link #getLabel()}.
	 */
	public void setDisplayLabel(boolean isDisplayLabel) {
		this.isDisplayLabel = isDisplayLabel;
	}

	/**
	 * @return font to be used in {@link #paintComponent(Graphics)} for labels
	 *         of lines when {@link #isDisplayLabel()} is set.
	 */
	public Font getLineLabelFont() {
		return lineLabelFont;
	}

	/**
	 * @param lineLabelFont
	 *            : font to be used in {@link #paintComponent(Graphics)} for
	 *            labels of lines when {@link #isDisplayLabel()} is set.
	 */
	public void setLineLabelFont(Font lineLabelFont) {
		this.lineLabelFont = lineLabelFont;
	}
}
