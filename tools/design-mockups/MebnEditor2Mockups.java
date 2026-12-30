import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.*;

import unbbayes.gui.Theme;

/**
 * Design mockups of the MEBN editor 2.0 ({@code docs/design/mebn-editor-2.md}, #2206), on {@link DesignKit}. Never
 * shipped. The model, the findings and the query's answer are what UnBBayes 4.50.0 with MEBN 1.23.0 shows for the
 * repository's {@code examples/mebn/StarTrek} (StarTrek.ubf, KnowledgeBase_Situation1.plm, DangerToSelf(ST0, T0));
 * the PR-OWL 2 and MEDG screens use {@code VehicleIdentification} and {@code fisher.ubf}. Illustrative: the elapsed
 * time while a query runs, and the empty new MTheory. The small pictures of the examples are drawn from the models by {@link MTheoryMockups}.
 *
 * <pre>
 * export JAVA_TOOL_OPTIONS="-javaagent:.../window-placement.jar -Dapple.awt.UIElement=true"
 * javac -d out -cp unbbayes.jar:lib/* *.java
 * java -Dunbbayes.theme=light -cp out:unbbayes.jar:lib/* MebnEditor2Mockups docs/assets/design/mebn-editor-2/light [screen]
 * java -Dunbbayes.theme=dark -cp out:unbbayes.jar:lib/* MebnEditor2Mockups - contrast
 * </pre>
 */
public class MebnEditor2Mockups extends JComponent {

	static final int W = 1280, H = 780, NARROW = 640;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	public static void main(String[] a) throws Exception {
		String only = a.length > 1 ? a[1] : null;
		Theme.installAtStartup();
		SwingUtilities.invokeAndWait(() -> {
			DesignKit.start();
			MebnLearningMockups.p = DesignKit.p; // its table is used here too
			if ("contrast".equals(only)) {
				DesignKit.contrast();
				return;
			}
			if ("parts".equals(only)) { // StarTrek as two pictures for a paper
				MTheoryMockups.save(MTheoryMockups.part("StarTrek", true, true, true, SHIPS), new File(a[0], "part-1.png"), new File(a[0], "part-1.pdf"));
				MTheoryMockups.save(MTheoryMockups.part("StarTrek", true, true, true, REPORTS), new File(a[0], "part-2.png"), new File(a[0], "part-2.pdf"));
				return;
			}
			if ("papers".equals(only)) { // the pictures that Save as picture… makes of the full view
				for (String m : new String[] { "StarTrek", "ServerRoom", "VehicleIdentification", "VehicleIdentification_extended", "LahoreBombing", "UAVCriticalMaterialTransportation", "HeparII_01" }) {
					for (int i = 0; i < 8; i++) {
						java.util.List<MTheoryMockups.Frame> f = MTheoryMockups.full(m, (i & 1) == 0, (i & 2) == 0, (i & 4) == 0);
						String name = m + ((i & 4) == 0 ? "-tall" : "-wide") + ((i & 1) == 0 ? "" : "-no-variables") + ((i & 2) == 0 ? "" : "-no-states");
						if (i == 0 || i == 3 || i == 4) {
							MTheoryMockups.save(f, new File(a[0], name + ".png"), new File(a[0], name + ".pdf"));
						}
						System.out.printf("%s: %.0f x %.0f, names %.1f points%n", name, MTheoryMockups.size(f).getWidth(), MTheoryMockups.size(f).getHeight(), MTheoryMockups.letters(f));
					}
				}
				return;
			}
			Map<String, Supplier<JComponent>> s = new LinkedHashMap<>();
			s.put("01-model", () -> editor(star(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), residentInspector(), kbLoaded()));
			s.put("02-table", () -> editor(star(), 0, modelTab(), withTable(), residentInspector(), t("DangerToSelf(s, t): the table has no problems.", "DangerToSelf(s, t): a tabela não tem problemas.")));
			s.put("03-entities", () -> editor(star(), 0, entitiesTab(), canvas(dangerToSelf(null)), entityInspector(), kbLoaded()));
			s.put("04-findings", () -> editor(star(), 0, findingsTab(), canvas(dangerToSelf(null)), findingInspector(), kbLoaded()));
			s.put("14-knowledge-base", MebnEditor2Mockups::kbMenu);
			s.put("05-query", () -> editor(star(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), queryPanel(0), kbLoaded()));
			s.put("06-query-running", () -> {
				running = true;
				JComponent x = editor(star(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), queryPanel(1), t("Building the network… 3 s", "Construindo a rede… 3 s"));
				running = false;
				return x;
			});
			s.put("07-query-problem", () -> editor(own(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), queryPanel(2), t("No evidence loaded.", "Nenhuma evidência carregada.")));
			s.put("30-example-evidence", () -> editor(example(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), queryPanel(3), comes()));
			s.put("31-own-evidence", MebnEditor2Mockups::ownMenu);
			s.put("32-example-question", MebnEditor2Mockups::opened);
			s.put("08-results", () -> results(false));
			s.put("09-map", MebnEditor2Mockups::map);
			s.put("34-full-mtheory", () -> full(true));
			s.put("35-full-small", () -> full(false));
			s.put("38-full-show", () -> full(true, true));
			s.put("39-full-part", () -> full(true, false, SHIPS));
			s.put("10-options", MebnEditor2Mockups::options);
			s.put("11-new", () -> fresh(false));
			s.put("33-new-narrow", () -> fresh(true));
			s.put("15-states", () -> editor(star(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), statesInspector(), kbLoaded()));
			s.put("16-condition", () -> editor(star(), 0, modelTab("not"), canvas(dangerToSelf("not")), conditionInspector(), kbLoaded()));
			s.put("12-prowl2", MebnEditor2Mockups::prowl2);
			s.put("13-medg", MebnEditor2Mockups::medg);
			s.put("18-arranged", MebnEditor2Mockups::arranged);
			s.put("19-colour", MebnEditor2Mockups::coloured);
			s.put("42-delete-question", MebnEditor2Mockups::deleteQuestion);
			s.put("43-undo-menu", MebnEditor2Mockups::undoMenu);
			s.put("44-undone", MebnEditor2Mockups::undone);
			s.put("20-load-clash", MebnEditor2Mockups::clash);
			s.put("21-new-language", () -> editor(star(), 0, modelTab(), withNewTable(), residentInspector(), t("DangerToSelf(s, t): translated. Apply puts it in the model.", "DangerToSelf(s, t): traduzido. Aplicar põe no modelo.")));
			s.put("22-number", MebnEditor2Mockups::number);
			s.put("23-number-values", MebnNumberMockups::values);
			s.put("24-number-question", MebnNumberMockups::question);
			s.put("25-number-accuracy", MebnNumberMockups::accuracy);
			s.put("26-number-observation", MebnNumberMockups::finding);
			s.put("27-number-answer", MebnNumberMockups::beliefs);
			s.put("28-number-too-large", MebnNumberMockups::tooLarge);
			s.put("29-number-limits", MebnNumberMockups::limits);
			s.forEach((k, v) -> {
				if (only == null || k.contains(only)) {
					DesignKit.paint(v.get(), k.contains("narrow") ? NARROW : W, k.contains("menu") && k.startsWith("43") ? H + 30 : H, new File(a[0], k + ".png"));
				}
			});
		});
		System.exit(0);
	}

	static String comes() {
		return t("This example comes with evidence.  Show", "Este exemplo vem com evidências.  Mostrar");
	}

	static String kbLoaded() {
		return t("Knowledge base loaded: 16 entities, 36 observations.", "Base de conhecimento carregada: 16 entidades, 36 observações.");
	}

	// ---- the window ----

	/** The page of a new model is there: nothing to draw on, so no tools and no zoom. */
	static boolean starting;
	/** Whether the window is maximised in the main window, whose tab has its title. */
	static boolean inTab;

	/** Below 800 px: the side bar is behind List, and the knowledge base is only its sign. */
	static boolean narrow;
	/** Whether a node is as wide as its words need in either language, so that the full MTheory has the same places in both. */
	static boolean widest;

	/** What the chrome needs to know about a document. */
	record Doc(String title, String kb, String[] pluginTabs, DesignKit.Kind[] pluginTools) {
	}

	static Doc star() {
		return new Doc("Starship_MTheory — StarTrek.ubf", t("Knowledge base: 36 observations", "Base: 36 observações"), null, null);
	}

	/** StarTrek as an example that was just opened: a copy without a file, and no evidence yet (#4741). */
	static Doc example() {
		return new Doc(t("Star Trek (example)", "Star Trek (exemplo)"), t("Knowledge base: empty", "Base: vazia"), null, null);
	}

	/** A model of the user's own; its files are made up. */
	static Doc own() {
		return new Doc("Starship_MTheory — fleet.ubf", t("Knowledge base: empty", "Base: vazia"), null, null);
	}

	/** The evidence that comes with StarTrek: a name and a line for each file, as an example on the start page has. */
	static String[][] starEvidence() {
		return new String[][] {
				{ t("Four starships around ours", "Quatro naves ao redor da nossa"), t("Two are cloaked. Sensors report on three.", "Duas camufladas, três com relatórios.") },
				{ t("One starship, distance unknown", "Uma nave, distância desconhecida"), t("ST4 and a friendly ship are in our zone.", "ST4 e uma nave amiga estão na nossa zona.") },
				{ t("One starship at phaser range", "Uma nave ao alcance do phaser"), t("ST1 is in our zone, with no friendly ship.", "ST1 na nossa zona, sem nave amiga.") } };
	}

	static JComponent frame(Doc d, JComponent content) {
		if (inTab) {
			return content;
		}
		JInternalFrame f = new JInternalFrame(d.title, true, true, true, true);
		f.setFrameIcon(DesignKit.glyph(M)); // an MTheory is a set of MFrags; never the look and feel's Java icon
		f.setContentPane(content);
		f.setVisible(true);
		JDesktopPane desk = new JDesktopPane() {
			@Override
			public void doLayout() {
				f.setBounds(0, 0, getWidth(), getHeight());
			}
		};
		desk.add(f);
		try {
			f.setSelected(true);
		} catch (java.beans.PropertyVetoException e) {
			throw new IllegalStateException(e);
		}
		return desk;
	}

	/** While a query runs, editing pauses: the drawing tools, Delete and Query… are disabled. */
	static boolean running;

	static JComponent disabled(JComponent c) {
		JPanel x = new JPanel(new BorderLayout()) {
			@Override
			public void paint(Graphics g) {
				Graphics2D h = (Graphics2D) g.create();
				h.setComposite(AlphaComposite.SrcOver.derive(.42f));
				super.paint(h);
				h.dispose();
			}
		};
		x.setOpaque(false);
		x.add(c);
		x.setMaximumSize(x.getPreferredSize());
		return x;
	}

	static JComponent header(Doc d, int mode) {
		JComponent query = DesignKit.primary(t("Ask…", "Perguntar…"));
		JComponent r = DesignKit.row(8, DesignKit.segments(mode, t("Model", "Modelo"), t("Map", "Mapa"), t("Beliefs", "Crenças")), DesignKit.push(),
				DesignKit.menu(d.kb), DesignKit.menu(t("More", "Mais")), running ? disabled(query) : query);
		if (narrow) {
			JButton base = DesignKit.menu("");
			base.setIcon(DesignKit.icon(34, 16, g -> {
				g.setColor(DesignKit.p.text());
				g.setStroke(new BasicStroke(1.5f));
				g.draw(new Ellipse2D.Double(1, 1, 13, 5));
				g.draw(new Line2D.Double(1, 3.5, 1, 12.5));
				g.draw(new Line2D.Double(14, 3.5, 14, 12.5));
				g.draw(new Arc2D.Double(1, 10, 13, 5, 180, 180, Arc2D.OPEN));
				g.draw(new Arc2D.Double(1, 5.5, 13, 5, 180, 180, Arc2D.OPEN));
				g.translate(20, 1);
				DesignKit.chevron().paintIcon(null, g, 0, 0);
			}));
JButton list = DesignKit.button(t("List", "Lista")), details = DesignKit.button(t("Details", "Detalhes")), more = DesignKit.menu(t("More", "Mais"));
			for (JButton button : new JButton[] { list, details, more, (JButton) query, base }) {
				button.setMargin(new Insets(2, 7, 2, 7));
			}
			r = DesignKit.row(4, list, DesignKit.segments(mode, t("Model", "Modelo"), t("Map", "Mapa"), t("Beliefs", "Crenças")), details, DesignKit.push(), base, more, query);
		}
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		if (d.pluginTabs != null) {
			x.add(DesignKit.pad(DesignKit.tabs(0, d.pluginTabs), 0, 6, 0, 0), BorderLayout.NORTH);
		}
		x.add(DesignKit.pad((JComponent) r, 8, 12, 8, 12));
		return DesignKit.edge(x, 0, 0, 1, 0);
	}

