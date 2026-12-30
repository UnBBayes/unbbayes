import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;

/**
 * Whole MTheories, as the example models have them: every MFrag with its nodes, their places and their arcs. {@code mtheories.txt}, beside
 * this file, was written from the {@code .ubf} files with MEBN's own reader; the places are the centres of the nodes.
 */
final class MTheoryMockups {

	/** At least so much is free between two nodes, inside a frame, and between two frames. */
	static final int NODE_GAP = 16, INSIDE = 20, TITLE = 34, FRAME_GAP = 28;
	/** What a saved or printed picture has empty on each side: as much as between a frame's line and its nodes. */
	static final int MARGIN = INSIDE;
	/** How wide and high a picture can be on a printed page, in points: 16.5 cm by 21 cm, what a page has between its margins, with room for a caption. */
	static final double PAGE_WIDE = 468, PAGE_HIGH = 600;

	/** One MFrag, with the place of its frame in the drawing. The nodes' places are inside the frame. */
	static final class Frame {
		final String name;
		final List<MebnEditor2Mockups.N> nodes = new ArrayList<>();
		final List<int[]> arcs = new ArrayList<>();
		/** The variables by type, when they aren't drawn as nodes; else null. */
		String variables;
		double x, y, w, h;

		Frame(String name) {
			this.name = name;
		}

		Rectangle2D box() {
			return new Rectangle2D.Double(x, y, w, h);
		}
	}

	private MTheoryMockups() {
	}

	/** @param shape how wide the drawing should be for its height */
	static List<Frame> read(String model, double shape) {
		List<Frame> all = raw(model);
		MebnEditor2Mockups.widest = true; // one picture for both languages
		all.forEach(MTheoryMockups::fit);
		MebnEditor2Mockups.widest = false;
		place(all, shape);
		check(model, all);
		return all;
	}

	/** One MFrag of a model for the canvas of <i>Model</i>, with its nodes where the file has them. */
	static MebnEditor2Mockups.Frag frag(String model, String name, String summary) {
		Frame f = full(model, true, true, false).stream().filter(x -> x.name.equals(name)).findFirst().get();
		List<MebnEditor2Mockups.N> nodes = f.nodes.stream().map(n -> new MebnEditor2Mockups.N(n.id(), n.kind(), n.name(), n.sub(), n.x() + 40, n.y() + 30)).toList();
		return new MebnEditor2Mockups.Frag("Starship_MTheory", name, summary, nodes, f.arcs.stream().map(e -> new String[] { nodes.get(e[0]).id(), nodes.get(e[1]).id() }).toArray(String[][]::new), null);
	}

