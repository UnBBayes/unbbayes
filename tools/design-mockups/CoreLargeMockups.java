import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.swing.*;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.*;

/**
 * Core 5.0's hard cases for docs/design/core-5.md (#1768): many states, a large network, a wide table, and the menus that
 * took over from today's tool bars. Never shipped. Painted by {@link CoreMockups}. Every number comes from UnBBayes: the
 * networks are loaded and compiled here, and the two observations are made in the engine.
 */
final class CoreLargeMockups {
	static final String FAULT = "Fault", OBS1 = "SINUSES", OBS2 = "FCB";

	/** A network as the pictures need it: places, arcs, and the beliefs before and after the observations. */
	static class Model {
		final ProbabilisticNetwork net;
		final Map<String, double[]> before = new HashMap<>(), now = new HashMap<>();

		Model(String file, String... seen) {
			try {
				net = (ProbabilisticNetwork) new NetIO().load(new File(CoreMockups.nets, file));
				new JunctionTreeAlgorithm(net).run();
				read(before);
				for (int i = 0; i < seen.length; i += 2) {
					TreeVariable v = (TreeVariable) net.getNode(seen[i]);
					v.addFinding(states(seen[i]).indexOf(seen[i + 1]));
				}
				if (seen.length > 0) {
					net.updateEvidences();
				}
				read(now);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}

		void read(Map<String, double[]> to) {
			for (Node n : net.getNodes()) {
				double[] v = new double[n.getStatesSize()];
				for (int i = 0; i < v.length; i++) {
					v[i] = ((TreeVariable) n).getMarginalAt(i);
				}
				to.put(n.getName(), v);
			}
		}

		List<String> states(String id) {
			List<String> s = new ArrayList<>();
			Node n = net.getNode(id);
			for (int i = 0; i < n.getStatesSize(); i++) {
				s.add(n.getStateAt(i));
			}
			return s;
		}

		/** The states, most likely first. */
		List<Integer> order(String id) {
			double[] v = now.get(id);
			List<Integer> o = new ArrayList<>();
			for (int i = 0; i < v.length; i++) {
				o.add(i);
			}
			o.sort(Comparator.comparingDouble(i -> -v[i]));
			return o;
		}
	}

	static Model plain, seen, alarm;

	static Model plain() {
		return plain == null ? plain = new Model("Pathfinder.net") : plain;
	}

	static Model seen() {
		return seen == null ? seen = new Model("Pathfinder.net", OBS1, "Completely_obliterated", OBS2, "Present") : seen;
	}

	static Model alarm() {
		return alarm == null ? alarm = new Model("alarm.net") : alarm;
	}

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent app(String file, JComponent content, String status, String zoom) {
		return CoreMockups.app(1, content, status, zoom, t("Start", "Início"), file);
	}

	static String size() {
		return t("135 nodes · 200 arcs", "135 nós · 200 arcos");
	}

	static String cut(Graphics2D g, String s, double w) {
		FontMetrics m = g.getFontMetrics();
		if (m.stringWidth(s) <= w) {
			return s;
		}
		while (s.length() > 1 && m.stringWidth(s + "…") > w) {
			s = s.substring(0, s.length() - 1);
		}
		return s + "…";
	}

	// ---- the whole network, far away ----

	/** The network at the size that fits. Nodes are marks; the ones that matter now carry their names. */
	static class Far extends CoreMockups.Net {
		final Model m;
		final String sel;
		final boolean beliefs;

		Far(Model m, String sel, boolean beliefs) {
			this.m = m;
			this.sel = sel;
			this.beliefs = beliefs;
		}

		@Override
		Rectangle2D box(CoreMockups.N n) {
			throw new UnsupportedOperationException();
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			double x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
			for (Node n : m.net.getNodes()) {
				x0 = Math.min(x0, n.getPosition().x);
				x1 = Math.max(x1, n.getPosition().x);
				y0 = Math.min(y0, n.getPosition().y);
				y1 = Math.max(y1, n.getPosition().y);
			}
			Map<String, double[]> z = new LinkedHashMap<>();
			for (Node n : m.net.getNodes()) {
				z.put(n.getName(), new double[] { 40 + (n.getPosition().x - x0) / (x1 - x0) * (getWidth() - 80), 34 + (n.getPosition().y - y0) / (y1 - y0) * (getHeight() - 110) });
			}
			Set<String> near = new LinkedHashSet<>();
			for (int pass = 0; pass < 2; pass++) {
				for (Edge e : m.net.getEdges()) {
					String a = e.getOriginNode().getName(), b = e.getDestinationNode().getName();
					boolean on = !beliefs && (a.equals(sel) || b.equals(sel));
					if (on != (pass == 1)) {
						continue;
					}
					if (on) {
						near.add(a);
						near.add(b);
					}
					double[] p = z.get(a), q = z.get(b);
					g.setColor(on ? DesignKit.p.accent() : DesignKit.alpha(DesignKit.p.arc(), 70));
					g.setStroke(new BasicStroke(on ? 1.4f : .6f));
					g.draw(new Line2D.Double(p[0], p[1], q[0], q[1]));
				}
			}
			for (var e : z.entrySet()) {
				String id = e.getKey();
				boolean obs = beliefs && (id.equals(OBS1) || id.equals(OBS2)), on = id.equals(sel);
				double w = on ? 22 : 14, h = on ? 14 : 9;
				Shape s = DesignKit.shape(CoreMockups.CH, e.getValue()[0] - w / 2, e.getValue()[1] - h / 2, w, h);
				if (on) {
					g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
					g.setStroke(new BasicStroke(7f));
					g.draw(s);
				}
				g.setColor(obs ? DesignKit.p.evidence() : beliefs ? DesignKit.panel() : CoreMockups.CH.fill());
				g.fill(s);
				g.setColor(on ? DesignKit.p.accent() : obs ? DesignKit.p.evidence() : beliefs ? DesignKit.outline() : CoreMockups.CH.line());
				g.setStroke(new BasicStroke(on ? 2.2f : 1.1f));
				g.draw(s);
			}
			List<Rectangle2D> used = new ArrayList<>();
			for (double[] q : z.values()) {
				used.add(new Rectangle2D.Double(q[0] - 8, q[1] - 5, 16, 10));
			}
			if (beliefs) {
				name(g, z.get(OBS1), OBS1 + " = Completely_obliterated", used, true);
				name(g, z.get(OBS2), OBS2 + " = Present", used, true);
				double[] q = z.get(sel);
				double h = 38 + 6 * 20, x = Math.max(12, Math.min(getWidth() - 252, q[0] - 120)), y = q[1] + 20;
				card(g, m, sel, new Rectangle2D.Double(x, y, 240, h), 5, true);
			} else {
				name(g, z.get(sel), sel, used, false);
				for (String n : near) {
					if (!n.equals(sel)) {
						name(g, z.get(n), n, used, false);
					}
				}
			}
		}

