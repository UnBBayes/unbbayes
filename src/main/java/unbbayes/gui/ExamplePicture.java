package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The small picture of an example's network on the start page (#4513): every node where its file puts it, in the shape and
 * colour of its kind, and the arcs as thin lines. It has no names, so it stands in the list of examples and no network file is
 * read to show it.
 * <p>
 * In the list it is <code>{"nodes": [[x, y, "c"], ...], "arcs": [[from, to], ...]}</code>: the places as the file writes them,
 * {@code c} for chance, {@code d} for a decision and {@code u} for a utility node, and each arc as two positions in the nodes.
 * <p>
 * A plug-in's MTheory (#4747) can also have <code>"frames": [[x, y, width, height], ...]</code>, one for each MFrag, and the
 * kinds {@code r} resident, {@code i} input, {@code x} context and {@code v} ordinary variable, in the shapes of the MFrag
 * canvas. Frames and nodes use the same places.
 */
final class ExamplePicture {

	/** The kind of a node, as the list writes it: {@code c} and {@code r} look alike. */
	private static final Map<String, CanvasPalette.MFragNode> KINDS = new HashMap<String, CanvasPalette.MFragNode>();
	static {
		KINDS.put("c", CanvasPalette.MFragNode.RESIDENT);
		KINDS.put("r", CanvasPalette.MFragNode.RESIDENT);
		KINDS.put("d", CanvasPalette.MFragNode.DECISION);
		KINDS.put("u", CanvasPalette.MFragNode.UTILITY);
		KINDS.put("i", CanvasPalette.MFragNode.INPUT);
		KINDS.put("x", CanvasPalette.MFragNode.CONTEXT);
		KINDS.put("v", CanvasPalette.MFragNode.VARIABLE);
	}

	/** Room between the picture's edge and the outermost nodes. */
	private static final int MARGIN = 12;

	private final List<Point2D> places;
	private final List<CanvasPalette.MFragNode> kinds;
	private final List<int[]> arcs;

	/** The frames of an MTheory's MFrags, in the places of the nodes; empty for a network. */
	private final List<Rectangle2D> frames;

	private ExamplePicture(List<Rectangle2D> frames, List<Point2D> places, List<CanvasPalette.MFragNode> kinds,
			List<int[]> arcs) {
		this.frames = frames;
		this.places = places;
		this.kinds = kinds;
		this.arcs = arcs;
	}

	/** @return the picture of an entry of the list; null if there is none, or it can't be read */
	static ExamplePicture of(JSONObject entry) {
		if (entry == null) {
			return null;
		}
		try {
			List<Point2D> places = new ArrayList<Point2D>();
			List<CanvasPalette.MFragNode> kinds = new ArrayList<CanvasPalette.MFragNode>();
			List<int[]> arcs = new ArrayList<int[]>();
			JSONArray nodes = entry.getJSONArray("nodes");
			for (int i = 0; i < nodes.length(); i++) {
				JSONArray node = nodes.getJSONArray(i);
				double x = node.getDouble(0), y = node.getDouble(1);
				CanvasPalette.MFragNode kind = KINDS.get(node.getString(2));
				if (Double.isNaN(x + y) || Double.isInfinite(x + y) || kind == null) {
					return null;
				}
				places.add(new Point2D.Double(x, y));
				kinds.add(kind);
			}
			List<Rectangle2D> frames = new ArrayList<Rectangle2D>();
			JSONArray boxes = entry.optJSONArray("frames");
			for (int i = 0; boxes != null && i < boxes.length(); i++) {
				JSONArray box = boxes.getJSONArray(i);
				double x = box.getDouble(0), y = box.getDouble(1), wide = box.getDouble(2), high = box.getDouble(3);
				if (Double.isNaN(x + y + wide + high) || Double.isInfinite(x + y + wide + high) || wide <= 0 || high <= 0) {
					return null;
				}
				frames.add(new Rectangle2D.Double(x, y, wide, high));
			}
			JSONArray lines = entry.getJSONArray("arcs");
			for (int i = 0; i < lines.length(); i++) {
				JSONArray arc = lines.getJSONArray(i);
				int from = arc.getInt(0), to = arc.getInt(1);
				if (from < 0 || to < 0 || from >= places.size() || to >= places.size()) {
					return null;
				}
				arcs.add(new int[] {from, to});
			}
			return places.isEmpty() ? null : new ExamplePicture(frames, places, kinds, arcs);
		} catch (JSONException e) {
			unbbayes.util.Debug.println(ExamplePicture.class, "Could not read a small picture", e);
			return null;
		}
	}

	/** @return how wide a node is drawn: the more nodes, the smaller, but in frames less so */
	private int nodeWidth() {
		boolean framed = !frames.isEmpty();
		return places.size() <= 20 ? 18 : places.size() <= 60 ? framed ? 12 : 10 : framed ? 9 : 6;
	}

