import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of PR-OWL 2 on the MEBN editor 2.0 in the Core 5.0 window (#2217). Never shipped. Run it from the
 * repository's root, because the start page behind one dialog draws the networks of examples/bn/net.
 *
 * <p>Where everything comes from: the plug-in's VehicleIdentification example, read and asked with PR-OWL 2 text mode
 * 1.1.1, MEBN 1.23.1 and Core 4.50.0 (6 MFrags, 12 resident nodes, 11 entities, 20 observations, ObjectType(Obj1): 7
 * nodes); the PR-OWL 2 RL example FraudInPublicProcurement, asked with PR-OWL 2 RL 1.0.11 (isSuspiciousProcurement(
 * procurement1): 26 nodes), and its tutorial's repository (2,713 statements); and examples/mebn/ProcurementRedFlags, which
 * stores no positions, entities or observations. New here, not in today's plug-in: the reading summary, the table that links
 * nodes to properties, the suggested argument, the counts per ontology, and laying out an MFrag without positions.</p>
 */
public final class Prowl2Mockups {
	static final DesignKit.Kind R = DesignKit.Kind.RESIDENT, I = DesignKit.Kind.INPUT, C = DesignKit.Kind.CONTEXT, V = DesignKit.Kind.VARIABLE, E = DesignKit.Kind.ENTITY, M = DesignKit.Kind.MFRAG;
	static final String CAR = "VehicleIdentification.ubf", FRAUD = "FraudInPublicProcurement.ubf", FLAGS = "ProcurementRedFlags.ubf";
	static final int PX = 186;

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			CoreMockups.nets = new File("examples/bn/net");
			s.put("01-opened", Prowl2Mockups::opened);
			s.put("02-open-as", Prowl2Mockups::openAs);
			s.put("03-node", Prowl2Mockups::linkedNode);
			s.put("04-properties", Prowl2Mockups::properties);
			s.put("05-imports", Prowl2Mockups::imports);
			s.put("06-knowledge-base", () -> knowledgeBase(0));
			s.put("07-protege-reasoner", () -> knowledgeBase(1));
			s.put("08-triplestore", () -> knowledgeBase(2));
			s.put("09-ask", Prowl2Mockups::ask);
			s.put("10-answer", Prowl2Mockups::answer);
			s.put("11-triplestore-answer", Prowl2Mockups::triplestoreAnswer);
			s.put("12-no-entities", Prowl2Mockups::noEntities);
			s.put("13-answer-pt", Prowl2Mockups::answer);
		});
	}

	// ---- the window ----

	static String[] tabs(boolean protege) {
		return protege ? new String[] { "MTheory", t("OWL 2 entities", "Entidades OWL 2"), t("Imports", "Importações"), t("Properties to nodes", "Propriedades para nós") }
				: new String[] { "MTheory", t("Imports", "Importações"), t("Properties to nodes", "Propriedades para nós") };
	}

	static MebnEditor2Mockups.Doc car() {
		return new MebnEditor2Mockups.Doc(CAR, t("Knowledge base: this ontology, 20 observations", "Base: esta ontologia, 20 observações"), tabs(false), null);
	}

	/** The MEBN editor 2.0 in a tab of the Core window. */
	static JComponent editor(MebnEditor2Mockups.Doc d, int mode, JComponent side, JComponent centre, JComponent right, String status) {
		JComponent e = MebnEditor2Mockups.editor(d, mode, side, centre, right, status);
		return app(d.title(), (JComponent) CoreFamilyMockups.frame(e).getContentPane());
	}

	static JComponent app(String file, JComponent page) {
		CoreMockups.undo = false;
		return CoreMockups.app(1, page, null, null, t("Start", "Início"), file + " ");
	}

	/** One of the plug-in's own tabs: it takes the place of the whole editor below the tabs. */
	static JComponent plugInTab(int on, JComponent page, String status) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		JPanel h = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		h.add(DesignKit.pad(DesignKit.tabs(on, tabs(false)), 0, 6, 0, 0));
		x.add(h, BorderLayout.NORTH);
		x.add(page);
		x.add(DesignKit.status(status, null), BorderLayout.SOUTH);
		return app(CAR, x);
	}

	static JLabel say(String html) {
		return DesignKit.wrapped(html, PX, 12.5f, DesignKit.p.text());
	}

	static JLabel quiet(String html) {
		return DesignKit.wrapped(html, PX, 12f, DesignKit.p.mutedText());
	}

	static JComponent left(JComponent c) {
		return DesignKit.row(0, c, DesignKit.push());
	}

	static JComponent fact(String name, String value) {
		return DesignKit.row(8, DesignKit.body(name), DesignKit.push(), DesignKit.strong(value));
	}

	static String read() {
		return t("Opened as PR-OWL 2. 11 entities and 20 observations were read from its ontology.", "Aberto como PR-OWL 2. 11 entidades e 20 observações foram lidas da ontologia.");
	}

	static JComponent carTree(String open, String sel) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), g(8), DesignKit.item(0, null, "VehiclesIdentification_MTheory", null, false)));
		Map<String, Object[][]> in = Map.of("Speed_MFrag", new Object[][] { { R, "Speed(obj, t)" }, { R, "MTI(rpt, t)" }, { I, "ObjectType(obj)" }, { I, "Speed(obj, tPrev)" }, { I, "TerrainType(rgn)" }, { C, "rgn = Location(obj)" }, { C, "obj = ReportedObject…" }, { C, "¬ isFirstTimeStep(t)" }, { C, "tPrev = PreviousTime(t)" } },
				"Object_MFrag", new Object[][] { { R, "ObjectType(obj)" }, { I, "TerrainType(rgn)" }, { C, "rgn = Location(obj)" } });
		for (String f : new String[] { "Speed_MFrag", "Object_MFrag", "ImageTypeReport_MFrag", "Reference_MFrag", "TerrainType_MFrag", "Region_MFrag" }) {
			boolean o = f.equals(open);
			c.add(MebnEditor2Mockups.fold(f, o, f.equals(sel)));
			if (o) {
				for (Object[] n : in.get(f)) {
					c.add(DesignKit.item(24, DesignKit.glyph((DesignKit.Kind) n[0]), (String) n[1], null, n[1].equals(sel)));
				}
			}
		}
		return MebnEditor2Mockups.side(0, DesignKit.all(c));
	}

	// ---- 1: opened ----

	static JComponent speedCanvas() {
		String here = t("from this MFrag, one step earlier", "desta MFrag, um passo antes");
		return MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("VehiclesIdentification_MTheory", "Speed_MFrag", t("2 residents · 3 inputs · 4 context nodes · 5 variables", "2 residentes · 3 entradas · 4 nós de contexto · 5 variáveis"),
				List.of(n("v1", V, "isA(tPrev, TimeStep)", null, 150, 112), n("v2", V, "isA(t, TimeStep)", null, 335, 112), n("v3", V, "isA(obj, Object)", null, 505, 112), n("v4", V, "isA(rpt, Report)", null, 245, 150), n("v5", V, "isA(rgn, Region)", null, 425, 150),
						n("c1", C, "rgn = Location(obj)", null, 215, 205), n("c2", C, "obj = ReportedObject(rpt)", null, 440, 205), n("c3", C, "¬ isFirstTimeStep(t)", null, 215, 258), n("c4", C, "tPrev = PreviousTime(t)", null, 440, 258),
						n("i1", I, "ObjectType(obj)", t("from Object_MFrag", "de Object_MFrag"), 125, 335), n("i2", I, "Speed(obj, tPrev)", here, 355, 335), n("i3", I, "TerrainType(rgn)", t("from TerrainType_MFrag", "de TerrainType_MFrag"), 600, 335),
						n("s", R, "Speed(obj, t)", t("5 states, Stationary to VeryFast", "5 estados, de Stationary a VeryFast"), 355, 435), n("m", R, "MTI(rpt, t)", "Fast · Medium · Slow · NoReport", 355, 525)),
				new String[][] { { "i1", "s" }, { "i2", "s" }, { "i3", "s" }, { "s", "m" } }, null));
	}

	static MebnEditor2Mockups.N n(String id, DesignKit.Kind k, String name, String sub, int x, int y) {
		return new MebnEditor2Mockups.N(id, k, name, sub, x, y);
	}

	static JComponent opened() {
		JComponent ins = MebnEditor2Mockups.inspector(null, t("What was read", "O que foi lido"), DesignKit.strong("VehicleIdentification.owl"), g(4), say(t("A PR-OWL 2 model. The ontology holds the model and the facts.", "Um modelo PR-OWL 2. A ontologia contém o modelo e os fatos.")), g(16),
				DesignKit.strong(t("The model", "O modelo")), g(6), fact("MFrags", "6"), g(3), fact(t("Resident nodes", "Nós residentes"), "12"), g(16), DesignKit.strong(t("The facts", "Os fatos")), g(6), fact(t("Entities", "Entidades"), "11"), g(3), fact(t("Observations", "Observações"), "20"), g(10),
				quiet(t("Questions use them. There is nothing else to load or choose.", "As perguntas usam esses fatos. Não há mais nada para carregar ou escolher.")), g(18), DesignKit.strong(t("To look at", "Para conferir")), g(6),
				DesignKit.note(t("<b>3 nodes don't say how their arguments match their property:</b> PreviousTime, Speed and isFirstTimeStep.", "<b>3 nós não dizem como seus argumentos correspondem à propriedade:</b> PreviousTime, Speed e isFirstTimeStep."), 172, true), g(8),
				DesignKit.row(8, DesignKit.button(t("Show them", "Mostrar")), DesignKit.push()));
		return editor(car(), 0, carTree("Speed_MFrag", "Speed_MFrag"), speedCanvas(), ins, read());
	}

	// ---- 2: more than one plug-in can open the file ----

	static JComponent dialog(JComponent base, String title, JComponent content, int w, int h, JComponent... buttons) {
		JPanel d = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		d.setLayout(new BorderLayout());
		d.add(DesignKit.pad(DesignKit.row(0, DesignKit.text(title, Font.BOLD, 16f, DesignKit.p.text()), DesignKit.push(), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 14, 20, 8, 18), BorderLayout.NORTH);
		JPanel q = DesignKit.panel(new BorderLayout());
		q.add(content, BorderLayout.NORTH);
		d.add(DesignKit.pad(q, 4, 20, 4, 20));
		List<JComponent> b = new ArrayList<>(List.of(DesignKit.push()));
		b.addAll(List.of(buttons));
		d.add(DesignKit.pad(DesignKit.row(8, b.toArray(new JComponent[0])), 12, 22, 16, 20), BorderLayout.SOUTH);
		return MebnEditor2Mockups.over(base, d, (PlugInKit.W - w) / 2, (PlugInKit.H - h) / 2, w, h, true);
	}

	static JComponent openAs() {
		CoreMockups.undo = false;
		JComponent base = CoreMockups.app(0, CoreMockups.start(), t("Opening VehicleIdentification.ubf", "Abrindo VehicleIdentification.ubf"), null, t("Start", "Início"));
		JComponent c = DesignKit.column(DesignKit.wrapped(t("<b>VehicleIdentification.ubf</b><br>More than one plug-in can open this file. How should UnBBayes read it?", "<b>VehicleIdentification.ubf</b><br>Mais de um plug-in pode abrir este arquivo. Como o UnBBayes deve lê-lo?"), 370, 13f, DesignKit.p.text()), g(14),
				CoreMockups.algorithm(t("PR-OWL 2 model (PR-OWL 2)", "Modelo PR-OWL 2 (PR-OWL 2)"), t("Opens quickly. Enough to edit the model and ask questions.", "Abre rápido. Basta para editar o modelo e fazer perguntas."), true), g(4),
				CoreMockups.algorithm(t("PR-OWL 2 model with Protégé's editor (PR-OWL 2 Protégé)", "Modelo PR-OWL 2 com o editor do Protégé (PR-OWL 2 Protégé)"), t("Also edits the classes, properties and individuals of the ontology.", "Também edita as classes, propriedades e indivíduos da ontologia."), false), g(14),
				CoreMockups.box(t("Remember for this file", "Lembrar para este arquivo"), true));
		return dialog(base, t("Open as…", "Abrir como…"), c, 560, 318, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Open", "Abrir")));
	}

	// ---- 3: a node and its property ----

	/** An OWL property: a small arrow between two dots, so it is never taken for a node. */
	static Icon property() {
		return DesignKit.icon(18, 14, g -> {
			g.setColor(DesignKit.p.arc());
			g.fill(new Ellipse2D.Double(1, 5, 5, 5));
			g.setStroke(new BasicStroke(1.5f));
			g.draw(new Line2D.Double(6, 7.5, 13, 7.5));
			DesignKit.head(g, 17, 7.5, 0, DesignKit.p.arc());
		});
	}

	static JComponent propertyList(String sel, boolean compact) {
		String[][] p = { { "GISReport", "GISReport" }, { "isFirstTimeStep", "isFirstTimeStep" }, { "Location", "Location" }, { "MTI", "MTI" }, { "MTI_hasReport", "" }, { "MTI_hasTimeStep", "" }, { "MTI_isReportOf", "" }, { "MTI_isTimeStepOf", "" }, { "ObjectType", "ObjectType" }, { "PreviousTime", "PreviousTime" },
				{ "ReportedObject", "ReportedObject" }, { "ReportedRegion", "ReportedRegion" }, { "reportsVehicleType", "ImageTypeReport" }, { "Speed", "Speed" }, { "TerrainType", "TerrainType" }, { "Weather", "Weather" } };
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter 16 properties", "Filtrar 16 propriedades")), g(6)));
		for (String[] x : p) {
			c.add(DesignKit.item(-4, property(), x[0], x[1].isEmpty() ? "" : t("has a node", "tem nó"), x[0].equals(sel)));
		}
		c.add(g(8));
		c.add(DesignKit.wrapped(t("Drag a property to the MFrag to make a node for it.", "Arraste uma propriedade para a MFrag para criar um nó."), compact ? 168 : PX, 12f, DesignKit.p.mutedText()));
		return DesignKit.all(c);
	}

	static JComponent linkedNode() {
		JPanel side = DesignKit.panel(new BorderLayout());
		side.add(DesignKit.tabs(1, t("Model", "Modelo"), t("OWL properties", "Propriedades OWL"), "⋯"), BorderLayout.NORTH);
		side.add(DesignKit.pad(propertyList("ObjectType", true), 10, 10, 10, 10));
		JComponent canvas = MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("VehiclesIdentification_MTheory", "Object_MFrag", t("1 resident · 1 input · 1 context node · 2 variables", "1 residente · 1 entrada · 1 nó de contexto · 2 variáveis"),
				List.of(n("obj", V, "isA(obj, Object)", null, 270, 140), n("rgn", V, "isA(rgn, Region)", null, 470, 140), n("loc", C, "rgn = Location(obj)", null, 370, 220), n("tt", I, "TerrainType(rgn)", t("from TerrainType_MFrag", "de TerrainType_MFrag"), 370, 325),
						n("ot", R, "ObjectType(obj)", "Tracked · Wheeled · NonVehicle", 370, 460)),
				new String[][] { { "tt", "ot" } }, "ot"));
		JComponent ins = MebnEditor2Mockups.inspector(R, t("Resident node", "Nó residente"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("ObjectType", ""), g(14), MebnEditor2Mockups.head(t("Arguments", "Argumentos"), t("Edit…", "Editar…")), g(6), MebnEditor2Mockups.pair("obj", "Object"), g(14),
				MebnEditor2Mockups.head(t("States", "Estados"), t("Edit…", "Editar…")), g(6), DesignKit.row(6, DesignKit.chip("Tracked"), DesignKit.chip("Wheeled"), DesignKit.chip("NonVehicle"), DesignKit.push()), g(18), MebnEditor2Mockups.head(t("OWL property", "Propriedade OWL"), t("Change…", "Trocar…")), g(4),
				DesignKit.item(-8, property(), "ObjectType", null, false), g(2), quiet(t("Facts of this property are observations of this node.", "Os fatos desta propriedade são observações deste nó.")), g(10), DesignKit.caption(t("In each fact, obj is", "Em cada fato, obj é")), g(3),
				DesignKit.combo(t("the one it is about (subject)", "de quem se fala (sujeito)"), t("the value (object)", "o valor (objeto)")), g(8), left(DesignKit.link(t("Remove the link", "Remover a ligação"))), g(16), MebnEditor2Mockups.head(t("Depends on", "Depende de"), null), g(4),
				DesignKit.item(-8, DesignKit.glyph(I), "TerrainType(rgn)", null, false), g(12), MebnEditor2Mockups.head(t("Probability table", "Tabela de probabilidades"), null), g(6), DesignKit.row(8, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()));
		return editor(car(), 0, side, canvas, ins, t("ObjectType(obj) is linked to the property ObjectType.", "ObjectType(obj) está ligado à propriedade ObjectType."));
	}

	// ---- 4: which property each node uses ----

	static JComponent ok(String s) {
		return DesignKit.text(s, Font.PLAIN, DesignKit.BODY, DesignKit.p.text());
	}

	static JComponent warn(String s) {
		JLabel l = DesignKit.text(s, Font.BOLD, DesignKit.BODY, DesignKit.p.text());
		l.setIcon(MebnLearningMockups.warnIcon());
		l.setIconTextGap(6);
		return l;
	}

	static JComponent properties() {
		String sub = t("%s is the subject", "%s é o sujeito"), none = t("Not said", "Não informado");
		String[][] r = { { "GISReport(rpt)", "GISReport", "rpt" }, { "ImageTypeReport(rpt)", "reportsVehicleType", "rpt" }, { "isFirstTimeStep(t)", "isFirstTimeStep", null }, { "Location(obj)", "Location", "obj" }, { "MTI(rpt, t)", "MTI", "" }, { "ObjectType(obj)", "ObjectType", "obj" }, { "PreviousTime(t)", "PreviousTime", null },
				{ "ReportedObject(rpt)", "ReportedObject", "rpt" }, { "ReportedRegion(rpt)", "ReportedRegion", "rpt" }, { "Speed(obj, t)", "Speed", null }, { "TerrainType(rgn)", "TerrainType", "rgn" }, { "Weather(rgn)", "Weather", "rgn" } };
		Object[][] rows = new Object[r.length][];
		for (int i = 0; i < r.length; i++) {
			rows[i] = new Object[] { r[i][0], r[i][1], r[i][2] == null ? warn(none) : ok(r[i][2].isEmpty() ? t("rpt: MTI_hasReport, t: MTI_hasTimeStep", "rpt: MTI_hasReport, t: MTI_hasTimeStep") : String.format(sub, r[i][2])) };
		}
		JPanel side = DesignKit.panel(new BorderLayout());
		side.add(DesignKit.pad(DesignKit.column(DesignKit.section(t("OWL properties", "Propriedades OWL")), g(8), propertyList(null, false), g(12), DesignKit.row(8, DesignKit.button(t("Add…", "Adicionar…")), DesignKit.button(t("Remove…", "Remover…")), DesignKit.push()), g(10),
				CoreMockups.box(t("Show PR-OWL's own (45)", "Mostrar as do PR-OWL (45)"), false)), 14, 12, 12, 12), BorderLayout.NORTH);
		JPanel mid = DesignKit.filled(new BorderLayout(0, 12), DesignKit.p.canvas());
		mid.add(DesignKit.column(DesignKit.text(t("Which property holds the facts of each node?", "Que propriedade contém os fatos de cada nó?"), Font.BOLD, DesignKit.TITLE, DesignKit.p.text()), g(4),
				DesignKit.text(t("The facts of a property become observations of the node linked to it.", "Os fatos de uma propriedade viram observações do nó ligado a ela."), Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), g(12),
				DesignKit.row(8, DesignKit.button(t("Make a node from a property…", "Criar um nó a partir de uma propriedade…")), DesignKit.push(), DesignKit.body(t("Show", "Mostrar")), DesignKit.fixed(DesignKit.combo(t("All 12 nodes", "Todos os 12 nós"), t("Only the 3 to look at", "Só os 3 a conferir")), 170))), BorderLayout.NORTH);
		JPanel top = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		top.add(MebnLearningMockups.table(new int[] { 178, 168 }, 33, 6, new String[] { t("Node", "Nó"), t("OWL property", "Propriedade OWL"), t("Its arguments in the property", "Seus argumentos na propriedade") }, rows), BorderLayout.NORTH);
		mid.add(top);
		JComponent ins = MebnEditor2Mockups.inspector(R, "PreviousTime(t)", DesignKit.caption(t("OWL property", "Propriedade OWL")), g(3), DesignKit.combo("PreviousTime"), g(6), DesignKit.row(12, DesignKit.link(t("New property…", "Nova propriedade…")), DesignKit.link(t("Remove the link", "Remover a ligação")), DesignKit.push()), g(18),
				DesignKit.strong(t("In each fact, what is t?", "Em cada fato, o que é t?")), g(8), CoreMockups.radio(t("The one it is about (subject)", "De quem se fala (sujeito)"), true), g(2), CoreMockups.radio(t("The value (object)", "O valor (objeto)"), false), g(2), CoreMockups.radio(t("Linked by another property…", "Ligado por outra propriedade…"), false), g(10),
				DesignKit.note(t("Suggested, because this node has one argument. The file doesn't say it.", "Sugestão, porque este nó tem um só argumento. O arquivo não diz."), 172, false), g(12), DesignKit.row(8, DesignKit.primary(t("Use this", "Usar isto")), DesignKit.push()), g(20),
				DesignKit.strong(t("An example from this file", "Um exemplo deste arquivo")), g(6), say("<b>T2</b> PreviousTime <b>T1</b>"), g(3), quiet(t("becomes PreviousTime(T2) = T1", "vira PreviousTime(T2) = T1")));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.fixed(CoreMockups.framed(side, 0, 1), 268), BorderLayout.WEST);
		x.add(DesignKit.pad(mid, 16, 18, 16, 18));
		x.add(DesignKit.fixed(CoreMockups.framed(ins, 1, 0), 284), BorderLayout.EAST);
		return plugInTab(2, x, t("12 nodes, 16 properties. 3 nodes to look at.", "12 nós, 16 propriedades. 3 nós a conferir."));
	}

	// ---- 5: imports ----

	static JComponent imports() {
		JComponent c = new JComponent() {
			void box(Graphics2D g, double x, double y, double w, double h, boolean sel, String name, String... lines) {
				RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, 20, 20);
				if (sel) {
					PlugInKit.halo(g, r);
				}
				g.setColor(DesignKit.panel());
				g.fill(r);
				g.setColor(sel ? DesignKit.p.accent() : DesignKit.outline());
				g.setStroke(new BasicStroke(sel ? 2f : 1.3f));
				g.draw(r);
				g.setFont(DesignKit.font(Font.BOLD, 14f));
				g.setColor(DesignKit.p.text());
				g.drawString(name, (float) x + 16, (float) y + 28);
				g.setFont(DesignKit.font(Font.PLAIN, 12.5f));
				for (int i = 0; i < lines.length; i++) {
					g.setColor(i == 0 ? DesignKit.p.mutedText() : DesignKit.p.text());
					g.drawString(lines[i], (float) x + 16, (float) y + 50 + i * 21);
				}
			}

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				DesignKit.grid(g, getWidth(), getHeight());
				double w = 420, x = (getWidth() - w) / 2d;
				DesignKit.arrow(g, getWidth() / 2d, 246, getWidth() / 2d, 336, DesignKit.p.arc(), new BasicStroke(1.7f));
				PlugInKit.chip(g, t("imports", "importa"), getWidth() / 2d, 290, false);
				box(g, x, 110, w, 136, false, "VehicleIdentification.owl", t("This file", "Este arquivo"), t("4 entity types: Object, Region, Report, TimeStep", "4 tipos de entidade: Object, Region, Report, TimeStep"), t("16 properties", "16 propriedades"), t("11 entities and 20 observations", "11 entidades e 20 observações"));
				box(g, x, 338, w, 114, true, "pr-owl2.owl", t("Read from a copy on this computer", "Lida de uma cópia neste computador"), t("The words a PR-OWL 2 model is written in:", "O vocabulário de um modelo PR-OWL 2:"), t("34 classes and 45 properties", "34 classes e 45 propriedades"));
				g.dispose();
			}
		};
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(8, DesignKit.body(t("An ontology can use the classes and properties of others.", "Uma ontologia pode usar as classes e propriedades de outras.")), DesignKit.push(), DesignKit.button(t("Import from a file…", "Importar de um arquivo…")), DesignKit.button(t("Import from an address…", "Importar de um endereço…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 8, 14, 8, 14);
		JPanel mid = DesignKit.panel(new BorderLayout());
		mid.add(tools, BorderLayout.NORTH);
		mid.add(c);
		JComponent ins = MebnEditor2Mockups.inspector(M, "pr-owl2.owl", DesignKit.strong(t("Address (IRI)", "Endereço (IRI)")), g(4), say("http://www.pr-owl.org/<br>pr-owl2.owl"), g(16), DesignKit.strong(t("Read from", "Lida de")), g(4), say("../pr-owl2.owl"), g(2),
				quiet(t("catalog-v001.xml says to use this copy, so it opens without the internet.", "O catalog-v001.xml manda usar esta cópia, então ela abre sem internet.")), g(8), DesignKit.row(8, DesignKit.button(t("Choose another copy…", "Escolher outra cópia…")), DesignKit.push()), g(18),
				DesignKit.strong(t("Imported by", "Importada por")), g(4), say("VehicleIdentification.owl"), g(18), DesignKit.row(8, DesignKit.button(t("Remove this import…", "Remover esta importação…")), DesignKit.push()), g(6),
				DesignKit.note(t("<b>This model needs it.</b> Without pr-owl2.owl the file is no longer a PR-OWL 2 model.", "<b>Este modelo precisa dela.</b>&nbsp; Sem pr-owl2.owl, o arquivo deixa de ser um modelo PR-OWL 2."), 172, true));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(mid);
		x.add(DesignKit.fixed(CoreMockups.framed(ins, 1, 0), 284), BorderLayout.EAST);
		return plugInTab(1, x, t("2 ontologies, all found.", "2 ontologias, todas encontradas."));
	}

	// ---- 6 to 8: the knowledge base ----

	/** @param on 0 this ontology, 1 Protégé's reasoner, 2 the triplestore that doesn't answer */
	static JComponent knowledgeBase(int on) {
		boolean rl = on == 2;
		JComponent base = rl ? editor(fraud(t("Triplestore: not connected", "Triplestore: não conectado")), 0, fraudTree(), fraudCanvas(), null, t("Opened as PR-OWL 2 RL. Connect to a triplestore to ask questions.", "Aberto como PR-OWL 2 RL. Conecte a um triplestore para fazer perguntas."))
				: editor(on == 1 ? new MebnEditor2Mockups.Doc(CAR, car().kb(), tabs(true), null) : car(), 0, carTree("Speed_MFrag", "Speed_MFrag"), speedCanvas(), null, read());
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.tabs(0, t("Knowledge base", "Base de conhecimento"), t("SSBN algorithm", "Algoritmo de SSBN"), t("Miscellaneous", "Diversos")), g(16), DesignKit.section(t("Where are the facts?", "Onde estão os fatos?")), g(8)));
		if (rl) {
			c.add(CoreMockups.algorithm(t("In a triplestore (PR-OWL 2 RL)", "Em um triplestore (PR-OWL 2 RL)"), t("A database of facts, such as GraphDB. For many facts.", "Um banco de fatos, como o GraphDB. Para muitos fatos."), true));
		} else {
			c.add(CoreMockups.algorithm(t("In the ontology (PR-OWL 2)", "Na ontologia (PR-OWL 2)"), t("Recommended for this file: its ontology has 20 observations.", "Recomendado para este arquivo: a ontologia tem 20 observações."), on == 0));
		}
		if (on == 1) {
			c.addAll(List.of(g(4), CoreMockups.algorithm(t("In the ontology, with Protégé's reasoner", "Na ontologia, com o raciocinador do Protégé"), t("The same facts, and you choose the program that reasons about them.", "Os mesmos fatos, e você escolhe o programa que raciocina sobre eles."), true)));
		}
		c.addAll(List.of(g(4), CoreMockups.algorithm(t("In a separate evidence file (PowerLoom)", "Em um arquivo de evidências separado (PowerLoom)"), t("MEBN's own knowledge base, with .plm files.", "A base do próprio MEBN, com arquivos .plm."), false), g(18)));
		if (rl) {
			c.addAll(List.of(DesignKit.section(t("Connection", "Conexão")), g(8), DesignKit.row(10, DesignKit.fixed(DesignKit.body(t("Address", "Endereço")), 100), DesignKit.field("http://localhost:7200/", "")), g(8),
					DesignKit.row(10, DesignKit.fixed(DesignKit.body(t("Repository", "Repositório")), 100), DesignKit.field("procurement", "")), g(10), DesignKit.row(10, DesignKit.gap(1), DesignKit.primary(t("Connect", "Conectar")), DesignKit.push(), DesignKit.body(t("Not connected", "Não conectado"))), g(12),
					DesignKit.note(t("<b>Nothing answers at http://localhost:7200/.</b> Is GraphDB running? Start it and choose Connect again, or check the address.", "<b>Nada responde em http://localhost:7200/.</b> O GraphDB está em execução? Inicie-o e escolha Conectar de novo, ou confira o endereço."), 392, true)));
		} else {
			if (on == 1) {
				c.addAll(List.of(DesignKit.section(t("Reasoner", "Raciocinador")), g(4), DesignKit.wrapped(t("The program that finds what follows from the facts.", "O programa que descobre o que decorre dos fatos."), 392, 12f, DesignKit.p.mutedText()), g(6), CoreMockups.radio("HermiT 1.3.1", true), g(2),
						CoreMockups.radio(t("None: use only the facts written in the ontology", "Nenhum: usar só os fatos escritos na ontologia"), false), g(16)));
			}
			c.addAll(List.of(DesignKit.section(t("Settings", "Configurações")), g(6), CoreMockups.box(t("Read the facts from another ontology file…", "Ler os fatos de outro arquivo de ontologia…"), false),
					DesignKit.pad(DesignKit.caption(t("Off: the facts are in VehicleIdentification.owl, with the model.", "Desligado: os fatos estão em VehicleIdentification.owl, com o modelo.")), 0, 24, 0, 0)));
			if (on == 0) {
				c.addAll(List.of(g(8), CoreMockups.box(t("List \"is a\" among the OWL properties (rdf:type)", "Listar \"é um\" entre as propriedades OWL (rdf:type)"), false),
						DesignKit.pad(DesignKit.caption(t("So a node can be about the type of a thing, such as \"Obj1 is an Object\".", "Assim um nó pode tratar do tipo de algo, como \"Obj1 é um Object\".")), 0, 24, 0, 0), g(18), left(DesignKit.caption(t("The program that reasons about the ontology is HermiT, which comes with this plug-in.", "O programa que raciocina sobre a ontologia é o HermiT, que vem com este plug-in.")))));
			}
		}
		return dialog(base, t("MEBN options", "Opções de MEBN"), DesignKit.all(c), 600, on == 0 ? 462 : on == 1 ? 530 : 500, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary("OK"));
	}

	// ---- 9: ask ----

	static JComponent ask() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.strong(t("What do you want to know?", "O que você quer saber?")), g(6), DesignKit.search(t("Filter 12 nodes", "Filtrar 12 nós")), g(6)));
		for (String s : new String[] { "GISReport(rpt)", "ImageTypeReport(rpt)", "isFirstTimeStep(t)", "Location(obj)", "MTI(rpt, t)", "ObjectType(obj)", "PreviousTime(t)" }) {
			c.add(DesignKit.item(0, DesignKit.glyph(R), s, null, s.startsWith("ObjectType")));
		}
		c.addAll(List.of(g(16), DesignKit.strong(t("For which entities?", "Para quais entidades?")), g(8), DesignKit.caption("obj · Object"), g(3), DesignKit.combo("Obj1", "Obj2"), g(16), DesignKit.strong(t("Your question", "Sua pergunta")), g(4), say(t("What is the <b>ObjectType</b> of <b>Obj1</b>?", "Qual é o <b>ObjectType</b> de <b>Obj1</b>?")), g(12),
				DesignKit.caption(t("Uses the 20 observations in the ontology.", "Usa as 20 observações da ontologia.")), g(12), DesignKit.row(8, DesignKit.primary(t("Ask", "Perguntar")), DesignKit.push())));
		return editor(car(), 0, carTree("Object_MFrag", "ObjectType(obj)"), MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("VehiclesIdentification_MTheory", "Object_MFrag", t("1 resident · 1 input · 1 context node · 2 variables", "1 residente · 1 entrada · 1 nó de contexto · 2 variáveis"),
				List.of(n("obj", V, "isA(obj, Object)", null, 270, 140), n("rgn", V, "isA(rgn, Region)", null, 470, 140), n("loc", C, "rgn = Location(obj)", null, 370, 220), n("tt", I, "TerrainType(rgn)", t("from TerrainType_MFrag", "de TerrainType_MFrag"), 370, 325),
						n("ot", R, "ObjectType(obj)", "Tracked · Wheeled · NonVehicle", 370, 460)),
				new String[][] { { "tt", "ot" } }, "ot")), MebnEditor2Mockups.inspector(null, t("Ask a question", "Fazer uma pergunta"), c.toArray(new JComponent[0])), read());
	}

	// ---- 10, 11: the answers ----

	/** Every state of the answer, the largest in bold. */
	static JComponent bars(Object[][] rows) {
		return DesignKit.wide(MebnLearningMockups.draw(220, rows.length * 36, g -> {
			double w = 255, top = DesignKit.largest(rows);
			for (int i = 0; i < rows.length; i++) {
				double v = (Double) rows[i][1];
				g.setFont(DesignKit.font(v == top ? Font.BOLD : Font.PLAIN, 13f));
				g.setColor(DesignKit.p.text());
				g.drawString((String) rows[i][0], 0, 14 + i * 36);
				String n = DesignKit.percent(v);
				g.drawString(n, (float) (w - g.getFontMetrics().stringWidth(n)), 14 + i * 36);
				g.setColor(DesignKit.p.divider());
				g.fill(new RoundRectangle2D.Double(0, 20 + i * 36, w, 7, 7, 7));
				g.setColor(DesignKit.bar(v == top));
				g.fill(new RoundRectangle2D.Double(0, 20 + i * 36, w * v, 7, 7, 7));
			}
		}));
	}

	static PlugInKit.Node node(String id, String name, double x, double y, Object[]... rows) {
		return new PlugInKit.Node(id, name, R, x, y).rows(rows);
	}

	static Object[] row(String s, double v) {
		return new Object[] { s, v };
	}

	static JComponent beliefs(PlugInKit.Graph net, String show, String count) {
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(8, DesignKit.body(t("Show", "Mostrar")), DesignKit.fixed(DesignKit.combo(show), 210), DesignKit.caption(count), DesignKit.push(), DesignKit.button(t("Save network…", "Salvar rede…")), DesignKit.button(t("Save as picture…", "Salvar como imagem…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 7, 14, 7, 14);
		JPanel x = DesignKit.panel(new BorderLayout());
		x.add(tools, BorderLayout.NORTH);
		x.add(net);
		return x;
	}

	static JComponent listed(JComponent... parts) {
		JPanel l = DesignKit.panel(new BorderLayout());
		l.add(DesignKit.pad(DesignKit.column(parts), 14, 12, 10, 12));
		return l;
	}

	static JComponent believed(String name, String state, double p, boolean sel) {
		return DesignKit.item(-4, null, name, "  " + state + " " + DesignKit.percent(p), sel);
	}

	static JComponent answer() {
		double[] speed = { .00829088, .26850143, .7207662, .0024082642, .000033263 };
		List<PlugInKit.Node> n = new ArrayList<>();
		n.add(node("s0", "Speed(Obj1, T0)", .18, .15, row("Fast", 0), row("Medium", .5038394), row("Slow", .49616063), row("Stationary", 0), row("VeryFast", 0)));
		n.add(node("tt", "TerrainType(Rgn1)", .5, .15, row("OffRoad", 0), row("Road", 0), row("VeryRough", 1)).seen(2));
		n.add(node("we", "Weather(Rgn1)", .82, .15, row("Clear", .7925293), row("Cloudy", .20747079)));
		n.add(node("s1", "Speed(Obj1, T1)", .18, .52, row("Fast", speed[0]), row("Medium", speed[1]), row("Slow", speed[2]), row("Stationary", speed[3]), row("VeryFast", speed[4])));
		n.add(node("ot", "ObjectType(Obj1)", .6, .52, row("NonVehicle", .011430938), row("Tracked", .9683617), row("Wheeled", .020207463)).sel());
		n.add(node("mti", "MTI(Rpt1, T1)", .18, .87, row("Fast", 0), row("Medium", 0), row("NoReport", 0), row("Slow", 1)).seen(3));
		n.add(node("im", "ImageTypeReport(Rpt1)", .82, .8, row("NonVehicle", 0), row("Tracked", 1), row("Wheeled", 0)).seen(1));
		PlugInKit.Graph net = new PlugInKit.Graph(n, List.of(new PlugInKit.Arc("tt", "ot"), new PlugInKit.Arc("s0", "s1"), new PlugInKit.Arc("tt", "s1"), new PlugInKit.Arc("ot", "s1"), new PlugInKit.Arc("s1", "mti"), new PlugInKit.Arc("ot", "im"), new PlugInKit.Arc("we", "im")));
		JComponent side = listed(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("3")), g(8), DesignKit.caption(t("From the ontology", "Da ontologia")), g(2), MebnEditor2Mockups.seen("ImageTypeReport(Rpt1)", "Tracked", false), MebnEditor2Mockups.seen("MTI(Rpt1, T1)", "Slow", false), MebnEditor2Mockups.seen("TerrainType(Rgn1)", "VeryRough", false), g(18),
				DesignKit.section(t("Nodes", "Nós")), g(8), DesignKit.search(t("Filter 7 nodes", "Filtrar 7 nós")), g(6), believed("ObjectType(Obj1)", "Tracked", .9683617, true), believed("Speed(Obj1, T0)", "Medium", .5038394, false), believed("Speed(Obj1, T1)", "Slow", .7207662, false), believed("Weather(Rgn1)", "Clear", .7925293, false));
		JComponent ins = MebnEditor2Mockups.inspector(R, t("Answer", "Resposta"), DesignKit.section("ObjectType(Obj1)"), g(12), bars(new Object[][] { { "NonVehicle", .011430938 }, { "Tracked", .9683617 }, { "Wheeled", .020207463 } }), g(4), say(t("<b>Obj1</b> is most likely <b>Tracked.</b>", "<b>Obj1</b> é mais provavelmente <b>Tracked.</b>")), g(12),
				DesignKit.row(8, DesignKit.button(t("Ask again…", "Perguntar de novo…")), DesignKit.button(t("Copy", "Copiar")), DesignKit.push()), g(20), MebnEditor2Mockups.head(t("Depends on", "Depende de"), t("Open its MFrag", "Abrir a MFrag")), g(4), DesignKit.item(-8, null, "TerrainType(Rgn1)", "VeryRough ✓", false), g(16), DesignKit.strong(t("Leads to", "Leva a")), g(4),
				DesignKit.item(-8, null, "ImageTypeReport(Rpt1)", "Tracked ✓", false), DesignKit.item(-8, null, "Speed(Obj1, T1)", "Slow " + DesignKit.percent(.7207662), false), g(16), quiet(t("Click a state in the network to try a \"what if\". Nothing is written to the ontology.", "Clique em um estado na rede para testar um \"e se\". Nada é gravado na ontologia.")));
		return editor(car(), 2, side, beliefs(net, t("All nodes", "Todos os nós"), t("7 of 7 nodes", "7 de 7 nós")), ins, t("Built from the 20 observations in the ontology: 7 nodes, 7 arcs.", "Construída com as 20 observações da ontologia: 7 nós, 7 arcos."));
	}

	static MebnEditor2Mockups.Doc fraud(String kb) {
		return new MebnEditor2Mockups.Doc(FRAUD, kb, tabs(true), null);
	}

	static JComponent triplestoreAnswer() {
		double no = .0001;
		List<PlugInKit.Node> n = new ArrayList<>();
		n.add(node("s", "isSuspended(enterprise3)", .24, .09, row("true", 1), row("false", 0)).seen(0));
		n.add(node("o1", "ownsSuspendedEnterprise(person1)", .24, .33, row("true", 1), row("false", 0)));
		n.add(node("o2", "ownsSuspendedEnterprise(person2)", .76, .33, row("true", no), row("false", 1 - no)));
		n.add(node("a", "isSuspiciousProcurement(procurement1)", .5, .57, row("true", .70115733), row("false", .29884282)).sel());
		n.add(node("c", "isCompetitionCompromised(procurement1)", .24, .81, row("true", .0028316271), row("false", .99716854)));
		n.add(node("h", "hasSuspiciousCommittee(procurement1)", .76, .81, row("true", .008741241), row("false", .9912589)));
		PlugInKit.Graph net = new PlugInKit.Graph(n, List.of(new PlugInKit.Arc("s", "o1"), new PlugInKit.Arc("o1", "a"), new PlugInKit.Arc("o2", "a"), new PlugInKit.Arc("c", "a"), new PlugInKit.Arc("h", "a")));
		JComponent side = listed(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("1")), g(8), DesignKit.caption(t("From the triplestore", "Do triplestore")), g(2), MebnEditor2Mockups.seen("isSuspended(enterprise3)", "true", false), g(18), DesignKit.section(t("Nodes", "Nós")), g(8), DesignKit.search(t("Filter 26 nodes", "Filtrar 26 nós")), g(6),
				DesignKit.item(-4, null, "existsFrontInEnterprise(ent…", null, false), DesignKit.item(-4, null, "hasCleanHistory(member1)", null, false), DesignKit.item(-4, null, "hasSuspiciousCommittee(pro…", null, false), DesignKit.item(-4, null, "isSuspended(enterprise1)", null, false),
				DesignKit.item(-4, null, "isSuspended(enterprise2)", null, false), DesignKit.item(-4, null, "isSuspiciousProcurement(p…", null, true), DesignKit.item(-4, null, "ownsSuspendedEnterprise(…", null, false), g(4), left(DesignKit.link(t("Show all 26", "Mostrar os 26"))));
		JComponent ins = MebnEditor2Mockups.inspector(R, t("Answer", "Resposta"), DesignKit.wrapped("<b>isSuspiciousProcurement<br>(procurement1)</b>", PX, 14f, DesignKit.p.text()), g(12), bars(new Object[][] { { "true", .70115733 }, { "false", .29884282 } }), g(4), say(t("<b>procurement1</b> is suspicious with a chance of 70.1%.", "<b>procurement1</b> é suspeita com chance de 70,1%.")), g(12),
				DesignKit.row(8, DesignKit.button(t("Ask again…", "Perguntar de novo…")), DesignKit.button(t("Copy", "Copiar")), DesignKit.push()), g(20), MebnEditor2Mockups.head(t("Depends on", "Depende de"), t("Open its MFrag", "Abrir a MFrag")), g(6), chance("ownsSuspendedEnterprise(person1)", 1), chance("hasSuspiciousCommittee(procurement1)", .008741241), chance("isCompetitionCompromised(procurement1)", .0028316271), chance("ownsSuspendedEnterprise(person2)", no));
		return editor(fraud(t("Triplestore: connected", "Triplestore: conectado")), 2, side, beliefs(net, t("The answer and its parents", "A resposta e seus pais"), t("6 of 26 nodes", "6 de 26 nós")), ins, t("Built from http://localhost:7200/procurement: 26 nodes, 25 arcs.", "Construída a partir de http://localhost:7200/procurement: 26 nós, 25 arcos."));
	}

	/** A long node name on its own line, and how likely it is to be true. */
	static JComponent chance(String name, double v) {
		return DesignKit.column(left(DesignKit.text(name, Font.PLAIN, 12.5f, DesignKit.p.text())), g(1), left(DesignKit.caption("true " + DesignKit.percent(v))), g(9));
	}

	static JComponent fraudTree() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), g(8), DesignKit.item(0, null, "FraudPreventionAndDetecti…", null, false), MebnEditor2Mockups.fold("SuspiciousProcurement_MFrag", true, false), DesignKit.item(24, DesignKit.glyph(R), "isSuspiciousProcurem…", null, true)));
		for (String f : new String[] { "SuspiciousCommittee_MFrag", "CompetitionCompromised_M…", "OwnsSuspendedEnterprise_…", "IsSuspended_MFrag", "ProcurementInfo_MFrag", "EnterpriseInfo_MFrag", "PersonalInfo_MFrag", "ParticipantIn_MFrag" }) {
			c.add(MebnEditor2Mockups.fold(f, false, false));
		}
		return MebnEditor2Mockups.side(0, DesignKit.all(c));
	}

	static JComponent fraudCanvas() {
		return MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("FraudPreventionAndDetectionInPublicProcurements_MTheory", "SuspiciousProcurement_MFrag", t("1 resident · 3 inputs · 2 context nodes · 3 variables", "1 residente · 3 entradas · 2 nós de contexto · 3 variáveis"),
				List.of(n("a", V, "isA(procurement, Procurement)", null, 150, 120), n("b", V, "isA(person, Person)", null, 370, 120), n("c", V, "isA(enterprise, Enterprise)", null, 570, 120), n("d", C, "isParticipantIn(enterprise, procurement)", null, 200, 195), n("e", C, "isResponsibleFor(person, enterprise)", null, 520, 195),
						n("f", I, "hasSuspiciousCommittee(procurement)", null, 190, 290), n("g", I, "ownsSuspendedEnterprise(person)", null, 540, 290), n("h", I, "isCompetitionCompromised(procurement)", null, 365, 360), n("r", R, "isSuspiciousProcurement(procurement)", "true · false", 365, 480)),
				new String[][] { { "f", "r" }, { "g", "r" }, { "h", "r" } }, "r"));
	}

	// ---- 12: nothing to ask about yet ----

	static JComponent noEntities() {
		MebnEditor2Mockups.Doc d = new MebnEditor2Mockups.Doc(FLAGS, t("Knowledge base: this ontology, no facts", "Base: esta ontologia, sem fatos"), tabs(false), null);
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter nodes and MFrags", "Filtrar nós e MFrags")), g(8), DesignKit.item(0, null, "ProcurementRedFlags", "20 MFrags", false)));
		for (String f : new String[] { "CandidatePair_MF", "Control_MF", "Identity_MF", "InLot_MF", "Cartel_MF", "Contract_MF", "Rigging_MF" }) {
			c.add(MebnEditor2Mockups.fold(f, f.equals("Rigging_MF"), false));
		}
		c.add(DesignKit.item(24, DesignKit.glyph(R), "Collusion(l)", null, true));
		c.add(DesignKit.item(24, DesignKit.glyph(I), "Related(o1, o2)", null, false));
		c.add(DesignKit.item(24, DesignKit.glyph(I), "Steers(b, q)", null, false));
		c.add(DesignKit.item(24, DesignKit.glyph(I), "CartelActive(m, q)", null, false));
		for (String f : new String[] { "PeriodOf_MF", "Award_MF", "Buyer_MF", "Tender_MF", "NamedIn_MF", "MarketOf_MF", "Period_MF", "Related_MF" }) {
			c.add(MebnEditor2Mockups.fold(f, false, false));
		}
		c.addAll(List.of(g(4), DesignKit.pad(DesignKit.caption(t("5 more below", "Mais 5 abaixo")), 0, 8, 0, 0)));
		JComponent canvas = MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("ProcurementRedFlags", "Rigging_MF", t("1 resident · 3 inputs · 5 context nodes · 7 variables", "1 residente · 3 entradas · 5 nós de contexto · 7 variáveis"),
				List.of(n("1", V, "isA(o1, Organisation)", null, 110, 112), n("2", V, "isA(o2, Organisation)", null, 290, 112), n("3", V, "isA(p, Procedure)", null, 460, 112), n("4", V, "isA(b, Buyer)", null, 605, 112), n("5", V, "isA(q, Period)", null, 195, 152), n("6", V, "isA(l, Lot)", null, 325, 152), n("7", V, "isA(m, Market)", null, 455, 152),
						n("8", C, "p = ProcedureOf(l)", null, 135, 212), n("9", C, "q = PeriodOf(l)", null, 320, 212), n("10", C, "m = MarketOf(l)", null, 500, 212), n("11", C, "RivalPair(l, o1, o2)", null, 230, 268), n("12", C, "b = BuyerOf(p)", null, 415, 268),
						n("r", I, "Related(o1, o2)", t("from Related_MF", "de Related_MF"), 120, 355), n("s", I, "Steers(b, q)", t("from Buyer_MF", "de Buyer_MF"), 340, 355), n("k", I, "CartelActive(m, q)", t("from Cartel_MF", "de Cartel_MF"), 560, 355), n("c", R, "Collusion(l)", "true · false", 340, 480)),
				new String[][] { { "r", "c" }, { "s", "c" }, { "k", "c" } }, "c"));
		JComboBox<String> none = DesignKit.combo(t("No entities yet", "Nenhuma entidade"));
		none.setEnabled(false);
		JComponent ins = MebnEditor2Mockups.inspector(null, t("Ask a question", "Fazer uma pergunta"), DesignKit.strong(t("What do you want to know?", "O que você quer saber?")), g(6), DesignKit.item(-8, DesignKit.glyph(R), "Collusion(l)", null, true), g(14), DesignKit.strong(t("For which entities?", "Para quais entidades?")), g(8), DesignKit.caption("l · Lot"), g(3), none, g(14),
				DesignKit.note(t("<b>This ontology has a model, but no entities.</b> A question needs at least one Lot, and facts about it.", "<b>Esta ontologia tem um modelo, mas nenhuma entidade.</b> Uma pergunta precisa de pelo menos um Lot e de fatos sobre ele."), 172, true), g(12), DesignKit.strong(t("What you can do", "O que você pode fazer")), g(8),
				DesignKit.row(8, DesignKit.button(t("Add entities", "Adicionar entidades")), DesignKit.push()), g(4), quiet(t("In the Entities tab, then their facts in Evidence.", "Na aba Entidades, e depois os fatos em Evidências.")), g(12), DesignKit.row(8, DesignKit.button(t("Read facts from another file…", "Ler fatos de outro arquivo…")), DesignKit.push()), g(4),
				quiet(t("Another ontology that uses this model.", "Outra ontologia que usa este modelo.")));
		return editor(d, 0, MebnEditor2Mockups.side(0, DesignKit.all(c)), canvas, ins, t("Opened as PR-OWL 2. This file stores no positions, so its MFrags were laid out.", "Aberto como PR-OWL 2. O arquivo não guarda posições, então as MFrags foram organizadas."));
	}
}