		/** A name next to its mark, in the first free place around it. */
		void name(Graphics2D g, double[] at, String s, List<Rectangle2D> used, boolean obs) {
			g.setFont(DesignKit.font(s.equals(sel) || obs ? Font.BOLD : Font.PLAIN, 11.5f));
			double w = g.getFontMetrics().stringWidth(s) + 10, h = 17;
			double[][] spots = { { -w / 2, 10 }, { -w / 2, -h - 10 }, { 13, -h / 2 }, { -w - 13, -h / 2 }, { 10, 8 }, { -w - 10, 8 }, { 10, -h - 8 }, { -w - 10, -h - 8 }, { -w / 2, 26 }, { -w / 2, -h - 26 } };
			Rectangle2D best = null;
			int least = Integer.MAX_VALUE;
			for (double[] d : spots) {
				Rectangle2D r = new Rectangle2D.Double(Math.max(6, Math.min(getWidth() - w - 6, at[0] + d[0])), at[1] + d[1], w, h);
				int hits = 0;
				for (Rectangle2D u : used) {
					hits += u.intersects(r) ? u.getHeight() > 12 ? 5 : 1 : 0;
				}
				if (hits < least) {
					least = hits;
					best = r;
				}
			}
			used.add(best);
			g.setColor(DesignKit.panel());
			g.fill(new RoundRectangle2D.Double(best.getX(), best.getY(), w, h, 8, 8));
			g.setColor(obs ? DesignKit.p.evidence() : s.equals(sel) ? DesignKit.p.accent() : DesignKit.p.nodeBorder());
			g.setStroke(new BasicStroke(1f));
			g.draw(new RoundRectangle2D.Double(best.getX(), best.getY(), w, h, 8, 8));
			g.setColor(DesignKit.p.text());
			g.drawString(s, (float) best.getX() + 5, (float) best.getY() + 12.5f);
		}
	}

	static JComponent nodeList(Model m, String sel, int rows) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Nodes", "Nós")), DesignKit.push(), DesignKit.caption("135")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		int k = 0;
		for (Node n : m.net.getNodes()) {
			if (n.getName().equals(sel)) {
				break;
			}
			k++;
		}
		int from = Math.max(0, Math.min(k - 6, m.net.getNodeCount() - rows));
		for (int i = from; i < from + rows; i++) {
			String id = m.net.getNodeAt(i).getName();
			c.add(DesignKit.item(0, DesignKit.glyph(CoreMockups.CH), id, null, id.equals(sel)));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	static List<String> children(Model m, String id) {
		List<String> c = new ArrayList<>();
		for (Edge e : m.net.getEdges()) {
			if (e.getOriginNode().getName().equals(id)) {
				c.add(e.getDestinationNode().getName());
			}
		}
		return c;
	}

	static JComponent model() {
		Model m = plain();
		String sel = "FOLLICLE";
		List<String> kids = children(m, sel);
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(sel, ""), DesignKit.gap(18), CoreMockups.head(t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(4),
				DesignKit.wrapped("Absent__0__, N_25_, N5_75_, " + t("and 3 more", "e mais 3"), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(18), CoreMockups.head(t("Depends on", "Depende de"), null), DesignKit.gap(4),
				DesignKit.item(-8, DesignKit.glyph(CoreMockups.CH), FAULT, null, false), DesignKit.gap(14), DesignKit.row(0, DesignKit.strong(t("Leads to", "Leva a")), DesignKit.push(), DesignKit.caption("" + kids.size())), DesignKit.gap(4)));
		for (String k : kids.subList(0, 5)) {
			c.add(DesignKit.item(-8, DesignKit.glyph(CoreMockups.CH), k, null, false));
		}
		c.addAll(List.of(DesignKit.gap(4), DesignKit.row(0, DesignKit.link(t("Show all ", "Mostrar todos os ") + kids.size()), DesignKit.push()), DesignKit.gap(18), DesignKit.row(0, DesignKit.button(t("Show only its neighbours", "Mostrar só os vizinhos")), DesignKit.push()), DesignKit.gap(18),
				CoreMockups.head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4), DesignKit.caption(t("6 states × 77 cases", "6 estados × 77 casos")), DesignKit.gap(8), DesignKit.row(0, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push())));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		x.add(new Far(m, sel, false));
		return app("Pathfinder.net", CoreMockups.document(0, null, nodeList(m, sel, 21), x, CoreMockups.inspector(t("Chance node", "Nó de probabilidade"), c.toArray(new JComponent[0]))), size(), "17%");
	}