	private static List<Frame> raw(String model) {
		List<Frame> all = new ArrayList<>();
		try {
			boolean here = false;
			for (String line : Files.readAllLines(new File("tools/design-mockups/mtheories.txt").toPath())) {
				String[] p = line.split("\\|", -1);
				if (line.startsWith("#MODEL ")) {
					here = line.substring(7).equals(model);
				} else if (here && p[0].equals("F")) {
					all.add(new Frame(p[1]));
				} else if (here && p[0].equals("N")) {
					all.get(all.size() - 1).nodes.add(node(p));
				} else if (here && p[0].equals("E")) {
					all.get(all.size() - 1).arcs.add(new int[] { Integer.parseInt(p[1]), Integer.parseInt(p[2]) });
				}
			}
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		return all;
	}

	/** The full view of a model. @param variables whether they are nodes, or a line under the MFrag's name  @param states whether residents show them  @param tall for a page, else wide, for a screen or a slide */
	static List<Frame> full(String model, boolean variables, boolean states, boolean tall) {
		return part(model, variables, states, tall, java.util.Set.of());
	}

	/** The full view after some MFrags were hidden and <i>Arrange</i> placed the others again. @param shown the MFrags that show; empty for all */
	static List<Frame> part(String model, boolean variables, boolean states, boolean tall, java.util.Set<String> shown) {
		MebnEditor2Mockups.widest = true;
		try {
			return arranged(model, variables, states, tall, shown);
		} finally {
			MebnEditor2Mockups.widest = false;
		}
	}

	private static List<Frame> arranged(String model, boolean variables, boolean states, boolean tall, java.util.Set<String> shown) {
		List<Frame> all = raw(model);
		all.removeIf(f -> !shown.isEmpty() && !shown.contains(f.name));
		for (Frame f : all) {
			Map<String, String> types = new LinkedHashMap<>();
			List<MebnEditor2Mockups.N> kept = new ArrayList<>();
			int[] now = new int[f.nodes.size()];
			for (int i = 0; i < f.nodes.size(); i++) {
				MebnEditor2Mockups.N n = f.nodes.get(i);
				now[i] = kept.size();
				if (n.kind() == MebnEditor2Mockups.V && !variables) {
					String[] v = n.name().replaceAll("isA\\((.*)\\)", "$1").split(", ");
					types.merge(v[1], v[0], (a, b) -> a + ", " + b);
				} else {
					kept.add(states || n.kind() != MebnEditor2Mockups.R || n.number() ? n : new MebnEditor2Mockups.N(n.id(), n.kind(), n.name(), null, n.x(), n.y()));
				}
			}
			f.nodes.clear();
			f.nodes.addAll(kept);
			f.arcs.replaceAll(e -> new int[] { now[e[0]], now[e[1]] });
			if (!variables) {
				f.variables = String.join(" · ", types.entrySet().stream().map(e -> e.getValue() + ": " + e.getKey()).toList());
			}
			fit(f);
		}
		arrange(all, tall ? PAGE_WIDE / PAGE_HIGH : 4 / 3.0);
		check(model, all);
		return all;
	}

	/** Each frame as far up and then as far left as it fits. Of four orders and many widths, the one that gives the largest letters in that shape. */
	private static void arrange(List<Frame> all, double shape) {
		List<Comparator<Frame>> orders = List.of(Comparator.comparingDouble(f -> -f.h), Comparator.comparingDouble(f -> -f.w), Comparator.comparingDouble(f -> -f.w * f.h), Comparator.comparingInt(all::indexOf));
		double best = 0, wide = 0, least = all.stream().mapToDouble(f -> f.w).max().orElse(0);
		List<Frame> chosen = all;
		for (Comparator<Frame> by : orders) {
			List<Frame> order = new ArrayList<>(all);
			order.sort(by);
			for (double w = least; w < least * 6; w += 10) {
				Rectangle2D size = arrangeIn(order, w);
				double k = Math.min(shape / size.getWidth(), 1 / size.getHeight());
				if (k > best) {
					best = k;
					wide = w;
					chosen = order;
				}
			}
		}
		arrangeIn(chosen, wide);
	}

	private static Rectangle2D arrangeIn(List<Frame> order, double wide) {
		for (int i = 0; i < order.size(); i++) {
			Frame f = order.get(i);
			TreeSet<Double> lefts = new TreeSet<>(List.of(0.0));
			List<Frame> before = order.subList(0, i);
			before.forEach(o -> lefts.add(o.x + o.w + FRAME_GAP));
			double x = 0, y = Double.MAX_VALUE;
			for (double left : lefts) {
				double top = 0;
				for (Frame o : before) {
					if (o.x < left + f.w + FRAME_GAP && o.x + o.w + FRAME_GAP > left) {
						top = Math.max(top, o.y + o.h + FRAME_GAP);
					}
				}
				if (left + f.w <= wide + 0.01 && top < y) {
					x = left;
					y = top;
				}
			}
			f.x = x;
			f.y = y;
		}
		List<Frame> across = new ArrayList<>(order);
		across.sort(Comparator.comparingDouble(f -> f.x));
		for (Frame f : across) { // to the left as far as there is room beside it
			f.x = across.stream().filter(o -> o.x < f.x && o.y < f.y + f.h + FRAME_GAP && o.y + o.h + FRAME_GAP > f.y).mapToDouble(o -> o.x + o.w + FRAME_GAP).max().orElse(0);
		}
		return size(order);
	}

	/** How large the names of the nodes are on a printed page, in points, with the margin of the picture counted. */
	static double letters(List<Frame> all) {
		Rectangle2D size = size(all);
		return 13 * Math.min(PAGE_WIDE / (size.getWidth() + 2 * MARGIN), PAGE_HIGH / (size.getHeight() + 2 * MARGIN));
	}

	/** The saved picture, always light and on white: a PNG with 300 dots per inch or more at a page's width, and a PDF. */
	static void save(List<Frame> all, File png, File pdf) {
		Rectangle2D size = size(all);
		double w = size.getWidth() + 2 * MARGIN, h = size.getHeight() + 2 * MARGIN, k = Math.max(2, PAGE_WIDE / 72 * 300 / w);
		BufferedImage picture = new BufferedImage((int) Math.ceil(w * k), (int) Math.ceil(h * k), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = DesignKit.aa(picture.createGraphics());
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, picture.getWidth(), picture.getHeight());
		g.scale(k, k);
		g.translate(MARGIN, MARGIN);
		draw(g, all, null);
		g.dispose();
		try {
			ImageIO.write(picture, "png", png);
			PdfPicture.write(pdf, w, h, Math.min(PAGE_WIDE, PAGE_HIGH * w / h), q -> {
				q.translate(MARGIN, MARGIN);
				draw(q, all, null);
			});
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static MebnEditor2Mockups.N node(String[] p) {
		DesignKit.Kind kind = switch (p[1]) {
		case "r" -> MebnEditor2Mockups.R;
		case "i" -> MebnEditor2Mockups.I;
		case "c" -> MebnEditor2Mockups.C;
		default -> MebnEditor2Mockups.V;
		};
		String sub = p[8].isEmpty() ? null : kind == MebnEditor2Mockups.I ? DesignKit.t("from ", "de ") + p[8] : p[8].replace(" more", DesignKit.t(" more", p[8].endsWith("+ 1 more") ? " outro" : " outros"));
		String name = p[2].replaceAll(",(?=\\S)", ", ").replaceAll("^\\( (.*) \\)$", "$1").replace("( ", "(").replace(" )", ")");
		return new MebnEditor2Mockups.N(p[7], kind, name, sub, Integer.parseInt(p[3]), Integer.parseInt(p[4]));
	}

	/** Moves nodes that are too close, right or down by as little as it takes, and puts the frame around them. */
	private static void fit(Frame f) {
		boolean moved = true;
		for (int round = 0; moved && round < 500; round++) {
			moved = false;
			for (int i = 0; i < f.nodes.size(); i++) {
				for (int k = i + 1; k < f.nodes.size(); k++) {
					Rectangle2D a = f.nodes.get(i).box(), b = f.nodes.get(k).box();
					double dx = Math.min(a.getMaxX(), b.getMaxX()) - Math.max(a.getX(), b.getX()) + NODE_GAP, dy = Math.min(a.getMaxY(), b.getMaxY()) - Math.max(a.getY(), b.getY()) + NODE_GAP;
					if (dx > 0.5 && dy > 0.5) {
						moved = true;
						if (dx < dy) {
							move(f, a.getCenterX() > b.getCenterX() ? i : k, (int) Math.ceil(dx), 0);
						} else {
							move(f, a.getCenterY() > b.getCenterY() ? i : k, 0, (int) Math.ceil(dy));
						}
					}
				}
			}
		}
		Rectangle2D all = null;
		for (MebnEditor2Mockups.N n : f.nodes) {
			all = all == null ? n.box() : all.createUnion(n.box());
		}
		int line = f.variables == null ? 0 : 18, words = f.variables == null ? 0 : DesignKit.width(DesignKit.font(Font.PLAIN, 12f), f.variables);
		f.w = Math.max(Math.max(all.getWidth(), words), DesignKit.width(DesignKit.font(Font.BOLD, 15f), f.name)) + 2 * INSIDE;
		f.h = all.getHeight() + TITLE + line + 2 * INSIDE - 8;
		int x = (int) (f.w / 2 - all.getCenterX()), y = (int) (TITLE + line + INSIDE - 8 - all.getY());
		for (int i = 0; i < f.nodes.size(); i++) {
			move(f, i, x, y);
		}
	}

	private static void move(Frame f, int i, int dx, int dy) {
		MebnEditor2Mockups.N n = f.nodes.get(i);
		f.nodes.set(i, new MebnEditor2Mockups.N(n.id(), n.kind(), n.name(), n.sub(), n.x() + dx, n.y() + dy));
	}

	/** Columns, each frame in the one that is the shortest so far, in the model's order; as many as bring the drawing closest to its shape. */
	private static void place(List<Frame> all, double shape) {
		int best = 1;
		double least = Double.MAX_VALUE;
		for (int columns = 1; columns <= all.size(); columns++) {
			Rectangle2D size = place(all, columns);
			double off = Math.abs(Math.log(size.getWidth() / size.getHeight() / shape));
			if (off < least) {
				least = off;
				best = columns;
			}
		}
		place(all, best);
	}

	private static Rectangle2D place(List<Frame> all, int columns) {
		double[] down = new double[columns], wide = new double[columns];
		int[] in = new int[all.size()];
		for (int i = 0; i < all.size(); i++) {
			int c = 0;
			for (int k = 1; k < columns; k++) {
				if (down[k] < down[c]) {
					c = k;
				}
			}
			Frame f = all.get(i);
			in[i] = c;
			f.y = down[c];
			down[c] += f.h + FRAME_GAP;
			wide[c] = Math.max(wide[c], f.w);
		}
		for (int i = 0; i < all.size(); i++) {
			double x = 0;
			for (int k = 0; k < in[i]; k++) {
				x += wide[k] + FRAME_GAP;
			}
			all.get(i).x = x;
		}
		return size(all);
	}

	static Rectangle2D size(List<Frame> all) {
		Rectangle2D r = null;
		for (Frame f : all) {
			r = r == null ? f.box() : r.createUnion(f.box());
		}
		return r;
	}

	private static void check(String model, List<Frame> all) {
		for (Frame f : all) {
			for (Frame o : all) {
				if (f != o && f.box().intersects(o.box())) {
					System.err.println("error: " + model + ": " + f.name + " covers " + o.name);
				}
			}
			for (MebnEditor2Mockups.N n : f.nodes) {
				for (MebnEditor2Mockups.N o : f.nodes) {
					if (n != o && n.box().intersects(o.box())) {
						System.err.println("error: " + model + ": " + n.name() + " covers " + o.name());
					}
				}
			}
		}
	}

	/** The whole drawing at 100 %, as it is in the full view and in a saved picture. */
	static void draw(Graphics2D g, List<Frame> all, String selected) {
		MebnEditor2Mockups.widest = true;
		try {
			drawn(g, all, selected);
		} finally {
			MebnEditor2Mockups.widest = false;
		}
	}

	private static void drawn(Graphics2D g, List<Frame> all, String selected) {
		for (Frame f : all) {
			Graphics2D h = (Graphics2D) g.create();
			h.translate(f.x, f.y);
			RoundRectangle2D r = new RoundRectangle2D.Double(0, 0, f.w, f.h, 20, 20);
			if (f.name.equals(selected)) {
				h.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
				h.setStroke(new BasicStroke(9f));
				h.draw(r);
			}
			h.setColor(DesignKit.panel());
			h.fill(r);
			h.setColor(f.name.equals(selected) ? DesignKit.p.accent() : DesignKit.outline());
			h.setStroke(new BasicStroke(f.name.equals(selected) ? 2.4f : 1.4f));
			h.draw(r);
			h.setFont(DesignKit.font(Font.BOLD, 15f));
			h.setColor(DesignKit.p.text());
			h.drawString(f.name, INSIDE, 27);
			if (f.variables != null) {
				h.setFont(DesignKit.font(Font.PLAIN, 12f));
				h.setColor(DesignKit.p.mutedText());
				h.drawString(f.variables, INSIDE, 45);
			}
			for (int[] e : f.arcs) {
				Rectangle2D a = f.nodes.get(e[0]).box(), b = f.nodes.get(e[1]).box();
				double[] s = DesignKit.leave(a, b.getCenterX(), b.getCenterY()), d = DesignKit.leave(b, a.getCenterX(), a.getCenterY());
				DesignKit.arrow(h, s[0], s[1], d[0], d[1], DesignKit.p.arc(), new BasicStroke(1.7f));
			}
			f.nodes.forEach(n -> MebnEditor2Mockups.node(h, n, false));
			h.dispose();
		}
	}

	/** The small picture on an example's card: the frames, the nodes in their shapes and colours, the arcs, and no words. */
	static JComponent small(String model) {
		List<Frame> all = read(model, 1);
		Rectangle2D size = size(all);
		int nodes = all.stream().mapToInt(f -> f.nodes.size()).sum();
		return new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				g.setColor(DesignKit.p.canvas());
				g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
				double kx = (getWidth() - 16) / size.getWidth(), ky = (getHeight() - 16) / size.getHeight(), w = nodes > 60 ? 9 : nodes > 20 ? 12 : 18, h = w * .6;
				g.translate(8, 8);
				for (Frame f : all) {
					Shape r = new RoundRectangle2D.Double(f.x * kx, f.y * ky, f.w * kx, f.h * ky, 5, 5);
					g.setColor(DesignKit.panel());
					g.fill(r);
					g.setColor(DesignKit.p.nodeBorder());
					g.setStroke(new BasicStroke(1f));
					g.draw(r);
					g.setColor(DesignKit.p.arc());
					g.setStroke(new BasicStroke(.8f));
					for (int[] e : f.arcs) {
						g.draw(new Line2D.Double(at(f, e[0], kx, ky), at(f, e[1], kx, ky)));
					}
					for (int i = 0; i < f.nodes.size(); i++) {
						Point2D c = at(f, i, kx, ky);
						Shape s = DesignKit.shape(f.nodes.get(i).kind(), c.getX() - w / 2, c.getY() - h / 2, w, h);
						g.setColor(f.nodes.get(i).kind().fill());
						g.fill(s);
						g.setColor(f.nodes.get(i).kind().line());
						g.setStroke(new BasicStroke(.9f));
						g.draw(s);
					}
				}
				g.dispose();
			}
		};
	}

	/** The frame has no title here, so its nodes have the title's room too. */
	private static Point2D at(Frame f, int i, double kx, double ky) {
		return new Point2D.Double((f.x + f.nodes.get(i).x()) * kx, f.y * ky + 3 + (f.nodes.get(i).y() - TITLE) / (f.h - TITLE) * (f.h * ky - 6));
	}
}