	/**
	 * @return where the nodes' middles come in a picture of this size: the network stretched to fill it, with a margin. With
	 *         frames, the frames fill it.
	 */
	List<Point2D> placesIn(Rectangle2D area) {
		if (!frames.isEmpty()) {
			AffineTransform fit = fit(area);
			List<Point2D> there = new ArrayList<Point2D>();
			for (Point2D place : places) {
				there.add(fit.transform(place, null));
			}
			return there;
		}
		double left = Double.MAX_VALUE, top = Double.MAX_VALUE, right = -Double.MAX_VALUE, bottom = -Double.MAX_VALUE;
		for (Point2D place : places) {
			left = Math.min(left, place.getX());
			right = Math.max(right, place.getX());
			top = Math.min(top, place.getY());
			bottom = Math.max(bottom, place.getY());
		}
		double wide = nodeWidth(), high = wide * 0.6;
		List<Point2D> there = new ArrayList<Point2D>();
		for (Point2D place : places) {
			there.add(new Point2D.Double(
					along(place.getX(), left, right, area.getX() + MARGIN + wide / 2, area.getWidth() - 2 * MARGIN - wide),
					along(place.getY(), top, bottom, area.getY() + MARGIN + high / 2, area.getHeight() - 2 * MARGIN - high)));
		}
		return there;
	}

	/** @return the frames as they come in a picture of this size, in the order of the list */
	List<Rectangle2D> framesIn(Rectangle2D area) {
		List<Rectangle2D> there = new ArrayList<Rectangle2D>();
		AffineTransform fit = frames.isEmpty() ? null : fit(area);
		for (Rectangle2D frame : frames) {
			there.add(fit.createTransformedShape(frame).getBounds2D());
		}
		return there;
	}

	/** @return what stretches the frames to the area, with the margin */
	private AffineTransform fit(Rectangle2D area) {
		Rectangle2D all = (Rectangle2D) frames.get(0).clone();
		for (Rectangle2D frame : frames) {
			all.add(frame);
		}
		AffineTransform fit = AffineTransform.getTranslateInstance(area.getX() + MARGIN, area.getY() + MARGIN);
		fit.scale((area.getWidth() - 2 * MARGIN) / all.getWidth(), (area.getHeight() - 2 * MARGIN) / all.getHeight());
		fit.translate(-all.getX(), -all.getY());
		return fit;
	}

	private static double along(double value, double low, double high, double start, double length) {
		return start + (high > low ? (value - low) / (high - low) : 0.5) * length;
	}

	/**
	 * Paints the picture in the area, in the colours of the theme of now. Nodes, margin and lines grow with the rest of the
	 * interface ({@link UIScale}).
	 */
	void paint(Graphics2D g, Rectangle2D area, CanvasPalette palette) {
		float scale = UIScale.scale(1f);
		Graphics2D to = (Graphics2D) g.create();
		to.translate(area.getX(), area.getY());
		to.scale(scale, scale);
		area = new Rectangle2D.Double(0, 0, area.getWidth() / scale, area.getHeight() / scale);
		to.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		to.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		List<Point2D> there = placesIn(area);
		int wide = nodeWidth();
		float high = wide * 0.6f;
		to.setStroke(new BasicStroke(1f));
		for (Rectangle2D frame : framesIn(area)) {
			RoundRectangle2D box = new RoundRectangle2D.Double(frame.getX(), frame.getY(), frame.getWidth(), frame.getHeight(), 6, 6);
			to.setColor(palette.nodeFill());
			to.fill(box);
			to.setColor(palette.nodeBorder());
			to.draw(box);
		}
		to.setColor(palette.arc());
		to.setStroke(new BasicStroke(wide > 6 ? 1f : 0.6f));
		for (int[] arc : arcs) {
			to.draw(new Line2D.Double(there.get(arc[0]), there.get(arc[1])));
		}
		to.setStroke(new BasicStroke(wide > 10 ? 1.4f : 1f));
		for (int i = 0; i < there.size(); i++) {
			Shape shape = shape(kinds.get(i), there.get(i).getX(), there.get(i).getY(), wide, high);
			to.setColor(palette.fill(kinds.get(i)));
			to.fill(shape);
			to.setColor(palette.line(kinds.get(i)));
			to.draw(shape);
		}
		to.dispose();
	}

	private static Shape shape(CanvasPalette.MFragNode kind, double x, double y, double wide, double high) {
		double left = x - wide / 2, top = y - high / 2;
		if (kind == CanvasPalette.MFragNode.UTILITY) {
			Path2D diamond = new Path2D.Double(); // as large as the others look
			diamond.moveTo(left, y);
			diamond.lineTo(x, top - 1);
			diamond.lineTo(left + wide, y);
			diamond.lineTo(x, top + high + 1);
			diamond.closePath();
			return diamond;
		}
		if (kind == CanvasPalette.MFragNode.INPUT || kind == CanvasPalette.MFragNode.CONTEXT) {
			Path2D shape = new Path2D.Double();
			if (kind == CanvasPalette.MFragNode.INPUT) { // a trapezoid, wider at the top
				shape.moveTo(left, top);
				shape.lineTo(left + wide, top);
				shape.lineTo(left + wide * 0.82, top + high);
				shape.lineTo(left + wide * 0.18, top + high);
			} else { // a house
				shape.moveTo(left, top + high * 0.35);
				shape.lineTo(x, top - 1);
				shape.lineTo(left + wide, top + high * 0.35);
				shape.lineTo(left + wide, top + high);
				shape.lineTo(left, top + high);
			}
			shape.closePath();
			return shape;
		}
		double round = kind == CanvasPalette.MFragNode.VARIABLE ? high : high * 0.7; // a variable is a pill
		return kind == CanvasPalette.MFragNode.DECISION ? new Rectangle2D.Double(left, top, wide, high)
				: new RoundRectangle2D.Double(left, top, wide, high, round, round);
	}
}
