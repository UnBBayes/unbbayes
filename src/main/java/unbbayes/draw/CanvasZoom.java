package unbbayes.draw;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * The arithmetic of zooming and panning the network canvas (issue #59), kept apart from
 * Swing so it can be unit tested.
 * <p>
 * The canvas has two coordinate systems:
 * <ul>
 * <li><b>model</b> coordinates are the ones nodes, arcs and every {@link UShape} bound use,
 * and the ones saved in the network file. Zooming never changes them;</li>
 * <li><b>view</b> coordinates are pixels on the screen, inside the canvas component:
 * {@code view = model * zoom}.</li>
 * </ul>
 * Zooming "around a point" keeps the model point under that point (the mouse pointer, or
 * the middle of the window) where it is on the screen: see
 * {@link #anchoredViewPosition(Point, Point, double, double)}.
 */
public final class CanvasZoom {

	/** Smallest zoom factor (10%). */
	public static final double MIN_ZOOM = 0.1;

	/** Largest zoom factor (400%). */
	public static final double MAX_ZOOM = 4.0;

	/**
	 * Largest zoom "fit to window" picks: a small network is not blown up past 200%, where
	 * the cards would look oversized.
	 */
	public static final double MAX_FIT_ZOOM = 2.0;

	/** Empty space, in view pixels, left around the network by "fit to window". */
	public static final int FIT_MARGIN = 24;

	/** The zoom levels ⌘+ and ⌘− step through, as in browsers and diagram tools. */
	static final double[] STEPS = { 0.1, 0.25, 0.33, 0.5, 0.67, 0.75, 0.9, 1.0, 1.1, 1.25, 1.5, 1.75,
			2.0, 2.5, 3.0, 4.0 };

	/**
	 * How much one notch of the mouse wheel zooms: each notch multiplies or divides the zoom
	 * by {@code exp(WHEEL_ZOOM_RATE)}, about 10%. Trackpads send fractions of a notch, so the
	 * zoom follows the fingers smoothly.
	 */
	static final double WHEEL_ZOOM_RATE = 0.1;

	/** Zoom factors closer than this are treated as equal (avoids 0.9999999 steps). */
	private static final double EPSILON = 1e-6;

	private CanvasZoom() {
		// static helpers only
	}

	/**
	 * @param zoom any zoom factor (NaN and infinities become 1)
	 * @return {@code zoom} kept within [{@link #MIN_ZOOM}, {@link #MAX_ZOOM}]
	 */
	public static double clamp(double zoom) {
		if (Double.isNaN(zoom) || Double.isInfinite(zoom)) {
			return 1.0;
		}
		return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
	}

	/**
	 * @param zoom the current zoom
	 * @return the next step of {@link #STEPS} above {@code zoom} (⌘+), or {@link #MAX_ZOOM}
	 */
	public static double zoomIn(double zoom) {
		for (double step : STEPS) {
			if (step > zoom + EPSILON) {
				return step;
			}
		}
		return MAX_ZOOM;
	}

	/**
	 * @param zoom the current zoom
	 * @return the next step of {@link #STEPS} below {@code zoom} (⌘−), or {@link #MIN_ZOOM}
	 */
	public static double zoomOut(double zoom) {
		for (int i = STEPS.length - 1; i >= 0; i--) {
			if (STEPS[i] < zoom - EPSILON) {
				return STEPS[i];
			}
		}
		return MIN_ZOOM;
	}

	/**
	 * The zoom after turning the wheel (or pinching, or scrolling on a trackpad) by
	 * {@code wheelRotation} notches with ⌘/Ctrl held. Turning the wheel towards the user
	 * (positive rotation, "scroll down") zooms out, as in browsers and diagram tools.
	 *
	 * @param zoom          the current zoom
	 * @param wheelRotation {@link java.awt.event.MouseWheelEvent#getPreciseWheelRotation()}
	 * @return the new zoom, clamped
	 */
	public static double wheelZoom(double zoom, double wheelRotation) {
		return clamp(zoom * Math.exp(-wheelRotation * WHEEL_ZOOM_RATE));
	}

	/**
	 * Where the viewport must scroll to so that the model point under {@code anchor} stays
	 * under it when the zoom changes from {@code oldZoom} to {@code newZoom}.
	 * <p>
	 * The model point is {@code m = (viewPosition + anchor) / oldZoom}; afterwards it is at
	 * {@code m * newZoom} in the canvas, so the new view position is
	 * {@code m * newZoom - anchor}. The result is not clamped, see
	 * {@link #clampViewPosition(Point, Dimension, Dimension)}.
	 *
	 * @param viewPosition the top-left corner of the visible part of the canvas, in view
	 *                     coordinates (the viewport's view position)
	 * @param anchor       the fixed point, relative to the viewport (e.g. the mouse pointer)
	 * @param oldZoom      the zoom before
	 * @param newZoom      the zoom after
	 * @return the new view position
	 */
	public static Point anchoredViewPosition(Point viewPosition, Point anchor, double oldZoom, double newZoom) {
		double modelX = (viewPosition.x + anchor.x) / oldZoom;
		double modelY = (viewPosition.y + anchor.y) / oldZoom;
		return new Point((int) Math.round(modelX * newZoom - anchor.x),
				(int) Math.round(modelY * newZoom - anchor.y));
	}

	/**
	 * Keeps a view position inside the scrollable range, so the viewport shows no area
	 * outside the canvas.
	 *
	 * @param position the wanted view position
	 * @param viewSize the size of the canvas (view coordinates)
	 * @param extent   the size of the visible area
	 * @return the position within [0, viewSize - extent] on each axis
	 */
	public static Point clampViewPosition(Point position, Dimension viewSize, Dimension extent) {
		int maxX = Math.max(0, viewSize.width - extent.width);
		int maxY = Math.max(0, viewSize.height - extent.height);
		return new Point(Math.max(0, Math.min(maxX, position.x)), Math.max(0, Math.min(maxY, position.y)));
	}

	/** Below this zoom, the words of a network can't be read. */
	public static final double READABLE = 0.4;

	/** A canvas that is no small one: what a network that opens would be shown at there counts (#2994). */
	public static final Dimension ROOMY = new Dimension(900, 600);

	/**
	 * The zoom that shows {@code content} whole in a window of size {@code extent}, with
	 * {@link #FIT_MARGIN} pixels around it, never above {@link #MAX_FIT_ZOOM}.
	 *
	 * @param content the area to show, in model coordinates (e.g. all nodes and arcs)
	 * @param extent  the size of the visible area, in pixels
	 * @return the zoom factor, clamped; 1 if {@code content} is empty
	 */
	public static double fitZoom(Rectangle content, Dimension extent) {
		if (content == null || content.isEmpty() || extent.width <= 0 || extent.height <= 0) {
			return 1.0;
		}
		double availableWidth = Math.max(1, extent.width - 2 * FIT_MARGIN);
		double availableHeight = Math.max(1, extent.height - 2 * FIT_MARGIN);
		double zoom = Math.min(availableWidth / content.width, availableHeight / content.height);
		return clamp(Math.min(MAX_FIT_ZOOM, zoom));
	}

	/**
	 * Converts a model point to view coordinates.
	 *
	 * @param model a point in model coordinates
	 * @param zoom  the zoom
	 * @return {@code model * zoom}
	 */
	public static Point2D toView(Point2D model, double zoom) {
		return new Point2D.Double(model.getX() * zoom, model.getY() * zoom);
	}

	/**
	 * Converts a view point to model coordinates.
	 *
	 * @param view a point in view coordinates
	 * @param zoom the zoom
	 * @return {@code view / zoom}
	 */
	public static Point2D toModel(Point2D view, double zoom) {
		return new Point2D.Double(view.getX() / zoom, view.getY() / zoom);
	}

	/**
	 * Converts a model rectangle to the smallest view rectangle (whole pixels) covering it,
	 * e.g. to repaint the area of a node.
	 *
	 * @param model a rectangle in model coordinates
	 * @param zoom  the zoom
	 * @return the covering rectangle in view coordinates
	 */
	public static Rectangle toView(Rectangle2D model, double zoom) {
		int x = (int) Math.floor(model.getX() * zoom);
		int y = (int) Math.floor(model.getY() * zoom);
		int right = (int) Math.ceil((model.getX() + model.getWidth()) * zoom);
		int bottom = (int) Math.ceil((model.getY() + model.getHeight()) * zoom);
		return new Rectangle(x, y, right - x, bottom - y);
	}

	/**
	 * Maps a mouse position as Swing reports it to a component on the zoomed canvas to the
	 * component's own (model) coordinates.
	 * <p>
	 * Swing knows nothing about the zoom: it measures the pointer from where the component
	 * would be at 100% ({@code offset}, the sum of its and its ancestors' locations up to
	 * the canvas). The pointer is really at view {@code local + offset}, i.e. model
	 * {@code (local + offset) / zoom}, which is {@code (local + offset) / zoom - offset} in
	 * the component.
	 *
	 * @param local  the coordinate Swing reports, relative to the component
	 * @param offset the component's location in the canvas, in model coordinates
	 * @param zoom   the canvas zoom
	 * @return the coordinate relative to the component, in model units
	 */
	public static double unzoomLocal(double local, double offset, double zoom) {
		return (local + offset) / zoom - offset;
	}

	/**
	 * @param zoom a zoom factor
	 * @return the zoom as shown to the user, e.g. "100%" or "67%"
	 */
	public static String format(double zoom) {
		return Math.round(zoom * 100) + "%";
	}

	/**
	 * @param a a zoom factor
	 * @param b another zoom factor
	 * @return true if they are the same zoom for display purposes
	 */
	public static boolean same(double a, double b) {
		return Math.abs(a - b) < EPSILON;
	}
}