	static JComponent insertBar(Doc d) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.tool(DesignKit.arrowIcon(), t("Select", "Seleção"), true), DesignKit.bar(),
				DesignKit.tool(DesignKit.glyph(DesignKit.Kind.MFRAG), "MFrag", false),
				DesignKit.tool(DesignKit.glyph(DesignKit.Kind.RESIDENT), t("Resident", "Residente"), false),
				DesignKit.tool(DesignKit.glyph(DesignKit.Kind.INPUT), t("Input", "Entrada"), false),
				DesignKit.tool(DesignKit.glyph(DesignKit.Kind.CONTEXT), t("Context", "Contexto"), false),
				DesignKit.tool(DesignKit.glyph(DesignKit.Kind.VARIABLE), t("Variable", "Variável"), false),
				DesignKit.tool(DesignKit.edgeIcon(), t("Arc", "Arco"), false)));
		// Always there: MEBN itself brings one plug-in node type, Identity.
		c.add(DesignKit.bar());
		JLabel more = DesignKit.body(t("More nodes", "Mais nós"));
		more.setIcon(DesignKit.chevron());
		more.setHorizontalTextPosition(SwingConstants.LEADING);
		c.add(DesignKit.pad(DesignKit.row(0, more), 5, 6, 5, 6));
		c.add(DesignKit.push());
		c.add(DesignKit.tool(DesignKit.trashIcon(), t("Delete", ""), false)); // the bar is full in Portuguese, so this word goes first
		if (running) {
			for (int i : new int[] { 2, 3, 4, 5, 6, 7, 9, c.size() - 1 }) {
				c.set(i, disabled(c.get(i)));
			}
		}
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.row(0, c.toArray(new JComponent[0])));
		DesignKit.edge(x, 0, 0, 1, 0);
		return DesignKit.pad(x, 5, 8, 5, 4);
	}

	static JComponent editor(Doc d, int mode, JComponent side, JComponent centre, JComponent right, String status) {
		JPanel mid = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		if (mode == 0 && !starting) {
			mid.add(insertBar(d), BorderLayout.NORTH);
		}
		mid.add(centre);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(header(d, mode), BorderLayout.NORTH);
		JPanel l = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		if (side != null) {
			l.add(side);
		}
		if (side != null) {
			x.add(DesignKit.width(DesignKit.edge(l, 0, 0, 0, 1), DesignKit.pt ? 268 : 252), BorderLayout.WEST);
		}
		x.add(mid);
		if (right != null) {
			JPanel r = DesignKit.filled(new BorderLayout(), DesignKit.panel());
			r.add(right);
			x.add(DesignKit.width(DesignKit.edge(r, 0, 1, 0, 0), 284), BorderLayout.EAST);
		}
		x.add(DesignKit.status(status, mode == 0 && !starting ? inTab ? "76%" : "100%" : null), BorderLayout.SOUTH);
		return frame(d, x);
	}

	// ---- the side bar ----

	static JComponent side(int tab, JComponent body) {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(DesignKit.tabs(tab, t("Model", "Modelo"), t("Variables", "Variáveis"), t("Entities", "Entidades"), t("Evidence", "Evidências")), BorderLayout.NORTH);
		x.add(DesignKit.pad(body, 10, 10, 10, 10));
		return x;
	}

	static final DesignKit.Kind R = DesignKit.Kind.RESIDENT, I = DesignKit.Kind.INPUT, C = DesignKit.Kind.CONTEXT, V = DesignKit.Kind.VARIABLE,
			M = DesignKit.Kind.MFRAG, E = DesignKit.Kind.ENTITY;

	static JComponent fold(String name, boolean open, boolean sel) {
		return fold(name, open, sel, false);
	}

	/** @param hidden whether the MFrag is hidden in the Map: a crossed-out eye at the end of the row */
	static JComponent fold(String name, boolean open, boolean sel, boolean hidden) {
		JComponent row = DesignKit.item(0, DesignKit.icon(32, 14, g -> {
			g.setColor(DesignKit.p.mutedText());
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (open) {
				g.draw(new Line2D.Double(1, 5, 4.5, 8.5));
				g.draw(new Line2D.Double(4.5, 8.5, 8, 5));
			} else {
				g.draw(new Line2D.Double(3, 3.5, 6.5, 7));
				g.draw(new Line2D.Double(6.5, 7, 3, 10.5));
			}
			DesignKit.glyph(M).paintIcon(null, g, 14, 0);
		}), name, null, sel);
		if (hidden) {
			row.add(new javax.swing.JLabel(DesignKit.icon(16, 14, g -> {
				g.setColor(DesignKit.p.mutedText());
				g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				Path2D eye = new Path2D.Double();
				eye.moveTo(1, 7);
				eye.quadTo(8, -1, 15, 7);
				eye.quadTo(8, 15, 1, 7);
				g.draw(eye);
				g.draw(new java.awt.geom.Ellipse2D.Double(6, 5, 4, 4));
				g.draw(new Line2D.Double(3, 13, 13, 1));
			})), BorderLayout.EAST);
		}
		return row;
	}

	static JComponent modelTab() {
		return modelTab("DangerToSelf");
	}

	static JComponent modelTab(String sel) {
		return modelTab(sel, "DangerToSelf_MFrag");
	}

	/** @param open the MFrag whose nodes are listed */
	static JComponent modelTab(String sel, String open) {
		if (!open.equals("DangerToSelf_MFrag")) {
			List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "Starship_MTheory", "8 MFrags", false)));
			for (String m : new String[] { "DangerToOthers_MFrag", "DangerToSelf_MFrag", "StarshipExistence_MFrag", "SRData_MFrag", "StarshipData_MFrag", "Zone_MFrag" }) {
				c.add(fold(m, false, false));
			}
			c.add(fold(open, true, true));
			for (String n : new String[] { "DistFromOwn(st, t)", "OperatorSpecies(st)", "StarshipClass(st)", "HarmPotential(st, t)", "CloakMode(st)" }) {
				c.add(DesignKit.item(24, DesignKit.glyph(R), n, null, false));
			}
			c.add(fold("SensorReport_MFrag", false, false));
			return side(0, DesignKit.column(c.toArray(new JComponent[0])));
		}
		return side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8),
				DesignKit.item(0, null, "Starship_MTheory", "8 MFrags", false), fold("DangerToOthers_MFrag", false, false), fold("DangerToSelf_MFrag", true, false),
				DesignKit.item(24, DesignKit.glyph(R), "DangerToSelf(s, t)", null, sel.equals("DangerToSelf")), DesignKit.item(24, DesignKit.glyph(I), "HarmPotential(st, t)", null, false),
				DesignKit.item(24, DesignKit.glyph(I), "OperatorSpecies(st)", null, false), DesignKit.item(24, DesignKit.glyph(C), "IsOwnStarship(s)", null, false),
				DesignKit.item(24, DesignKit.glyph(C), "¬ (s = st)", null, sel.equals("not")), fold("StarshipExistence_MFrag", false, false), fold("SRData_MFrag", false, false),
				fold("StarshipData_MFrag", false, false), fold("Zone_MFrag", false, false), fold("Starship_MFrag", false, false), fold("SensorReport_MFrag", false, false)));
	}

	static JComponent entitiesTab() {
		JComponent add = DesignKit.row(8, DesignKit.button(t("Add type", "Adicionar tipo")), DesignKit.button(t("Add entity", "Adicionar entidade")));
		return side(2, DesignKit.column(DesignKit.search(t("Filter entities", "Filtrar entidades")), DesignKit.gap(8), DesignKit.item(0, DesignKit.glyph(M), "SensorReport", "4", false),
				DesignKit.item(0, DesignKit.glyph(M), "Starship", "5", true), DesignKit.item(24, DesignKit.glyph(E), "ST0", null, false), DesignKit.item(24, DesignKit.glyph(E), "ST1", null, false),
				DesignKit.item(24, DesignKit.glyph(E), "ST2", null, false), DesignKit.item(24, DesignKit.glyph(E), "ST3", null, false), DesignKit.item(24, DesignKit.glyph(E), "ST4", null, false),
				DesignKit.item(0, DesignKit.glyph(M), "TimeStep", t("4, ordered", "4, ordenado"), false), DesignKit.item(0, DesignKit.glyph(M), "Zone", "3", false),
				DesignKit.gap(12), add));
	}

	static JComponent findingsTab() {
		String[][] f = { { "CloakMode(st)", "3" }, { "DangerToOthers(s, t)", "0" }, { "DangerToSelf(s, t)", "0" }, { "DistFromOwn(st, t)", "4" }, { "HarmPotential(st, t)", "0" },
				{ "IsOwnStarship(st)", "5" }, { "ItExists(st)", "5" }, { "OperatorSpecies(st)", "0" }, { "SRClass(sr, t)", "3" }, { "SRDistance(sr, t)", "3" },
				{ "StarshipClass(st)", "2" }, { "StarshipZone(st)", "4" }, { "Subject(sr)", "3" }, { "ZoneEShips(z)", "0" }, { "ZoneFShips(z)", "0" }, { "ZoneMD(z, t)", "2" }, { "ZoneNature(z)", "2" } };
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter evidence", "Filtrar evidências")), DesignKit.gap(8)));
		for (String[] x : f) {
			c.add(DesignKit.item(0, DesignKit.glyph(R), x[0], x[1].equals("0") ? "" : x[1], x[0].startsWith("StarshipClass")));
		}
		return side(3, DesignKit.all(c));
	}

	// ---- the inspector ----

	static JComponent inspector(DesignKit.Kind k, String kind, JComponent... parts) {
		JLabel h = DesignKit.section(kind);
		if (k != null) {
			h.setIcon(DesignKit.glyph(k));
			h.setIconTextGap(8);
		}
		JLabel close = DesignKit.text("✕", Font.PLAIN, 13f, DesignKit.p.mutedText());
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(DesignKit.pad(DesignKit.edge(DesignKit.row(8, h, DesignKit.push(), close), 0, 0, 1, 0), 10, 14, 10, 14), BorderLayout.NORTH);
		x.add(DesignKit.pad(DesignKit.column(parts), 12, 14, 12, 14));
		return x;
	}

	static JComponent pair(String a, String b) {
		return DesignKit.row(8, DesignKit.fixed(DesignKit.body(a), 34), DesignKit.text(b, Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), DesignKit.push());
	}

	static JComponent head(String s, String action) {
		return DesignKit.row(8, DesignKit.strong(s), DesignKit.push(), action == null ? DesignKit.gap(1) : DesignKit.link(action));
	}

	static JComponent residentInspector() {
		return residentInspector(appearance());
	}

	static JComponent residentInspector(JComponent appearance) {
		return inspector(R, t("Resident node", "Nó residente"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field("DangerToSelf", ""), DesignKit.gap(16),
				head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")), DesignKit.gap(6), pair("s", "Starship"), DesignKit.gap(3), pair("t", "TimeStep"), DesignKit.gap(16),
				head(t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(6),
				DesignKit.row(6, DesignKit.chip("Hi"), DesignKit.chip("Low"), DesignKit.chip("Medium"), DesignKit.chip("Un"), DesignKit.push()), DesignKit.gap(16),
				head(t("Depends on", "Depende de"), null), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(I), "HarmPotential(st, t)", null, false),
				DesignKit.item(-8, DesignKit.glyph(I), "OperatorSpecies(st)", null, false), DesignKit.gap(12), head(t("Probability table", "Tabela de probabilidades"), null), DesignKit.gap(4),
				DesignKit.text(t("A script with 8 cases", "Um script com 8 casos"), Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), DesignKit.gap(8), DesignKit.row(8, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()), DesignKit.gap(16),
				appearance, DesignKit.gap(16),
				head(t("Description", "Descrição"), null), DesignKit.gap(6), DesignKit.field("", t("What does this node mean?", "O que este nó significa?")));
	}

	static JComponent appearance() {
		return head(t("Appearance", "Aparência"), t("Colour…", "Cor…"));
	}

	/** The colours to choose from, as in Core. The first one is the colour of the node's kind. */
	static JComponent swatches(int on) {
		Color[] c = { R.fill(), new Color(0xDCEBFF), new Color(0xDDF5E3), new Color(0xFDE2E1), new Color(0xEDE4FF), new Color(0xE5E9EF) };
		return new JLabel(DesignKit.icon(200, 30, g -> {
			for (int i = 0; i < c.length; i++) {
				Shape s = new RoundRectangle2D.Double(3 + i * 33, 3, 24, 24, 8, 8);
				g.setColor(c[i]);
				g.fill(s);
				g.setColor(i == on ? DesignKit.p.accent() : i == 0 ? R.line() : DesignKit.outline());
				g.setStroke(new BasicStroke(i == on ? 2.4f : 1.2f));
				g.draw(s);
			}
		}));
	}

	/** Three nodes with a colour of their own, and the part of the inspector where it's chosen. */
	static JComponent coloured() {
		JComponent open = DesignKit.column(head(t("Appearance", "Aparência"), t("Done", "Pronto")), DesignKit.gap(8), DesignKit.row(0, swatches(1), DesignKit.push()), DesignKit.gap(4),
				DesignKit.row(0, DesignKit.caption(t("The first is the colour of its kind", "A primeira é a cor do tipo")), DesignKit.push()), DesignKit.gap(6),
				DesignKit.row(0, DesignKit.link(t("Another colour…", "Outra cor…")), DesignKit.push()));
		JComponent canvas = canvas(dangerToSelf("DangerToSelf"));
		Map<String, Color> mine = Map.of("DangerToSelf", new Color(0xDCEBFF), "os", new Color(0x1E3A8A), "own", new Color(0xFDE2E1));
		JPanel x = new JPanel(new BorderLayout()) {
			@Override
			protected void paintChildren(Graphics g) {
				own = mine;
				super.paintChildren(g);
				own = Map.of();
			}
		};
		x.add(canvas);
		return editor(star(), 0, modelTab(), x, residentInspector(open), kbLoaded());
	}

	/** The states of a resident node: what kind of values it takes, and each state's options. */
	static JComponent statesInspector() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(6, DesignKit.link("‹ DangerToSelf(s, t)"), DesignKit.push()), DesignKit.gap(12), DesignKit.strong(t("Values", "Valores")), DesignKit.gap(6)));
		String[][] kind = { { t("A list of states", "Uma lista de estados"), "x" }, { t("True or false", "Verdadeiro ou falso"), "" }, { t("Entities of a type", "Entidades de um tipo"), "" } };
		for (String[] x : kind) {
			JRadioButton b = new JRadioButton(x[0], !x[1].isEmpty());
			b.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
			c.add(b);
		}
		c.add(DesignKit.gap(14));
		c.add(head(t("States", "Estados"), t("Choose existing…", "Escolher existentes…")));
		c.add(DesignKit.gap(6));
		for (String s : new String[] { "Hi", "Low", "Medium", "Un" }) {
			boolean open = s.equals("Un");
			DesignKit.Rounded x = new DesignKit.Rounded(open ? DesignKit.p.canvas() : null, DesignKit.p.nodeBorder(), 8);
			x.setLayout(new BorderLayout());
			JComponent line = DesignKit.row(8, DesignKit.strong(s), DesignKit.push(), DesignKit.link(t("Remove", "Remover")));
			JCheckBox only = new JCheckBox(t("Globally exclusive", "Globalmente exclusivo"));
			only.setFont(DesignKit.font(Font.PLAIN, 12.5f));
			x.add(open ? DesignKit.column(line, DesignKit.gap(4), only, DesignKit.wrapped(t("Only one combination of entities can have this state.", "Só uma combinação de entidades pode ter este estado."), 175, DesignKit.CAPTION, DesignKit.p.mutedText())) : line);
			c.add(DesignKit.wide(DesignKit.pad(x, 6, 10, 6, 10)));
			c.add(DesignKit.gap(4));
		}
		c.add(DesignKit.gap(8));
		c.add(DesignKit.row(8, DesignKit.field("", t("New state", "Novo estado")), DesignKit.button(t("Add", "Adicionar"))));
		return inspector(R, t("States", "Estados"), c.toArray(new JComponent[0]));
	}

	static JComponent conditionInspector() {
		DesignKit.Rounded f = new DesignKit.Rounded(DesignKit.p.canvas(), DesignKit.outline(), 6);
		f.setLayout(new BorderLayout());
		f.add(DesignKit.text("¬ (s = st)", Font.PLAIN, 15f, DesignKit.p.text()));
		DesignKit.wide(DesignKit.pad(f, 9, 11, 9, 11));
		JComponent ops = DesignKit.row(4, DesignKit.chip("="), DesignKit.chip("¬"), DesignKit.chip("∧"), DesignKit.chip("∨"), DesignKit.chip("→"), DesignKit.chip("↔"), DesignKit.chip("∀"), DesignKit.chip("∃"));
		return inspector(C, t("Context node", "Nó de contexto"), DesignKit.strong(t("Condition", "Condição")), DesignKit.gap(6), f, DesignKit.gap(6),
				DesignKit.text(t("✓ No problems", "✓ Sem problemas"), Font.PLAIN, 12.5f, DesignKit.Kind.CONTEXT.line()), DesignKit.gap(14), DesignKit.caption(t("Insert an operator", "Inserir um operador")), DesignKit.gap(4), ops,
				DesignKit.gap(14), DesignKit.caption(t("Insert a variable", "Inserir uma variável")), DesignKit.gap(4), DesignKit.row(4, DesignKit.chip("s"), DesignKit.chip("st"), DesignKit.chip("t"), DesignKit.push()), DesignKit.gap(14),
				DesignKit.caption(t("Insert a node or an entity", "Inserir um nó ou uma entidade")), DesignKit.gap(4), DesignKit.search(t("Filter", "Filtrar")), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(R), "CloakMode(st)", null, false),
				DesignKit.item(-8, DesignKit.glyph(R), "DangerToOthers(s, t)", null, false), DesignKit.item(-8, DesignKit.glyph(R), "DangerToSelf(s, t)", null, false), DesignKit.item(-8, DesignKit.glyph(E), "ST0", null, false), DesignKit.gap(16), appearance());
	}

	static JComponent entityInspector() {
		return inspector(M, t("Entity type", "Tipo de entidade"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field("Starship", ""), DesignKit.gap(14),
				new JCheckBox(t("Ordered (such as time steps)", "Ordenado (como passos de tempo)")), DesignKit.gap(16), head(t("Entities", "Entidades"), t("Add…", "Adicionar…")), DesignKit.gap(6),
				DesignKit.row(6, DesignKit.chip("ST0"), DesignKit.chip("ST1"), DesignKit.chip("ST2"), DesignKit.chip("ST3"), DesignKit.chip("ST4"), DesignKit.push()), DesignKit.gap(16),
				head(t("Used by", "Usado por"), null), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(R), "CloakMode(st)", null, false), DesignKit.item(-8, DesignKit.glyph(R), "DangerToOthers(s, t)", null, false),
				DesignKit.item(-8, DesignKit.glyph(R), "DangerToSelf(s, t)", null, false), DesignKit.link(t("Show all 10", "Mostrar os 10")));
	}

	static JComponent findingInspector() {
		return findingInspector("Freighter", "WarBird");
	}

	static JComponent findingInspector(String st1, String st2) {
		return inspector(R, "StarshipClass(st)", head(t("Evidence", "Evidências"), null), DesignKit.gap(6), known("ST1", st1), DesignKit.gap(4), known("ST2", st2), DesignKit.gap(20),
				head(t("Add an observation", "Adicionar observação"), null), DesignKit.gap(8), DesignKit.caption("st · Starship"), DesignKit.gap(3), DesignKit.combo("ST3"), DesignKit.gap(10), DesignKit.caption(t("Value", "Valor")),
				DesignKit.gap(3), DesignKit.combo("Freighter"), DesignKit.gap(12), DesignKit.row(8, DesignKit.primary(t("Add", "Adicionar")), DesignKit.push()));
	}

	static JComponent known(String who, String value) {
		DesignKit.Rounded x = new DesignKit.Rounded(DesignKit.p.canvas(), DesignKit.p.nodeBorder(), 8);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.row(8, DesignKit.body(who + " = "), DesignKit.strong(value), DesignKit.push(), DesignKit.link(t("Remove", "Remover"))));
		return DesignKit.wide(DesignKit.pad(x, 6, 10, 6, 10));
	}

	/** @param state 0 ready, 1 building, 2 a type has no entities, in a model of one's own; 3 the same in an example that comes with evidence */
	static JComponent queryPanel(int state) {
		List<JComponent> c = new ArrayList<>();
		if (state == 4) { // an example that was just opened: no node is chosen yet, so there are no entities to choose either
			c.add(DesignKit.strong(t("Try this question", "Experimente esta pergunta")));
			c.add(DesignKit.gap(6));
			c.add(card(t("Can starship ST4 harm us, at T1?", "A nave ST4 pode nos causar dano, em T1?"), t("Loads “Four starships around ours”.", "Carrega “Quatro naves ao redor da nossa”."), true));
			c.add(DesignKit.gap(18));
		}
		c.add(DesignKit.strong(state == 4 ? t("Or choose what you want to know", "Ou escolha o que quer saber") : t("What do you want to know?", "O que você quer saber?")));
		c.add(DesignKit.gap(6));
		c.add(DesignKit.search(t("Filter nodes", "Filtrar nós")));
		c.add(DesignKit.gap(6));
		for (String s : new String[] { "CloakMode(st)", "DangerToOthers(s, t)", "DangerToSelf(s, t)", "DistFromOwn(st, t)", "HarmPotential(st, t)", "IsOwnStarship(st)" }) {
			c.add(DesignKit.item(0, DesignKit.glyph(R), s, null, state != 4 && s.startsWith("DangerToSelf")));
		}
		c.add(DesignKit.gap(state == 3 ? 10 : 16));
		if (state == 4) {
			sets(c);
			return inspector(null, t("Ask a question", "Fazer uma pergunta"), c.toArray(new JComponent[0]));
		}
		c.add(DesignKit.strong(t("For which entities?", "Para quais entidades?")));
		c.add(DesignKit.gap(8));
		c.add(DesignKit.caption("s · Starship"));
		c.add(DesignKit.gap(3));
		JComboBox<String> s = DesignKit.combo(state >= 2 ? t("No entities yet", "Nenhuma entidade") : "ST0"), time = DesignKit.combo("T0"); // the model's file has T0 to T3
		s.setEnabled(state != 1);
		time.setEnabled(state != 1);
		if (state >= 2) { // a name can be typed
			s.setEditable(true);
			s.setSelectedItem(null);
			s.putClientProperty("JTextField.placeholderText", t("No entities yet", "Nenhuma entidade"));
		}
		c.add(s);
		c.add(DesignKit.gap(10));
		c.add(DesignKit.caption("t · TimeStep"));
		c.add(DesignKit.gap(3));
		c.add(time);
		c.add(DesignKit.gap(state == 3 ? 10 : 14));
		if (state == 3) {
			sets(c);
		} else if (state == 2) {
			c.add(DesignKit.note(t("<b>This model has no Starship entities yet.</b> Load evidence, or add them in the Entities tab.",
					"<b>Este modelo ainda não tem entidades de Starship.</b> Carregue evidências ou adicione-as na aba Entidades."), 178, true));
			c.add(DesignKit.gap(12));
			c.add(DesignKit.caption(t("In this model's folder:", "Na pasta deste modelo:")));
			c.add(DesignKit.gap(6));
			for (String e : new String[] { "fleet-monday.plm", "fleet-tuesday.plm" }) {
				c.add(card(e, null));
				c.add(DesignKit.gap(6));
			}
			c.add(DesignKit.gap(4));
			c.add(DesignKit.link(t("Load evidence from a file…", "Carregar evidências de um arquivo…")));
			c.add(DesignKit.gap(12));
			c.add(DesignKit.row(8, disabled(DesignKit.primary(t("Ask", "Perguntar"))), DesignKit.push()));
		} else if (state == 1) {
			JProgressBar b = new JProgressBar();
			b.setIndeterminate(true);
			c.add(DesignKit.body(t("Building the network… 3 s", "Construindo a rede… 3 s")));
			c.add(DesignKit.gap(6));
			c.add(DesignKit.wide(b));
			c.add(DesignKit.gap(12));
			c.add(DesignKit.row(8, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.push()));
			c.add(DesignKit.gap(6));
			c.add(DesignKit.wrapped(t("You can look around and save. Editing resumes when the answer is ready.", "Você pode navegar e salvar. A edição volta quando a resposta estiver pronta."), 185, DesignKit.CAPTION,
					DesignKit.p.mutedText()));
		} else {
			c.add(DesignKit.caption(t("Uses the 36 observations in the knowledge base.", "Usa as 36 observações da base.")));
			c.add(DesignKit.gap(12));
			c.add(DesignKit.row(8, DesignKit.primary(t("Ask", "Perguntar")), DesignKit.push()));
		}
		return inspector(null, t("Ask a question", "Fazer uma pergunta"), c.toArray(new JComponent[0]));
	}

	/** The sets of evidence of an example, and what is below them. */
	private static void sets(List<JComponent> c) {
		c.add(DesignKit.strong(t("Load evidence for this example", "Carregue evidências deste exemplo")));
		c.add(DesignKit.gap(1));
		c.add(DesignKit.caption(t("One at a time. You can change it later.", "Uma de cada vez. Você pode trocar depois.")));
		c.add(DesignKit.gap(6));
		for (String[] e : starEvidence()) {
			c.add(card(e[0], e[1]));
			c.add(DesignKit.gap(6));
		}
		c.add(DesignKit.gap(2));
		c.add(DesignKit.link(t("Load evidence from a file…", "Carregar evidências de um arquivo…")));
		c.add(DesignKit.gap(9));
		c.add(DesignKit.row(8, disabled(DesignKit.primary(t("Ask", "Perguntar"))), DesignKit.push()));
	}

	/** One set of evidence in the query panel: a button that loads it, drawn like an example on the start page. */
	static JComponent card(String name, String line) {
		return card(name, line, false);
	}

	/** @param main the first thing to do here: it has the outline of the start page's first card */
	static JComponent card(String name, String line, boolean main) {
		DesignKit.Rounded x = new DesignKit.Rounded(DesignKit.p.canvas(), main ? DesignKit.p.accent() : DesignKit.outline(), 8);
		x.setLayout(new BorderLayout());
		x.add(line == null ? DesignKit.strong(name) : DesignKit.column(main ? DesignKit.wrapped("<b>" + name + "</b>", 178, DesignKit.BODY, DesignKit.p.text()) : DesignKit.strong(name), DesignKit.gap(1), DesignKit.wrapped(line, 178, DesignKit.CAPTION, DesignKit.p.mutedText())));
		return DesignKit.wide(DesignKit.pad(x, 7, 10, 7, 10));
	}

	// ---- the MFrag canvas ----

	/** One element of an MFrag; x and y are its centre. */
	record N(String id, DesignKit.Kind kind, String name, String sub, int x, int y) {
		/** A resident whose values are a number: its range has a unit. It gets Core's curve sign. */
		boolean number() {
			return kind == R && sub != null && sub.matches(".*\\d (kW|°C)");
		}

		Rectangle2D box() {
			int w = Math.max(DesignKit.width(DesignKit.font(Font.BOLD, 13f), name), sub == null ? 0 : DesignKit.width(DesignKit.font(Font.PLAIN, 11.5f), sub));
			if (widest && sub != null) { // as wide as in the other language
				w = Math.max(w, DesignKit.width(DesignKit.font(Font.PLAIN, 11.5f), kind == I ? sub.replaceFirst("^de ", "from ") : sub.replaceFirst("(\\+ \\d+) (more|outro)$", "$1 outros")));
			}
			w += number() ? 66 : kind == I ? 58 : kind == DesignKit.Kind.UTILITY ? 120 : 34;
			int h = kind == DesignKit.Kind.UTILITY ? 78 : sub != null ? 50 : kind == V ? 28 : kind == C ? 40 : 38;
			return new Rectangle2D.Double(x - w / 2.0, y - h / 2.0, w, h);
		}
	}

	record Frag(String path, String name, String summary, List<N> nodes, String[][] edges, String selected) {
	}

	static Frag dangerToSelf(String selected) {
		String from = t("from Starship_MFrag", "de Starship_MFrag");
		return new Frag("Starship_MTheory", "DangerToSelf_MFrag", t("1 resident · 2 inputs · 2 context nodes · 3 variables", "1 residente · 2 entradas · 2 nós de contexto · 3 variáveis"),
				List.of(new N("s", V, "isA(s, Starship)", null, 175, 130), new N("st", V, "isA(st, Starship)", null, 365, 130), new N("t", V, "isA(t, TimeStep)", null, 560, 130),
						new N("own", C, "IsOwnStarship(s)", null, 270, 205), new N("not", C, "¬ (s = st)", null, 450, 205), new N("os", I, "OperatorSpecies(st)", from, 235, 315),
						new N("hp", I, "HarmPotential(st, t)", from, 485, 315), new N("DangerToSelf", R, "DangerToSelf(s, t)", "Hi · Low · Medium · Un", 360, 445)),
				new String[][] { { "os", "DangerToSelf" }, { "hp", "DangerToSelf" } }, selected);
	}

	/** How much smaller an MFrag is drawn so that all of it is in the canvas. */
	static double fit(Frag f, int w, int h) {
		double low = f.nodes.stream().mapToDouble(n -> n.box().getMaxY()).max().orElse(0), right = f.nodes.stream().mapToDouble(n -> n.box().getMaxX()).max().orElse(0);
		return Math.min(1, Math.min((w - 40) / right, (h - 84 - 56) / low));
	}

	static JComponent canvas(Frag f) {
		boolean whole = inTab;
		return new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				g.setFont(DesignKit.font(Font.PLAIN, 12f));
				g.setColor(DesignKit.p.mutedText());
				g.drawString(f.path + "  ›", 20, 28);
				g.setFont(DesignKit.font(Font.BOLD, DesignKit.TITLE));
				g.setColor(DesignKit.p.text());
				g.drawString(f.name, 20, 51);
				g.setFont(DesignKit.font(Font.PLAIN, 12f));
				g.setColor(DesignKit.p.mutedText());
				g.drawString(f.summary, 20, 70);
				arrange(g, getWidth() - 20, 30);
				Map<String, N> by = new HashMap<>();
				f.nodes.forEach(n -> by.put(n.id, n));
				apart(f);
				double right = f.nodes.stream().mapToDouble(n -> n.box().getMaxX()).max().orElse(0);
				Graphics2D page = g;
				if (whole) { // it opened at Fit, below its name and above the legend
					double k = fit(f, getWidth(), getHeight());
					g = (Graphics2D) page.create();
					g.translate((getWidth() - right * k) / 2, 76);
					g.scale(k, k);
				}
				g.setStroke(new BasicStroke(1.6f));
				for (String[] e : f.edges) {
					Rectangle2D a = by.get(e[0]).box(), b = by.get(e[1]).box();
					double[] s = DesignKit.leave(a, b.getCenterX(), b.getCenterY()), d = DesignKit.leave(b, a.getCenterX(), a.getCenterY());
					DesignKit.arrow(g, s[0], s[1], d[0], d[1], DesignKit.p.arc(), new BasicStroke(1.7f));
				}
				for (N n : f.nodes) {
					node(g, n, n.id.equals(f.selected));
				}
				g = page;
				if (getHeight() > 400) {
					legend(g, 20, getHeight() - 20);
				}
				zoom(g, getWidth() - 20, getHeight() - 16);
				g.dispose();
			}
		};
	}

	/** Nodes with a colour of their own, by id. The text on it is the one that reads best: Core's {@code CanvasPalette.textOn}. */
	static Map<String, Color> own = Map.of();

	static void node(Graphics2D g, N n, boolean sel) {
		Rectangle2D b = n.box();
		Shape s = DesignKit.shape(n.kind, b.getX(), b.getY(), b.getWidth(), b.getHeight());
		if (sel) {
			g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
			g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(s);
		}
		Color fill = own.getOrDefault(n.id, n.kind.fill());
		g.setColor(fill);
		g.fill(s);
		g.setColor(sel ? DesignKit.p.accent() : n.kind.line());
		g.setStroke(n.kind == I && !sel ? new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, new float[] { 5, 3 }, 0) : new BasicStroke(sel ? 2.2f : 1.5f));
		g.draw(s);
		double y = b.getCenterY() + (n.sub == null ? 4.5 : -2) + (n.kind == C ? 3 : 0);
		if (n.number()) {
			bell(g, b.getX() + 10, b.getCenterY() + 8, 22, 15, sel ? DesignKit.p.accent() : R.line());
			b.setFrame(b.getX() + 28, b.getY(), b.getWidth() - 28, b.getHeight()); // the words are centred beside it
		}
		g.setColor(DesignKit.p.textOn(fill));
		g.setFont(DesignKit.font(n.kind == R || n.kind == DesignKit.Kind.DECISION || n.kind == DesignKit.Kind.UTILITY ? Font.BOLD : Font.PLAIN, 13f));
		g.drawString(n.name, (float) (b.getCenterX() - g.getFontMetrics().stringWidth(n.name) / 2.0), (float) y);
		if (n.sub != null) {
			g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
			g.setColor(own.containsKey(n.id) ? DesignKit.p.textOn(fill) : DesignKit.p.mutedText());
			g.drawString(n.sub, (float) (b.getCenterX() - g.getFontMetrics().stringWidth(n.sub) / 2.0), (float) y + 16);
		}
	}

	/** Core's sign for a node whose values are a number. */
	static void bell(Graphics2D g, double x, double y, double w, double h, Color c) {
		Path2D b = new Path2D.Double();
		for (int i = 0; i <= 24; i++) {
			double z = (i - 12) / 4.2, yy = y - h * Math.exp(-z * z / 2);
			if (i == 0) {
				b.moveTo(x, yy);
			} else {
				b.lineTo(x + w * i / 24, yy);
			}
		}
		g.setColor(c);
		g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(b);
	}

	static Icon bellIcon() {
		return DesignKit.icon(20, 16, g -> bell(g, 1, 13, 18, 11, R.line()));
	}

	static void legend(Graphics2D g, int x, int y) {
		Object[][] k = { { R, t("Resident: defined here", "Residente: definido aqui") }, { I, t("Input: a copy of a resident", "Entrada: uma cópia") }, { C, t("Context: a condition", "Contexto: condição") },
				{ V, t("Variable", "Variável") } };
		g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
		for (Object[] e : k) {
			DesignKit.glyph((DesignKit.Kind) e[0]).paintIcon(null, g, x, y - 11);
			g.setColor(DesignKit.p.mutedText());
			g.drawString((String) e[1], x + 24, y);
			x += 32 + g.getFontMetrics().stringWidth((String) e[1]);
		}
	}

	/** The button that puts the nodes in rows. It's in the MFrag's title line, so it never covers a node. */
	static void arrange(Graphics2D g, int right, int top) {
		String name = t("Arrange", "Organizar");
		Font font = DesignKit.font(Font.PLAIN, 13f);
		int w = DesignKit.width(font, name) + 24;
		RoundRectangle2D r = new RoundRectangle2D.Double(right - w, top, w, 28, 14, 14);
		g.setColor(DesignKit.panel());
		g.fill(r);
		g.setColor(DesignKit.outline());
		g.setStroke(new BasicStroke(1f));
		g.draw(r);
		g.setColor(DesignKit.p.text());
		g.setFont(font);
		g.drawString(name, right - w + 12, top + 19);
	}

	/** No picture may show a node over another: at least 16 px are free between any two. */
	static void apart(Frag f) {
		for (N a : f.nodes) {
			Rectangle2D near = a.box();
			near.setFrame(near.getX() - 16, near.getY() - 16, near.getWidth() + 32, near.getHeight() + 32);
			for (N b : f.nodes) {
				if (a != b && near.intersects(b.box())) {
					System.err.println("error: " + f.name + ": " + a.name + " is too close to " + b.name);
				}
			}
		}
	}

	static void zoom(Graphics2D g, int right, int bottom) {
		int w = DesignKit.pt ? 116 : 92;
		RoundRectangle2D r = new RoundRectangle2D.Double(right - w, bottom - 26, w, 28, 14, 14);
		g.setColor(DesignKit.panel());
		g.fill(r);
		g.setColor(DesignKit.p.nodeBorder());
		g.setStroke(new BasicStroke(1f));
		g.draw(r);
		g.setColor(DesignKit.p.text());
		g.setFont(DesignKit.font(Font.PLAIN, 13f));
		g.drawString("−", right - w + 12, bottom - 7);
		g.drawString("+", right - w + 36, bottom - 7);
		g.drawString(t("Fit", "Ajustar"), right - w + 62, bottom - 7);
	}

	// ---- the table editor, docked under the MFrag ----

	static JComponent withTable() {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(canvas(new Frag("Starship_MTheory", "DangerToSelf_MFrag", "", List.of(new N("os", I, "OperatorSpecies(st)", t("from Starship_MFrag", "de Starship_MFrag"), 235, 115),
				new N("hp", I, "HarmPotential(st, t)", t("from Starship_MFrag", "de Starship_MFrag"), 485, 115), new N("DangerToSelf", R, "DangerToSelf(s, t)", "Hi · Low · Medium · Un", 360, 210)),
				new String[][] { { "os", "DangerToSelf" }, { "hp", "DangerToSelf" } }, "DangerToSelf")));
		JPanel d = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		DesignKit.edge(d, 1, 0, 0, 0);
		JLabel ok = DesignKit.text(t("✓ No problems", "✓ Sem problemas"), Font.PLAIN, 12.5f, DesignKit.p.isDarkPalette() ? DesignKit.p.evidence() : new Color(0x15803D));
		d.add(DesignKit.pad(DesignKit.row(8, DesignKit.section(t("Table of DangerToSelf(s, t)", "Tabela de DangerToSelf(s, t)")), DesignKit.gap(1), ok, DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")),
				DesignKit.primary(t("Apply", "Aplicar"))), 8, 14, 8, 14), BorderLayout.NORTH);
		d.add(new Script());
		JComponent insert = DesignKit.column(DesignKit.tabs(0, t("Insert", "Inserir"), t("Check", "Verificação")), DesignKit.gap(8), DesignKit.caption(t("Parents", "Pais")), DesignKit.item(-6, DesignKit.glyph(I), "HarmPotential", null, false),
				DesignKit.item(-6, DesignKit.glyph(I), "OperatorSpecies", null, false), DesignKit.gap(6), DesignKit.caption(t("States of this node", "Estados deste nó")), DesignKit.gap(4),
				DesignKit.row(4, DesignKit.chip("Hi"), DesignKit.chip("Low"), DesignKit.chip("Medium"), DesignKit.chip("Un"), DesignKit.push()), DesignKit.gap(10), DesignKit.caption(t("Conditions", "Condições")), DesignKit.gap(4),
				DesignKit.row(4, DesignKit.chip("if any"), DesignKit.chip("if all"), DesignKit.chip("else"), DesignKit.push()), DesignKit.gap(10), DesignKit.caption(t("Functions", "Funções")), DesignKit.gap(4),
				DesignKit.row(4, DesignKit.chip("CARDINALITY"), DesignKit.chip("MIN"), DesignKit.chip("MAX"), DesignKit.push()));
		d.add(DesignKit.pad(DesignKit.width(insert, 216), 4, 12, 10, 12), BorderLayout.EAST);
		x.add(DesignKit.pref(d, 1, 372), BorderLayout.SOUTH);
		return x;
	}

	/** The same script in the new table language, as the design note translates it. The column beside it says what the check found. */
	static JComponent withNewTable() {
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(canvas(new Frag("Starship_MTheory", "DangerToSelf_MFrag", "", List.of(new N("os", I, "OperatorSpecies(st)", t("from Starship_MFrag", "de Starship_MFrag"), 235, 115),
				new N("hp", I, "HarmPotential(st, t)", t("from Starship_MFrag", "de Starship_MFrag"), 485, 115), new N("DangerToSelf", R, "DangerToSelf(s, t)", "Hi · Low · Medium · Un", 360, 210)),
				new String[][] { { "os", "DangerToSelf" }, { "hp", "DangerToSelf" } }, "DangerToSelf")));
		JPanel d = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		DesignKit.edge(d, 1, 0, 0, 0);
		d.add(DesignKit.pad(DesignKit.row(8, DesignKit.section(t("Table of DangerToSelf(s, t)", "Tabela de DangerToSelf(s, t)")), DesignKit.gap(1), DesignKit.text(t("New language · 1 thing to know", "Linguagem nova · 1 aviso"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(),
				DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Apply", "Aplicar"))), 8, 14, 8, 14), BorderLayout.NORTH);
		d.add(new Script(Script.NEW, 8, 21));
		long four = 4 * 18L * 18 * 18 * 18; // four states; each of the four other ships has 6 species and 3 kinds of harm
		JComponent check = DesignKit.column(DesignKit.tabs(1, t("Insert", "Inserir"), t("Check", "Verificação")), DesignKit.gap(10), DesignKit.strong(t("✓ The same table", "✓ A mesma tabela")), DesignKit.gap(2),
				say(t("Old and new script give the same numbers for the evidence loaded now.", "O script antigo e o novo dão os mesmos números para as evidências carregadas agora.")), DesignKit.gap(12), DesignKit.strong(t("! Line 21 can differ later", "! A linha 21 pode mudar depois")), DesignKit.gap(2),
				say(t("If a ship lacks one of the two parents, the new script leaves that ship out.", "Se uma nave não tiver um dos dois pais, o script novo deixa essa nave de fora.")), DesignKit.gap(3), DesignKit.link(t("Go to line 21", "Ir para a linha 21")), DesignKit.gap(12),
				DesignKit.strong(t("How it is calculated", "Como é calculado")), DesignKit.gap(2),
				say(t("It goes through the entities of type Starship one at a time. As one table, 4 of them would need %,d numbers.", "Passa pelas entidades do tipo Starship uma por vez. Em uma só tabela, 4 delas precisariam de %,d números.").formatted(four)), DesignKit.gap(12), DesignKit.link(t("Show the old script", "Mostrar o script antigo")));
		d.add(DesignKit.pad(DesignKit.width(check, 232), 4, 12, 10, 12), BorderLayout.EAST);
		x.add(DesignKit.pref(d, 1, 372), BorderLayout.SOUTH);
		return x;
	}

	static JComponent say(String s) {
		return DesignKit.wrapped(s, 160, DesignKit.CAPTION, DesignKit.p.mutedText());
	}

	/** Loading a file whose values contradict the ones in the model. Nothing has been loaded yet. */
	static JComponent clash() {
		JComponent base = editor(star(), 0, findingsTab(), canvas(dangerToSelf(null)), findingInspector("Cruiser", "Frigate"), t("Loading KnowledgeBase_Situation1.plm…", "Carregando KnowledgeBase_Situation1.plm…"));
		JPanel dlg = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		dlg.setBorder(BorderFactory.createLineBorder(DesignKit.outline()));
		JComponent rows = MebnLearningMockups.table(new int[] { 190, 130, 130 }, 32, -1, new String[] { t("Observation", "Observação"), t("Here now", "Aqui agora"), t("In the file", "No arquivo") }, new Object[] { "StarshipClass(ST1)", "Cruiser", "Freighter" },
				new Object[] { "StarshipClass(ST2)", "Frigate", "WarBird" });
		dlg.add(DesignKit.pad(DesignKit.column(DesignKit.section(t("2 observations have another value in the file", "2 observações têm outro valor no arquivo")), DesignKit.gap(6),
				DesignKit.wrapped(t("Which values do you want? The other 34 observations in KnowledgeBase_Situation1.plm are loaded either way.", "Quais valores você quer? As outras 34 observações de KnowledgeBase_Situation1.plm são carregadas de qualquer forma."), 370, DesignKit.BODY, DesignKit.p.mutedText()),
				DesignKit.gap(14), rows, DesignKit.gap(12), DesignKit.wrapped(t("Using the file's values replaces the ones here. This can't be undone.", "Usar os valores do arquivo substitui os daqui. Isto não pode ser desfeito."), 370, DesignKit.BODY, DesignKit.p.mutedText())), 16, 18, 10, 18));
		dlg.add(DesignKit.pad(DesignKit.edge(DesignKit.row(8, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.push(), DesignKit.button(t("Use the file's values", "Usar os do arquivo")), DesignKit.primary(t("Keep the values here", "Manter os daqui"))), 1, 0, 0, 0), 12, 18, 14, 18), BorderLayout.SOUTH);
		return over(base, dlg, (W - 530) / 2, (H - 284) / 2, 530, 284, true);
	}

	/** A number as a resident node: the machine of Core's numeric nodes page, for any machine m. */
	static JComponent number() {
		Doc d = new Doc("Machines — machines.ubf", t("Knowledge base: empty", "Base: vazia"), null, null);
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(canvas(new Frag("Machines", "Heat_MFrag", "", List.of(new N("m", V, "isA(m, Machine)", null, 610, 110), new N("f", R, "Faulty(m)", "true · false", 190, 115), new N("l", R, "Load(m)", t("0 to 100 kW", "0 a 100 kW"), 400, 115),
				new N("t", R, "Temperature(m)", t("0 to 200 °C", "0 a 200 °C"), 295, 215), new N("a", R, "Alarm(m)", "on · off", 560, 215)), new String[][] { { "f", "t" }, { "l", "t" }, { "t", "a" } }, "t")));
		JPanel c = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		DesignKit.edge(c, 1, 0, 0, 0);
		c.add(DesignKit.pad(DesignKit.row(8, DesignKit.section(t("Distribution of Temperature(m)", "Distribuição de Temperature(m)")), DesignKit.gap(1), DesignKit.text(t("✓ Kept between 0 and 200 °C", "✓ Fica entre 0 e 200 °C"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(),
				DesignKit.link(t("As text", "Como texto")), DesignKit.gap(1), DesignKit.text("✕", Font.PLAIN, 13f, DesignKit.p.mutedText())), 12, 14, 8, 14), BorderLayout.NORTH);
		JComponent lines = DesignKit.column(line(DesignKit.caption(t("When", "Quando")), DesignKit.caption(t("Shape", "Forma")), DesignKit.caption(t("Average", "Média")), DesignKit.caption(t("Std. dev.", "Desvio"))), DesignKit.gap(4),
				line(DesignKit.combo("Faulty(m) = true"), DesignKit.combo("Normal"), DesignKit.field("95", ""), DesignKit.field("10", "")), DesignKit.gap(8),
				line(DesignKit.body(t("Otherwise", "Senão")), DesignKit.combo("Normal"), DesignKit.field("40 + 0.5 * Load(m)", ""), DesignKit.field("5", "")), DesignKit.gap(10), DesignKit.link(t("Add a case", "Adicionar um caso")), DesignKit.gap(12),
				DesignKit.wrapped(t("The first line that matches is used. Nodes are written with their arguments, so it is clear which machine is meant.", "Vale a primeira linha que combina. Os nós são escritos com seus argumentos, para ficar claro de qual máquina se fala."), 330, DesignKit.CAPTION, DesignKit.p.mutedText()));
		c.add(DesignKit.pad(lines, 4, 14, 10, 14));
		JComponent plot = MebnLearningMockups.draw(200, 150, g -> {
			hill(g, 95, 10, R.line(), t("faulty", "com defeito"));
			hill(g, 70, 5, DesignKit.p.accent(), t("otherwise", "senão"));
			g.setColor(DesignKit.outline());
			g.fill(new Rectangle2D.Double(0, 110, 200, 1.2));
			g.setFont(DesignKit.font(Font.PLAIN, 11f));
			g.setColor(DesignKit.p.mutedText());
			for (int v : new int[] { 40, 70, 95, 130 }) {
				String n = "" + v;
				int w = g.getFontMetrics().stringWidth(n);
				g.drawString(n, (float) Math.max(0, Math.min(200 - w, (v - 40) * 200 / 90. - w / 2.)), 125);
			}
			g.drawString(t("when Load(m) is 60 kW", "quando Load(m) é 60 kW"), 34, 143);
		});
		c.add(DesignKit.pad(DesignKit.width(DesignKit.column(plot), 218), 4, 0, 10, 14), BorderLayout.EAST);
		x.add(DesignKit.pref(c, 1, 260), BorderLayout.SOUTH);
		JComponent side = side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "Machines", "1 MFrag", false), fold("Heat_MFrag", true, false), DesignKit.item(24, DesignKit.glyph(R), "Faulty(m)", null, false),
				DesignKit.item(24, bellIcon(), "Load(m)", null, false), DesignKit.item(24, bellIcon(), "Temperature(m)", null, true), DesignKit.item(24, DesignKit.glyph(R), "Alarm(m)", null, false)));
		JComponent ins = inspector(R, t("Resident node", "Nó residente"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field("Temperature", ""), DesignKit.gap(16), head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")), DesignKit.gap(6), pair("m", "Machine"), DesignKit.gap(16),
				head(t("Values", "Valores"), t("Edit…", "Editar…")), DesignKit.gap(4), DesignKit.body(t("A number, 0 to 200 °C", "Um número, 0 a 200 °C")), DesignKit.gap(16), head(t("Depends on", "Depende de"), null), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(R), "Faulty(m)", null, false),
				DesignKit.item(-8, bellIcon(), "Load(m)", null, false), DesignKit.gap(12), head(t("Distribution", "Distribuição"), null), DesignKit.gap(4), DesignKit.text(t("Normal, in 2 cases", "Normal, em 2 casos"), Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), DesignKit.gap(8),
				DesignKit.row(8, DesignKit.button(t("Edit distribution", "Editar distribuição")), DesignKit.push()), DesignKit.gap(16), head(t("Accuracy", "Precisão"), t("Change…", "Mudar…")), DesignKit.gap(4), DesignKit.text(t("32 calculation steps", "32 passos de cálculo"), Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), DesignKit.gap(16), appearance());
		return editor(d, 0, side, x, ins, t("Ready.", "Pronto."));
	}

	static JComponent line(JComponent when, JComponent shape, JComponent average, JComponent sd) {
		return DesignKit.row(8, DesignKit.fixed(when, 152), DesignKit.fixed(shape, 90), DesignKit.fixed(average, 130), DesignKit.fixed(sd, 46), DesignKit.push());
	}

	/** One normal curve on a scale from 40 to 130; both have the same area. */
	static void hill(Graphics2D g, double mean, double sd, Color line, String name) {
		Path2D c = new Path2D.Double();
		c.moveTo(0, 110);
		for (int i = 0; i <= 200; i++) {
			double z = (40 + i * 90 / 200. - mean) / sd;
			c.lineTo(i, 110 - 85 * 5 / sd * Math.exp(-z * z / 2));
		}
		c.lineTo(200, 110);
		g.setColor(DesignKit.alpha(line, 45));
		g.fill(c);
		g.setColor(line);
		g.setStroke(new BasicStroke(1.7f));
		g.draw(c);
		g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
		g.setColor(DesignKit.p.text());
		g.drawString(name, (float) ((mean - 40) * 200 / 90 - (sd < 6 ? 24 : 10)), (float) (110 - 85 * 5 / sd - 6));
	}

	/** The start of the script StarTrek.ubf holds for DangerToSelf, coloured; and the same in the new language. */
	static class Script extends JComponent {
		/** From its line 8 on; lines 1 to 7 are the marker, three counts and three numbers made from them. */
		static final String[] NEW = { "case {", "  c >= 1 -> { Un: unC, Hi: (1 - unC) * 0.80,", "    Medium: (1 - unC) * 0.20, Low: 0 };", "  r >= 1 -> { Un: unR, Hi: (1 - unR) * 0.60,", "    Medium: (1 - unR) * 0.30, Low: (1 - unR) * 0.10 };",
				"  u >= 1 -> { Hi: hiU, Un: 0.50 - hiU,", "    Medium: hiU, Low: 0.50 - hiU };", "  any { st : OperatorSpecies(st) = Klingon", "      and HarmPotential(st, t) } -> {", "    Un: 0.10, Hi: 0.15, Medium: 0.15, Low: 0.60 };",
				"  any { st : OperatorSpecies(st) = Friend", "      and HarmPotential(st, t) } -> {", "    Medium: 0.01, Low: 0.99 };", "  any { st : HarmPotential(st, t) = false } -> {", "    Medium: 0.01, Low: 0.99 };", "  any { st : OperatorSpecies(st) = Absurd",
				"      or HarmPotential(st, t) = absurd } -> {", "    Medium: 0.01, Low: 0.99 };" };
		final String[] lines;
		final int first, marked;

		Script() {
			this(LINES, 1, -1);
		}

		/** @param marked the line the check speaks of, or -1 */
		Script(String[] lines, int first, int marked) {
			this.lines = lines;
			this.first = first;
			this.marked = marked;
		}

		static final String[] LINES = { "if any st have ( OperatorSpecies = Cardassian", "      & HarmPotential = true ) [", "  Un = .90 + MIN( .10 ; .025 * CARDINALITY (st) ) ,", "  Hi = ( 1 - Un ) * .80 ,",
				"  Medium = ( 1 - Un ) * .20 ,", "  Low = 0", "] else if any st have ( OperatorSpecies = Romulan", "      & HarmPotential = true ) [", "  Un = .70 + MIN( .30 ; .03 * CARDINALITY (st) ) ,", "  Hi = ( 1 - Un ) * .60 ,",
				"  Medium = ( 1 - Un ) * .30 ,", "  Low = ( 1 - Un ) * .10", "] else if any st have ( OperatorSpecies = Unknown", "      & HarmPotential = true ) [", "  Hi = .50 - MIN (.20 ; .02 * CARDINALITY (st) ) ,", "  Un = ( .50 - Hi ) ,",
				"  Medium = .50 - MIN (.20 ; .02 * CARDINALITY (st) ) ,", "  Low = (.50 - Medium)", "] else if any st have ( OperatorSpecies = Klingon", "      & HarmPotential = true ) [" };

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = DesignKit.aa(g0);
			g.setColor(DesignKit.p.canvas());
			g.fillRect(0, 0, getWidth(), getHeight());
			Font f = DesignKit.mono(11f);
			g.setFont(f);
			FontMetrics m = g.getFontMetrics();
			int number = first - 1;
			for (int i = 0; i < lines.length; i++) {
				int y = 20 + i * 18;
				String n = lines[i].startsWith("      ") ? "" : "" + ++number; // a wrapped line has no number
				if (number == marked) {
					g.setColor(DesignKit.alpha(DesignKit.Kind.RESIDENT.line(), 50));
					g.fillRect(0, y - 13, getWidth(), 18);
				}
				g.setColor(DesignKit.p.mutedText());
				g.drawString(n, 28 - m.stringWidth(n), y);
				int x = 40;
				for (String w : lines[i].split("(?<=\\W)|(?=\\W)")) {
					g.setColor(w.matches("if|any|all|have|else|let|case|count|and|or|lpd2") ? DesignKit.Kind.DECISION.line() : w.matches("CARDINALITY|MIN|MAX|min|max") ? DesignKit.p.accent()
							: w.matches("Un|Hi|Medium|Low") ? DesignKit.Kind.RESIDENT.line() : w.matches("OperatorSpecies|HarmPotential") ? DesignKit.Kind.VARIABLE.line() : DesignKit.p.text());
					g.setFont(w.matches("if|any|all|have|else|let|case|count|and|or|lpd2") ? f.deriveFont(Font.BOLD) : f);
					g.drawString(w, x, y);
					x += g.getFontMetrics().stringWidth(w);
				}
			}
			g.dispose();
		}
	}

	// ---- results ----

	static final Object[][] ANSWER = { { "Hi", .13914, .151101 }, { "Low", .0437158, .05851 }, { "Medium", .0713592, .0800567 }, { "Un", .745785, .710332 } };

	/** One row of the evidence list: Core's check mark, the node and its value; × only for what the user added here. */
	static JComponent seen(String name, String value, boolean added) {
		return DesignKit.item(-4, DesignKit.icon(18, 14, g -> {
			g.setColor(DesignKit.p.evidence());
			g.fill(new Ellipse2D.Double(2.5, .5, 13, 13));
			g.setColor(DesignKit.panel());
			g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			Path2D p = new Path2D.Double();
			p.moveTo(6, 7.2);
			p.lineTo(8.2, 9.4);
			p.lineTo(12.2, 4.8);
			g.draw(p);
		}), name, added ? value + "   ×" : value, false);
	}

	/**
	 * The answer in Core's layout: evidence and nodes on the left, the asked node on the right.
	 *
	 * @param added the user has observed HarmPotential(ST3, T0) = false in the network
	 */
	static JComponent results(boolean added) {
		int now = added ? 2 : 1;
		JPanel bars = new JPanel() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				for (int i = 0; i < ANSWER.length; i++) {
					double v = (Double) ANSWER[i][now], before = (Double) ANSWER[i][1];
					boolean top = v > .5;
					g.setFont(DesignKit.font(top ? Font.BOLD : Font.PLAIN, 13f));
					g.setColor(DesignKit.p.text());
					g.drawString((String) ANSWER[i][0], 0, 14 + i * 36);
					String n = DesignKit.percent(v);
					g.drawString(n, getWidth() - g.getFontMetrics().stringWidth(n), 14 + i * 36);
					g.setColor(DesignKit.p.divider());
					g.fill(new RoundRectangle2D.Double(0, 20 + i * 36, getWidth(), 7, 7, 7));
					g.setColor(DesignKit.bar(top));
					g.fill(new RoundRectangle2D.Double(0, 20 + i * 36, getWidth() * v, 7, 7, 7));
					if (added) {
						g.setColor(DesignKit.p.text());
						g.fill(new Rectangle2D.Double(getWidth() * before - 1, 17 + i * 36, 2, 13));
					}
				}
				if (added) {
					g.fill(new Rectangle2D.Double(1, 148, 2, 11));
					g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
					g.setColor(DesignKit.p.mutedText());
					g.drawString(t("before what you added", "antes do que você adicionou"), 9f, 158f);
				}
				g.dispose();
			}
		};
		bars.setOpaque(false);
		bars.setPreferredSize(new Dimension(220, added ? 164 : 144));
		DesignKit.wide(bars);
		List<JComponent> a = new ArrayList<>(List.of(DesignKit.section("DangerToSelf(ST0, T0)"), DesignKit.gap(12), bars, DesignKit.gap(8)));
		if (added) {
			a.addAll(List.of(DesignKit.wrapped(t("Your observation lowered <b>Un</b> from 74.6% to 71.0%.", "Sua observação reduziu <b>Un</b> de 74,6% para 71,0%."), 186, 12.5f, DesignKit.p.text()), DesignKit.gap(12)));
		}
		a.addAll(List.of(DesignKit.row(8, DesignKit.button(t("Ask again…", "Perguntar de novo…")), DesignKit.button(t("Copy", "Copiar")), DesignKit.push()), DesignKit.gap(20), head(t("Depends on", "Depende de"), t("Open its MFrag", "Abrir a MFrag")), DesignKit.gap(4)));
		String[][] on = { { "HarmPotential(ST1, T0)", "false 95.0%" }, { "HarmPotential(ST2, T0)", "true 100.0%" }, { "HarmPotential(ST3, T0)", added ? "false ✓" : "true 61.2%" }, { "HarmPotential(ST4, T0)", "true 90.8%" } };
		for (String[] n : on) {
			a.add(DesignKit.item(-8, null, n[0], DesignKit.pt ? n[1].replace('.', ',') : n[1], false));
		}
		a.addAll(List.of(DesignKit.row(0, DesignKit.link(t("Show all 8", "Mostrar os 8")), DesignKit.push())));
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption(added ? "19" : "18")), DesignKit.gap(8)));
		if (added) {
			c.addAll(List.of(DesignKit.row(0, DesignKit.caption(t("Added here", "Adicionadas aqui")), DesignKit.push(), DesignKit.link(t("Clear what I added", "Limpar o que adicionei"))), DesignKit.gap(2), seen("HarmPotential(ST3, T0)", "false", true), DesignKit.gap(10)));
		}
		c.addAll(List.of(DesignKit.caption(t("From the knowledge base", "Da base de conhecimento")), DesignKit.gap(2), seen("CloakMode(ST1)", "false", false), seen("CloakMode(ST2)", "true", false), seen("CloakMode(ST4)", "true", false),
				seen("StarshipClass(ST1)", "Freighter", false), DesignKit.gap(2), DesignKit.row(0, DesignKit.link(t("Show all 18", "Mostrar as 18")), DesignKit.push()), DesignKit.gap(18), DesignKit.section(t("Nodes", "Nós")), DesignKit.gap(8),
				DesignKit.search(t("Filter 41 nodes", "Filtrar 41 nós")), DesignKit.gap(6)));
		for (String[] n : new String[][] { { "CloakMode(ST3)", added ? "false 81.4%" : "false 61.0%" }, { "DangerToSelf(ST0, T0)", added ? "Un 71.0%" : "Un 74.6%" }, { "HarmPotential(ST1, T0)", "false 95.0%" }, { "HarmPotential(ST2, T0)", "true 100.0%" }, { "HarmPotential(ST4, T0)", "true 90.8%" } }) {
			c.add(DesignKit.item(-4, null, n[0], DesignKit.pt ? n[1].replace('.', ',') : n[1], n[0].startsWith("DangerToSelf")));
		}
		JPanel left = DesignKit.panel(new BorderLayout());
		left.add(DesignKit.pad(DesignKit.all(c), 14, 12, 10, 12));
		Object[][][] species = { { { "Cardassian", .235728 }, { "Friend", .203089 }, { "Klingon", .158342 }, { "Romulan", .148704 }, { "Unknown", .254138 } },
				{ { "Cardassian", 0.0 }, { "Friend", 0.0 }, { "Klingon", .158345 }, { "Romulan", .840866 }, { "Unknown", .000788804 } },
				added ? new Object[][] { { "Absurd", .000182977 }, { "Cardassian", .218302 }, { "Friend", .287609 }, { "Klingon", .158566 }, { "Romulan", .209769 }, { "Unknown", .125572 } }
						: new Object[][] { { "Absurd", .0000709759 }, { "Cardassian", .176781 }, { "Friend", .197981 }, { "Klingon", .233766 }, { "Romulan", .321824 }, { "Unknown", .069577 } },
				{ { "Cardassian", 0.0 }, { "Friend", 0.0 }, { "Klingon", .289401 }, { "Romulan", .708223 }, { "Unknown", .00237561 } } };
		double[][] harm = { { .05, .95 }, { 1, 0 }, added ? new double[] { 0, 1 } : new double[] { .612104, .387896 }, { .908063, .0919366 } };
		JComponent net = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				int up = Math.max(0, 616 - getHeight()); // a lower window moves the network up
				g.translate(0, -up);
				int w = 172, gap = 12, x0 = (getWidth() - 4 * w - 3 * gap) / 2;
				double qx = getWidth() / 2.0 - 110, qy = 482;
				for (int i = 0; i < 4; i++) {
					double x = x0 + i * (w + gap);
					double to = qx + 32 + i * 52;
					Path2D c = new Path2D.Double();
					// the species card's arc passes beside the harm card below it
					double side = x + (i < 2 ? w + gap / 2.0 : -gap / 2.0);
					c.moveTo(x + (i < 2 ? w - 24 : 24), 219 + (species[i].length - 5) * 19);
					c.curveTo(side, 245, side, 280, side, 330);
					c.curveTo(side, 440, to - (i < 2 ? 11 : -11), 440, to - (i < 2 ? 11 : -11), qy - 8);
					g.setColor(DesignKit.p.arc());
					g.setStroke(new BasicStroke(1.5f));
					g.draw(c);
					DesignKit.head(g, to - (i < 2 ? 11 : -11), qy - 1, Math.PI / 2, DesignKit.p.arc());
					Path2D h = new Path2D.Double();
					h.moveTo(x + w / 2.0, 378);
					h.curveTo(x + w / 2.0, 440, to + (i < 2 ? 8 : -8), 425, to + (i < 2 ? 8 : -8), qy - 8);
					g.draw(h);
					DesignKit.head(g, to + (i < 2 ? 8 : -8), qy - 1, Math.PI / 2, DesignKit.p.arc());
				}
				for (int i = 0; i < 4; i++) {
					double x = x0 + i * (w + gap);
					DesignKit.beliefCard(g, x, 86, w, "OperatorSpecies(ST" + (i + 1) + ")", species[i], false, false);
					DesignKit.beliefCard(g, x, 300, w, "HarmPotential(ST" + (i + 1) + ", T0)", new Object[][] { { "true", harm[i][0] }, { "false", harm[i][1] } }, false, false);
				}
				DesignKit.beliefCard(g, qx, qy, 220, "DangerToSelf(ST0, T0)", java.util.Arrays.stream(ANSWER).map(r -> new Object[] { r[0], r[now] }).toArray(Object[][]::new), true, false);
				if (added) {
					double x = x0 + 2 * (w + gap);
					g.setColor(DesignKit.p.evidence());
					g.setStroke(new BasicStroke(2.2f));
					g.draw(new RoundRectangle2D.Double(x, 300, w, 76, 16, 16));
					g.setColor(DesignKit.alpha(DesignKit.p.evidence(), 34));
					g.fill(new Rectangle2D.Double(x + 1, 353, w - 2, 19));
					g.setColor(DesignKit.p.evidence());
					g.fill(new RoundRectangle2D.Double(x + w - 47, 359, 36, 6, 6, 6));
				}
				g.translate(0, up);
				zoom(g, getWidth() - 20, getHeight() - 16);
				g.dispose();
			}
		};
		net.setLayout(null);
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(8, DesignKit.body(t("Show", "Mostrar")), DesignKit.fixed(DesignKit.combo(t("The answer and its parents", "A resposta e seus pais")), 210),
				DesignKit.caption(t("9 of 41 nodes", "9 de 41 nós")), DesignKit.push(), DesignKit.button(t("Save network…", "Salvar rede…")), DesignKit.button(t("Save as picture…", "Salvar como imagem…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 7, 14, 7, 14);
		JPanel centre = DesignKit.panel(new BorderLayout());
		centre.add(tools, BorderLayout.NORTH);
		centre.add(net);
		return editor(star(), 2, left, centre, inspector(R, t("Answer", "Resposta"), a.toArray(new JComponent[0])), added ? t("HarmPotential(ST3, T0) observed as false.", "HarmPotential(ST3, T0) observado como false.") : t("Built from 36 observations: 41 nodes, 68 arcs.", "Construída com 36 observações: 41 nós, 68 arcos."));
	}

	// ---- the whole MTheory ----

	static JComponent map() {
		Object[][] f = { { "Zone_MFrag", 60, 60, new String[] { "ZoneNature(z)", "ZoneFShips(z)", "ZoneEShips(z)", "ZoneMD(z, t)" } },
				{ "Starship_MFrag", 385, 45, new String[] { "OperatorSpecies(st)", "StarshipClass(st)", "DistFromOwn(st, t)", "HarmPotential(st, t)", "CloakMode(st)" } },
				{ "DangerToSelf_MFrag", 740, 30, new String[] { "DangerToSelf(s, t)" } }, { "DangerToOthers_MFrag", 740, 150, new String[] { "DangerToOthers(s, t)" } },
				{ "StarshipExistence_MFrag", 60, 320, new String[] { "ItExists(st)" } }, { "SensorReport_MFrag", 740, 290, new String[] { "SRClass(sr, t)", "SRDistance(sr, t)" } },
				{ "StarshipData_MFrag", 60, 480, new String[] { "StarshipZone(st)", "IsOwnStarship(st)" } }, { "SRData_MFrag", 385, 480, new String[] { "Subject(sr)" } } };
		JComponent c = new JComponent() {
			Rectangle2D box(int i) {
				return new Rectangle2D.Double((Integer) f[i][1], (Integer) f[i][2], 232, 42 + 27 * ((String[]) f[i][3]).length);
			}

			void link(Graphics2D g, int a, double ya, int b, double yb, boolean back, String label) {
				Rectangle2D s = box(a), d = box(b);
				double x1 = back ? s.getX() : s.getMaxX(), x2 = back ? d.getMaxX() : d.getX(), y1 = s.getY() + ya, y2 = d.getY() + yb;
				Path2D q = new Path2D.Double();
				q.moveTo(x1, y1);
				q.curveTo((x1 + x2) / 2, y1, (x1 + x2) / 2, y2, x2 + (back ? 8 : -8), y2);
				g.setColor(DesignKit.p.arc());
				g.setStroke(new BasicStroke(1.7f));
				g.draw(q);
				DesignKit.head(g, x2 + (back ? 1 : -1), y2, back ? Math.PI : 0, DesignKit.p.arc());
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				link(g, 0, 70, 1, 50, false, null);
				link(g, 1, 155, 0, 135, true, null);
				link(g, 1, 45, 2, 45, false, null);
				link(g, 1, 90, 3, 45, false, null);
				link(g, 1, 130, 5, 40, false, null);
				g.setColor(DesignKit.p.arc());
				g.setStroke(new BasicStroke(1.7f));
				Rectangle2D z = box(0), e = box(4), r = box(5);
				DesignKit.arrow(g, z.getCenterX(), z.getMaxY(), e.getCenterX(), e.getY(), DesignKit.p.arc(), new BasicStroke(1.7f));
				Path2D q = new Path2D.Double();
				q.moveTo(e.getMaxX(), e.getY() + 45);
				q.curveTo(e.getMaxX() + 200, e.getY() + 45, r.getX() - 200, r.getY() + 72, r.getX() - 8, r.getY() + 72);
				g.draw(q);
				DesignKit.head(g, r.getX() - 1, r.getY() + 72, 0, DesignKit.p.arc());
				for (int i = 0; i < f.length; i++) {
					Rectangle2D b = box(i);
					RoundRectangle2D rr = new RoundRectangle2D.Double(b.getX(), b.getY(), b.getWidth(), b.getHeight(), 20, 20);
					boolean sel = i == 1;
					if (sel) {
						g.setColor(DesignKit.alpha(DesignKit.p.accent(), 60));
						g.setStroke(new BasicStroke(8f));
						g.draw(rr);
					}
					g.setColor(DesignKit.panel());
					g.fill(rr);
					g.setColor(sel ? DesignKit.p.accent() : DesignKit.outline());
					g.setStroke(new BasicStroke(sel ? 2f : 1.3f));
					g.draw(rr);
					g.setFont(DesignKit.font(Font.BOLD, 14f));
					g.setColor(DesignKit.p.text());
					g.drawString((String) f[i][0], (float) b.getX() + 14, (float) b.getY() + 24);
					g.setFont(DesignKit.font(Font.PLAIN, 12.5f));
					String[] n = (String[]) f[i][3];
					for (int k = 0; k < n.length; k++) {
						DesignKit.glyph(R).paintIcon(null, g, (int) b.getX() + 14, (int) b.getY() + 38 + k * 27);
						g.setColor(DesignKit.p.text());
						g.drawString(n[k], (float) b.getX() + 40, (float) b.getY() + 50 + k * 27);
					}
				}
				g.setFont(DesignKit.font(Font.PLAIN, 12f));
				g.setColor(DesignKit.p.mutedText());
				g.drawString(t("Used only in conditions", "Usadas só em condições"), 60, 468);
				zoom(g, getWidth() - 20, getHeight() - 16);
				g.dispose();
			}
		};
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		JComponent cond = DesignKit.menu(t("Show", "Mostrar"));
		tools.add(DesignKit.row(12, DesignKit.body(t("An arrow means: this MFrag's nodes are inputs of that one.", "A seta significa: nós desta MFrag são entradas daquela.")), DesignKit.push(), cond, DesignKit.button(t("Save as picture…", "Salvar como imagem…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 7, 14, 7, 14);
		JPanel centre = DesignKit.panel(new BorderLayout());
		centre.add(tools, BorderLayout.NORTH);
		centre.add(c);
		JComponent side = side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "Starship_MTheory", "8 MFrags", false), fold("DangerToOthers_MFrag", false, false),
				fold("DangerToSelf_MFrag", false, false), fold("StarshipExistence_MFrag", false, false), fold("SRData_MFrag", false, false), fold("StarshipData_MFrag", false, false), fold("Zone_MFrag", false, false), fold("Starship_MFrag", false, true), fold("SensorReport_MFrag", false, false)));
		return editor(star(), 1, side, centre, null, t("8 MFrags, 17 resident nodes. Double-click an MFrag to open it.", "8 MFrags, 17 nós residentes. Clique duas vezes em uma MFrag para abri-la."));
	}

	/** StarTrek in two pictures: the ships and their zones, then what the sensors report and who is in danger. */
	static final java.util.Set<String> SHIPS = java.util.Set.of("Starship_MFrag", "Zone_MFrag", "StarshipExistence_MFrag", "StarshipData_MFrag"),
			REPORTS = java.util.Set.of("SensorReport_MFrag", "SRData_MFrag", "DangerToSelf_MFrag", "DangerToOthers_MFrag");

	/** The <i>Map</i> with the full MTheory. @param all with the variables and the states; without them the Show menu is open */
	static JComponent full(boolean all) {
		return full(all, !all);
	}

	static JComponent full(boolean all, boolean open) {
		return full(all, open, java.util.Set.of());
	}

	/** @param shown the MFrags that show after <i>Only the selected MFrags</i>; empty for all */
	static JComponent full(boolean all, boolean open, java.util.Set<String> shown) {
		boolean part = !shown.isEmpty();
		java.util.List<MTheoryMockups.Frame> frames = MTheoryMockups.part("StarTrek", all, all, !all || part, shown);
		JComponent c = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				Rectangle2D size = MTheoryMockups.size(frames);
				double k = Math.min(1, Math.min((getWidth() - 40) / size.getWidth(), (getHeight() - 90) / size.getHeight()));
				Graphics2D h = (Graphics2D) g.create();
				h.translate((getWidth() - size.getWidth() * k) / 2, 20);
				h.scale(k, k);
				MTheoryMockups.draw(h, frames, part ? null : "Starship_MFrag");
				h.dispose();
				zoom(g, getWidth() - 20, getHeight() - 16);
				g.dispose();
			}
		};
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(12, DesignKit.segments(1, t("Cards", "Cartões"), t("Full MTheory", "MTheory completa")), DesignKit.push(), DesignKit.menu(t("Show", "Mostrar")), DesignKit.menu(t("Arrange", "Organizar")),
				DesignKit.button(t("Save as picture…", "Salvar como imagem…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 5, 14, 5, 14);
		JPanel centre = DesignKit.panel(new BorderLayout());
		centre.add(tools, BorderLayout.NORTH);
		centre.add(c);
		JComponent side = side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "Starship_MTheory", "8 MFrags", false), fold("DangerToOthers_MFrag", false, false, part && !shown.contains("DangerToOthers_MFrag")),
				fold("DangerToSelf_MFrag", false, false, part && !shown.contains("DangerToSelf_MFrag")), fold("StarshipExistence_MFrag", false, false, part && !shown.contains("StarshipExistence_MFrag")), fold("SRData_MFrag", false, false, part && !shown.contains("SRData_MFrag")), fold("StarshipData_MFrag", false, false, part && !shown.contains("StarshipData_MFrag")), fold("Zone_MFrag", false, false, part && !shown.contains("Zone_MFrag")), fold("Starship_MFrag", false, !part, part && !shown.contains("Starship_MFrag")), fold("SensorReport_MFrag", false, false, part && !shown.contains("SensorReport_MFrag"))));
		String size = String.format(DesignKit.t("en", "pt").equals("pt") ? Locale.forLanguageTag("pt") : Locale.ENGLISH, "%.1f", MTheoryMockups.letters(frames));
		JComponent x = editor(star(), 1, side, centre, null, t((part ? "4 of 8 MFrags." : "8 MFrags, 17 resident nodes.") + " On a printed page, the names are " + size + " points high. From 6 on, they are easy to read." + (part ? "" : " Show and Arrange can make them larger."), (part ? "4 de 8 MFrags." : "8 MFrags, 17 nós residentes.") + " Em uma página impressa, os nomes têm " + size + " pontos. A partir de 6, são fáceis de ler." + (!part ? " Mostrar e Organizar podem aumentá-los." : "")));
		if (!open) {
			return x;
		}
		DesignKit.Rounded menu = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 8);
		menu.setLayout(new BorderLayout());
		menu.add(DesignKit.column(ticked(t("Variables", "Variáveis"), t("As nodes, or in a line under the name", "Como nós ou em uma linha sob o nome"), all, true), ticked(t("States", "Estados"), t("Of the resident nodes", "Dos nós residentes"), all, false), line(),
				evidence(t("Only the selected MFrags", "Só as MFrags selecionadas"), null, false, false), evidence(t("Show all MFrags", "Mostrar todas as MFrags"), null, false, false)));
		DesignKit.pad(menu, 6, 4, 6, 4);
		return over(x, menu, t("en", "pt").equals("pt") ? 870 : 924, 112, 262, menu.getPreferredSize().height, false);
	}

	// ---- options ----

	static JComponent options() {
		JComponent base = editor(star(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), residentInspector(), kbLoaded());
		JPanel dlg = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		dlg.setBorder(BorderFactory.createLineBorder(DesignKit.outline()));
		JComponent tabs = DesignKit.tabs(1, t("Knowledge base", "Base de conhecimento"), t("SSBN algorithm", "Algoritmo de SSBN"), t("Miscellaneous", "Diversos"));
		JLabel title = DesignKit.section(t("MEBN options", "Opções de MEBN"));
		dlg.add(DesignKit.column(DesignKit.pad(DesignKit.row(0, title, DesignKit.push()), 14, 18, 8, 18), DesignKit.pad(tabs, 0, 10, 0, 10)), BorderLayout.NORTH);
		dlg.add(DesignKit.pad(DesignKit.column(DesignKit.strong(t("How should questions be answered?", "Como as perguntas devem ser respondidas?")), DesignKit.gap(10),
				radio(t("Default algorithm", "Algoritmo padrão"), t("Builds the network from the evidence, then calculates the answer exactly.", "Constrói a rede a partir das evidências e calcula a resposta exatamente."), false), DesignKit.gap(8),
				radio(t("Grounded Gibbs sampling", "Amostragem de Gibbs"), t("An approximate answer, by sampling.", "Uma resposta aproximada, por amostragem."), false), DesignKit.gap(8),
				radio("Noisy-MAX", t("Combines many parents with noisy-MAX. From the Noisy-MAX plug-in.", "Combina muitos pais com noisy-MAX. Do plug-in Noisy-MAX."), true), DesignKit.gap(18),
				DesignKit.strong(t("Settings for Noisy-MAX", "Configurações do Noisy-MAX")), DesignKit.gap(8), DesignKit.row(10, DesignKit.fixed(DesignKit.body(t("Tolerance (ε)", "Tolerância (ε)")), 120), DesignKit.fixed(DesignKit.field(t("0.00005", "0,00005"), ""), 120), DesignKit.push())),
				16, 18, 10, 18));
		dlg.add(DesignKit.pad(DesignKit.edge(DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary("OK")), 1, 0, 0, 0), 12, 18, 14, 18), BorderLayout.SOUTH);
		return over(base, dlg, (W - 570) / 2, (H - 500) / 2, 570, 500, true);
	}

	/** An MFrag after Arrange nodes: a row for each kind, and the residents below their parents. The status line offers the way back. */
	static JComponent arranged() {
		return starship(star(), false, null, t("Nodes arranged.  Undo", "Nós organizados.  Desfazer"));
	}

	/** @param without whether CloakMode was deleted (#4820) @param selected the id of a node; null for none */
	private static JComponent starship(Doc doc, boolean without, String selected, String status) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "Starship_MTheory", "8 MFrags", false)));
		for (String f : new String[] { "DangerToOthers_MFrag", "DangerToSelf_MFrag", "StarshipExistence_MFrag", "SRData_MFrag", "StarshipData_MFrag", "Zone_MFrag" }) {
			c.add(fold(f, false, false));
		}
		c.add(fold("Starship_MFrag", true, selected == null));
		String[][] in = { { "r", "OperatorSpecies(st)" }, { "r", "HarmPotential(st, t)" }, { "r", "CloakMode(st)" }, { "r", "StarshipClass(st)" }, { "r", "DistFromOwn(st, t)" }, { "i", "ZoneFShips(z)" }, { "i", "DistFromOwn(st, tPrev)" }, { "i", "ZoneEShips(z)" }, { "c", "ItExists(st)" }, { "c", "¬ IsOwnStarship(st)" }, { "c", "StarshipZone(st) = z" } };
		for (String[] n : in) {
			if (!without || !n[1].equals("CloakMode(st)")) {
				c.add(DesignKit.item(28, DesignKit.glyph(n[0].equals("r") ? R : n[0].equals("i") ? I : C), n[1], null, "cm".equals(selected) && n[1].equals("CloakMode(st)")));
			}
		}
		c.add(fold("SensorReport_MFrag", false, false));
		String zone = t("from Zone_MFrag", "de Zone_MFrag");
		int a = 130, b = 196, d = 274, e = 366, f = 458, h = 550;
		List<N> n = new ArrayList<>(List.of(new N("z", V, "isA(z, Zone)", null, 190, a), new N("st", V, "isA(st, Starship)", null, 350, a), new N("t", V, "isA(t, TimeStep)", null, 524, a), new N("tp", V, "isA(tPrev, TimeStep)", null, 714, a),
				new N("ex", C, "ItExists(st)", null, 260, b), new N("own", C, "¬ IsOwnStarship(st)", null, 440, b), new N("sz", C, "StarshipZone(st) = z", null, 640, b),
				new N("dp", I, "DistFromOwn(st, tPrev)", t("from Starship_MFrag", "de Starship_MFrag"), 250, d), new N("fs", I, "ZoneFShips(z)", zone, 496, d), new N("es", I, "ZoneEShips(z)", zone, 672, d),
				new N("do", R, "DistFromOwn(st, t)", t("Absurd · OutOfRange + 4 more", "Absurd · OutOfRange e mais 4"), 250, e), new N("os", R, "OperatorSpecies(st)", t("Absurd · Cardassian · Friend + 3 more", "Absurd · Cardassian · Friend e mais 3"), 584, e), new N("sc", R, "StarshipClass(st)", t("Absurd · Cruiser · Explorer + 3 more", "Absurd · Cruiser · Explorer e mais 3"), 450, f),
				new N("hp", R, "HarmPotential(st, t)", "true · false · absurd", 300, h), new N("cm", R, "CloakMode(st)", "true · false · absurd", 584, h)));
		List<String[]> arcs = new ArrayList<>(List.of(new String[][] { { "dp", "do" }, { "fs", "os" }, { "es", "os" }, { "os", "sc" }, { "os", "cm" }, { "sc", "hp" }, { "sc", "cm" }, { "do", "hp" } }));
		if (without) {
			n.removeIf(one -> one.id.equals("cm"));
			arcs.removeIf(arc -> arc[1].equals("cm"));
		}
		String residents = without ? t("4 residents", "4 residentes") : t("5 residents", "5 residentes");
		return editor(doc, 0, side(0, DesignKit.all(c)), canvas(new Frag("Starship_MTheory", "Starship_MFrag", residents + t(" · 3 inputs · 3 context nodes · 4 variables", " · 3 entradas · 3 nós de contexto · 4 variáveis"), n,
				arcs.toArray(new String[0][]), selected)), null, status);
	}

	/** 42: the question before CloakMode is deleted. The nodes and tables that it names are what MEBN's own question lists for StarTrek. */
	static JComponent deleteQuestion() {
		JPanel dlg = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		dlg.setBorder(BorderFactory.createLineBorder(DesignKit.outline()));
		dlg.add(DesignKit.pad(DesignKit.column(DesignKit.section(t("Delete CloakMode(st)?", "Excluir CloakMode(st)?")), DesignKit.gap(10), DesignKit.body(t("You lose:", "Você perde:")), DesignKit.gap(3),
				DesignKit.body(t("- CloakMode(st): its probability table and 2 observations", "- CloakMode(st): a tabela de probabilidades e 2 observações")), DesignKit.gap(9),
				DesignKit.wrapped(t("These tables use what you delete, and will have a problem until you correct them: ZoneMD, SRDistance, SRClass.", "Estas tabelas usam o que você vai excluir e terão um problema até você corrigi-las: ZoneMD, SRDistance, SRClass."), 350, DesignKit.BODY, DesignKit.p.text()), DesignKit.gap(9),
				DesignKit.body(t("These input nodes stand for CloakMode, and will be empty:", "Estes nós de entrada representam CloakMode e vão ficar vazios:")), DesignKit.gap(3),
				DesignKit.body(t("- IX5 in Zone_MFrag: CloakMode(st)", "- IX5 em Zone_MFrag: CloakMode(st)")), DesignKit.gap(3), DesignKit.body(t("- IX15 in SensorReport_MFrag: CloakMode(st)", "- IX15 em SensorReport_MFrag: CloakMode(st)")), DesignKit.gap(12),
				DesignKit.strong(t("Undo brings everything back.", "Desfazer traz tudo de volta."))), 18, 18, 14, 18));
		dlg.add(DesignKit.pad(DesignKit.edge(DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Delete", "Excluir")), DesignKit.primary(t("Cancel", "Cancelar"))), 1, 0, 0, 0), 12, 18, 14, 18), BorderLayout.SOUTH);
		return over(starship(star(), false, "cm", kbLoaded()), dlg, (W - 500) / 2, (H - 296) / 2, 500, 296, true);
	}

	/** 43: after Delete. Edit names the step, and the status line offers it. */
	static JComponent undoMenu() {
		Doc fewer = new Doc(star().title, t("Knowledge base: 34 observations", "Base: 34 observações"), null, null);
		JPanel bar = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		String[] names = DesignKit.pt ? new String[] { "Arquivo", "Editar", "Exibir", "Ferramentas", "Janela", "Ajuda" } : new String[] { "File", "Edit", "View", "Tools", "Window", "Help" };
		List<JComponent> menus = new ArrayList<>();
		for (int i = 0; i < names.length; i++) {
			DesignKit.Rounded m = new DesignKit.Rounded(i == 1 ? DesignKit.p.selectionFill() : null, null, 5);
			m.setLayout(new BorderLayout());
			m.add(DesignKit.body(names[i]));
			menus.add(DesignKit.pad(m, 3, 8, 3, 8));
		}
		JPanel left = DesignKit.filled(new java.awt.FlowLayout(java.awt.FlowLayout.LEADING, 2, 0), DesignKit.panel());
		menus.forEach(left::add);
		bar.add(DesignKit.pad(left, 3, 6, 3, 6));
		JPanel all = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		all.add(DesignKit.edge(bar, 0, 0, 1, 0), BorderLayout.NORTH);
		all.add(starship(fewer, true, null, t("Deleted CloakMode(st). 2 observations were deleted too.  Undo", "Excluído: CloakMode(st). 2 observações também foram excluídas.  Desfazer")));
		JPanel menu = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		menu.setBorder(BorderFactory.createLineBorder(DesignKit.outline()));
		menu.add(DesignKit.pad(DesignKit.column(command(t("Undo deletion of CloakMode", "Desfazer exclusão de CloakMode"), "⌘Z", true, true), command(t("Redo", "Refazer"), "⇧⌘Z", false, false), line(),
				command(t("Cut", "Recortar"), "⌘X", false, false), command(t("Copy", "Copiar"), "⌘C", false, false), command(t("Paste", "Colar"), "⌘V", false, false), command(t("Delete", "Excluir"), "⌫", false, false), line(),
				command(t("Select All", "Selecionar tudo"), "⌘A", true, false)), 5, 5, 5, 5));
		return over(all, menu, DesignKit.pt ? 74 : 42, 32, 300, 200, false);
	}

	private static JComponent command(String name, String key, boolean on, boolean selected) {
		JComponent x = DesignKit.item(0, null, name, key, false);
		if (selected) {
			DesignKit.Rounded r = new DesignKit.Rounded(DesignKit.p.selectionFill(), null, 6);
			r.setLayout(new BorderLayout());
			r.add(x);
			x = DesignKit.wide(r);
		}
		return on ? x : DesignKit.wide(disabled(x));
	}

	/** 44: after Undo, the node is back with its arcs, selected, and the status line says what was undone. The inspector is closed here. */
	static JComponent undone() {
		return starship(star(), false, "cm", t("Undone: deletion of CloakMode.", "Desfeito: exclusão de CloakMode."));
	}

	/** The knowledge base menu, open, in an example: what is loaded, the evidence that comes with it, and everything that loads, saves or clears. */
	static JComponent kbMenu() {
		Doc d = new Doc(example().title, star().kb, null, null);
		List<JComponent> c = new ArrayList<>(List.of(heading(t("Evidence for this example", "Evidências deste exemplo"), t("One at a time: another one replaces it.", "Uma de cada vez: outra toma o lugar dela."))));
		for (String[] e : starEvidence()) {
			c.add(evidence(e[0], e[1], c.size() == 1, c.size() == 2));
		}
		return menu(editor(d, 0, findingsTab(), canvas(dangerToSelf(null)), findingInspector(), kbLoaded()), t("16 entities, 36 observations", "16 entidades, 36 observações"),
				t("From “Four starships around ours”", "De “Quatro naves ao redor da nossa”"), c);
	}

	/** The same menu in a model of one's own, with nothing loaded: the files next to it, and those used last with it. */
	static JComponent ownMenu() {
		String adds = t("Each one adds to what is loaded.", "Cada uma se soma ao que já está carregado.");
		List<JComponent> c = List.of(heading(t("In this model's folder", "Na pasta deste modelo"), adds), evidence("fleet-monday.plm", null, false, true), evidence("fleet-tuesday.plm", null, false, false),
				line(), heading(t("Used last with this model", "Usadas por último com este modelo"), adds), evidence("exercise.plm", t("in Documents/Exercises", "em Documentos/Exercícios"), false, false));
		return menu(editor(own(), 0, modelTab(), canvas(dangerToSelf("DangerToSelf")), residentInspector(), t("No evidence loaded.", "Nenhuma evidência carregada.")), t("4 entities, no observations", "4 entidades, nenhuma observação"),
				null, c);
	}

	private static JComponent menu(JComponent base, String loaded, String from, List<JComponent> evidence) {
		DesignKit.Rounded menu = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 8);
		menu.setLayout(new BorderLayout());
		List<JComponent> c = new ArrayList<>();
		c.add(DesignKit.pad(from == null ? DesignKit.column(DesignKit.strong(loaded)) : DesignKit.column(DesignKit.strong(loaded), DesignKit.gap(2), DesignKit.caption(from)), 6, 12, 8, 12));
		c.add(line());
		c.addAll(evidence);
		c.add(line());
		for (String s : new String[] { t("Load evidence…", "Carregar evidências…"), t("Save evidence…", "Salvar evidências…"), t("Clear evidence…", "Limpar evidências…") }) {
			c.add(DesignKit.item(4, null, s, null, false));
		}
		c.add(line());
		c.add(DesignKit.item(4, null, t("Choose another knowledge base…", "Escolher outra base…"), null, false));
		menu.add(DesignKit.all(c));
		DesignKit.pad(menu, 6, 4, 6, 4);
		return over(base, menu, 796, 70, 326, menu.getPreferredSize().height, false);
	}

	/** What a list has, and what a click on one of its rows does to the evidence that is loaded. */
	static JComponent heading(String s, String what) {
		return DesignKit.wide(DesignKit.pad(DesignKit.column(DesignKit.section(s), DesignKit.gap(1), DesignKit.caption(what)), 3, 12, 4, 12));
	}

	/** A line of a menu with a box that is ticked or empty. */
	static JComponent ticked(String name, String line, boolean on, boolean selected) {
		return row(DesignKit.icon(16, 16, g -> {
			RoundRectangle2D box = new RoundRectangle2D.Double(1, 1.5, 14, 14, 4, 4);
			g.setColor(on ? DesignKit.p.accent() : DesignKit.panel());
			g.fill(box);
			g.setColor(on ? DesignKit.p.accent() : DesignKit.p.mutedText());
			g.setStroke(new BasicStroke(1.4f));
			g.draw(box);
			if (on) {
				g.setColor(DesignKit.panel());
				g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.draw(new Line2D.Double(4.5, 9, 7, 11.5));
				g.draw(new Line2D.Double(7, 11.5, 11.5, 5.5));
			}
		}), name, line, selected);
	}

	/** One set of evidence in the menu: its name, a line about it, and a tick when it is loaded. */
	static JComponent evidence(String name, String line, boolean loaded, boolean selected) {
		Icon tick = DesignKit.icon(16, 16, g -> {
			if (loaded) {
				g.setColor(DesignKit.p.accent());
				g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.draw(new Line2D.Double(3, 8.5, 6.5, 12));
				g.draw(new Line2D.Double(6.5, 12, 13, 4.5));
			}
		});
		return row(tick, name, line, selected);
	}

	private static JComponent row(Icon tick, String name, String line, boolean selected) {
		DesignKit.Rounded x = new DesignKit.Rounded(selected ? DesignKit.p.selectionFill() : null, null, 6);
		x.setLayout(new BorderLayout(6, 0));
		JLabel mark = new JLabel(tick);
		mark.setVerticalAlignment(SwingConstants.TOP);
		x.add(mark, BorderLayout.WEST);
		x.add(line == null ? DesignKit.strong(name) : DesignKit.column(DesignKit.strong(name), DesignKit.gap(1), DesignKit.caption(line)));
		return DesignKit.wide(DesignKit.pad(x, 5, 8, 5, 8));
	}

	static JComponent line() {
		JPanel x = DesignKit.panel(new BorderLayout());
		return DesignKit.wide(DesignKit.pref(DesignKit.edge(x, 1, 0, 0, 0), 10, 7));
	}

	static JComponent radio(String name, String what, boolean on) {
		JRadioButton b = new JRadioButton(name, on);
		b.setFont(DesignKit.font(Font.BOLD, DesignKit.BODY));
		return DesignKit.column(b, DesignKit.pad(DesignKit.text(what, Font.PLAIN, 12.5f, DesignKit.p.mutedText()), 1, 23, 0, 0));
	}

	/** A dialog or menu over a window, dimmed for a dialog. */
	static JComponent over(JComponent base, JComponent dlg, int x, int y, int w, int h, boolean dimmed) {
		JLayeredPane l = new JLayeredPane() {
			@Override
			public void doLayout() {
				getComponent(getIndexOf(base)).setBounds(0, 0, getWidth(), getHeight());
				for (Component c : getComponents()) {
					if (c == dlg) {
						c.setBounds(x, y, w, h);
					} else {
						c.setBounds(0, 0, getWidth(), getHeight());
					}
				}
			}
		};
		JComponent dim = new JComponent() {
			@Override
			protected void paintComponent(Graphics g) {
				g.setColor(new Color(0, 0, 0, DesignKit.p.isDarkPalette() ? 120 : 70));
				g.fillRect(0, 0, getWidth(), getHeight());
			}
		};
		l.add(base, Integer.valueOf(0));
		if (dimmed) {
			l.add(dim, Integer.valueOf(1));
		}
		l.add(dlg, Integer.valueOf(2));
		return l;
	}

	// ---- first use ----

	/** The six examples of the page, in the order of MEBN's {@code examples.json}: the model, its name and its question. */
	static String[][] examples() {
		return new String[][] { { "StarTrek", "Star Trek", t("Which starships are a danger?", "Quais naves são um perigo?") },
				{ "ServerRoom", t("Server room", "Sala de servidores"), t("How warm is each room, and which sensor is broken?", "Qual é a temperatura de cada sala, e qual sensor está com defeito?") },
				{ "VehicleIdentification", t("Vehicle identification", "Identificação de veículos"), t("What kind of vehicle did the sensor see?", "Que tipo de veículo o sensor viu?") },
				{ "VehicleIdentification_extended", t("Vehicle identification, with images", "Identificação de veículos, com imagens"), t("The same, with reports from images and the weather.", "O mesmo, com relatórios de imagens e o tempo.") },
				{ "LahoreBombing", t("Conference in Lahore", "Conferência em Lahore"), t("Is an attack planned, and where?", "Há um ataque planejado, e onde?") },
				{ "UAVCriticalMaterialTransportation", t("Drones for hospitals", "Drones para hospitais"), t("Will critical material reach each hospital?", "O material crítico chegará a cada hospital?") } };
	}

	/** An example's card, as on Core's start page: the MTheory drawn small, then its name and its question. */
	static JComponent example(String[] e, int wide) {
		long frags = MTheoryMockups.read(e[0], 1).size();
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 9);
		x.setLayout(new BorderLayout(0, 8));
		x.add(DesignKit.pref(MTheoryMockups.small(e[0]), wide - 28, 185), BorderLayout.NORTH);
		JLabel count = DesignKit.caption(frags + " MFrags");
		JPanel top = DesignKit.panel(new BorderLayout(8, 0));
		count.setVerticalAlignment(SwingConstants.TOP);
		JLabel name = DesignKit.wrapped("<b>" + e[1] + "</b>", (int) ((wide - 28 - count.getPreferredSize().width - 10) / 1.3), DesignKit.BODY, DesignKit.p.text());
		name.setVerticalAlignment(SwingConstants.TOP);
		top.add(name);
		top.add(count, BorderLayout.EAST);
		JPanel words = DesignKit.panel(new BorderLayout(0, 3)); // at the top, so that the names of a row stand in one line
		words.add(top, BorderLayout.NORTH);
		JLabel question = DesignKit.wrapped(e[2], (int) ((wide - 28) / 1.3), DesignKit.CAPTION, DesignKit.p.mutedText());
		question.setVerticalAlignment(SwingConstants.TOP);
		words.add(question);
		x.add(words);
		return DesignKit.pad(x, 11, 14, 11, 14);
	}

	/** One of the two ways to begin, as on Core's start page; the first one is what most people came for. */
	static JComponent begin(Icon icon, String title, String line, boolean main, int wide) {
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), main ? DesignKit.p.accent() : DesignKit.outline(), 9);
		x.setLayout(new BorderLayout(12, 0));
		x.add(new JLabel(icon), BorderLayout.WEST);
		x.add(DesignKit.column(DesignKit.strong(title), DesignKit.gap(2), DesignKit.wrapped(line, (int) ((wide - 28 - 12 - icon.getIconWidth()) / 1.36), DesignKit.CAPTION, DesignKit.p.mutedText())));
		return DesignKit.wide(DesignKit.pad(x, 11, 14, 11, 14));
	}

	/** A new model: the page in the style of Core's start page, in a tab of its own that stays (#4747). */
	static JComponent fresh(boolean small) {
		int left = small ? NARROW - 48 - 24 : 300, columns = small ? 2 : 3, right = small ? left : 808, wide = (right - 14 * (columns - 1)) / columns;
		JComponent start = DesignKit.column(DesignKit.section(t("Start", "Começar")), DesignKit.gap(12),
				begin(DesignKit.glyph(M), t("Add an MFrag", "Adicionar uma MFrag"), t("An MFrag describes one piece of what you know, such as how a sensor report depends on the ship it saw. A model is a set of MFrags.",
						"Uma MFrag descreve uma parte do que você sabe, como a relação entre o relatório de um sensor e a nave que ele viu. Um modelo é um conjunto de MFrags."), true, left),
				DesignKit.gap(8), begin(unbbayes.gui.SvgIcons.lucide("folder-open"), t("Open a file…", "Abrir um arquivo…"), t("Or drop it anywhere in this window", "Ou solte-o em qualquer lugar desta janela"), false, left), DesignKit.gap(28),
				DesignKit.section(t("Learn", "Aprender")), DesignKit.gap(8), DesignKit.link(t("Your first MEBN question, in 15 minutes", "Sua primeira pergunta em MEBN, em 15 minutos")), DesignKit.gap(6),
				DesignKit.link(t("Numbers in a MEBN model", "Números em um modelo MEBN")));
		List<JComponent> rows = new ArrayList<>();
		String[][] all = examples();
		for (int i = 0; i < all.length; i += columns) {
			JPanel row = DesignKit.panel(new GridLayout(1, columns, 14, 0));
			for (int k = i; k < Math.min(i + columns, all.length); k++) {
				row.add(example(all[k], wide));
			}
			rows.add(row);
			rows.add(DesignKit.gap(14));
		}
		JPanel list = DesignKit.panel(new BorderLayout(0, 12));
		list.add(DesignKit.row(0, DesignKit.section(t("Try an example", "Experimente um exemplo")), DesignKit.push(), DesignKit.link(t("All examples…", "Todos os exemplos…"))), BorderLayout.NORTH);
		list.add(DesignKit.all(rows));
		JPanel page = DesignKit.filled(null, DesignKit.p.canvas());
		page.add(start);
		page.add(list);
		page.setLayout(new BorderLayout() {
			@Override
			public void layoutContainer(Container c) {
				int x = small ? 24 : Math.max(24, (c.getWidth() - left - 44 - right) / 2);
				start.setBounds(x, 36, left, start.getPreferredSize().height);
				list.setBounds(small ? x : x + left + 44, small ? 36 + start.getPreferredSize().height + 28 : 36, right, list.getPreferredSize().height);
			}
		});
		return tabs(1, page, t("Ready.", "Pronto."), t("New MTheory", "Nova MTheory"));
	}

	/** The main window with its tabs: Start, then these. @param status null if the content has its own status line */
	static JComponent tabs(int on, JComponent content, String status, String... names) {
		String[] all = new String[names.length + 1];
		all[0] = t("Start", "Início");
		System.arraycopy(names, 0, all, 1, names.length);
		boolean save = CoreMockups.save;
		CoreMockups.save = on > 1; // a page has nothing to save
		JComponent x = CoreMockups.app(on, content, status, null, all);
		CoreMockups.save = save;
		return x;
	}

	/** An example that was opened from the page of a new model: it has a tab of its own, and the page is still there. */
	static JComponent opened() {
		inTab = true;
		JComponent x = editor(example(), 0, modelTab("", "Starship_MFrag"), canvas(MTheoryMockups.frag("StarTrek", "Starship_MFrag", t("5 residents · 3 inputs · 3 context nodes · 4 variables", "5 residentes · 3 entradas · 3 nós de contexto · 4 variáveis"))), queryPanel(4), comes());
		inTab = false;
		return tabs(2, x, null, t("New MTheory", "Nova MTheory"), t("Star Trek (example)", "Star Trek (exemplo)"));
	}

	// ---- plug-ins on the same chrome ----

	static JComponent prowl2() {
		Doc d = new Doc("VehiclesIdentification_MTheory — VehicleIdentification.ubf", t("Knowledge base: PR-OWL 2 reasoner", "Base: raciocinador PR-OWL 2"),
				new String[] { "MTheory", t("OWL 2 entities", "Entidades OWL 2"), t("Imports", "Importações"), t("Properties to nodes", "Propriedades para nós") }, null);
		Frag f = new Frag("VehiclesIdentification_MTheory", "Object_MFrag", t("1 resident · 1 input · 1 context node · 2 variables", "1 residente · 1 entrada · 1 nó de contexto · 2 variáveis"),
				List.of(new N("obj", V, "isA(obj, Object)", null, 240, 130), new N("rgn", V, "isA(rgn, Region)", null, 460, 130), new N("loc", C, "rgn = Location(obj)", null, 350, 205),
						new N("tt", I, "TerrainType(rgn)", t("from TerrainType_MFrag", "de TerrainType_MFrag"), 350, 305), new N("ot", R, "ObjectType(obj)", "Tracked · Wheeled · NonVehicle", 350, 430)),
				new String[][] { { "tt", "ot" } }, "ot");
		JComponent side = side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "VehiclesIdentification_MTheory", null, false), fold("Speed_MFrag", false, false), fold("Object_MFrag", true, false),
				DesignKit.item(24, DesignKit.glyph(R), "ObjectType(obj)", null, true), DesignKit.item(24, DesignKit.glyph(I), "TerrainType(rgn)", null, false), DesignKit.item(24, DesignKit.glyph(C), "rgn = Location(obj)", null, false),
				fold("Region_MFrag", false, false), fold("TerrainType_MFrag", false, false), fold("Reference_MFrag", false, false), fold("ImageTypeReport_MFrag", false, false)));
		JComponent ins = inspector(R, t("Resident node", "Nó residente"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field("ObjectType", ""), DesignKit.gap(16), head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")), DesignKit.gap(6),
				pair("obj", "Object"), DesignKit.gap(16), head(t("States", "Estados"), t("Edit…", "Editar…")), DesignKit.gap(6), DesignKit.row(6, DesignKit.chip("Tracked"), DesignKit.chip("Wheeled"), DesignKit.chip("NonVehicle"), DesignKit.push()));
		return editor(d, 0, side, canvas(f), ins, t("Ready.", "Pronto."));
	}

	static JComponent medg() {
		Doc d = new Doc("MEBN — fisher.ubf", t("Knowledge base: empty", "Base: vazia"), null, new DesignKit.Kind[] { DesignKit.Kind.DECISION, DesignKit.Kind.UTILITY });
		Frag f = new Frag("MEBN", "FisherMFrag", t("2 residents · 1 decision · 1 utility · 2 inputs · 2 context nodes · 3 variables", "2 residentes · 1 decisão · 1 utilidade · 2 entradas · 2 nós de contexto · 3 variáveis"),
				List.of(new N("a", V, "isA(tPrev, TimeStep)", null, 150, 112), new N("b", V, "isA(t, TimeStep)", null, 350, 112), new N("c", V, "isA(sea, Sea)", null, 520, 112), new N("d", C, "tPrev = Previous(t)", null, 235, 178),
						new N("e", C, "¬ IsFirstTimeStep(t)", null, 455, 178), new N("f", I, "ActualFishVolume(sea, tPrev)", t("from FisherMFrag", "de FisherMFrag"), 180, 262), new N("g", I, "AllowableCatchVolume(sea, tPrev)", t("from FisherMFrag", "de FisherMFrag"), 500, 262),
						new N("h", R, "ActualFishVolume(sea, t)", null, 180, 358), new N("i", R, "ObservedFishVolume(sea, t)", null, 500, 358), new N("j", DesignKit.Kind.DECISION, "AllowableCatchVolume(sea, t)", null, 180, 470),
						new N("k", DesignKit.Kind.UTILITY, "UtilitySea(sea, t)", null, 500, 470)),
				new String[][] { { "f", "h" }, { "g", "h" }, { "h", "i" }, { "i", "j" }, { "j", "k" } }, "j");
		JComponent side = side(0, DesignKit.column(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), DesignKit.gap(8), DesignKit.item(0, null, "MEBN", null, false), fold("FisherMFrag", true, false),
				DesignKit.item(24, DesignKit.glyph(R), "ActualFishVolume(sea, t)", null, false), DesignKit.item(24, DesignKit.glyph(R), "ObservedFishVolume(s…", null, false), DesignKit.item(24, DesignKit.glyph(DesignKit.Kind.DECISION), "AllowableCatchVolum…", null, true),
				DesignKit.item(24, DesignKit.glyph(DesignKit.Kind.UTILITY), "UtilitySea(sea, t)", null, false), fold("ReferenceMFrag", false, false)));
		JComponent ins = inspector(DesignKit.Kind.DECISION, t("Decision node", "Nó de decisão"), DesignKit.caption(t("Name", "Nome")), DesignKit.gap(3), DesignKit.field("AllowableCatchVolume", ""), DesignKit.gap(16), head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")),
				DesignKit.gap(6), pair("sea", "Sea"), DesignKit.gap(3), pair("t", "TimeStep"), DesignKit.gap(16), head(t("Known when deciding", "Conhecido ao decidir"), null), DesignKit.gap(4), DesignKit.item(-8, DesignKit.glyph(R), "ObservedFishVolume(sea, t)", null, false));
		JComponent canvas = canvas(f);
		canvas.setLayout(null);
		DesignKit.Rounded menu = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 8);
		menu.setLayout(new BorderLayout());
		menu.add(DesignKit.column(DesignKit.item(0, DesignKit.glyph(DesignKit.Kind.DECISION), t("Decision", "Decisão"), null, false),
				DesignKit.item(0, DesignKit.glyph(DesignKit.Kind.UTILITY), t("Utility", "Utilidade"), null, false), DesignKit.item(0, DesignKit.glyph(DesignKit.Kind.MFRAG), t("Identity", "Identidade"), null, false)));
		DesignKit.pad(menu, 6, 4, 6, 4);
		menu.setBounds(535, 2, 150, 92);
		canvas.add(menu);
		return editor(d, 0, side, canvas, ins, t("Ready.", "Pronto."));
	}
}