	// ---- beliefs ----

	/** A belief card that never grows past {@code rows} states: the most likely ones, then what is left. */
	static void card(Graphics2D g, Model m, String id, Rectangle2D r, int rows, boolean on) {
		boolean obs = id.equals(OBS1) || id.equals(OBS2);
		double x = r.getX(), y = r.getY(), w = r.getWidth(), bw = 60;
		RoundRectangle2D s = new RoundRectangle2D.Double(x, y, w, r.getHeight(), 16, 16);
		if (on) {
			g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
			g.setStroke(new BasicStroke(7f));
			g.draw(s);
		}
		g.setColor(DesignKit.panel());
		g.fill(s);
		if (obs) {
			Shape old = g.getClip();
			g.clip(s);
			g.setColor(DesignKit.alpha(DesignKit.p.evidence(), 28));
			g.fill(new Rectangle2D.Double(x, y + 33, w, 20));
			g.setClip(old);
		}
		g.setColor(on ? DesignKit.p.accent() : obs ? DesignKit.p.evidence() : DesignKit.outline());
		g.setStroke(new BasicStroke(on || obs ? 2.2f : 1.2f));
		g.draw(s);
		g.setColor(DesignKit.p.text());
		g.setFont(DesignKit.font(Font.BOLD, 12.5f));
		g.drawString(id, (float) x + 12, (float) y + 20);
		if (obs) {
			CoreMockups.check(g, x + w - 16, y + 16);
		}
		g.setColor(DesignKit.p.divider());
		g.fill(new Rectangle2D.Double(x + 1, y + 31, w - 2, 1));
		double[] v = m.now.get(id);
		List<Integer> o = m.order(id);
		double rest = 1;
		for (int i = 0; i < Math.min(rows, v.length); i++) {
			int k = o.get(i);
			rest -= v[k];
			double by = y + 33 + i * 20;
			g.setFont(DesignKit.font(obs && i == 0 ? Font.BOLD : Font.PLAIN, 12f));
			g.setColor(obs && i > 0 ? DesignKit.p.mutedText() : DesignKit.p.text());
			String q = DesignKit.percent(v[k]);
			double qx = x + w - bw - 22 - g.getFontMetrics().stringWidth(q);
			g.drawString(cut(g, m.states(id).get(k), qx - x - 20), (float) x + 12, (float) by + 14);
			g.drawString(q, (float) qx, (float) by + 14);
			g.setColor(DesignKit.p.divider());
			g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, bw, 6, 6, 6));
			if (v[k] > .0005) {
				g.setColor(obs ? DesignKit.p.evidence() : DesignKit.bar(i == 0));
				g.fill(new RoundRectangle2D.Double(x + w - bw - 12, by + 7, Math.max(3, bw * v[k]), 6, 6, 6));
			}
		}
		if (v.length > rows) {
			double by = y + 33 + rows * 20;
			g.setFont(DesignKit.font(Font.PLAIN, 12f));
			g.setColor(DesignKit.p.accent());
			g.drawString((v.length - rows) + t(" more", " outros"), (float) x + 12, (float) by + 14);
			String q = DesignKit.percent(Math.max(0, rest));
			g.setColor(DesignKit.p.mutedText());
			g.drawString(q, (float) (x + w - bw - 22 - g.getFontMetrics().stringWidth(q)), (float) by + 14);
		}
	}

	static String best(Model m, String id) {
		int k = m.order(id).get(0);
		String s = m.states(id).get(k);
		return "  " + (s.length() > 11 ? s.substring(0, 10) + "…" : s) + "  " + DesignKit.percent(m.now.get(id)[k]);
	}

	static JComponent beliefList(Model m, String sel, int rows, List<String> only) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("2")), DesignKit.gap(6), DesignKit.item(0, CoreMockups.seenIcon(), OBS1, "Completely_…   ×", false),
				DesignKit.item(0, CoreMockups.seenIcon(), OBS2, "Present   ×", false), DesignKit.gap(18), DesignKit.row(0, DesignKit.section(t("Nodes", "Nós")), DesignKit.push(), DesignKit.caption(only == null ? "133" : t("3 of 133", "3 de 133"))), DesignKit.gap(8),
				DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		int k = 0;
		for (Node n : m.net.getNodes()) {
			String id = n.getName();
			if (id.equals(OBS1) || id.equals(OBS2) || only != null && !only.contains(id) || k++ >= rows) {
				continue;
			}
			c.add(DesignKit.item(0, DesignKit.glyph(CoreMockups.CH), id, best(m, id), id.equals(sel)));
		}
		if (only != null) {
			c.addAll(List.of(DesignKit.gap(10), DesignKit.row(0, DesignKit.link(t("Show all 135 nodes", "Mostrar todos os 135 nós")), DesignKit.push())));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	/** All states of a node with many of them: a filter, the most likely first, and a mark where each was before. */
	static JComponent statesInspector(Model m, String id, int rows) {
		double[] b = m.before.get(id), v = m.now.get(id);
		List<Integer> o = m.order(id);
		JComponent list = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				double w = getWidth() - 14, max = v[o.get(0)];
				for (int i = 0; i < rows; i++) {
					int k = o.get(i);
					double y = i * 34;
					g.setFont(DesignKit.font(i == 0 ? Font.BOLD : Font.PLAIN, 12.5f));
					g.setColor(DesignKit.p.text());
					String q = DesignKit.percent(v[k]);
					double qw = g.getFontMetrics().stringWidth(q);
					g.drawString(cut(g, m.states(id).get(k), w - qw - 10), 0f, (float) y + 12);
					g.drawString(q, (float) (w - qw), (float) y + 12);
					g.setColor(DesignKit.p.divider());
					g.fill(new RoundRectangle2D.Double(0, y + 18, w, 6, 6, 6));
					g.setColor(DesignKit.bar(i == 0));
					g.fill(new RoundRectangle2D.Double(0, y + 18, Math.max(3, w * v[k]), 6, 6, 6));
					g.setColor(DesignKit.p.text());
					g.fill(new Rectangle2D.Double(w * b[k] - 1, y + 15, 2, 12));
				}
				g.setColor(DesignKit.alpha(DesignKit.p.mutedText(), 110));
				g.fill(new RoundRectangle2D.Double(getWidth() - 6, 0, 6, 60, 6, 6));
			}
		};
		list.setPreferredSize(new Dimension(240, rows * 34));
		list.setMaximumSize(new Dimension(1000, rows * 34));
		list.setAlignmentX(0);
		int k = o.get(0);
		return CoreMockups.inspector(id, DesignKit.wrapped(t("The 2 observations raised <b>" + m.states(id).get(k) + "</b> from " + DesignKit.percent(b[k]) + " to " + DesignKit.percent(v[k]) + ".",
				"As 2 observações aumentaram <b>" + m.states(id).get(k) + "</b> de " + DesignKit.percent(b[k]) + " para " + DesignKit.percent(v[k]) + "."), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(14),
				DesignKit.row(0, DesignKit.strong(v.length + t(" states", " estados")), DesignKit.push(), DesignKit.caption(t("Most likely first", "Mais prováveis antes"))), DesignKit.gap(8), DesignKit.search(t("Filter states", "Filtrar estados")), DesignKit.gap(12), list, DesignKit.gap(4),
				DesignKit.wrapped(t("| before any evidence.<br>Click a state to observe it.", "| antes das evidências.<br>Clique em um estado para observá-lo."), 186, 11.5f, DesignKit.p.mutedText()));
	}

	static JComponent farBeliefs() {
		Model m = seen();
		return app("Pathfinder.net", CoreMockups.document(1, null, beliefList(m, FAULT, 17, null), new Far(m, FAULT, true), statesInspector(m, FAULT, 12)), t("Junction tree · updated in 0.01 s", "Árvore de junção · atualizado em 0,01 s"), "17%");
	}

	static JComponent nearBeliefs() {
		Model m = seen();
		List<String> only = List.of(FAULT, "FOLLICLE", "INTFOL");
		Map<String, double[]> at = new LinkedHashMap<>();
		at.put(FAULT, new double[] { .5, 60, 250 });
		at.put("FOLLICLE", new double[] { .26, 290, 210 });
		at.put("INTFOL", new double[] { .74, 290, 210 });
		at.put(OBS1, new double[] { .5, 460, 250 });
		CoreMockups.Net c = new CoreMockups.Net() {
			@Override
			Rectangle2D box(CoreMockups.N n) {
				throw new UnsupportedOperationException();
			}

			Rectangle2D at(String id) {
				double[] q = at.get(id);
				int n = Math.min(5, m.now.get(id).length) + (m.now.get(id).length > 5 ? 1 : 0);
				if (id.equals(OBS1)) {
					n = 2;
				}
				return new Rectangle2D.Double(getWidth() * q[0] - q[2] / 2, q[1], q[2], 38 + n * 20);
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				for (Edge e : m.net.getEdges()) {
					String a = e.getOriginNode().getName(), b = e.getDestinationNode().getName();
					if (at.containsKey(a) && at.containsKey(b)) {
						Rectangle2D f = at(a), h = at(b);
						double[] s = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), z = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
						DesignKit.arrow(g, s[0], s[1], z[0], z[1], a.equals(FAULT) || b.equals(FAULT) ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(1.4f));
					}
				}
				for (String id : at.keySet()) {
					card(g, m, id, at(id), id.equals(OBS1) ? 1 : 5, id.equals(FAULT));
				}
			}
		};
		JPanel note = DesignKit.filled(new BorderLayout(), DesignKit.p.selectionFill());
		note.add(DesignKit.row(12, DesignKit.body(t("Showing SINUSES and the 3 nodes it depends on. 131 nodes are hidden.", "Mostrando SINUSES e os 3 nós de que ele depende. 131 nós estão ocultos.")), DesignKit.push(), DesignKit.button(t("Show all", "Mostrar todos"))));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.pad(note, 4, 14, 4, 10), BorderLayout.NORTH);
		x.add(c);
		return app("Pathfinder.net", CoreMockups.document(1, null, beliefList(m, FAULT, 17, only), x, statesInspector(m, FAULT, 12)), t("Junction tree · updated in 0.01 s", "Árvore de junção · atualizado em 0,01 s"), "100%");
	}

	// ---- a wide table ----

	static final String WIDE = "Catechol";
	static final String[] PARENTS = { "InsuffAnesth", "SaO2", "TPR", "ArtCO2" };

	/** The probability of the node's state in one case, read from the network. */
	static double cell(int state, int[] parents) {
		ProbabilisticNode n = (ProbabilisticNode) alarm().net.getNode(WIDE);
		PotentialTable p = n.getProbabilityFunction();
		int[] at = new int[p.variableCount()];
		at[0] = state;
		for (int i = 1; i < at.length; i++) {
			at[i] = parents[List.of(PARENTS).indexOf(p.getVariableAt(i).getName())];
		}
		return p.getValue(p.getLinearCoord(at));
	}

	/** Case {@code c} of 54 as one state for each parent; the last parent changes fastest. */
	static int[] parents(int c) {
		int[] q = new int[4];
		for (int i = 3; i >= 0; i--) {
			int n = alarm().net.getNode(PARENTS[i]).getStatesSize();
			q[i] = c % n;
			c /= n;
		}
		return q;
	}

	static String two(double v) {
		return String.format(DesignKit.pt ? new Locale("pt", "BR") : Locale.US, "%.2f", v);
	}

	static JComponent docked() {
		JComponent grid = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				double x0 = 14, nw = 112, cw = 62, rh = 26, right = getWidth() - 14;
				g.setColor(DesignKit.p.tableHeader());
				g.fill(new Rectangle2D.Double(x0, 0, right - x0, 4 * rh));
				g.fill(new Rectangle2D.Double(x0, 0, nw, 6 * rh));
				Shape old = g.getClip();
				g.clip(new Rectangle2D.Double(x0 + nw, 0, right - x0 - nw, 7 * rh));
				int[] span = { 27, 9, 3, 1 };
				for (int r = 0; r < 4; r++) {
					for (int c = 0; c < 12; c += span[r]) {
						double a = x0 + nw + c * cw, b = r == 3 ? a + cw : Math.min(right, a + span[r] * cw);
						if (a > right) {
							break;
						}
						CoreMockups.centre(g, alarm().states(PARENTS[r]).get(parents(c)[r]), DesignKit.font(Font.PLAIN, 12.5f), DesignKit.p.text(), (a + b) / 2, r * rh + 17.5);
						g.setColor(DesignKit.p.nodeBorder());
						g.fill(new Rectangle2D.Double(a, r * rh, 1, r == 3 ? 3 * rh : rh));
					}
				}
				for (int c = 0; c < 12; c++) {
					double mid = x0 + nw + c * cw + cw / 2;
					for (int s = 0; s < 2; s++) {
						CoreMockups.centre(g, two(cell(s, parents(c))), DesignKit.font(Font.PLAIN, 13f), DesignKit.p.text(), mid, (4 + s) * rh + 17.5);
					}
				}
				g.setClip(old);
				for (int r = 0; r < 6; r++) {
					g.setFont(DesignKit.font(Font.BOLD, 12.5f));
					g.setColor(DesignKit.p.text());
					g.drawString(r < 4 ? PARENTS[r] : alarm().states(WIDE).get(r - 4), (float) x0 + 10, (float) (r * rh + 17.5));
				}
				g.setColor(DesignKit.p.nodeBorder());
				for (int r = 0; r <= 6; r++) {
					g.fill(new Rectangle2D.Double(x0, r * rh, right - x0, 1));
				}
				g.setColor(DesignKit.outline());
				g.fill(new Rectangle2D.Double(x0 + nw, 0, 1.5, 6 * rh));
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2f));
				g.draw(new Rectangle2D.Double(x0 + nw + cw, 4 * rh, cw, rh));
				double track = right - x0 - nw;
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(x0 + nw, 6 * rh + 7, track, 7, 7, 7));
				g.setColor(DesignKit.p.mutedText());
				g.fill(new RoundRectangle2D.Double(x0 + nw, 6 * rh + 7, track * (track / cw) / 54, 7, 7, 7));
			}
		};
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.pad(DesignKit.row(12, DesignKit.section(t("Table of ", "Tabela de ") + WIDE), DesignKit.text(t("54 cases, all add up to 1", "54 casos, todos somam 1"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(), DesignKit.menu(t("Fill", "Preencher")),
				DesignKit.button(t("Open large", "Abrir grande")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 9, 14, 9, 14), BorderLayout.NORTH);
		x.add(DesignKit.pref(grid, 100, 178));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("The names stay in place while you scroll. Open large shows one case per line.", "Os nomes ficam no lugar ao rolar. Abrir grande mostra um caso por linha."))), 4, 14, 10, 14), BorderLayout.SOUTH);
		DesignKit.edge(x, 1, 0, 0, 0);
		CoreMockups.Net net = new CoreMockups.Net() {
			@Override
			Rectangle2D box(CoreMockups.N n) {
				throw new UnsupportedOperationException();
			}

			Rectangle2D at(Node n) {
				Point2D c = alarm().net.getNode(WIDE).getPosition();
				double w = Math.max(60, DesignKit.width(DesignKit.font(Font.BOLD, 12.5f), n.getName()) + 18);
				return new Rectangle2D.Double(getWidth() / 2d + (n.getPosition().getX() - c.getX()) * .92 - w / 2, 126 + (n.getPosition().getY() - c.getY()) * .82, w, 30);
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				for (Edge e : alarm().net.getEdges()) {
					Rectangle2D f = at(e.getOriginNode()), h = at(e.getDestinationNode());
					double[] s = DesignKit.leave(f, h.getCenterX(), h.getCenterY()), z = DesignKit.leave(h, f.getCenterX(), f.getCenterY());
					boolean on = e.getOriginNode().getName().equals(WIDE) || e.getDestinationNode().getName().equals(WIDE);
					DesignKit.arrow(g, s[0], s[1], z[0], z[1], on ? DesignKit.p.accent() : DesignKit.p.arc(), new BasicStroke(on ? 1.8f : 1.3f));
				}
				for (Node n : alarm().net.getNodes()) {
					Rectangle2D r = at(n);
					Shape s = DesignKit.shape(CoreMockups.CH, r.getX(), r.getY(), r.getWidth(), r.getHeight());
					boolean on = n.getName().equals(WIDE);
					g.setColor(CoreMockups.CH.fill());
					g.fill(s);
					g.setColor(on ? DesignKit.p.accent() : CoreMockups.CH.line());
					g.setStroke(new BasicStroke(on ? 2.6f : 1.3f));
					g.draw(s);
					CoreMockups.centre(g, n.getName(), DesignKit.font(Font.BOLD, 12.5f), DesignKit.p.text(), r.getCenterX(), r.getCenterY() + 4.5);
				}
			}
		};
		JPanel mid = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		mid.add(CoreMockups.modelTools(), BorderLayout.NORTH);
		mid.add(net);
		mid.add(x, BorderLayout.SOUTH);
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field(WIDE, ""), DesignKit.gap(18), CoreMockups.head(t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(6), DesignKit.row(6, DesignKit.chip("Normal"), DesignKit.chip("High"), DesignKit.push()),
				DesignKit.gap(18), CoreMockups.head(t("Depends on", "Depende de"), null), DesignKit.gap(4)));
		for (String p : PARENTS) {
			c.add(DesignKit.item(-8, DesignKit.glyph(CoreMockups.CH), p, null, false));
		}
		c.addAll(List.of(DesignKit.gap(16), CoreMockups.head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4), DesignKit.caption(t("2 states × 54 cases, all add up to 1", "2 estados × 54 casos, todos somam 1"))));
		return app("alarm.net", CoreMockups.document(0, null, alarmNodes(), mid, CoreMockups.inspector(t("Chance node", "Nó de probabilidade"), c.toArray(new JComponent[0]))), t("37 nodes · 46 arcs", "37 nós · 46 arcos"), "90%");
	}

	static JComponent alarmNodes() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Nodes", "Nós")), DesignKit.push(), DesignKit.caption("37")), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		List<String> all = new ArrayList<>();
		for (Node n : alarm().net.getNodes()) {
			all.add(n.getName());
		}
		int from = Math.max(0, Math.min(all.indexOf(WIDE) - 8, all.size() - 21));
		for (String s : all.subList(from, from + 21)) {
			c.add(DesignKit.item(0, DesignKit.glyph(CoreMockups.CH), s, null, s.equals(WIDE)));
		}
		return CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0])));
	}

	/** The same table in the whole window: a line for each case, and a filter above each parent. */
	static JComponent large() {
		JComponent grid = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				double rh = 27, w = getWidth() - 14, num = 54, pw = 176, vw = (w - num - 4 * pw) / 3;
				int rows = (int) Math.ceil(getHeight() / rh);
				g.setColor(DesignKit.p.tableHeader());
				g.fill(new Rectangle2D.Double(0, 0, num + 4 * pw, getHeight()));
				int[] last = null;
				for (int r = 0; r < rows; r++) {
					int[] q = parents(r);
					double y = r * rh;
					g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
					g.setColor(DesignKit.p.mutedText());
					String k = "" + (r + 1);
					g.drawString(k, (float) (num - 14 - g.getFontMetrics().stringWidth(k)), (float) y + 18);
					for (int c = 0; c < 4; c++) {
						boolean same = last != null;
						for (int d = 0; d <= c && same; d++) {
							same = last[d] == q[d];
						}
						g.setFont(DesignKit.font(Font.PLAIN, 13f));
						g.setColor(same ? DesignKit.p.mutedText() : DesignKit.p.text());
						g.drawString(alarm().states(PARENTS[c]).get(q[c]), (float) (num + c * pw + 12), (float) y + 18);
					}
					for (int s = 0; s < 3; s++) {
						String v = s < 2 ? two(cell(s, q)) : "1";
						g.setFont(DesignKit.font(Font.PLAIN, s == 2 ? 12f : 13f));
						g.setColor(s == 2 ? DesignKit.p.mutedText() : DesignKit.p.text());
						g.drawString(v, (float) (num + 4 * pw + (s + 1) * vw - 20 - g.getFontMetrics().stringWidth(v)), (float) y + 18);
					}
					g.setColor(r > 0 && r % 9 == 0 ? DesignKit.outline() : DesignKit.p.nodeBorder());
					g.fill(new Rectangle2D.Double(0, y, w, 1));
					last = q;
				}
				g.setColor(DesignKit.outline());
				g.fill(new Rectangle2D.Double(num + 4 * pw, 0, 1.5, getHeight()));
				g.setColor(DesignKit.p.nodeBorder());
				g.fill(new Rectangle2D.Double(num + 4 * pw + vw, 0, 1, getHeight()));
				g.fill(new Rectangle2D.Double(num + 4 * pw + 2 * vw, 0, 1, getHeight()));
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2f));
				g.draw(new Rectangle2D.Double(num + 4 * pw, 15 * rh, vw, rh));
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(getWidth() - 8, 4, 7, getHeight() - 8, 7, 7));
				g.setColor(DesignKit.p.mutedText());
				g.fill(new RoundRectangle2D.Double(getWidth() - 8, 4, 7, (getHeight() - 8) * (getHeight() / rh) / 54, 7, 7));
			}
		};
		JPanel names = new JPanel(null) {
			@Override
			public void doLayout() {
				double w = getWidth() - 14, num = 54, pw = 176, vw = (w - num - 4 * pw) / 3;
				for (int i = 0; i < getComponentCount(); i++) {
					Component c = getComponent(i);
					if (i < 8) {
						int k = i / 2;
						c.setBounds((int) (num + k * pw + 12), i % 2 == 0 ? 6 : 26, (int) pw - 24, i % 2 == 0 ? 18 : 26);
					} else {
						int k = i - 8;
						c.setBounds((int) (num + 4 * pw + k * vw), 30, (int) vw - 20, 18);
					}
				}
			}
		};
		names.setBackground(DesignKit.p.tableHeader());
		for (String p : PARENTS) {
			names.add(DesignKit.strong(p));
			names.add(DesignKit.combo(t("All", "Todos")));
		}
		for (String s : new String[] { "Normal", "High", t("Total", "Total") }) {
			JLabel l = s.equals("Total") ? DesignKit.text(s, Font.PLAIN, 12.5f, DesignKit.p.mutedText()) : DesignKit.strong(s);
			l.setHorizontalAlignment(SwingConstants.RIGHT);
			names.add(l);
		}
		JPanel head = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		head.add(DesignKit.pad(DesignKit.row(12, DesignKit.button(t("‹ Back to the network", "‹ Voltar à rede")), DesignKit.section(t("Table of ", "Tabela de ") + WIDE), DesignKit.text(t("54 cases, all add up to 1", "54 casos, todos somam 1"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(),
				DesignKit.segments(0, t("Cases as lines", "Casos em linhas"), t("Cases as columns", "Casos em colunas")), DesignKit.menu(t("Fill", "Preencher"))), 8, 12, 8, 12));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.edge(head, 0, 0, 1, 0), BorderLayout.NORTH);
		JPanel in = DesignKit.panel(new BorderLayout());
		in.add(DesignKit.pref(names, 100, 58), BorderLayout.NORTH);
		in.add(grid);
		x.add(DesignKit.pad(in, 14, 16, 0, 16));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("Select several lines and use Fill to change them together. Copy and paste work with a spreadsheet.", "Selecione várias linhas e use Preencher para mudá-las juntas. Copiar e colar funcionam com uma planilha."))), 8, 16, 10, 16), BorderLayout.SOUTH);
		return app("alarm.net", x, t("37 nodes · 46 arcs", "37 nós · 46 arcos"), null);
	}

	// ---- where the tool bars went ----

	/** An open menu. Each entry is a name, then what stands on the right; "-" is a line and a leading ✓ a mark. */
	static JComponent popup(int w, String... e) {
		List<JComponent> c = new ArrayList<>();
		for (int i = 0; i < e.length; i += 2) {
			if (e[i].equals("-")) {
				JPanel l = DesignKit.filled(new BorderLayout(), DesignKit.p.divider());
				l.setPreferredSize(new Dimension(10, 1));
				l.setMaximumSize(new Dimension(1000, 1));
				l.setAlignmentX(0);
				c.addAll(List.of(DesignKit.gap(5), l, DesignKit.gap(5)));
				continue;
			}
			boolean on = e[i].startsWith("✓"), title = e[i].startsWith("#");
			String s = on || title ? e[i].substring(1) : e[i];
			JLabel mark = DesignKit.text(on ? "✓" : "", Font.BOLD, 12f, DesignKit.p.accent());
			c.add(DesignKit.pad(DesignKit.row(0, DesignKit.fixed(mark, 18), title ? DesignKit.caption(s) : DesignKit.body(s), DesignKit.push(), DesignKit.caption(e[i + 1])), 4, 8, 4, 12));
		}
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.column(c.toArray(new JComponent[0])));
		DesignKit.pad(x, 6, 0, 6, 0);
		x.setSize(w, x.getPreferredSize().height);
		return x;
	}

	/** A node of the list, opened: its states with their bars, as today's evidence tree shows them. */
	static JComponent stateLine(String s, double v, boolean most) {
		JComponent bar = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(0, getHeight() / 2d - 3, getWidth(), 6, 6, 6));
				g.setColor(DesignKit.bar(most));
				g.fill(new RoundRectangle2D.Double(0, getHeight() / 2d - 3, getWidth() * v, 6, 6, 6));
			}
		};
		return DesignKit.pad(DesignKit.row(0, DesignKit.body(s), DesignKit.push(), DesignKit.body(DesignKit.percent(v)), DesignKit.fixed(DesignKit.panel(new BorderLayout()), 8), DesignKit.fixed(DesignKit.pref(bar, 56, 14), 56)), 3, 36, 3, 8);
	}

	static JComponent menus() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("3")), DesignKit.gap(6)));
		for (String s : List.of("A", "X", "D")) {
			c.add(DesignKit.item(0, CoreMockups.seenIcon(), CoreMockups.node(s).label(), CoreMockups.yes() + "   ×", false));
		}
		c.addAll(List.of(DesignKit.gap(18), DesignKit.row(0, DesignKit.section(t("Nodes", "Nós")), DesignKit.push(), DesignKit.menu(t("List", "Lista"))), DesignKit.gap(8), DesignKit.search(t("Filter nodes", "Filtrar nós")), DesignKit.gap(8)));
		for (String s : List.of("S", "T", "L", "B", "E")) {
			CoreMockups.N n = CoreMockups.node(s);
			c.add(DesignKit.item(0, DesignKit.glyph(CoreMockups.CH), n.label(), null, false));
			c.add(stateLine(CoreMockups.yes(), n.now(), n.now() >= .5));
			c.add(stateLine(CoreMockups.no(), DesignKit.rest(n.now()), n.now() < .5));
		}
		JComponent back = CoreMockups.app(1, CoreMockups.document(1, null, CoreMockups.top(DesignKit.column(c.toArray(new JComponent[0]))), new CoreMockups.Beliefs(""), CoreMockups.evidenceInspector()), t("Junction tree · updated in 0.02 s", "Árvore de junção · atualizado em 0,02 s"), "100%");
		JComponent list = popup(236, t("#Order", "#Ordem"), "", t("✓As on the canvas", "✓Como na rede"), "", t("Alphabetical", "Alfabética"), "", t("As in the file", "Como no arquivo"), "", "-", "", t("✓Observed nodes on top", "✓Observados no topo"), "", "-", "", t("Open all", "Abrir todos"), "", t("Close all", "Fechar todos"), "");
		JComponent more = popup(270, t("✓Update while I work", "✓Atualizar enquanto trabalho"), "", t("Update now", "Atualizar agora"), "⌘↩", "-", "", t("Show only some nodes…", "Mostrar só alguns nós…"), "⌘L", t("How it was calculated…", "Como foi calculado…"), "", t("Open a copy", "Abrir uma cópia"), "", "-", "", t("Print…", "Imprimir…"), "⌘P", t("Save as picture…", "Salvar como imagem…"), "", "-", "", t("Options…", "Opções…"), "");
		return over(back, list, 172, 270, more, W - 384, 132);
	}

	/** Beliefs with some nodes as shapes: these look as in Model, and an observed one says what was observed. */
	static class Mixed extends CoreMockups.Beliefs {
		final Set<String> shapes;

		Mixed(String sel, Set<String> shapes) {
			super(sel);
			this.shapes = shapes;
		}

		@Override
		Rectangle2D box(CoreMockups.N n) {
			Rectangle2D r = super.box(n);
			if (!shapes.contains(n.id())) {
				return r;
			}
			double w = Math.max(116, DesignKit.width(DesignKit.font(Font.BOLD, 13f), n.label()) + (n.seen() ? 72 : 32));
			return new Rectangle2D.Double(r.getCenterX() - w / 2, r.getCenterY() - 22, w, 44);
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			DesignKit.grid(g, getWidth(), getHeight());
			arcs(g, sel);
			for (CoreMockups.N n : CoreMockups.ASIA) {
				Rectangle2D r = box(n);
				if (!shapes.contains(n.id())) {
					card(g, n, r, n.id().equals(sel));
					continue;
				}
				Shape x = DesignKit.shape(CoreMockups.CH, r.getX(), r.getY(), r.getWidth(), r.getHeight());
				g.setColor(CoreMockups.CH.fill());
				g.fill(x);
				g.setColor(n.seen() ? DesignKit.p.evidence() : CoreMockups.CH.line());
				g.setStroke(new BasicStroke(n.seen() ? 2.2f : 1.4f));
				g.draw(x);
				CoreMockups.centre(g, n.label(), DesignKit.font(Font.BOLD, 13f), DesignKit.p.text(), r.getCenterX(), r.getY() + 19);
				CoreMockups.centre(g, n.seen() ? CoreMockups.yes() : CoreMockups.yes() + " · " + CoreMockups.no(), DesignKit.font(n.seen() ? Font.BOLD : Font.PLAIN, 11.5f), n.seen() ? DesignKit.p.text() : DesignKit.p.mutedText(), r.getCenterX(), r.getY() + 34);
				if (n.seen()) {
					CoreMockups.check(g, r.getMaxX() - 14, r.getY() + 14);
				}
			}
		}
	}

	/** The right-click menu of a node in Beliefs. Three nodes are already shown as shapes. */
	static JComponent nodeMenu() {
		JComponent back = CoreMockups.app(1, CoreMockups.document(1, null, CoreMockups.beliefSide("L"), new Mixed("L", Set.of("A", "S", "T")), CoreMockups.evidenceInspector()), t("Junction tree · updated in 0.02 s", "Árvore de junção · atualizado em 0,02 s"), "100%");
		JComponent menu = popup(236, t("Not this state", "Não é este estado"), "", t("Uncertain evidence…", "Evidência incerta…"), "", "-", "", t("Show as a shape", "Mostrar como forma"), "", t("Align", "Alinhar"), "›", t("Distribute", "Distribuir"), "›", t("Colour…", "Cor…"), "", "-", "", t("Edit in Model", "Editar no Modelo"), "");
		return over(back, menu, 610, 372, new JPanel(null), 0, 0);
	}

	static final int W = CoreMockups.W;

	static JComponent fileMenu() {
		JComponent back = CoreMockups.app(1, CoreMockups.document(0, null, CoreMockups.nodesSide("D"), CoreMockups.modelCanvas("D", null), CoreMockups.nodeInspector()), t("8 nodes · 8 arcs", "8 nós · 8 arcos"), "100%");
		JComponent file = popup(250, t("New network", "Nova rede"), "⌘N", t("New from a plug-in", "Nova de um plug-in"), "›", t("Open…", "Abrir…"), "⌘O", t("Open example…", "Abrir exemplo…"), "", t("Open from gallery…", "Abrir da galeria…"), "", t("Get all gallery models…", "Baixar todos os modelos da galeria…"), "", t("Open recent", "Abrir recente"), "›", "-", "", t("Save", "Salvar"), "⌘S", t("Save as…", "Salvar como…"), "⇧⌘S",
				"-", "", t("Print…", "Imprimir…"), "⌘P", t("Save as picture…", "Salvar como imagem…"), "", "-", "", t("Exit", "Sair"), "");
		JComponent more = popup(270, t("Test its accuracy…", "Testar a acurácia…"), "", t("Groups of nodes…", "Grupos de nós…"), "", t("Show only some nodes…", "Mostrar só alguns nós…"), "⌘L", t("Canvas size…", "Tamanho da área…"), "", t("Open a copy", "Abrir uma cópia"), "", "-", "", t("Print…", "Imprimir…"), "⌘P", t("Save as picture…", "Salvar como imagem…"), "", "-", "", t("Options…", "Opções…"), "");
		return over(back, file, 4, 24, more, W - 372, 132);
	}

	/** Two open menus over a window. In the app, only one is open at a time. */
	static JComponent over(JComponent back, JComponent a, int ax, int ay, JComponent b, int bx, int by) {
		JPanel x = new JPanel(null) {
			@Override
			public boolean isOptimizedDrawingEnabled() {
				return false;
			}

			@Override
			public void doLayout() {
				back.setBounds(0, 0, getWidth(), getHeight());
				a.setBounds(ax, ay, a.getWidth(), a.getPreferredSize().height);
				b.setBounds(bx, by, b.getWidth(), b.getPreferredSize().height);
			}
		};
		x.add(a);
		x.add(b);
		x.add(back);
		return x;
	}
}
