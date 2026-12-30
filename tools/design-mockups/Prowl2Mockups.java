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
 * stores no positions, entities or observations. The tab Ontology (#4794): what the
 * files of these examples say, and unbbayes.gui.mebn.ontology.protege/examples/SPL for the imports; 27 shows the facts of the RL
 * example's own .ttl. New here, not in today's plug-in: the reading summary, the table that links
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
			s.put("04-properties", () -> properties(false));
			s.put("05-imports", Prowl2Mockups::imports);
			s.put("06-knowledge-base", () -> knowledgeBase(0));
			s.put("07-protege-reasoner", () -> knowledgeBase(1));
			s.put("08-triplestore", () -> knowledgeBase(2));
			s.put("09-ask", Prowl2Mockups::ask);
			s.put("10-answer", Prowl2Mockups::answer);
			s.put("11-triplestore-answer", Prowl2Mockups::triplestoreAnswer);
			s.put("12-no-entities", Prowl2Mockups::noEntities);
			s.put("13-not-checked", Prowl2Mockups::notChecked);
			s.put("14-two-arguments", () -> properties(true));
			s.put("15-knowledge-menu", () -> knowledgeMenu(false));
			s.put("16-owl-entities", Prowl2Mockups::owlEntities);
			s.put("17-save-as", Prowl2Mockups::saveAs);
			s.put("18-separate-file", () -> knowledgeBase(3));
			s.put("19-separate-menu", () -> knowledgeMenu(true));
			s.put("20-some-not-added", Prowl2Mockups::someNotAdded);
			s.put("21-connect-first", Prowl2Mockups::connectFirst);
			s.put("22-damaged", Prowl2Mockups::damaged);
			s.put("23-ontology", () -> wholeOntology(false));
			s.put("24-individual", Prowl2Mockups::reportClass);
			s.put("25-property", () -> wholeOntology(true));
			s.put("26-find", Prowl2Mockups::findInImports);
			s.put("27-triplestore-individuals", Prowl2Mockups::triplestoreIndividuals);
			s.put("28-beside-protege", Prowl2Mockups::besideProtege);
			s.put("29-no-individuals", Prowl2Mockups::noIndividuals);
			s.put("30-classes-below", Prowl2Mockups::classTree);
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
		return plugInTab(CAR, on, page, status);
	}

	static JComponent plugInTab(String file, int on, JComponent page, String status) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		JPanel h = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		h.add(DesignKit.pad(DesignKit.tabs(on, tabs(false)), 0, 6, 0, 0));
		x.add(h, BorderLayout.NORTH);
		x.add(page);
		x.add(DesignKit.status(status, null), BorderLayout.SOUTH);
		return app(file, x);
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
				List.of(n("v1", V, "isA(tPrev, TimeStep)", null, 150, 108), n("v2", V, "isA(t, TimeStep)", null, 335, 108), n("v3", V, "isA(obj, Object)", null, 505, 108), n("v4", V, "isA(rpt, Report)", null, 245, 154), n("v5", V, "isA(rgn, Region)", null, 425, 154),
						n("c1", C, "rgn = Location(obj)", null, 215, 208), n("c2", C, "obj = ReportedObject(rpt)", null, 440, 208), n("c3", C, "¬ isFirstTimeStep(t)", null, 215, 266), n("c4", C, "tPrev = PreviousTime(t)", null, 440, 266),
						n("i1", I, "ObjectType(obj)", t("from Object_MFrag", "de Object_MFrag"), 125, 342), n("i2", I, "Speed(obj, tPrev)", here, 355, 342), n("i3", I, "TerrainType(rgn)", t("from TerrainType_MFrag", "de TerrainType_MFrag"), 600, 342),
						n("s", R, "Speed(obj, t)", t("5 states, Stationary to VeryFast", "5 estados, de Stationary a VeryFast"), 355, 440), n("m", R, "MTI(rpt, t)", "Fast · Medium · Slow · NoReport", 355, 530)),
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

	// ---- 22: the file is damaged ----

	/** What the file lacked comes first, because saving over the file would lose it for good. */
	static JComponent damaged() {
		JComponent ins = MebnEditor2Mockups.inspector(null, t("What was read", "O que foi lido"), DesignKit.strong(t("Missing in the file", "O que falta no arquivo")), g(6),
				DesignKit.note(t("<b>The .ubf file ends too early.</b> The places and colors of nodes and the order of time steps may be missing. The rest comes from the .owl file.", "<b>O arquivo .ubf termina antes do fim.</b> Podem faltar o lugar e a cor dos nós e a ordem dos passos de tempo. O resto vem do arquivo .owl."), 172, true), g(6),
				say(t("If you have another copy, open that one.", "Se você tem outra cópia, abra essa cópia.")), g(4), left(DesignKit.link(t("Details", "Detalhes"))), g(18),
				DesignKit.strong(t("The model", "O modelo")), g(6), fact("MFrags", "6"), g(3), fact(t("Resident nodes", "Nós residentes"), "12"), g(16), DesignKit.strong(t("The facts", "Os fatos")), g(6), fact(t("Entities", "Entidades"), "11"), g(3), fact(t("Observations", "Observações"), "20"), g(18),
				DesignKit.strong(t("To look at", "Para conferir")), g(6), say(t("3 nodes don't say how their arguments match their property.", "3 nós não dizem como seus argumentos correspondem à propriedade.")), g(8), DesignKit.row(8, DesignKit.button(t("Show them", "Mostrar")), DesignKit.push()));
		return editor(car(), 0, carTree("Speed_MFrag", "Speed_MFrag"), speedCanvas(), ins, t("Opened in part: VehicleIdentification.ubf is incomplete.", "Aberto em parte: VehicleIdentification.ubf está incompleto."));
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
				CoreMockups.box(t("Remember for this file", "Lembrar para este arquivo"), true), DesignKit.pad(DesignKit.caption(t("To choose again: File › Open as…", "Para escolher de novo: Arquivo › Abrir como…")), 0, 24, 0, 0));
		return dialog(base, t("Open as…", "Abrir como…"), c, 560, 340, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Open", "Abrir")));
	}

	// ---- 3: a node and its property ----

	/** An OWL property: a small arrow between two dots, so it is never taken for a node. */
	/** A property that links two things ends in an arrow; one that holds a value (a number, a word, true or false) ends in a square. */
	static Icon property() {
		return property(false);
	}

	static Icon property(boolean value) {
		return DesignKit.icon(18, 14, g -> {
			g.setColor(DesignKit.p.arc());
			g.fill(new Ellipse2D.Double(1, 5, 5, 5));
			g.setStroke(new BasicStroke(1.5f));
			g.draw(new Line2D.Double(6, 7.5, value ? 11 : 13, 7.5));
			if (value) {
				g.draw(new Rectangle2D.Double(11.5, 4.5, 5.5, 5.5));
			} else {
				DesignKit.head(g, 17, 7.5, 0, DesignKit.p.arc());
			}
		});
	}

	static JComponent propertyList(String sel, boolean compact) {
		String[][] p = { { "GISReport", "GISReport" }, { "isFirstTimeStep", "isFirstTimeStep" }, { "Location", "Location" }, { "MTI", "MTI" }, { "MTI_hasReport", "" }, { "MTI_hasTimeStep", "" }, { "MTI_isReportOf", "" }, { "MTI_isTimeStepOf", "" }, { "ObjectType", "ObjectType" }, { "PreviousTime", "PreviousTime" },
				{ "ReportedObject", "ReportedObject" }, { "ReportedRegion", "ReportedRegion" }, { "reportsVehicleType", "ImageTypeReport" }, { "Speed", "Speed" }, { "TerrainType", "TerrainType" }, { "Weather", "Weather" } };
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.search(t("Filter 16 properties", "Filtrar 16 propriedades")), g(6)));
		for (String[] x : p) {
			c.add(DesignKit.item(-4, property(x[0].equals("isFirstTimeStep")), x[0], x[1].isEmpty() ? "" : t("has a node", "tem nó"), x[0].equals(sel)));
		}
		c.add(g(8));
		c.add(DesignKit.wrapped(compact ? t("Drag one or more to the MFrag to make a node for each.", "Arraste uma ou mais para a MFrag para criar um nó para cada uma.")
				: t("Select one or more to make a node for each.", "Selecione uma ou mais para criar um nó para cada uma."), compact ? 168 : PX, 12f, DesignKit.p.mutedText()));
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
				MebnEditor2Mockups.head(t("States", "Estados"), t("Edit…", "Editar…")), g(6), DesignKit.row(6, DesignKit.chip("Tracked"), DesignKit.chip("Wheeled"), DesignKit.chip("NonVehicle"), DesignKit.push()), g(16), MebnEditor2Mockups.head(t("OWL property", "Propriedade OWL"), t("Change…", "Trocar…")), g(4),
				DesignKit.item(-8, property(), "ObjectType", null, false), g(2), quiet(t("Facts of this property are observations of this node.", "Os fatos desta propriedade são observações deste nó.")), g(10), DesignKit.caption(t("In each fact, obj is", "Em cada fato, obj é")), g(3),
				DesignKit.combo(t("the one it is about (subject)", "de quem se fala (sujeito)"), t("the value (object)", "o valor (objeto)")), g(8), left(DesignKit.link(t("Remove the link", "Remover a ligação"))), g(16), MebnEditor2Mockups.head(t("Depends on", "Depende de"), null), g(4),
				DesignKit.item(-8, DesignKit.glyph(I), "TerrainType(rgn)", null, false), g(12), MebnEditor2Mockups.head(t("Probability table", "Tabela de probabilidades"), null), g(6), DesignKit.row(8, DesignKit.button(t("Edit table", "Editar tabela")), DesignKit.push()), g(16), MebnEditor2Mockups.appearance());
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

	static JComponent properties(boolean two) {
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
		top.add(MebnLearningMockups.table(new int[] { 178, 168 }, 33, two ? 4 : 6, new String[] { t("Node", "Nó"), t("OWL property", "Propriedade OWL"), t("Its arguments in the property", "Seus argumentos na propriedade") }, rows), BorderLayout.NORTH);
		mid.add(top);
		JComponent ins = two ? twoArguments() : oneArgument();
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(DesignKit.fixed(CoreMockups.framed(side, 0, 1), 268), BorderLayout.WEST);
		x.add(DesignKit.pad(mid, 16, 18, 16, 18));
		x.add(DesignKit.fixed(CoreMockups.framed(ins, 1, 0), 284), BorderLayout.EAST);
		return plugInTab(2, x, t("12 nodes, 16 properties. 3 nodes to look at.", "12 nós, 16 propriedades. 3 nós a conferir."));
	}

	// ---- 5: imports ----

	static JComponent oneArgument() {
		return MebnEditor2Mockups.inspector(R, "PreviousTime(t)", DesignKit.caption(t("OWL property", "Propriedade OWL")), g(3), DesignKit.combo("PreviousTime"), g(4), quiet(t("Links two things (object property)", "Liga duas coisas (propriedade de objeto)")), g(6), DesignKit.row(12, DesignKit.link(t("New property…", "Nova propriedade…")), DesignKit.link(t("Remove the link", "Remover a ligação")), DesignKit.push()), g(18),
				DesignKit.strong(t("In each fact, what is t?", "Em cada fato, o que é t?")), g(8), CoreMockups.radio(t("The one it is about (subject)", "De quem se fala (sujeito)"), true), g(2), CoreMockups.radio(t("The value (object)", "O valor (objeto)"), false), g(2), CoreMockups.radio(t("Linked by another property…", "Ligado por outra propriedade…"), false), g(2), CoreMockups.radio(t("Not said", "Não informado"), false), g(10),
				DesignKit.note(t("Suggested, because this node has one argument. The file doesn't say it.", "Sugestão, porque este nó tem um só argumento. O arquivo não diz."), 172, false), g(12), DesignKit.row(8, DesignKit.primary(t("Use this", "Usar isto")), DesignKit.push()), g(20),
				DesignKit.strong(t("An example from this file", "Um exemplo deste arquivo")), g(6), say("<b>T2</b> PreviousTime <b>T1</b>"), g(3), quiet(t("becomes PreviousTime(T2) = T1", "vira PreviousTime(T2) = T1")));
	}

	/** Two arguments: neither is the subject of the property, so each is reached by a property of its own. */
	static JComponent twoArguments() {
		String by = t("Linked by another property", "Ligado por outra propriedade"), about = t("The one it is about (subject)", "De quem se fala (sujeito)"), value = t("The value (object)", "O valor (objeto)"), none = t("Not said", "Não informado");
		String object = t("%s is its value (object)", "%s é o valor dela (objeto)"), subject = t("%s is the one it is about (subject)", "%s é de quem ela fala (sujeito)");
		return MebnEditor2Mockups.inspector(R, "MTI(rpt, t)", DesignKit.caption(t("OWL property", "Propriedade OWL")), g(3), DesignKit.combo("MTI"), g(4), quiet(t("Links two things (object property)", "Liga duas coisas (propriedade de objeto)")), g(6), DesignKit.row(12, DesignKit.link(t("New property…", "Nova propriedade…")), DesignKit.link(t("Remove the link", "Remover a ligação")), DesignKit.push()), g(18),
				DesignKit.strong(t("In each fact, what is rpt?", "Em cada fato, o que é rpt?")), g(6), DesignKit.combo(by, about, value, none), g(6), DesignKit.combo("MTI_hasReport"), g(6), DesignKit.combo(String.format(object, "rpt"), String.format(subject, "rpt"), none), g(16),
				DesignKit.strong(t("In each fact, what is t?", "Em cada fato, o que é t?")), g(6), DesignKit.combo(by, about, value, none), g(6), DesignKit.combo("MTI_hasTimeStep"), g(6), DesignKit.combo(String.format(object, "t"), String.format(subject, "t"), none), g(20),
				DesignKit.strong(t("An example from this file", "Um exemplo deste arquivo")), g(6), say("FINDING_MTI_Rpt1_T1_Slow"), g(3), say("MTI_hasReport <b>Rpt1</b><br>MTI_hasTimeStep <b>T1</b><br>MTI <b>Slow</b>"), g(3), quiet(t("becomes MTI(Rpt1, T1) = Slow", "vira MTI(Rpt1, T1) = Slow")));
	}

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
				double w = 390, mid = getWidth() / 2d, l = mid - w - 30, r = mid + 30;
				BasicStroke line = new BasicStroke(1.7f);
				DesignKit.arrow(g, mid - 90, 160, l + w / 2, 258, DesignKit.p.arc(), line);
				DesignKit.arrow(g, mid + 90, 160, r + w / 2, 258, DesignKit.p.arc(), line);
				DesignKit.arrow(g, r + w / 2, 374, r + w / 2, 472, DesignKit.p.arc(), line);
				PlugInKit.chip(g, t("imports", "importa"), (mid - 90 + l + w / 2) / 2, 209, false);
				PlugInKit.chip(g, t("imports", "importa"), (mid + 90 + r + w / 2) / 2, 209, false);
				PlugInKit.chip(g, t("imports", "importa"), r + w / 2, 423, false);
				box(g, mid - w / 2, 68, w, 92, false, "FeatureRecommendation10.owl", t("This file", "Este arquivo"), t("The model: 7 MFrags and 12 resident nodes", "O modelo: 7 MFrags e 12 nós residentes"));
				box(g, l, 260, w, 114, false, "pr-owl2.owl", t("Comes with UnBBayes", "Vem com o UnBBayes"), t("The words a PR-OWL 2 model is written in:", "O vocabulário de um modelo PR-OWL 2:"), t("33 classes and 45 properties", "33 classes e 45 propriedades"));
				box(g, r, 260, w, 114, true, "unbbayesConfigurationTransition.owl", t("In this model's folder", "Na pasta deste modelo"), t("19 classes and 4 properties", "19 classes e 4 propriedades"));
				box(g, r, 474, w, 92, false, "unbbayesFeatureModel.owl", t("In this model's folder", "Na pasta deste modelo"), t("56 classes, 28 properties and 15 individuals", "56 classes, 28 propriedades e 15 indivíduos"));
				g.dispose();
			}
		};
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(8, DesignKit.body(t("This model can use what is in the ontologies it imports.", "Este modelo pode usar o que está nas ontologias que ele importa.")), DesignKit.push(), DesignKit.button(t("Import a file…", "Importar um arquivo…")),
				DesignKit.button(t("Import from an address…", "Importar de um endereço…"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 8, 14, 8, 14);
		JPanel mid = DesignKit.panel(new BorderLayout());
		mid.add(tools, BorderLayout.NORTH);
		mid.add(c);
		JComponent ins = MebnEditor2Mockups.inspector(M, t("Imported ontology", "Ontologia importada"), DesignKit.strong(t("Name", "Nome")), g(4), say("unbbayesConfiguration<br>Transition.owl"), g(16),
				DesignKit.strong(t("Address (IRI)", "Endereço (IRI)")), g(4), say("http://www.cic.unb.br/TES/2010/<br>02/shou/unbbayesConfiguration<br>Transition.owl"), g(16), DesignKit.strong(t("Read from", "Lida de")), g(4),
				say(t("A file with the same name, in this model's folder.", "Um arquivo com o mesmo nome, na pasta deste modelo.")), g(16), DesignKit.strong(t("Imported by", "Importada por")), g(4), say("FeatureRecommendation10.owl"), g(18),
				DesignKit.strong(t("If you remove it", "Se você a remover")), g(4), say(t("unbbayesFeatureModel.owl goes with it, because only this one imports it. The model uses 59 names from there.", "unbbayesFeatureModel.owl sai junto, porque só esta a importa. O modelo usa 59 nomes de lá.")), g(8),
				DesignKit.row(8, DesignKit.button(t("Remove the import…", "Remover a importação…")), DesignKit.push()));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(mid);
		x.add(DesignKit.fixed(CoreMockups.framed(ins, 1, 0), 284), BorderLayout.EAST);
		return plugInTab("FeatureRecommendation10.ubf", 1, x, t("4 ontologies, all found.", "4 ontologias, todas encontradas."));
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
			c.add(CoreMockups.algorithm(t("In the ontology (PR-OWL 2)", "Na ontologia (PR-OWL 2)"), t("Recommended for this file: VehicleIdentification.owl has 20 observations.", "Recomendado para este arquivo: VehicleIdentification.owl tem 20 observações."), on == 0 || on == 3));
		}
		if (on == 1) {
			c.addAll(List.of(g(4), CoreMockups.algorithm(t("In the ontology, with Protégé's reasoner", "Na ontologia, com o raciocinador do Protégé"), t("The same facts, and you choose the program that reasons about them.", "Os mesmos fatos, e você escolhe o programa que raciocina sobre eles."), true)));
		}
		c.addAll(List.of(g(4), CoreMockups.algorithm(t("In evidence files (PowerLoom)", "Em arquivos de evidências (PowerLoom)"), t("For facts in evidence files (.plm) beside the model.", "Para fatos em arquivos de evidências (.plm) ao lado do modelo."), false), g(18)));
		if (rl) {
			c.addAll(List.of(DesignKit.section(t("Connection", "Conexão")), g(8), DesignKit.row(10, DesignKit.fixed(DesignKit.body(t("Address", "Endereço")), 100), DesignKit.field("http://localhost:7200/", "")), g(8),
					DesignKit.row(10, DesignKit.fixed(DesignKit.body(t("Repository", "Repositório")), 100), DesignKit.field("procurement", "")), g(10), DesignKit.row(10, DesignKit.gap(1), DesignKit.primary(t("Connect", "Conectar")), DesignKit.push(), DesignKit.body(t("Not connected", "Não conectado"))), g(12),
					DesignKit.note(t("<b>Nothing answers at http://localhost:7200/.</b> Is GraphDB running? Start it and choose Connect again, or check the address.", "<b>Nada responde em http://localhost:7200/.</b> O GraphDB está em execução? Inicie-o e escolha Conectar de novo, ou confira o endereço."), 392, true)));
		} else {
			if (on == 1) {
				c.addAll(List.of(DesignKit.section(t("Reasoner", "Raciocinador")), g(4), DesignKit.wrapped(t("The program that finds what follows from the facts.", "O programa que descobre o que decorre dos fatos."), 392, 12f, DesignKit.p.mutedText()), g(6), CoreMockups.radio(t("None: use only the facts written in the ontology", "Nenhum: usar só os fatos escritos na ontologia"), false), g(2),
						CoreMockups.radio("HermiT 1.3.1", true), g(16)));
			}
			c.addAll(List.of(DesignKit.section(t("Settings", "Configurações")), g(6), CoreMockups.box(t("Keep the facts in a separate ontology file", "Guardar os fatos em um arquivo de ontologia separado"), on == 3),
					DesignKit.pad(on == 3 ? DesignKit.column(DesignKit.row(8, DesignKit.field("VehicleFacts.owl", ""), DesignKit.button(t("Choose…", "Escolher…"))), g(5), DesignKit.caption(t("Load evidence and Save evidence ask for the file, and suggest this one.", "Carregar e Salvar evidências perguntam o arquivo e sugerem este.")))
							: DesignKit.caption(t("Off: the facts are in VehicleIdentification.owl, with the model.", "Desligado: os fatos estão em VehicleIdentification.owl, com o modelo.")), on == 3 ? 4 : 0, 24, 0, 0)));
			if (on == 0 || on == 3) {
				c.addAll(List.of(g(8), CoreMockups.box(t("Let nodes use rdf:type, the type of an individual", "Permitir que os nós usem rdf:type, o tipo de um indivíduo"), false),
						DesignKit.pad(DesignKit.caption(t("rdf:type is then in the list of OWL properties.", "rdf:type passa a aparecer na lista de propriedades OWL.")), 0, 24, 0, 0), g(18), left(DesignKit.caption(t("The program that reasons about the ontology is HermiT, which comes with this plug-in.", "O programa que raciocina sobre a ontologia é o HermiT, que vem com este plug-in.")))));
			}
		}
		return dialog(base, t("MEBN options", "Opções de MEBN"), DesignKit.all(c), 600, on == 0 ? 462 : on == 1 ? 530 : on == 3 ? 500 : 500, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary("OK"));
	}

	// ---- 15: load, save and clear the facts ----

	/** The facts are in the ontology, so loading and saving need no file window and lose their "…". */
	static JComponent knowledgeMenu(boolean apart) {
		String dots = apart ? "…" : "";
		JComponent base = editor(apart ? new MebnEditor2Mockups.Doc(CAR, t("Knowledge base: VehicleFacts, 20 observations", "Base: VehicleFacts, 20 observações"), tabs(false), null) : car(), 0, carTree("Speed_MFrag", "Speed_MFrag"), speedCanvas(), null, apart ? t("11 entities and 20 observations were read from VehicleFacts.owl.", "11 entidades e 20 observações foram lidas de VehicleFacts.owl.") : read());
		DesignKit.Rounded menu = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 8);
		menu.setLayout(new BorderLayout());
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.pad(DesignKit.column(DesignKit.strong(t("11 entities, 20 observations", "11 entidades, 20 observações")), g(2), DesignKit.caption(apart ? t("In VehicleFacts.owl, apart from the model", "Em VehicleFacts.owl, fora do modelo") : t("In VehicleIdentification.owl, with the model", "Em VehicleIdentification.owl, com o modelo"))), 6, 12, 8, 12), MebnEditor2Mockups.line()));
		if (apart) { // the lists of the MEBN editor, with the ontologies of the folder
			c.addAll(List.of(MebnEditor2Mockups.heading(t("In this model's folder", "Na pasta deste modelo"), t("Each one adds to what is loaded.", "Cada uma se soma ao que já está carregado.")), MebnEditor2Mockups.evidence("VehicleFacts.owl", null, true, false), MebnEditor2Mockups.evidence("VehicleFacts-night.owl", null, false, true), MebnEditor2Mockups.line()));
		}
		c.addAll(List.of(DesignKit.item(4, null, t("Load evidence", "Carregar evidências") + dots, null, !apart), DesignKit.item(4, null, apart ? t("Save evidence…", "Salvar evidências…") : t("Save the model with its evidence", "Salvar o modelo com as evidências"), null, false), DesignKit.item(4, null, t("Clear evidence…", "Limpar evidências…"), null, false), MebnEditor2Mockups.line(),
				DesignKit.item(4, null, t("Choose another knowledge base…", "Escolher outra base…"), null, false)));
		menu.add(DesignKit.all(c));
		DesignKit.pad(menu, 6, 4, 6, 4);
		return MebnEditor2Mockups.over(base, menu, 786, 164, 326, menu.getPreferredSize().height, false);
	}

	// ---- 16: Protégé's own editor ----

	/** Protégé draws this part itself, so the picture shows only its place and what is around it. */
	/** Three properties were dropped and one of them has a node already: the other two are made, and one note says so. */
	static JComponent someNotAdded() {
		JPanel side = DesignKit.panel(new BorderLayout());
		side.add(DesignKit.tabs(1, t("Model", "Modelo"), t("OWL properties", "Propriedades OWL"), "⋯"), BorderLayout.NORTH);
		side.add(DesignKit.pad(propertyList("Speed", true), 10, 10, 10, 10));
		JComponent canvas = MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("VehiclesIdentification_MTheory", "Region_MFrag", t("3 residents · 1 variable", "3 residentes · 1 variável"),
				List.of(n("rgn", V, "isA(rgn, Region)", null, 370, 140), n("w", R, "Weather(rgn)", "Clear · Cloudy", 370, 250), n("a", R, "MTI_hasReport", "true · false", 250, 380), n("b", R, "MTI_hasTimeStep", "true · false", 490, 380)), new String[0][], "a"));
		JPanel centre = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		centre.add(DesignKit.pad(DesignKit.row(12, DesignKit.wide(DesignKit.note(t("<b>2 of the 3 nodes were added.</b> Speed wasn't: there is already a node with this name, in Speed_MFrag.", "<b>2 dos 3 nós foram adicionados.</b> Speed não: já existe um nó com esse nome, em Speed_MFrag."), 520, true)), DesignKit.button(t("Show it", "Mostrar")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 10, 12, 4, 12), BorderLayout.NORTH);
		centre.add(canvas);
		return editor(car(), 0, side, centre, null, t("2 nodes added to Region_MFrag. 1 wasn't.", "2 nós adicionados a Region_MFrag. 1 não."));
	}

	static JComponent owlEntities() {
		JPanel tools = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		tools.add(DesignKit.row(10, DesignKit.body(t("The classes, properties and individuals of VehicleIdentification.owl", "As classes, propriedades e indivíduos de VehicleIdentification.owl")), DesignKit.push(), DesignKit.caption("HermiT 1.3.1"), DesignKit.button(t("Update what follows from the facts", "Atualizar o que decorre dos fatos"))));
		DesignKit.pad(DesignKit.edge(tools, 0, 0, 1, 0), 8, 14, 8, 14);
		JPanel hole = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		hole.setLayout(new GridBagLayout());
		hole.add(DesignKit.column(DesignKit.strong(t("Protégé's own editor", "O editor do próprio Protégé")), g(6), DesignKit.wrapped(t("It appears here as it does today, with its own menus and tabs. This design doesn't change it.", "Ele aparece aqui como hoje, com seus próprios menus e abas. Este desenho não o altera."), 330, 13f, DesignKit.p.mutedText())));
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(tools, BorderLayout.NORTH);
		x.add(DesignKit.pad(hole, 18, 18, 18, 18));
		JPanel page = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		JPanel h = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		h.add(DesignKit.pad(DesignKit.tabs(1, tabs(true)), 0, 6, 0, 0));
		page.add(h, BorderLayout.NORTH);
		page.add(x);
		page.add(DesignKit.status(t("Protégé and the model use the same ontology.", "O Protégé e o modelo usam a mesma ontologia."), null), BorderLayout.SOUTH);
		return app(CAR, page);
	}

	// ---- 17: save in another format ----

	static JComponent saveAs() {
		JComponent c = DesignKit.column(DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("VehicleIdentification", ""), g(4), DesignKit.caption(t("Writes VehicleIdentification.ubf and VehicleIdentification.owl.", "Grava VehicleIdentification.ubf e VehicleIdentification.owl.")), g(16), DesignKit.section(t("Format", "Formato")), g(8),
				CoreMockups.algorithm("PR-OWL 2", t("As it was opened. The ontology holds the model and the facts.", "Como foi aberto. A ontologia contém o modelo e os fatos."), true), g(4),
				CoreMockups.algorithm(t("MEBN (PR-OWL 1)", "MEBN (PR-OWL 1)"), t("Opens without this plug-in. The links to OWL properties are lost.", "Abre sem este plug-in. As ligações com propriedades OWL se perdem."), false), g(16),
				CoreMockups.box(t("Also write this session's answers in the ontology (1)", "Gravar também as respostas desta sessão na ontologia (1)"), true));
		return dialog(answer(), t("Save as…", "Salvar como…"), c, 560, 372, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Save", "Salvar")));
	}

	// ---- 9: ask ----

	static JComponent ask() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.strong(t("What do you want to know?", "O que você quer saber?")), g(6), DesignKit.search(t("Filter nodes", "Filtrar nós")), g(6)));
		for (String s : new String[] { "GISReport(rpt)", "ImageTypeReport(rpt)", "isFirstTimeStep(t)", "Location(obj)", "MTI(rpt, t)", "ObjectType(obj)", "PreviousTime(t)" }) {
			c.add(DesignKit.item(0, DesignKit.glyph(R), s, null, s.startsWith("ObjectType")));
		}
		c.addAll(List.of(g(16), DesignKit.strong(t("For which entities?", "Para quais entidades?")), g(8), DesignKit.caption("obj · Object"), g(3), DesignKit.combo("Obj1", "Obj2"), g(16),
				quiet(t("Uses the 20 observations in the knowledge base.", "Usa as 20 observações da base de conhecimento.")), g(12), DesignKit.row(8, DesignKit.primary(t("Ask", "Perguntar")), DesignKit.push())));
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
		JComponent side = listed(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("3")), g(8), DesignKit.caption(t("From the knowledge base", "Da base de conhecimento")), g(2), MebnEditor2Mockups.seen("ImageTypeReport(Rpt1)", "Tracked", false), MebnEditor2Mockups.seen("MTI(Rpt1, T1)", "Slow", false), MebnEditor2Mockups.seen("TerrainType(Rgn1)", "VeryRough", false), g(18),
				DesignKit.section(t("Nodes", "Nós")), g(8), DesignKit.search(t("Filter 7 nodes", "Filtrar 7 nós")), g(6), believed("ObjectType(Obj1)", "Tracked", .9683617, true), believed("Speed(Obj1, T0)", "Medium", .5038394, false), believed("Speed(Obj1, T1)", "Slow", .7207662, false), believed("Weather(Rgn1)", "Clear", .7925293, false));
		JComponent ins = MebnEditor2Mockups.inspector(R, t("Answer", "Resposta"), DesignKit.section("ObjectType(Obj1)"), g(12), bars(new Object[][] { { "NonVehicle", .011430938 }, { "Tracked", .9683617 }, { "Wheeled", .020207463 } }), g(12),
				DesignKit.row(8, DesignKit.button(t("Ask again…", "Perguntar de novo…")), DesignKit.button(t("Copy", "Copiar")), DesignKit.push()), g(20), MebnEditor2Mockups.head(t("Depends on", "Depende de"), t("Open its MFrag", "Abrir a MFrag")), g(4), DesignKit.item(-8, null, "TerrainType(Rgn1)", "VeryRough ✓", false));
		return editor(car(), 2, side, beliefs(net, t("All nodes", "Todos os nós"), t("7 of 7 nodes", "7 de 7 nós")), ins, t("7 nodes, 7 arcs, and 3 of the 20 observations in the knowledge base.", "7 nós, 7 arcos e 3 das 20 observações da base de conhecimento."));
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
		JComponent side = listed(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("1")), g(8), DesignKit.caption(t("From the knowledge base", "Da base de conhecimento")), g(2), MebnEditor2Mockups.seen("isSuspended(enterprise3)", "true", false), g(18), DesignKit.section(t("Nodes", "Nós")), g(8), DesignKit.search(t("Filter 26 nodes", "Filtrar 26 nós")), g(6),
				DesignKit.item(-4, null, "existsFrontInEnterprise(ent…", null, false), DesignKit.item(-4, null, "hasCleanHistory(member1)", null, false), DesignKit.item(-4, null, "hasSuspiciousCommittee(pro…", null, false), DesignKit.item(-4, null, "isSuspended(enterprise1)", null, false),
				DesignKit.item(-4, null, "isSuspended(enterprise2)", null, false), DesignKit.item(-4, null, "isSuspiciousProcurement(p…", null, true), DesignKit.item(-4, null, "ownsSuspendedEnterprise(…", null, false), g(4), left(DesignKit.link(t("Show all 26", "Mostrar os 26"))));
		JComponent ins = MebnEditor2Mockups.inspector(R, t("Answer", "Resposta"), DesignKit.wrapped("<b>isSuspiciousProcurement<br>(procurement1)</b>", PX, 14f, DesignKit.p.text()), g(12), bars(new Object[][] { { "true", .70115733 }, { "false", .29884282 } }), g(12),
				DesignKit.row(8, DesignKit.button(t("Ask again…", "Perguntar de novo…")), DesignKit.button(t("Copy", "Copiar")), DesignKit.push()), g(20), MebnEditor2Mockups.head(t("Depends on", "Depende de"), t("Open its MFrag", "Abrir a MFrag")), g(6), chance("ownsSuspendedEnterprise(person1)", 1), chance("hasSuspiciousCommittee(procurement1)", .008741241), chance("isCompetitionCompromised(procurement1)", .0028316271), chance("ownsSuspendedEnterprise(person2)", no));
		return editor(fraud(t("Triplestore: connected", "Triplestore: conectado")), 2, side, beliefs(net, t("The answer and its parents", "A resposta e seus pais"), t("6 of 26 nodes", "6 de 26 nós")), ins, t("26 nodes, 25 arcs, and 1 observation from the triplestore.", "26 nós, 25 arcos e 1 observação do triplestore."));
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
		return fraudCanvas(false);
	}

	/** @param implies the two conditions are one, joined with "implies", and it is selected */
	static JComponent fraudCanvas(boolean implies) {
		List<MebnEditor2Mockups.N> conditions = implies ? List.of(n("d", C, "isParticipantIn(enterprise, procurement) → isResponsibleFor(person, enterprise)", null, 365, 195))
				: List.of(n("d", C, "isParticipantIn(enterprise, procurement)", null, 200, 195), n("e", C, "isResponsibleFor(person, enterprise)", null, 520, 195));
		List<MebnEditor2Mockups.N> all = new ArrayList<>(List.of(n("a", V, "isA(procurement, Procurement)", null, 150, 120), n("b", V, "isA(person, Person)", null, 370, 120), n("c", V, "isA(enterprise, Enterprise)", null, 570, 120)));
		all.addAll(conditions);
		all.addAll(List.of(n("f", I, "hasSuspiciousCommittee(procurement)", null, 175, 365), n("g", I, "ownsSuspendedEnterprise(person)", null, 560, 365), n("h", I, "isCompetitionCompromised(procurement)", null, 365, 290), n("r", R, "isSuspiciousProcurement(procurement)", "true · false", 365, 480)));
		return MebnEditor2Mockups.canvas(new MebnEditor2Mockups.Frag("FraudPreventionAndDetectionInPublicProcurements_MTheory", "SuspiciousProcurement_MFrag", implies ? t("1 resident · 3 inputs · 1 context node · 3 variables", "1 residente · 3 entradas · 1 nó de contexto · 3 variáveis") : t("1 resident · 3 inputs · 2 context nodes · 3 variables", "1 residente · 3 entradas · 2 nós de contexto · 3 variáveis"),
				all,
				new String[][] { { "f", "r" }, { "g", "r" }, { "h", "r" } }, "r"));
	}

	// ---- 13, 21: the triplestore can't answer ----

	/** The question that didn't get an answer, with what was chosen still in the panel. */
	private static JComponent unanswered(JComponent... problem) {
		JComboBox<String> e = DesignKit.combo("procurement1");
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.strong(t("What do you want to know?", "O que você quer saber?")), g(6), DesignKit.search(t("Filter nodes", "Filtrar nós")), g(6)));
		for (String s : new String[] { "hasSuspiciousCommittee(pr…", "isCompetitionCompromised…", "isSuspiciousProcurement(…", "ownsSuspendedEnterprise(p…" }) {
			c.add(DesignKit.item(0, DesignKit.glyph(R), s, null, s.startsWith("isSuspicious")));
		}
		c.addAll(List.of(g(14), DesignKit.strong(t("For which entities?", "Para quais entidades?")), g(8), DesignKit.caption("procurement · Procurement"), g(3), e, g(14)));
		c.addAll(List.of(problem));
		c.addAll(List.of(g(14), DesignKit.row(8, DesignKit.primary(t("Ask", "Perguntar")), DesignKit.push())));
		return MebnEditor2Mockups.inspector(null, t("Ask a question", "Fazer uma pergunta"), c.toArray(new JComponent[0]));
	}

	/** One condition is made of two with "implies": the triplestore has no way to ask it. */
	static JComponent notChecked() {
		String formula = "isParticipantIn(enterprise, procurement) → isResponsibleFor(person, enterprise)";
		JComponent ins = unanswered(DesignKit.note(t("<b>The triplestore can't check a condition of SuspiciousProcurement_MFrag.</b><br>It has no way to ask for → (implies).", "<b>O triplestore não consegue verificar uma condição de SuspiciousProcurement_MFrag.</b><br>Não há como perguntar por → (implica)."), 178, true), g(10),
				DesignKit.caption(t("The condition", "A condição")), g(3), say(formula.replace(" → ", "<br>→ ")), g(6), left(DesignKit.link(t("Show the condition", "Mostrar a condição"))), g(14),
				DesignKit.caption(t("What helps", "O que ajuda")), g(3), say(t("If both sides must be true, write them as two conditions, without →. A triplestore can check a node, ¬ and a node, and = between two things.", "Se os dois lados precisam ser verdadeiros, escreva-os como duas condições, sem →. Um triplestore verifica um nó, ¬ e um nó, e = entre duas coisas.")));
		return editor(fraud(t("Triplestore: connected", "Triplestore: conectado")), 0, fraudTree(), fraudCanvas(true), ins, t("The question was not answered.", "A pergunta não foi respondida."));
	}

	static JComponent connectFirst() {
		JComponent ins = unanswered(DesignKit.note(t("<b>UnBBayes isn't connected to a triplestore.</b> The facts of this model are there.", "<b>O UnBBayes não está conectado a um triplestore.</b> Os fatos deste modelo estão lá."), 178, true), g(10), left(DesignKit.link(t("Connect…", "Conectar…"))));
		return editor(fraud(t("Triplestore: not connected", "Triplestore: não conectado")), 0, fraudTree(), fraudCanvas(false), ins, t("Opened as PR-OWL 2 RL. Connect to a triplestore to ask questions.", "Aberto como PR-OWL 2 RL. Conecte a um triplestore para fazer perguntas."));
	}

	// ---- 12: nothing to ask about yet ----

	static JComponent noEntities() {
		MebnEditor2Mockups.Doc d = new MebnEditor2Mockups.Doc(FLAGS, t("Knowledge base: empty", "Base: vazia"), tabs(false), null);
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
				List.of(n("1", V, "isA(o1, Organisation)", null, 110, 106), n("2", V, "isA(o2, Organisation)", null, 290, 106), n("3", V, "isA(p, Procedure)", null, 460, 106), n("4", V, "isA(b, Buyer)", null, 605, 106), n("5", V, "isA(q, Period)", null, 195, 154), n("6", V, "isA(l, Lot)", null, 325, 154), n("7", V, "isA(m, Market)", null, 455, 154),
						n("8", C, "p = ProcedureOf(l)", null, 135, 214), n("9", C, "q = PeriodOf(l)", null, 320, 214), n("10", C, "m = MarketOf(l)", null, 500, 214), n("11", C, "RivalPair(l, o1, o2)", null, 230, 274), n("12", C, "b = BuyerOf(p)", null, 415, 274),
						n("r", I, "Related(o1, o2)", t("from Related_MF", "de Related_MF"), 120, 355), n("s", I, "Steers(b, q)", t("from Buyer_MF", "de Buyer_MF"), 340, 355), n("k", I, "CartelActive(m, q)", t("from Cartel_MF", "de Cartel_MF"), 560, 355), n("c", R, "Collusion(l)", "true · false", 340, 480)),
				new String[][] { { "r", "c" }, { "s", "c" }, { "k", "c" } }, "c"));
		JComboBox<String> none = DesignKit.combo(t("No entities yet", "Nenhuma entidade"));
		none.setEditable(true); // a name can be typed
		none.setSelectedItem(null);
		none.putClientProperty("JTextField.placeholderText", t("No entities yet", "Nenhuma entidade"));
		JComponent ins = MebnEditor2Mockups.inspector(null, t("Ask a question", "Fazer uma pergunta"), DesignKit.strong(t("What do you want to know?", "O que você quer saber?")), g(6), DesignKit.search(t("Filter nodes", "Filtrar nós")), g(6), DesignKit.item(0, DesignKit.glyph(R), "CartelActive(m, q)", null, false), DesignKit.item(0, DesignKit.glyph(R), "Collusion(l)", null, true), DesignKit.item(0, DesignKit.glyph(R), "ProcedureOf(l)", null, false), g(14),
				DesignKit.strong(t("For which entities?", "Para quais entidades?")), g(8), DesignKit.caption("l · Lot"), g(3), none, g(14),
				DesignKit.note(t("<b>This model has no Lot entities yet.</b> Load evidence, or add them in the Entities tab.", "<b>Este modelo ainda não tem entidades de Lot.</b> Carregue evidências ou adicione-as na aba Entidades."), 178, true), g(12), DesignKit.caption(t("In this model's folder:", "Na pasta deste modelo:")), g(6), MebnEditor2Mockups.card("ProcurementRedFlags-Scene.plm", null), g(10),
				left(DesignKit.link(t("Load evidence from a file…", "Carregar evidências de um arquivo…"))), g(12), DesignKit.row(8, MebnEditor2Mockups.disabled(DesignKit.primary(t("Ask", "Perguntar"))), DesignKit.push()));
		return editor(d, 0, MebnEditor2Mockups.side(0, DesignKit.all(c)), canvas, ins, t("Opened as PR-OWL 2. Its ontology has no facts. It stores no positions either, so the MFrags were arranged.", "Aberto como PR-OWL 2. A ontologia não tem fatos. Também não guarda posições, então as MFrags foram organizadas."));
	}

	// ---- 23 to 30: the tab Ontology ----

	/** The tabs with Ontology. Pictures 1 to 22 were accepted before there was one. */
	static String[] ontologyTabs(boolean protege) {
		List<String> all = new ArrayList<>(List.of(tabs(protege)));
		all.add(1, t("Ontology", "Ontologia"));
		return all.toArray(new String[0]);
	}

	/** A class: filled when the model uses it. @param open null for a class without classes below it */
	static Icon classIcon(boolean used, Boolean open) {
		return DesignKit.icon(26, 14, g -> {
			g.setColor(DesignKit.p.mutedText());
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (open != null && open) {
				g.draw(new Line2D.Double(1, 5, 4.5, 8.5));
				g.draw(new Line2D.Double(4.5, 8.5, 8, 5));
			} else if (open != null) {
				g.draw(new Line2D.Double(3, 3.5, 6.5, 7));
				g.draw(new Line2D.Double(6.5, 7, 3, 10.5));
			}
			dot(g, used, 14);
		});
	}

	static void dot(Graphics2D g, boolean used, double x) {
		Shape c = new Ellipse2D.Double(x, 2, 10, 10);
		g.setColor(used ? DesignKit.p.accent() : DesignKit.p.mutedText());
		g.setStroke(new BasicStroke(1.5f));
		if (used) {
			g.fill(c);
		}
		g.draw(c);
	}

	/** A class that the model doesn't use, with one below it that the model uses: a dot in the ring. */
	static Icon below(Icon ring, double x) {
		return DesignKit.icon(ring.getIconWidth(), 14, g -> {
			ring.paintIcon(null, g, 0, 0);
			g.setColor(DesignKit.p.accent());
			g.fill(new Ellipse2D.Double(x + 3, 5, 4, 4));
		});
	}

	static Icon small(boolean used) {
		return DesignKit.icon(13, 14, g -> dot(g, used, 1));
	}

	static Icon individual() {
		return DesignKit.icon(14, 14, g -> {
			Path2D d = new Path2D.Double();
			d.moveTo(7, 1.5);
			d.lineTo(12.5, 7);
			d.lineTo(7, 12.5);
			d.lineTo(1.5, 7);
			d.closePath();
			g.setColor(DesignKit.p.mutedText());
			g.setStroke(new BasicStroke(1.6f));
			g.draw(d);
		});
	}

	static Icon whole() {
		return DesignKit.icon(14, 14, g -> {
			g.setColor(DesignKit.p.mutedText());
			g.setStroke(new BasicStroke(1.5f));
			g.draw(new RoundRectangle2D.Double(2, 1, 10, 12, 3, 3));
			g.draw(new Line2D.Double(4.5, 5, 9.5, 5));
			g.draw(new Line2D.Double(4.5, 8.5, 9.5, 8.5));
		});
	}

	static JComponent icon(JLabel l, Icon i) {
		l.setIcon(i);
		l.setIconTextGap(8);
		return l;
	}

	/** The panel at the left. @param typed what was typed in the field, or null */
	static JComponent ontologySide(String typed, JComponent... tree) {
		return ontologySide(typed, t("Find a class, property or individual", "Buscar um nome na ontologia"), tree);
	}

	static JComponent ontologySide(String typed, String hint, JComponent... tree) {
		return ontologySide(typed, hint, false, tree);
	}

	/** @param deep whether the ontology has classes below others: then there is a third sign */
	static JComponent ontologySide(String typed, String hint, boolean deep, JComponent... tree) {
		JTextField find = DesignKit.search(hint);
		if (typed != null) {
			find.setText(typed);
		}
		JPanel side = DesignKit.panel(new BorderLayout());
		side.add(DesignKit.pad(DesignKit.column(DesignKit.section(typed == null ? t("Classes", "Classes") : t("Found", "Encontrados")), g(8), find, g(8), DesignKit.all(new ArrayList<>(List.of(tree)))), 14, 12, 12, 12), BorderLayout.NORTH);
		side.add(DesignKit.pad(DesignKit.column(icon(DesignKit.caption(t("The model uses it", "O modelo usa")), small(true)), g(4), icon(DesignKit.caption(t("The model doesn't use it", "O modelo não usa")), small(false)), g(deep ? 4 : 0),
				deep ? icon(DesignKit.caption(t("The model uses a class below it", "O modelo usa uma classe abaixo dela")), below(small(false), 1)) : g(0), g(10),
				CoreMockups.box(t("<html>Show PR-OWL's own<br>classes and properties</html>", "<html>Mostrar as classes e<br>propriedades do PR-OWL</html>"), false)), 0, 14, 14, 12), BorderLayout.SOUTH);
		return side;
	}

	static JComponent count() {
		return DesignKit.wrapped(t("The numbers count the individuals, with those of the classes below.", "Os números contam os indivíduos, com os das classes abaixo."), PX, 12f, DesignKit.p.mutedText());
	}

	static JComponent carClasses(String sel) {
		String all = t("The whole ontology", "A ontologia inteira"), none = t("Without a class", "Sem classe");
		return ontologySide(null, DesignKit.item(-4, whole(), all, null, sel == null), g(4), DesignKit.item(-8, classIcon(true, null), "Object", "2", "Object".equals(sel)), DesignKit.item(-8, classIcon(true, null), "Region", "2", "Region".equals(sel)),
				DesignKit.item(-8, classIcon(true, null), "Report", "4", "Report".equals(sel)), DesignKit.item(-8, classIcon(true, null), "TimeStep", "3", "TimeStep".equals(sel)), g(4), DesignKit.item(-4, individual(), none, "12", false), g(6),
				count());
	}

	static JComponent ontologyTab(String file, boolean protege, JComponent side, JComponent mid, JComponent ins, String status, String right) {
		JPanel top = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		top.add(mid, BorderLayout.NORTH);
		JPanel in = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		in.add(DesignKit.fixed(CoreMockups.framed(side, 0, 1), 268), BorderLayout.WEST);
		in.add(DesignKit.pad(top, 16, 18, 16, 18));
		in.add(DesignKit.fixed(CoreMockups.framed(ins, 1, 0), 284), BorderLayout.EAST);
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		JPanel h = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		h.add(DesignKit.pad(DesignKit.tabs(1, ontologyTabs(protege)), 0, 6, 0, 0));
		x.add(h, BorderLayout.NORTH);
		x.add(in);
		x.add(DesignKit.status(status, right), BorderLayout.SOUTH);
		return app(file, x);
	}

	static JComponent title(String s, String sub) {
		return DesignKit.column(DesignKit.text(s, Font.BOLD, DesignKit.TITLE, DesignKit.p.text()), g(4), DesignKit.text(sub, Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()));
	}

	static JComponent dim(String s) {
		return DesignKit.text(s, Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText());
	}

	static final int[] PROPERTY_COLUMNS = { 186, 104, 150, 50 };

	/** @param facts whether they are counted: not in a triplestore */
	static JComponent propertyTable(int selected, boolean facts, Object[]... rows) {
		List<Object[]> r = new ArrayList<>();
		for (Object[] x : rows) {
			JComponent name = icon(DesignKit.body((String) x[0]), property(Boolean.TRUE.equals(x[5])));
			r.add(facts ? new Object[] { name, x[1], x[2], x[3], x[4] } : new Object[] { name, x[1], x[2], x[4] });
		}
		String property = t("Property", "Propriedade"), from = t("From", "De"), to = t("To", "Para"), model = t("In the model", "No modelo");
		return MebnLearningMockups.table(facts ? PROPERTY_COLUMNS : new int[] { 206, 110, 124 }, 30, selected, facts ? new Object[] { property, from, to, t("Facts", "Fatos"), model } : new Object[] { property, from, to, model }, r.toArray(new Object[0][]));
	}

	static JComponent brackets() {
		return DesignKit.column(left(DesignKit.caption(t("In parentheses: the ontology doesn't say it, but its facts show it.", "Entre parênteses: a ontologia não diz, mas os fatos mostram."))), g(4),
				DesignKit.row(16, icon(DesignKit.caption(t("Links two things", "Liga duas coisas")), property()), icon(DesignKit.caption(t("Has a value", "Tem um valor")), property(true)), DesignKit.push()));
	}

	static Object[][] carProperties() {
		String no = t("Not said", "Não informado"), none = t("(no class)", "(sem classe)"), out = t("Not in the model", "Fora do modelo"), arg = t("argument %s of MTI(rpt, t)", "argumento %s de MTI(rpt, t)");
		return new Object[][] { { "GISReport", dim(no), dim(no), "0", "GISReport(rpt)", null }, { "isFirstTimeStep", "TimeStep", t("true or false", "true ou false"), "3", "isFirstTimeStep(t)", true }, { "Location", "(Object)", "(Region)", "2", "Location(obj)", null },
				{ "MTI", none, "(Fast, Medium, Slow)", "6", "MTI(rpt, t)", null }, { "MTI_hasReport", none, "Report", "6", String.format(arg, "rpt"), null }, { "MTI_hasTimeStep", none, "TimeStep", "6", String.format(arg, "t"), null },
				{ "MTI_isReportOf", "Report", dim(no), "0", dim(out), null }, { "MTI_isTimeStepOf", "TimeStep", dim(no), "0", dim(out), null }, { "ObjectType", dim(no), dim(no), "0", "ObjectType(obj)", null }, { "PreviousTime", "(TimeStep)", "(TimeStep)", "3", "PreviousTime(t)", null },
				{ "ReportedObject", "(Report)", "(Object)", "2", "ReportedObject(rpt)", null }, { "ReportedRegion", "(Report)", "(Region)", "2", "ReportedRegion(rpt)", null }, { "reportsVehicleType", "Report", t("one of 4 individuals", "um de 4 indivíduos"), "1", "ImageTypeReport(rpt)", null },
				{ "Speed", dim(no), dim(no), "0", "Speed(obj, t)", null }, { "TerrainType", "(Region)", "(Road, VeryRough)", "2", "TerrainType(rgn)", null }, { "Weather", dim(no), dim(no), "0", "Weather(rgn)", null } };
	}

	static Object[][] pick(Object[][] all, String... names) {
		List<String> n = List.of(names);
		return Arrays.stream(all).filter(r -> n.contains(r[0])).toArray(Object[][]::new);
	}

	static JComponent wholeOntology(boolean one) {
		JComponent mid = DesignKit.column(DesignKit.row(8, title(t("What each property links", "O que cada propriedade liga"), t("From the individuals of one class to those of another, or to a value.", "Dos indivíduos de uma classe aos de outra, ou a um valor.")), DesignKit.push(), DesignKit.body(t("Show", "Mostrar")),
				DesignKit.fixed(DesignKit.combo(t("All 16 properties", "Todas as 16"), t("Only the 2 not in the model", "Só as 2 fora do modelo"), t("Only the 4 that don't say what they link", "Só as 4 que não dizem o que ligam")), 160)), g(12), propertyTable(one ? 6 : -1, true, carProperties()), g(8), left(brackets()));
		JComponent ins = one ? notInTheModel()
				: panel(whole(), "VehicleIdentification.owl", DesignKit.strong(t("What is in it", "O que há nela")), g(6), fact(t("Classes", "Classes"), "4"), g(4), fact(t("Properties", "Propriedades"), "16"), g(4), fact(t("Individuals", "Indivíduos"), "23"), g(4), fact(t("Facts", "Fatos"), "33"), g(18),
						DesignKit.strong(t("What the model uses", "O que o modelo usa")), g(6), fact(t("Classes", "Classes"), t("4 of 4", "4 de 4")), g(4), fact(t("Properties", "Propriedades"), t("14 of 16", "14 de 16")), g(8), quiet(t("Not in the model:", "Fora do modelo:")), g(4), left(DesignKit.link("MTI_isReportOf")), g(3), left(DesignKit.link("MTI_isTimeStepOf")), g(18),
						DesignKit.strong(t("This tab only shows", "Esta aba só mostra")), g(4), quiet(t("It shows what is written in the ontology, not what a reasoner finds. To change the ontology, use Protégé.", "Ela mostra o que está escrito na ontologia, não o que um raciocinador descobre. Para alterar a ontologia, use o Protégé.")));
		return ontologyTab(CAR, false, carClasses(null), mid, ins, t("4 classes, 16 properties, 23 individuals.", "4 classes, 16 propriedades, 23 indivíduos."), null);
	}

	/** The panel at the right, with an icon of this tab. */
	static JComponent panel(Icon i, String name, JComponent... parts) {
		JComponent x = MebnEditor2Mockups.inspector(null, name, parts);
		JPanel head = (JPanel) ((BorderLayout) x.getLayout()).getLayoutComponent(BorderLayout.NORTH);
		icon((JLabel) head.getComponent(0), i);
		return x;
	}

	static JComponent notInTheModel() {
		return panel(property(), "MTI_isReportOf", quiet(t("Links two things (object property)", "Liga duas coisas (propriedade de objeto)")), g(14), fact(t("From", "De"), "Report"), g(4), fact(t("To", "Para"), t("Not said", "Não informado")), g(4), fact(t("Facts", "Fatos"), "0"), g(18),
				DesignKit.strong(t("The same, the other way round", "A mesma, no sentido contrário")), g(4), left(DesignKit.link("MTI_hasReport")), g(3), quiet(t("The model uses it already: it is the argument rpt of MTI(rpt, t).", "O modelo já a usa: ela é o argumento rpt de MTI(rpt, t).")), g(18),
				DesignKit.strong(t("In the model", "No modelo")), g(4), say(t("No node uses this property.", "Nenhum nó usa esta propriedade.")), g(8), left(DesignKit.link(t("Show in Properties to nodes", "Mostrar em Propriedades para nós"))), g(3), quiet(t("There you can make a node from it.", "Lá você pode criar um nó a partir dela.")), g(18),
				DesignKit.strong(t("Comes from", "Vem de")), g(4), say("VehicleIdentification.owl"));
	}

	/** A fact, and what the model makes of it. */
	static JComponent told(String before, String link, String becomes) {
		return DesignKit.column(DesignKit.row(5, DesignKit.body(before), DesignKit.link(link), DesignKit.push()), g(1), left(DesignKit.caption(becomes)), g(8));
	}

	/** A fact in which something else names this one. */
	static JComponent named(String link, String after, String becomes) {
		return DesignKit.column(left(DesignKit.link(link)), g(1), left(DesignKit.body(after)), g(1), left(DesignKit.wrapped(becomes, PX, DesignKit.CAPTION, DesignKit.p.mutedText())), g(8));
	}

	static JComponent individuals(int selected, String[]... rows) {
		Object[][] r = new Object[rows.length][];
		for (int i = 0; i < rows.length; i++) {
			r[i] = new Object[] { icon(DesignKit.body(rows[i][0]), individual()), rows[i].length > 2 ? dim(rows[i][1]) : rows[i][1] };
		}
		return MebnLearningMockups.table(new int[] { PROPERTY_COLUMNS[0] }, 30, selected, new Object[] { t("Individual", "Indivíduo"), t("Its facts", "Seus fatos") }, r);
	}

	static String becomes(String s) {
		return t("becomes ", "vira ") + s;
	}

	static JComponent reportClass() {
		JComponent mid = DesignKit.column(title("Report", t("4 individuals. 5 nodes of the model are about it.", "4 indivíduos. 5 nós do modelo falam dela.")), g(16), left(DesignKit.section(t("Its properties", "Suas propriedades"))), g(8),
				propertyTable(-1, true, pick(carProperties(), "MTI_hasReport", "MTI_isReportOf", "ReportedObject", "ReportedRegion", "reportsVehicleType")), g(8), left(brackets()), g(4),
				DesignKit.row(6, DesignKit.caption(t("4 properties of this ontology don't say what they link.", "4 propriedades desta ontologia não dizem o que ligam.")), DesignKit.text(t("Show them", "Mostrar"), Font.PLAIN, DesignKit.CAPTION, DesignKit.p.accent()), DesignKit.push()), g(20),
				left(DesignKit.section(t("Its individuals", "Seus indivíduos"))), g(8), individuals(0, new String[] { "Rpt1", "ReportedObject Obj1 · ReportedRegion Rgn1 · reportsVehicleType Tracked" }, new String[] { "Rpt2", "ReportedObject Obj2 · ReportedRegion Rgn2" },
						new String[] { "Rpt3", t("None of its own. 2 others name it.", "Nenhum próprio. 2 outros falam dele."), "" }, new String[] { "Rpt4", t("None", "Nenhum"), "" }));
		JComponent ins = panel(individual(), "Rpt1", DesignKit.row(5, DesignKit.body(t("Class", "Classe")), DesignKit.link("Report"), DesignKit.push()), g(16), DesignKit.strong(t("Its facts", "Seus fatos")), g(6), told("ReportedObject", "Obj1", becomes("ReportedObject(Rpt1) = Obj1")), told("ReportedRegion", "Rgn1", becomes("ReportedRegion(Rpt1) = Rgn1")),
				told("reportsVehicleType", "Tracked", becomes("ImageTypeReport(Rpt1) = Tracked")), g(10), DesignKit.strong(t("Others that name it", "Outros que falam dele")), g(6), named("FINDING_MTI_Rpt1_T0_Slow", "MTI_hasReport Rpt1", becomes("MTI(Rpt1, T0) = Slow")), named("FINDING_MTI_Rpt1_T1_Slow", "MTI_hasReport Rpt1", becomes("MTI(Rpt1, T1) = Slow")), g(10),
				DesignKit.strong(t("Comes from", "Vem de")), g(4), say("VehicleIdentification.owl"));
		return ontologyTab(CAR, false, carClasses("Report"), mid, ins, t("4 classes, 16 properties, 23 individuals.", "4 classes, 16 propriedades, 23 indivíduos."), null);
	}

	static JComponent findInImports() {
		String file = "FeatureRecommendation10.ubf";
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.caption(t("7 classes", "7 classes")), g(2)));
		for (String s : new String[] { "SuggestIncrementalLearning", "SuggestLearning", "unbbayes.learning", "unbbayes.lea…ocationCounter", "unbbayes.learning_Rule", "unbbayes.lea…mentalLearning", "unbbayes.lea…alLearning_Rule" }) {
			c.add(DesignKit.item(-4, small(false), s, null, s.equals("unbbayes.learning")));
		}
		c.addAll(List.of(g(10), DesignKit.caption(t("2 properties", "2 propriedades")), g(2), DesignKit.item(-4, property(), "has_unbbayes.learning", null, false), DesignKit.item(-4, property(), "has_unbbayes…entalLearning", null, false), g(10), DesignKit.caption(t("2 individuals", "2 indivíduos")), g(2),
				DesignKit.item(-4, individual(), "unbbayes.learning_sample", null, false), DesignKit.item(-4, individual(), "unbbayes.lea…Learning_sample", null, false)));
		String out = t("Not in the model", "Fora do modelo");
		JComponent mid = DesignKit.column(title("unbbayes.learning", t("1 individual. No node of the model is about it.", "1 indivíduo. Nenhum nó do modelo fala dela.")), g(16), left(DesignKit.section(t("Its properties", "Suas propriedades"))), g(8),
				propertyTable(-1, true, new Object[] { "has_unbbayes.learning", "(Configuration)", "unbbayes.learning", "1", dim(out), null }, new Object[] { "hasPluginURL", t("(several)", "(várias)"), t("(text)", "(texto)"), "12", dim(out), true }), g(8), left(brackets()), g(20),
				left(DesignKit.section(t("Its individuals", "Seus indivíduos"))), g(8), individuals(-1, new String[] { "unbbayes.learning_sample", "hasPluginURL http://www.sourceforge.net/unbbayes/download/unbba…" }));
		JComponent ins = panel(small(false), "unbbayes.learning", DesignKit.strong(t("Classes above it", "Classes acima dela")), g(6), left(DesignKit.link("Features")), g(3), left(DesignKit.link("FeatureModel")), g(16),
				DesignKit.strong(t("In the model", "No modelo")), g(4), quiet(t("Not used itself. The model uses Features, a class above it:", "Ela mesma não é usada. O modelo usa Features, uma classe acima dela:")), g(5), left(DesignKit.link("FeatureIdentity(feat)")), g(3), left(DesignKit.link("hasFeature(config, feat)")), g(3), left(DesignKit.link("hasSuggestion(config, suggestion)")), g(16),
				DesignKit.strong(t("Comes from", "Vem de")), g(4), say("unbbayesFeatureModel.owl"), g(3), left(DesignKit.link(t("Show in Imports", "Mostrar em Importações"))), g(16),
				DesignKit.strong(t("Not shown here", "O que não aparece aqui")), g(4), quiet(t("The ontology has 2 more rules about this class. Protégé shows them.", "A ontologia tem mais 2 regras sobre esta classe. O Protégé as mostra.")));
		return ontologyTab(file, false, ontologySide("learning", "", true, c.toArray(new JComponent[0])), mid, ins, t("11 found in this ontology and the ones it imports.", "11 encontrados nesta ontologia e nas que ela importa."), null);
	}

	/** A long name, cut in the middle when it is wider than this. */
	static String cut(String s, int width) {
		FontMetrics m = new JLabel().getFontMetrics(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		String x = s;
		for (int n = s.length() - 1; m.stringWidth(x) > width; n--) {
			x = s.substring(0, n / 2) + "…" + s.substring(s.length() - (n - 1) / 2);
		}
		return x;
	}

	static JComponent classTree() {
		JComponent side = ontologySide(null, t("Find a class, property or individual", "Buscar um nome na ontologia"), true, DesignKit.item(-4, whole(), t("The whole ontology", "A ontologia inteira"), null, false), g(4),
				DesignKit.item(-8, below(classIcon(false, true), 14), "FeatureModel", "17", false), DesignKit.item(8, classIcon(true, true), "Configuration", "2", true), DesignKit.item(24, classIcon(false, null), "UnBBayesDefaultRelease", "1", false),
				DesignKit.item(8, classIcon(false, false), "FeatureRules", "0", false), DesignKit.item(8, classIcon(true, false), "Features", "15", false), DesignKit.item(-8, classIcon(false, null), "Main", "0", false), DesignKit.item(-8, classIcon(false, false), "TransitionModel", "0", false), g(6), count());
		String out = t("Not in the model", "Fora do modelo");
		List<Object[]> rows = new ArrayList<>();
		for (String s : new String[] { "edu.gmu.seor.prognos.unbbayesplugin.cps", "unbbayes.core", "unbbayes.datamining", "unbbayes.gui.mebn.ontology.protege", "unbbayes.gui.mebn.ontology.protege.2", "unbbayes.io.DneIO", "unbbayes.io.NetIO", "unbbayes.io.XMLBIFIO", "unbbayes.learning" }) {
			rows.add(new Object[] { cut("has_" + s, 150), "(Configuration)", cut(s, 138), "1", dim(out), null });
		}
		rows.add(new Object[] { "queryDriver", "Configuration", t("true or false", "true ou false"), "0", dim(out), true });
		JComponent table = MebnLearningMockups.table(new int[] { 210, 170 }, 30, -1, new Object[] { t("Individual", "Indivíduo"), t("Class", "Classe"), t("Its facts", "Seus fatos") },
				new Object[] { icon(DesignKit.body("Configuration1"), individual()), "Configuration", "has_unbbayes.core unbbayes.core_sample · has_un…" },
				new Object[] { icon(DesignKit.body(cut("UnBBayesDefaultReleaseSample", 176)), individual()), "UnBBayesDefaultRelease", dim(t("None", "Nenhum")) });
		JComponent mid = DesignKit.column(title("Configuration", t("2 individuals. 11 nodes of the model are about it.", "2 indivíduos. 11 nós do modelo falam dela.")), g(16), left(DesignKit.section(t("Its properties", "Suas propriedades"))), g(8), propertyTable(-1, true, rows.toArray(new Object[0][])), g(8), left(brackets()), g(4),
				DesignKit.row(6, DesignKit.caption(t("3 properties of this ontology don't say what they link.", "3 propriedades desta ontologia não dizem o que ligam.")), DesignKit.text(t("Show them", "Mostrar"), Font.PLAIN, DesignKit.CAPTION, DesignKit.p.accent()), DesignKit.push()), g(20),
				left(DesignKit.section(t("Its individuals, with those of the class below", "Seus indivíduos, com os da classe abaixo"))), g(8), table);
		List<JComponent> p = new ArrayList<>(List.of(quiet("Put your configuration here to check its consistency"), g(14), DesignKit.strong(t("Class above it", "Classe acima dela")), g(4), left(DesignKit.link("FeatureModel")), g(12), DesignKit.strong(t("Class below it", "Classe abaixo dela")), g(4),
				left(DesignKit.link("UnBBayesDefaultRelease")), g(12), DesignKit.strong(t("In the model", "No modelo")), g(4), quiet(t("An argument of", "É argumento de")), g(4)));
		for (String s : new String[] { "ammountOfData", "dataFormat", "hasDataSet", "hasFeature", "hasSubdomain", "hasSuggestion", "isFamiliarWithBN", "modelMustBeOWL2", "modelShouldBeCompatibleToHugin", "MustBeExportableToDatabase", "usesJapanese" }) {
			p.addAll(List.of(left(DesignKit.link(cut(s + (s.equals("hasFeature") ? "(config, feat)" : s.equals("hasSuggestion") ? "(config, suggestion)" : "(config)"), 226) + " ")), g(3)));
		}
		p.addAll(List.of(g(9), DesignKit.strong(t("Comes from", "Vem de")), g(4), say("unbbayesFeatureModel.owl"), g(3), left(DesignKit.link(t("Show in Imports", "Mostrar em Importações")))));
		return ontologyTab("FeatureRecommendation10.ubf", false, side, mid, panel(small(true), "Configuration", p.toArray(new JComponent[0])), t("75 classes, 33 properties, 17 individuals.", "75 classes, 33 propriedades, 17 indivíduos."), null);
	}

	static JComponent triplestoreIndividuals() {
		JComponent side = ontologySide(null, t("Find a class or property", "Buscar classe ou propriedade"), DesignKit.item(-4, whole(), t("The whole ontology", "A ontologia inteira"), null, false), g(4), DesignKit.item(-8, classIcon(false, null), "Address", null, false), DesignKit.item(-8, classIcon(true, null), "Enterprise", null, true), DesignKit.item(-8, classIcon(true, null), "Person", null, false),
				DesignKit.item(-8, classIcon(true, null), "Procurement", null, false), DesignKit.item(-8, classIcon(true, null), "PublicAgency", null, false), g(6), DesignKit.wrapped(t("The individuals are in the triplestore. They are read when you select a class.", "Os indivíduos estão no triplestore. Eles são lidos quando você seleciona uma classe."), PX, 12f, DesignKit.p.mutedText()));
		String yes = t("true or false", "true ou false");
		JComponent mid = DesignKit.column(title("Enterprise", t("6 nodes of the model are about it.", "6 nós do modelo falam dela.")), g(16), left(DesignKit.section(t("Its properties", "Suas propriedades"))), g(8),
				propertyTable(-1, false, new Object[] { "existsFrontInEnterprise", "Enterprise", yes, null, "existsFrontInEnterprise(enterprise)", true }, new Object[] { "hasWinnerOfProcurement", "Procurement", "Enterprise", null, "hasWinnerOfProcurement(procure…", null },
						new Object[] { "isFrontFor", "Person", "Enterprise", null, "isFrontFor(person, enterprise)", null }, new Object[] { "isParticipantIn", "Enterprise", "Procurement", null, "isParticipantIn(enterprise, procur…", null }, new Object[] { "isResponsibleFor", "Person", "Enterprise", null, "isResponsibleFor(person, enterpri…", null },
						new Object[] { "isSuspended", "Enterprise", yes, null, "isSuspended(enterprise)", true }),
				g(20), DesignKit.row(10, DesignKit.section(t("Its individuals", "Seus indivíduos")), DesignKit.caption(t("3, from the triplestore", "3, do triplestore")), DesignKit.push(), DesignKit.link(t("Read again", "Ler de novo"))), g(8),
				individuals(2, new String[] { "enterprise1", "isParticipantIn procurement1" }, new String[] { "enterprise2", "isParticipantIn procurement1" }, new String[] { "enterprise3", "isSuspended true" }));
		JComponent ins = panel(individual(), "enterprise3", DesignKit.row(5, DesignKit.body(t("Class", "Classe")), DesignKit.link("Enterprise"), DesignKit.push()), g(16), DesignKit.strong(t("Its facts", "Seus fatos")), g(6), DesignKit.column(left(DesignKit.body("isSuspended true")), g(1), left(DesignKit.caption(becomes("isSuspended(enterprise3) = true"))), g(8)), g(10),
				DesignKit.strong(t("Others that name it", "Outros que falam dele")), g(6), named("person1", "isResponsibleFor enterprise3", becomes("isResponsibleFor(person1, enterprise3) = true")), g(10), DesignKit.strong(t("Comes from", "Vem de")), g(4), say(t("The triplestore", "O triplestore")));
		return ontologyTab(FRAUD, true, side, mid, ins, t("5 classes and 24 properties. The individuals are read from the triplestore.", "5 classes e 24 propriedades. Os indivíduos são lidos do triplestore."), t("Triplestore: connected", "Triplestore: conectado"));
	}

	static JComponent besideProtege() {
		JComponent mid = DesignKit.column(title("Region", t("2 individuals. 4 nodes of the model are about it.", "2 indivíduos. 4 nós do modelo falam dela.")), g(16), left(DesignKit.section(t("Its properties", "Suas propriedades"))), g(8),
				propertyTable(-1, true, pick(carProperties(), "Location", "ReportedRegion", "TerrainType")), g(8), left(brackets()), g(4),
				DesignKit.row(6, DesignKit.caption(t("4 properties of this ontology don't say what they link.", "4 propriedades desta ontologia não dizem o que ligam.")), DesignKit.text(t("Show them", "Mostrar"), Font.PLAIN, DesignKit.CAPTION, DesignKit.p.accent()), DesignKit.push()), g(20),
				left(DesignKit.section(t("Its individuals", "Seus indivíduos"))), g(8), individuals(-1, new String[] { "Rgn1", "TerrainType VeryRough" }, new String[] { "Rgn2", "TerrainType Road" }));
		JComponent ins = panel(small(true), "Region", DesignKit.strong(t("In the model", "No modelo")), g(4), quiet(t("An argument of", "É argumento de")), g(4), left(DesignKit.link("TerrainType(rgn)")), g(3), left(DesignKit.link("Weather(rgn)")), g(10), quiet(t("The answer of", "É a resposta de")), g(4), left(DesignKit.link("Location(obj)")), g(3), left(DesignKit.link("ReportedRegion(rpt)")), g(18),
				DesignKit.strong(t("Comes from", "Vem de")), g(4), say("VehicleIdentification.owl"), g(18), DesignKit.strong(t("Change it", "Alterar")), g(4), left(DesignKit.link(t("Open in OWL 2 entities", "Abrir em Entidades OWL 2"))), g(3), quiet(t("There, Protégé can change it. This tab follows.", "Lá o Protégé pode alterá-la. Esta aba acompanha.")));
		return ontologyTab(CAR, true, carClasses("Region"), mid, ins, t("4 classes, 16 properties, 23 individuals.", "4 classes, 16 propriedades, 23 indivíduos."), null);
	}

	/** A place in the middle where there is nothing to list. */
	static JComponent nothing(String html) {
		return DesignKit.note(html, 480, false);
	}

	static JComponent noIndividuals() {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.item(-4, whole(), t("The whole ontology", "A ontologia inteira"), null, false), g(4)));
		for (String s : new String[] { "Buyer", "Lot", "Market", "Organisation", "Period", "Person", "Procedure", "Tender" }) {
			c.add(DesignKit.item(-8, classIcon(true, null), s, "0", s.equals("Lot")));
		}
		c.addAll(List.of(g(6), count()));
		JComponent mid = DesignKit.column(title("Lot", t("No individuals. 8 nodes of the model are about it.", "Nenhum indivíduo. 8 nós do modelo falam dela.")), g(16), left(DesignKit.section(t("Its properties", "Suas propriedades"))), g(8),
				nothing(t("This ontology has no properties of its own yet. The model's nodes work without them, but then its facts can't come from an ontology.", "Esta ontologia ainda não tem propriedades próprias. Os nós do modelo funcionam sem elas, mas então os fatos não podem vir de uma ontologia.")), g(20),
				left(DesignKit.section(t("Its individuals", "Seus indivíduos"))), g(8), nothing(t("This ontology has no individuals. Facts can also come from an evidence file: they are in Evidence, in the tab MTheory.", "Esta ontologia não tem indivíduos. Os fatos também podem vir de um arquivo de evidências: eles ficam em Evidências, na aba MTheory.")));
		List<JComponent> p = new ArrayList<>(List.of(DesignKit.strong(t("In the model", "No modelo")), g(4), quiet(t("An argument of", "É argumento de")), g(4)));
		for (String s : new String[] { "Collusion(l)", "ContractState(l, q)", "InLot(t, l2)", "MarketOf(l)", "PeriodOf(l)", "ProcedureOf(l)", "RivalPair(l, o2, o3)", "SingleBidder(l)" }) {
			p.addAll(List.of(left(DesignKit.link(s)), g(3)));
		}
		p.addAll(List.of(g(15), DesignKit.strong(t("Comes from", "Vem de")), g(4), say("ProcurementRedFlags.owl")));
		return ontologyTab(FLAGS, false, ontologySide(null, c.toArray(new JComponent[0])), mid, panel(small(true), "Lot", p.toArray(new JComponent[0])), t("8 classes, no properties, no individuals.", "8 classes, nenhuma propriedade, nenhum indivíduo."), null);
	}
}
