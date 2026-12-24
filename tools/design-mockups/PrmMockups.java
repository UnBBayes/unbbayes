import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of the merged PRM plug-in (#2215, #2212): PRM gains the database source of PRM (RU). Never shipped.
 *
 * <p>Two examples, both the plug-ins' own. BloodType_AUX.sql: the classes, the rows, the 64 probabilities and the
 * beliefs are the file's and those of docs/tutorials/prm.md, calculated by PRM 0.2.1; so is the 0% everywhere that Mary = B
 * gives today. BloodType.db (Derby): the nine rows, the shares of the five known blood types and the links are read from
 * the database; the table given the mother is the tutorial's, made up there; XX's beliefs are PRM (RU) 0.3.1's, and
 * XX's beliefs before any evidence are that table applied to those shares, as PRM (RU) gives them for Pebles, whose
 * mother has no known type. MovieTest.db: only its tables and rows are counted. Illustrative: the MySQL
 * server that doesn't answer; its address is the one the dialog starts with today.</p>
 */
public final class PrmMockups {
	static final DesignKit.Kind CH = DesignKit.Kind.RESIDENT;
	static final String FILE = "BloodType_AUX.sql", DB = "BloodType.db", GW = "George Washington", BT = "BloodType", UP = "BLOODTYPE";

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-start", PrmMockups::start);
			s.put("02-database", () -> connect(true));
			s.put("03-no-server", () -> connect(false));
			s.put("04-model", PrmMockups::model);
			s.put("05-attributes", PrmMockups::attributes);
			s.put("06-dependency", PrmMockups::dependency);
			s.put("07-table", PrmMockups::fromMother);
			s.put("08-data", PrmMockups::data);
			s.put("09-beliefs", () -> beliefs(0));
			s.put("10-evidence", () -> beliefs(1));
			s.put("11-impossible", () -> beliefs(2));
			s.put("12-database-rows", PrmMockups::rows);
			s.put("13-database-beliefs", PrmMockups::xx);
			s.put("14-evidence-pt", () -> beliefs(1));
		});
	}

	// ---- start ----

	static JComponent start() {
		JComponent cards = MebnLearningMockups.grid(3, 14,
				task(t("Read a database", "Ler um banco de dados"), t("Its tables, links and rows are read. You add what depends on what.", "As tabelas, as ligações e as linhas são lidas. Você diz o que depende do quê."), PrmMockups::fromTables, DesignKit.primary(t("Choose a database…", "Escolher um banco…"))),
				task(t("Open a PRM file", "Abrir um arquivo PRM"), t("The classes, the rows and the probabilities are all in the file.", "As classes, as linhas e as probabilidades estão todas no arquivo."), PrmMockups::fromFile, DesignKit.button(t("Open a .sql file…", "Abrir um arquivo .sql…"))),
				task(t("Start from nothing", "Começar do zero"), t("Draw the classes yourself and type the rows.", "Desenhe as classes e digite as linhas."), g -> pair(g, 40, true), DesignKit.button(t("New model", "Novo modelo"))));
		JComponent ex = MebnLearningMockups.table(new int[] { 210, 430, 300 }, 34, -1, new String[] { t("File", "Arquivo"), t("The question it answers", "A pergunta que ele responde"), t("What is in it", "O que tem nele"), "" },
				new Object[] { FILE, t("Which blood type does George Washington have?", "Qual é o tipo sanguíneo de George Washington?"), t("2 classes, 4 rows", "2 classes, 4 linhas"), DesignKit.link(t("Open", "Abrir")) },
				new Object[] { DB, t("Which blood type does XX have, given the mother's?", "Qual é o tipo sanguíneo de XX, dado o da mãe?"), t("Database: 1 table, 9 rows", "Banco de dados: 1 tabela, 9 linhas"), DesignKit.link(t("Open", "Abrir")) },
				new Object[] { "MovieTest.db", t("None yet: a database to try your own on", "Nenhuma ainda: um banco para você experimentar"), t("Database: 3 tables, 12 rows", "Banco de dados: 3 tabelas, 12 linhas"), DesignKit.link(t("Open", "Abrir")) });
		JPanel x = DesignKit.filled(new BorderLayout(0, 18), DesignKit.p.canvas());
		x.add(DesignKit.column(DesignKit.text(t("Probabilities for a database", "Probabilidades para um banco de dados"), Font.BOLD, 22f, DesignKit.p.text()), g(6),
				PlugInKit.say(t("In a probabilistic relational model (PRM), a value in one row can depend on values in related rows. A person's blood type, for example, depends on the father's and the mother's.",
						"Em um modelo relacional probabilístico (PRM), um valor de uma linha pode depender de valores de linhas relacionadas. O tipo sanguíneo de uma pessoa, por exemplo, depende do tipo do pai e do da mãe."), 1000)), BorderLayout.NORTH);
		x.add(PlugInKit.north(DesignKit.column(DesignKit.wide(cards), g(26), DesignKit.section(t("Or try an example", "Ou experimente um exemplo")), g(10), ex)));
		return PlugInKit.app(false, "PRM", DesignKit.pad(x, 22, 34, 22, 34), t("Ready.", "Pronto."), null);
	}

	static JComponent task(String title, String line, DesignKit.Draw d, JButton b) {
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 11);
		x.setLayout(new BorderLayout(0, 14));
		x.add(DesignKit.column(DesignKit.text(title + " ", Font.BOLD, 16f, DesignKit.p.text()), g(5), PlugInKit.say(line, 330)), BorderLayout.NORTH);
		x.add(MebnLearningMockups.draw(330, 170, g -> {
			g.translate(0, 38);
			g.scale(1.1, 1.1);
			d.on(g);
		}));
		x.add(DesignKit.row(12, b, DesignKit.push()), BorderLayout.SOUTH);
		return DesignKit.pad(x, 16, 18, 16, 18);
	}

	static void blob(Graphics2D g, double x, double y) {
		PlugInKit.pill(g, new PlugInKit.Node("", "", CH, 0, 0), new Rectangle2D.Double(x - 21, y - 10, 42, 20));
	}

	static void go(Graphics2D g, double x) {
		DesignKit.arrow(g, x, 45, x + 46, 45, DesignKit.p.accent(), new BasicStroke(2.4f));
	}

	static void drum(Graphics2D g, double x, double y) {
		double w = 58, h = 62, e = 16;
		Path2D b = new Path2D.Double();
		b.append(new Arc2D.Double(x, y + h - e, w, e, 180, 180, Arc2D.OPEN), false);
		b.lineTo(x + w, y + e / 2);
		b.lineTo(x, y + e / 2);
		b.closePath();
		g.setColor(DesignKit.p.tableHeader());
		g.fill(b);
		g.fill(new Ellipse2D.Double(x, y, w, e));
		g.setColor(DesignKit.outline());
		g.setStroke(new BasicStroke(1.4f));
		g.draw(new Ellipse2D.Double(x, y, w, e));
		g.draw(new Line2D.Double(x, y + e / 2, x, y + h - e / 2));
		g.draw(new Line2D.Double(x + w, y + e / 2, x + w, y + h - e / 2));
		g.draw(new Arc2D.Double(x, y + h - e, w, e, 180, 180, Arc2D.OPEN));
		g.draw(new Arc2D.Double(x, y + h / 2 - e / 2, w, e, 180, 180, Arc2D.OPEN));
	}

	/** Two small tables; an uncertain value is amber, and the second one depends on the first. */
	static void pair(Graphics2D g, double x, boolean arc) {
		for (int k = 0; k < 2; k++) {
			double bx = x + k * 104, by = k * 22;
			g.setColor(DesignKit.panel());
			g.fill(new Rectangle2D.Double(bx, by + 2, 66, 60));
			g.setColor(DesignKit.p.tableHeader());
			g.fill(new Rectangle2D.Double(bx, by + 2, 66, 14));
			g.setColor(DesignKit.outline());
			g.setStroke(new BasicStroke(1.3f));
			g.draw(new Rectangle2D.Double(bx, by + 2, 66, 60));
			g.draw(new Line2D.Double(bx, by + 16, bx + 66, by + 16));
			g.setColor(DesignKit.p.divider());
			g.fill(new Rectangle2D.Double(bx + 8, by + 24, 34, 4));
			blob(g, bx + 33, by + 46);
		}
		if (arc) {
			DesignKit.arrow(g, x + 55, 48, x + 115, 66, DesignKit.p.accent(), new BasicStroke(2.2f));
		}
	}

	static void fromTables(Graphics2D g) {
		drum(g, 6, 14);
		go(g, 82);
		pair(g, 150, true);
	}

	static void fromFile(Graphics2D g) {
		Path2D p = new Path2D.Double();
		p.moveTo(8, 10);
		p.lineTo(44, 10);
		p.lineTo(58, 24);
		p.lineTo(58, 78);
		p.lineTo(8, 78);
		p.closePath();
		g.setColor(DesignKit.p.tableHeader());
		g.fill(p);
		g.setColor(DesignKit.outline());
		g.setStroke(new BasicStroke(1.4f));
		g.draw(p);
		CoreMockups.centre(g, ".sql", DesignKit.font(Font.BOLD, 13f), DesignKit.p.text(), 33, 54);
		go(g, 82);
		pair(g, 150, true);
	}

	// ---- the database ----

	static JComponent labelled(String label, JComponent c) {
		return DesignKit.column(DesignKit.caption(label), g(3), c);
	}

	static JComponent both(JComponent a, JComponent b, int bw) {
		return DesignKit.row(10, a, DesignKit.fixed(b, bw));
	}

	static JComponent connect(boolean ok) {
		JPasswordField pw = new JPasswordField("12345678");
		pw.setFocusable(false);
		JComponent form = ok
				? DesignKit.column(labelled(t("Kind of database", "Tipo de banco de dados"), DesignKit.combo(t("Derby: a folder on this computer, no server", "Derby: uma pasta neste computador, sem servidor"))), g(14),
						labelled(t("Folder", "Pasta"), DesignKit.row(8, DesignKit.field("examples/bloodType/BloodType.db", ""), DesignKit.button(t("Choose…", "Escolher…")))), g(14),
						CoreMockups.box(t("Work on a copy (recommended)", "Trabalhar em uma cópia (recomendado)"), true), DesignKit.pad(PlugInKit.quiet(t("Derby writes into every folder it opens.", "O Derby grava em toda pasta que abre."), 330), 0, 26, 0, 0), g(16),
						DesignKit.row(0, DesignKit.link(t("Type the address yourself (JDBC URL)…", "Digitar o endereço você mesmo (URL JDBC)…")), DesignKit.push()))
				: DesignKit.column(labelled(t("Kind of database", "Tipo de banco de dados"), DesignKit.combo(t("MySQL: a server", "MySQL: um servidor"))), g(14),
						both(labelled(t("Server", "Servidor"), DesignKit.field("localhost", "")), labelled(t("Port", "Porta"), DesignKit.field("3306", "")), 90), g(14), labelled(t("Database", "Banco de dados"), DesignKit.field("MDA", "")), g(14),
						both(labelled(t("User", "Usuário"), DesignKit.field("", t("Your user name", "Seu usuário"))), labelled(t("Password", "Senha"), DesignKit.field("", t("Not saved", "Não é salva"))), 170), g(16),
						DesignKit.row(0, DesignKit.link(t("Type the address yourself (JDBC URL)…", "Digitar o endereço você mesmo (URL JDBC)…")), DesignKit.push()));
		JComponent left = MebnLearningMockups.card(DesignKit.section(t("Where is it?", "Onde ele está?")), g(12), form);
		JComponent right;
		if (ok) {
			String e = "–";
			String[][] v = { { "1", e, e, "Pedro", "" }, { "2", e, e, "Vilma", "" }, { "3", "1", "2", "Pebles", "" }, { "10", "11", "12", "bacteria cabeluda", "O" }, { "11", e, e, "bicho", "A" }, { "12", e, e, "baraja", "B" }, { "13", "12", "14", "uruguaya", "AB" }, { "14", e, e, "samara", "O" }, { "34", e, "12", "XX", "" } };
			Object[][] r = new Object[9][];
			for (int i = 0; i < 9; i++) {
				r[i] = new Object[] { v[i][0], v[i][1], v[i][2], v[i][3], v[i][4].isEmpty() ? unknown() : v[i][4] };
			}
			right = MebnLearningMockups.card(DesignKit.row(10, DesignKit.section(t("What is in it", "O que tem nele")), DesignKit.push(), DesignKit.body(t("✓ Opened", "✓ Aberto"))), g(12),
					MebnLearningMockups.table(new int[] { 100, 70, 200 }, 32, 0, new String[] { t("Table", "Tabela"), t("Rows", "Linhas"), t("Links", "Ligações"), t("Gaps you can calculate", "Lacunas que dá para calcular") },
							new Object[] { DesignKit.strong("PERSON"), "9", t("MOTHER, FATHER → PERSON", "MOTHER, FATHER → PERSON"), t("BLOODTYPE: 4 of 9", "BLOODTYPE: 4 de 9") }),
					g(16), DesignKit.strong("PERSON"), g(8), MebnLearningMockups.table(new int[] { 60, 90, 90, 190 }, 28, -1, new String[] { "ID", "FATHER", "MOTHER", "NAME", UP }, r));
		} else {
			JComponent why = DesignKit.note(t("<b>No server answered at localhost, port 3306.</b><br>Is MySQL running? If it is on another computer, change the server on the left.", "<b>Nenhum servidor respondeu em localhost, porta 3306.</b><br>O MySQL está rodando? Se ele fica em outro computador, mude o servidor à esquerda."), 430, true);
			right = MebnLearningMockups.card(DesignKit.section(t("What is in it", "O que tem nele")), g(12), why, g(12), DesignKit.row(8, DesignKit.button(t("Try again", "Tentar de novo")), DesignKit.button(t("Copy the error", "Copiar o erro")), DesignKit.push()), g(26), DesignKit.strong(t("No server at hand?", "Sem servidor por perto?")), g(6),
					PlugInKit.say(t("The example BloodType.db is a Derby database. It is a folder, and needs no server and no password.", "O exemplo BloodType.db é um banco Derby. Ele é uma pasta, e não precisa de servidor nem de senha."), 570), g(12), DesignKit.row(0, DesignKit.button(t("Use the example", "Usar o exemplo")), DesignKit.push()));
		}
		JComponent open = DesignKit.primary(t("Open", "Abrir"));
		JComponent foot = DesignKit.row(8, DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), ok ? open : CoreMockups.disabled(DesignKit.button(t("Open", "Abrir"))));
		JPanel p = DesignKit.panel(new BorderLayout(14, 0));
		p.add(DesignKit.fixed(PlugInKit.north(left), 420), BorderLayout.WEST);
		p.add(PlugInKit.north(DesignKit.column(right, g(14), foot)));
		JPanel x = DesignKit.filled(new BorderLayout(0, 14), DesignKit.p.canvas());
		x.add(MebnLearningMockups.page(t("Read a database", "Ler um banco de dados"), t("UnBBayes looks inside before opening it, so you can check that it is the right one.", "O UnBBayes olha dentro dele antes de abrir, para você conferir se é o certo."), p));
		return PlugInKit.app(false, "PRM", DesignKit.pad(x, 22, 34, 18, 34), ok ? t("1 table, 9 rows. Nothing was changed.", "1 tabela, 9 linhas. Nada foi mudado.") : t("Not connected.", "Sem conexão."), null);
	}

	static JComponent unknown() {
		return DesignKit.text(t("unknown", "desconhecido"), Font.ITALIC, 12.5f, DesignKit.p.mutedText());
	}

	// ---- the picture of the classes ----

	record Row(String name, String note, boolean value) {
	}

	record Box(String name, double x, double y, List<Row> rows) {
		static final double W = 236, H = 30;

		Rectangle2D row(int i) {
			return new Rectangle2D.Double(x, y + 32 + i * H, W, H);
		}

		Rectangle2D pill(int i) {
			Rectangle2D r = row(i);
			return new Rectangle2D.Double(r.getX() + 10, r.getY() + 2, W - 20, H - 5);
		}

		Rectangle2D all() {
			return new Rectangle2D.Double(x, y, W, 32 + rows.size() * H + 5);
		}
	}

	static JComponent map(DesignKit.Draw d) {
		return MebnLearningMockups.draw(400, 200, g -> {
			DesignKit.grid(g, 2000, 1200);
			d.on(g);
		});
	}

	static void box(Graphics2D g, Box b, String sel) {
		Rectangle2D r = b.all();
		RoundRectangle2D s = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), 14, 14);
		boolean me = b.name.equals(sel);
		if (me) {
			PlugInKit.halo(g, s);
		}
		g.setColor(DesignKit.panel());
		g.fill(s);
		Shape clip = g.getClip();
		g.clip(s);
		g.setColor(DesignKit.p.tableHeader());
		g.fill(new Rectangle2D.Double(r.getX(), r.getY(), r.getWidth(), 28));
		g.setClip(clip);
		g.setColor(me ? DesignKit.p.accent() : DesignKit.outline());
		g.setStroke(new BasicStroke(me ? 2.2f : 1.3f));
		g.draw(s);
		g.setFont(DesignKit.font(Font.BOLD, 13.5f));
		g.setColor(DesignKit.p.text());
		g.drawString(b.name, (float) b.x + 14, (float) b.y + 19);
		for (int i = 0; i < b.rows.size(); i++) {
			Row q = b.rows.get(i);
			Rectangle2D c = b.row(i);
			if (q.value) {
				PlugInKit.Node n = new PlugInKit.Node(q.name, q.name, CH, 0, 0);
				n.sel = (b.name + "." + q.name).equals(sel);
				PlugInKit.pill(g, n, b.pill(i));
			} else {
				g.setFont(DesignKit.font(Font.PLAIN, 13f));
				g.setColor(DesignKit.p.text());
				g.drawString(q.name, (float) c.getX() + 14, (float) c.getY() + 19);
				g.setFont(DesignKit.font(Font.PLAIN, 11.5f));
				g.setColor(DesignKit.p.mutedText());
				g.drawString(q.note, (float) (c.getMaxX() - 14 - g.getFontMetrics().stringWidth(q.note)), (float) c.getY() + 19);
			}
		}
	}

	/** A dependency drawn as a curve, with the link it goes through. */
	static void dep(Graphics2D g, double x1, double y1, double cx1, double cy1, double cx2, double cy2, double x2, double y2, String label, boolean on) {
		Color c = on ? DesignKit.p.accent() : DesignKit.p.arc();
		g.setColor(c);
		g.setStroke(new BasicStroke(on ? 2.4f : 1.5f));
		CubicCurve2D q = new CubicCurve2D.Double(x1, y1, cx1, cy1, cx2, cy2, x2, y2);
		g.draw(q);
		DesignKit.head(g, x2, y2, Math.atan2(y2 - cy2, x2 - cx2), c);
		PlugInKit.chip(g, label, (x1 + 3 * cx1 + 3 * cx2 + x2) / 8, (y1 + 3 * cy1 + 3 * cy2 + y2) / 8, on);
	}

	static final float[] DASH = { 4f, 3f };

	static void link(Graphics2D g, double x1, double y1, double x2, double y2) {
		DesignKit.arrow(g, x1, y1, x2, y2, DesignKit.p.mutedText(), new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, DASH, 0f));
	}

	/** Person and AuxPerson of BloodType_AUX.sql. */
	static JComponent two(String sel, double top) {
		boolean on = "Person.BloodType".equals(sel);
		return map(g -> {
			Box p = new Box("Person", 70, top, List.of(new Row("id", t("key", "chave"), false), new Row("Father", "→ Person", false), new Row("Mother", "→ AuxPerson", false), new Row(BT, "", true)));
			Box a = new Box("AuxPerson", 440, top + 30, List.of(new Row("id", t("key", "chave") + ", → Person", false), new Row(BT, "", true)));
			double py = p.row(0).getCenterY(), my = p.row(2).getCenterY(), ay = a.row(0).getCenterY(), l = a.x, r = p.x + Box.W;
			link(g, r, my, l, ay + 5);
			link(g, l, ay - 5, r, py);
			box(g, p, sel);
			box(g, a, sel);
			Rectangle2D pb = p.pill(3), ab = a.pill(1);
			dep(g, pb.getX() + 40, pb.getMaxY(), pb.getX() + 30, pb.getMaxY() + 80, pb.getX() + 130, pb.getMaxY() + 80, pb.getX() + 112, pb.getMaxY() + 2, t("Father's", "do Father"), on);
			dep(g, ab.getX(), ab.getCenterY(), ab.getX() - 60, ab.getCenterY() + 6, pb.getMaxX() + 60, pb.getCenterY(), pb.getMaxX() + 2, pb.getCenterY(), t("Mother's", "da Mother"), on);
			dep(g, pb.getMaxX() - 30, pb.getMaxY(), pb.getMaxX() + 20, pb.getMaxY() + 96, ab.getCenterX(), pb.getMaxY() + 96, ab.getCenterX(), ab.getMaxY() + 2, t("same person", "mesma pessoa"), false);
		});
	}

	static JComponent legend() {
		return DesignKit.row(18, glyph(t("uncertain: can be calculated", "incerto: dá para calcular")), PlugInKit.arcKey(PlugInKit.Look.PLAIN, t("depends on, and whose value it is", "depende de, e de quem é o valor")), dashed(t("link: names a row of another class", "ligação: indica uma linha de outra classe")), DesignKit.push());
	}

	static JComponent glyph(String s) {
		JLabel l = DesignKit.caption(s);
		l.setIcon(DesignKit.glyph(CH));
		l.setIconTextGap(6);
		return l;
	}

	static JComponent dashed(String s) {
		JLabel l = DesignKit.caption(s);
		l.setIcon(DesignKit.icon(30, 12, g -> link(g, 1, 6, 28, 6)));
		l.setIconTextGap(6);
		return l;
	}

	static JComponent tools(boolean db) {
		Icon table = unbbayes.gui.SvgIcons.lucide("table");
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.tool(DesignKit.arrowIcon(), t("Select", "Seleção"), true)));
		if (!db) {
			c.add(DesignKit.tool(table, t("Class", "Classe"), false));
			c.add(DesignKit.tool(DesignKit.glyph(CH), t("Attribute", "Atributo"), false));
			c.add(DesignKit.tool(DesignKit.icon(24, 14, g -> link(g, 0, 7, 23, 7)), t("Link", "Ligação"), false));
		}
		c.add(DesignKit.tool(DesignKit.edgeIcon(), t("Dependency", "Dependência"), false));
		c.add(DesignKit.push());
		if (db) {
			c.add(DesignKit.caption(t("The tables come from the database. Here you add only what depends on what.", "As tabelas vêm do banco de dados. Aqui você só diz o que depende do quê.")));
		} else {
			c.add(DesignKit.tool(DesignKit.trashIcon(), t("Delete", "Excluir"), false));
		}
		return PlugInKit.strip(DesignKit.row(4, c.toArray(new JComponent[0])), 0, 1);
	}

	static JComponent centre(JComponent tools, JComponent canvas, JComponent dock) {
		JPanel s = DesignKit.panel(new BorderLayout());
		if (dock != null) {
			s.add(dock);
		}
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(tools, BorderLayout.NORTH);
		JPanel c = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		c.add(canvas);
		c.add(PlugInKit.strip(legend(), 1, 0), BorderLayout.SOUTH);
		x.add(c);
		x.add(s, BorderLayout.SOUTH);
		return x;
	}

	static JComponent bar(int on, boolean db, JComponent last) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.segments(on, t("Model", "Modelo"), t("Data", "Dados"), t("Beliefs", "Crenças")), DesignKit.push()));
		if (db) {
			c.add(DesignKit.menu(t("Database: BloodType.db, a copy", "Banco de dados: BloodType.db, uma cópia")));
		}
		c.add(DesignKit.menu(t("More", "Mais")));
		c.add(last);
		return DesignKit.row(8, c.toArray(new JComponent[0]));
	}

	static JComponent see() {
		return DesignKit.primary(t("See beliefs", "Ver crenças"));
	}

	/** The classes and their attributes. sel is Class or Class.attribute. */
	static JComponent classes(String sel, Object[]... rows) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.section(t("Classes", "Classes")), g(8), DesignKit.search(t("Filter classes and attributes", "Filtrar classes e atributos")), g(8)));
		Icon table = unbbayes.gui.SvgIcons.lucide("table");
		for (Object[] r : rows) {
			String name = (String) r[1];
			boolean head = r[0] == null;
			c.add(DesignKit.item(head ? 0 : 18, head ? table : (Boolean) r[3] ? DesignKit.glyph(CH) : DesignKit.icon(16, 14, g -> {
			}), name, (String) r[2], (head ? name : r[0] + "." + name).equals(sel)));
		}
		return CoreMockups.top(DesignKit.all(c));
	}

	static JComponent classesOfFile(String sel) {
		String k = t("key", "chave"), l = t("link", "ligação");
		return classes(sel, new Object[] { null, "Person", t("3 rows", "3 linhas") }, new Object[] { "Person", "id", k, false }, new Object[] { "Person", "Father", l, false }, new Object[] { "Person", "Mother", l, false }, new Object[] { "Person", BT, null, true },
				new Object[] { null, "AuxPerson", t("1 row", "1 linha") }, new Object[] { "AuxPerson", "id", k + ", " + l, false }, new Object[] { "AuxPerson", BT, null, true });
	}

	static JComponent classesOfDb(String sel) {
		String k = t("key", "chave"), l = t("link", "ligação");
		return classes(sel, new Object[] { null, "PERSON", t("9 rows", "9 linhas") }, new Object[] { "PERSON", "ID", k, false }, new Object[] { "PERSON", "FATHER", l, false }, new Object[] { "PERSON", "MOTHER", l, false }, new Object[] { "PERSON", "NAME", t("text", "texto"), false }, new Object[] { "PERSON", UP, null, true });
	}

	static JComponent chips(String... s) {
		List<JComponent> c = new ArrayList<>();
		for (String q : s) {
			c.add(DesignKit.chip(q));
		}
		c.add(DesignKit.push());
		return DesignKit.row(6, c.toArray(new JComponent[0]));
	}

	static JComponent through(String what, String how) {
		return DesignKit.pad(DesignKit.row(8, new JLabel(DesignKit.glyph(CH)), DesignKit.body(what), DesignKit.push(), DesignKit.caption(how)), 4, 0, 4, 0);
	}

	// ---- the tables ----

	static final String[] TYPES = { "A", "B", "AB", "O" };
	/** P(BloodType | father's, mother's), father first: the 64 numbers of BloodType_AUX.sql. */
	static final double[] CPT = { .75, 0, 0, .25, .25, .25, .25, .25, .334, .333, .333, 0, .5, 0, 0, .5, .25, .25, .25, .25, 0, .75, 0, .25, .333, .334, .333, 0, 0, .5, 0, .5, .334, .333, .333, 0, .333, .334, .333, 0, .333, .333, .334, 0, .5, .5, 0, 0, .5, 0, 0, .5, 0, .5, 0, .5, .5, .5, 0, 0, 0, 0, 0, 1 };

	/** A docked probability table. heads: the parent rows, each a name and one word per column. */
	static JComponent dock(String title, String under, String[] states, String[][] heads, double[][] col, int first, int rowH) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		x.add(DesignKit.pad(DesignKit.row(12, DesignKit.section(title), DesignKit.text(t("✓ Every column adds up to 1", "✓ Todas as colunas somam 1"), Font.PLAIN, 12.5f, DesignKit.p.mutedText()), DesignKit.push(), DesignKit.menu(t("Fill", "Preencher")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 9, 14, 9, 14), BorderLayout.NORTH);
		JComponent c = new JComponent() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = DesignKit.aa(g0);
				int n = col.length;
				double left = 14, w = getWidth() - 28, cw = (w - first) / n;
				g.setColor(DesignKit.p.tableHeader());
				g.fill(new Rectangle2D.Double(left, 0, w, heads.length * rowH));
				g.fill(new Rectangle2D.Double(left, 0, first, (heads.length + states.length) * rowH));
				for (int h = 0; h < heads.length; h++) {
					text(g, heads[h][0], left + 8, h * rowH, true);
					for (int k = 0; k < n; k++) {
						int e = k;
						while (h < heads.length - 1 && e + 1 < n && heads[h][e + 2].equals(heads[h][k + 1])) {
							e++;
						}
						CoreMockups.centre(g, heads[h][k + 1], DesignKit.font(Font.BOLD, 12f), DesignKit.p.text(), left + first + (k + e + 1) * cw / 2, h * rowH + rowH / 2d + 4.5);
						if (k > 0) {
							line(g, left + first + k * cw, h * rowH, left + first + k * cw, (h + 1) * rowH, false);
						}
						k = e;
					}
				}
				for (int i = 0; i < states.length; i++) {
					text(g, states[i], left + 8, (heads.length + i) * rowH, true);
					for (int k = 0; k < n; k++) {
						g.setFont(DesignKit.font(Font.PLAIN, 12.5f));
						g.setColor(col[k][i] == 0 ? DesignKit.p.mutedText() : DesignKit.p.text());
						String v = num(col[k][i]);
						g.drawString(v, (float) (left + first + (k + 1) * cw - (cw > 60 ? 16 : 6) - g.getFontMetrics().stringWidth(v)), (float) ((heads.length + i + .5) * rowH + 4.5));
					}
				}
				for (int i = 1; i < heads.length + states.length; i++) {
					line(g, left, i * rowH, left + w, i * rowH, i == heads.length);
				}
				int group = heads.length > 1 ? 4 : 1;
				for (int k = 0; k < n; k += group) {
					line(g, left + first + k * cw, 0, left + first + k * cw, (heads.length + states.length) * rowH, k == 0);
				}
				g.setColor(DesignKit.outline());
				g.draw(new Rectangle2D.Double(left, .5, w, (heads.length + states.length) * rowH - 1));
			}

			void text(Graphics2D g, String s, double x, double y, boolean bold) {
				g.setFont(DesignKit.font(bold ? Font.BOLD : Font.PLAIN, 12f));
				g.setColor(DesignKit.p.text());
				g.drawString(s, (float) x, (float) (y + rowH / 2d + 4.5));
			}

			void line(Graphics2D g, double x1, double y1, double x2, double y2, boolean strong) {
				g.setColor(strong ? DesignKit.outline() : DesignKit.p.divider());
				g.setStroke(new BasicStroke(1f));
				g.draw(new Line2D.Double(x1, y1, x2, y2));
			}
		};
		x.add(DesignKit.pref(c, 100, (heads.length + states.length) * rowH + 1));
		x.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(under)), 6, 14, 10, 14), BorderLayout.SOUTH);
		return DesignKit.edge(x, 1, 0, 0, 0);
	}

	static String num(double v) {
		if (v == 0 || v == 1) {
			return v == 0 ? "0" : "1";
		}
		String s = String.format(Locale.US, "%.3f", v).replaceAll("0+$", "");
		return DesignKit.pt ? s.replace('.', ',') : s;
	}

	static JComponent model() {
		double[][] col = new double[16][4];
		String[][] h = new String[2][17];
		h[0][0] = t("Father's", "Do Father");
		h[1][0] = t("Mother's", "Da Mother");
		for (int k = 0; k < 16; k++) {
			h[0][k + 1] = TYPES[k / 4];
			h[1][k + 1] = TYPES[k % 4];
			System.arraycopy(CPT, k * 4, col[k], 0, 4);
		}
		JComponent table = dock(t("Table of BloodType", "Tabela de BloodType"), t("Type a number to fill in the rest of the column. You can paste from a spreadsheet.", "Digite um número para completar o resto da coluna. Você pode colar de uma planilha."), TYPES, h, col, 86, 24);
		JComponent right = CoreMockups.inspector(t("Attribute", "Atributo"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field(BT, ""), g(16), CoreMockups.head(t("States", "Estados"), t("Edit…", "Editar…")), g(6), chips(TYPES), g(16),
				CoreMockups.box(t("Can be calculated when empty", "Pode ser calculado quando vazio"), true), g(16), CoreMockups.head(t("Depends on", "Depende de"), t("Add…", "Adicionar…")), g(4), through("Person.BloodType", t("the Father's", "do Father")), through("AuxPerson.BloodType", t("the Mother's", "da Mother")), g(16),
				DesignKit.note(t("<b>Parents who aren't in the data.</b> UnBBayes uses the first column for them, two parents of type A. <b>B</b> and <b>AB</b> then become impossible.", "<b>Pais que não estão nos dados.</b> O UnBBayes usa a primeira coluna para eles, pai e mãe do tipo A. <b>B</b> e <b>AB</b> ficam impossíveis."), 178, true), g(8),
				DesignKit.row(0, DesignKit.button(t("Say how common each type is…", "Dizer a frequência de cada tipo…")), DesignKit.push()));
		return PlugInKit.app(true, FILE, PlugInKit.document(bar(0, false, see()), classesOfFile("Person.BloodType"), centre(tools(false), two("Person.BloodType", 34), table), right), t("2 classes · 2 uncertain attributes · 3 dependencies", "2 classes · 2 atributos incertos · 3 dependências"), "100%");
	}

	static JComponent attributes() {
		JPanel d = DesignKit.filled(new BorderLayout(), DesignKit.panel());
		d.add(DesignKit.pad(DesignKit.row(8, DesignKit.section(t("Attributes of Person", "Atributos de Person")), DesignKit.push(), DesignKit.button(t("Add attribute", "Adicionar atributo")), DesignKit.button(t("Delete", "Excluir")), DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText())), 9, 14, 9, 14), BorderLayout.NORTH);
		String no = "–";
		JComponent v = MebnLearningMockups.table(new int[] { 150, 130, 230 }, 32, 1, new String[] { t("Name", "Nome"), t("Kind", "Tipo"), t("Can hold", "Pode ter"), t("When empty", "Quando vazio") },
				new Object[] { DesignKit.strong("id"), t("Key", "Chave"), t("any text, one for each row", "qualquer texto, um por linha"), no }, new Object[] { field("Father"), t("Link", "Ligação"), t("the id of a Person", "o id de uma Person"), t("no father in the data", "sem pai nos dados") },
				new Object[] { DesignKit.strong("Mother"), t("Link", "Ligação"), t("the id of an AuxPerson", "o id de uma AuxPerson"), t("no mother in the data", "sem mãe nos dados") }, new Object[] { DesignKit.strong(BT), t("Uncertain", "Incerto"), "A, B, AB, O", t("UnBBayes calculates it", "o UnBBayes calcula") });
		d.add(DesignKit.pad(DesignKit.column(v), 0, 14, 0, 14));
		d.add(DesignKit.pad(DesignKit.row(0, DesignKit.caption(t("Click a cell to change it. Enter keeps the change, Esc takes it back.", "Clique em uma célula para mudá-la. Enter guarda a mudança, Esc desfaz.  "))), 6, 14, 10, 14), BorderLayout.SOUTH);
		JComponent right = CoreMockups.inspector(DesignKit.Kind.ENTITY, t("Link", "Ligação"), DesignKit.caption(t("Name", "Nome")), g(3), DesignKit.field("Father", ""), g(14), DesignKit.caption(t("Points to a row of", "Aponta para uma linha de")), g(3), DesignKit.combo("Person"), g(14), DesignKit.caption(t("Found by its", "Encontrada pelo")), g(3), DesignKit.combo(t("id (the key)", "id (a chave)")), g(20),
				DesignKit.strong(t("In your data", "Nos seus dados")), g(6), PlugInKit.say(t("1 of the 3 people has a <b>Father</b>: George Washington's is Augustine.", "1 das 3 pessoas tem um <b>Father</b>: o de George Washington é Augustine."), PlugInKit.TEXT), g(20), DesignKit.strong(t("Used by", "Usada por")), g(6), PlugInKit.say(t("<b>BloodType</b> depends on the BloodType of the row this link names.", "<b>BloodType</b> depende do BloodType da linha que esta ligação indica."), PlugInKit.TEXT), g(20),
				DesignKit.strong(t("Name in the file", "Nome no arquivo")), g(6), DesignKit.field("FK_Person_Father", ""));
		return PlugInKit.app(true, FILE, PlugInKit.document(bar(0, false, see()), classesOfFile("Person.Father"), centre(tools(false), two("Person", 34), DesignKit.edge(d, 1, 0, 0, 0)), right), t("2 classes · 2 uncertain attributes · 3 dependencies", "2 classes · 2 atributos incertos · 3 dependências"), "100%");
	}

	static JComponent field(String s) {
		JPanel x = DesignKit.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(0, 0, 0, 14);
		x.add(DesignKit.field(s, ""), c);
		return x;
	}

	// ---- the database model ----

	static JComponent one(boolean dep) {
		return map(g -> {
			Box p = new Box("PERSON", 246, 26, List.of(new Row("ID", t("key", "chave"), false), new Row("FATHER", "→ PERSON", false), new Row("MOTHER", "→ PERSON", false), new Row("NAME", t("text", "texto"), false), new Row(UP, "", true)));
			box(g, p, "PERSON." + UP);
			if (dep) {
				Rectangle2D b = p.pill(4);
				dep(g, b.getCenterX() - 46, b.getMaxY(), b.getCenterX() - 60, b.getMaxY() + 84, b.getCenterX() + 60, b.getMaxY() + 84, b.getCenterX() + 46, b.getMaxY() + 2, t("the MOTHER's", "da MOTHER"), true);
			}
		});
	}

	static final double[] SHARE = { .2, .2, .2, .4 };

	static JComponent fromMother() {
		String[] st = { "A", "AB", "B", "O" };
		double[][] col = new double[5][4];
		col[0] = SHARE;
		for (int m = 0; m < 4; m++) {
			for (int c = 0; c < 4; c++) {
				col[m + 1][c] = m == c ? .7 : .1;
			}
		}
		JComponent table = dock(t("Table of BLOODTYPE", "Tabela de BLOODTYPE"), t("“Not in the data” starts with the shares of the 5 blood types that are known. You can change them.", "“Fora dos dados” começa com as proporções dos 5 tipos sanguíneos conhecidos. Você pode mudá-las."), st, new String[][] { { t("The MOTHER's", "Da MOTHER"), t("not in the data", "fora dos dados"), "A", "AB", "B", "O" } }, col, 130, 28);
		JComponent right = CoreMockups.inspector(t("Attribute", "Atributo"), DesignKit.text("PERSON." + UP + " ", Font.BOLD, 15f, DesignKit.p.text()), g(16), DesignKit.strong(t("States", "Estados")), g(6), chips(st), g(6), PlugInKit.quiet(t("Read from the 5 rows that have one.", "Lidos das 5 linhas que têm um."), PlugInKit.TEXT), g(16),
				CoreMockups.box(t("Can be calculated when empty", "Pode ser calculado quando vazio"), true), g(16), CoreMockups.head(t("Depends on", "Depende de"), t("Add…", "Adicionar…")), g(4), through(UP, t("the MOTHER's", "da MOTHER")), g(16),
				DesignKit.strong(t("In your data", "Nos seus dados")), g(6), PlugInKit.say(t("4 of the 9 people have a mother in the data. The other 5 use the column <b>not in the data</b>.", "4 das 9 pessoas têm a mãe nos dados. As outras 5 usam a coluna <b>fora dos dados</b>."), PlugInKit.TEXT));
		return PlugInKit.app(true, DB, PlugInKit.document(bar(0, true, see()), classesOfDb("PERSON." + UP), centre(tools(true), one(true), table), right), t("1 table · 1 uncertain attribute · 1 dependency", "1 tabela · 1 atributo incerto · 1 dependência"), "100%");
	}

	static JComponent dependency() {
		JComponent right = CoreMockups.inspector(t("Attribute", "Atributo"), DesignKit.text("PERSON." + UP + " ", Font.BOLD, 15f, DesignKit.p.text()), g(16), DesignKit.strong(t("States", "Estados")), g(6), chips("A", "AB", "B", "O"), g(16), CoreMockups.head(t("Depends on", "Depende de"), t("Add…", "Adicionar…")), g(4), PlugInKit.quiet(t("Nothing yet.", "Nada ainda."), PlugInKit.TEXT));
		JComponent back = PlugInKit.app(true, DB, PlugInKit.document(bar(0, true, see()), classesOfDb("PERSON." + UP), centre(tools(true), one(false), null), right), t("1 table · 1 uncertain attribute · 0 dependencies", "1 tabela · 1 atributo incerto · 0 dependências"), "100%");
		JComponent c = DesignKit.column(PlugInKit.say(t("Whose <b>BLOODTYPE</b> does a person's <b>BLOODTYPE</b> depend on?", "O <b>BLOODTYPE</b> de uma pessoa depende do <b>BLOODTYPE</b> de quem?"), 480), g(10),
				CoreMockups.algorithm(t("The mother's", "Da mãe"), t("Through MOTHER. 4 of the 9 people have one in the data.", "Por MOTHER. 4 das 9 pessoas têm uma nos dados."), true), g(3),
				CoreMockups.algorithm(t("The father's", "Do pai"), t("Through FATHER. 3 of the 9 people have one in the data.", "Por FATHER. 3 das 9 pessoas têm um nos dados."), false), g(3),
				CoreMockups.algorithm(t("The children's, for a mother", "Dos filhos, para uma mãe"), t("The people whose MOTHER is this person. Up to 2 in the data.", "As pessoas cuja MOTHER é esta pessoa. Até 2 nos dados."), false), g(3),
				CoreMockups.algorithm(t("The children's, for a father", "Dos filhos, para um pai"), t("The people whose FATHER is this person. Up to 1 in the data.", "As pessoas cujo FATHER é esta pessoa. Até 1 nos dados."), false), g(14),
				MebnLearningMockups.draw(480, 58, g -> {
					example(g, 0, "baraja", "B");
					DesignKit.arrow(g, 172, 29, 300, 29, DesignKit.p.accent(), new BasicStroke(2.2f));
					PlugInKit.chip(g, t("mother of", "mãe de"), 234, 29, true);
					example(g, 304, "XX", t("unknown", "desconhecido"));
				}), g(12), PlugInKit.quiet(t("A person has only one mother, so there is nothing to combine. When there can be several rows, you choose here how to combine them.", "Uma pessoa só tem uma mãe, então não há nada para combinar. Quando pode haver várias linhas, você escolhe aqui como combiná-las."), 480));
		return CoreStatesMockups.modal(back, MebnLearningMockups.dialog(t("Add a dependency", "Adicionar uma dependência"), 540, c, DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Add, and fill in the table", "Adicionar e preencher a tabela"))));
	}

	static void example(Graphics2D g, double x, String name, String value) {
		PlugInKit.pill(g, new PlugInKit.Node(name, name, CH, 0, 0).sub(UP + ": " + value), new Rectangle2D.Double(x + 1, 6, 168, 46));
	}

	// ---- the rows ----

	static JComponent grid(JComponent tools, JComponent table, String under) {
		JPanel x = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		x.add(tools, BorderLayout.NORTH);
		x.add(DesignKit.pad(PlugInKit.north(DesignKit.column(table, g(8), PlugInKit.quiet(under, 690))), 14, 16, 14, 16));
		return x;
	}

	static JComponent rowTools(boolean db) {
		JComponent find = DesignKit.fixed(DesignKit.search(t("Find a row", "Buscar uma linha")), 190);
		return PlugInKit.strip(db ? DesignKit.row(8, find, DesignKit.push(), DesignKit.caption(t("Call each row by its", "Chamar cada linha por")), DesignKit.fixed(DesignKit.combo("NAME"), 110))
				: DesignKit.row(8, DesignKit.button(t("Add a row", "Adicionar uma linha")), DesignKit.button(t("Delete the row", "Excluir a linha")), DesignKit.push(), find), 0, 1);
	}

	static JComponent rowClasses(String word, String[]... c) {
		List<JComponent> x = new ArrayList<>(List.of(DesignKit.section(word), g(8)));
		Icon table = unbbayes.gui.SvgIcons.lucide("table");
		for (int i = 0; i < c.length; i++) {
			x.add(DesignKit.item(0, table, c[i][0], c[i][1], i == 0));
		}
		x.addAll(List.of(g(18), DesignKit.section(t("What an empty cell means", "O que uma célula vazia quer dizer")), g(8), PlugInKit.say(t("Unknown: UnBBayes can calculate it.", "Desconhecido: o UnBBayes pode calcular."), 215), g(6), PlugInKit.say(t("<b>–</b>: there is none, or it isn't in the data.", "<b>–</b>: não há, ou não está nos dados."), 215)));
		return CoreMockups.top(DesignKit.all(x));
	}

	static JComponent picked(String s) {
		JPanel x = DesignKit.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(0, 0, 0, 14);
		x.add(DesignKit.combo(s), c);
		return x;
	}

	static JComponent data() {
		String no = "–";
		JComponent v = MebnLearningMockups.table(new int[] { 210, 140, 140 }, 36, 0, new String[] { "id", "Father", "Mother", BT }, new Object[] { DesignKit.strong(GW), "Augustine", "Mary", picked(t("unknown", "desconhecido")) }, new Object[] { "Augustine", no, no, unknown() }, new Object[] { "Mary", no, no, unknown() });
		JComponent aux = MebnLearningMockups.table(new int[] { 210, 280 }, 36, -1, new String[] { "id", t("The same person in", "A mesma pessoa em"), BT }, new Object[] { "Mary", "Person", unknown() });
		v = DesignKit.column(DesignKit.section("Person"), g(8), v, g(26), DesignKit.section("AuxPerson"), g(4),
				PlugInKit.quiet(t("A copy of the mothers. An attribute can depend on itself through one link only, so the mother's blood type goes through this class.", "Uma cópia das mães. Um atributo só pode depender dele mesmo por uma ligação, então o tipo sanguíneo da mãe passa por esta classe."), 640), g(8), aux, g(10));
		JComponent right = CoreMockups.inspector(GW + " ", DesignKit.strong(BT), g(6), PlugInKit.say(t("It is empty, so UnBBayes can calculate it.", "Está vazio, então o UnBBayes pode calcular."), PlugInKit.TEXT), g(12), DesignKit.row(0, DesignKit.primary(t("See its beliefs", "Ver as crenças dele")), DesignKit.push()), g(22),
				DesignKit.strong(t("Do you know it?", "Você sabe qual é?")), g(6), CoreMockups.radio(t("No", "Não"), true), CoreMockups.radio(t("It is ", "É ") + "A", false), CoreMockups.radio(t("It is ", "É ") + "B", false), CoreMockups.radio(t("It is ", "É ") + "AB", false), CoreMockups.radio(t("It is ", "É ") + "O", false), g(22),
				CoreMockups.head(t("Depends on", "Depende de"), t("Edit in Model", "Editar no Modelo")), g(4), through("Augustine", t("unknown", "desconhecido")), through("Mary", t("unknown", "desconhecido")));
		return PlugInKit.app(true, FILE, PlugInKit.document(bar(1, false, see()), rowClasses(t("Classes", "Classes"), new String[] { "Person", t("3 rows", "3 linhas") }, new String[] { "AuxPerson", t("1 row", "1 linha") }),
				grid(rowTools(false), v, t("A value you type here is part of your data. To try one out without changing the data, observe it in Beliefs.", "Um valor digitado aqui faz parte dos seus dados. Para experimentar um valor sem mudar os dados, observe-o em Crenças.")), right), t("Person: 3 rows, no known BloodType", "Person: 3 linhas, nenhum BloodType conhecido"), null);
	}

	static JComponent rows() {
		String no = "–";
		String[][] v = { { "1", "Pedro", "", "", "" }, { "2", "Vilma", "", "", "" }, { "3", "Pebles", "Pedro", "Vilma", "" }, { "10", "bacteria cabeluda", "bicho", "baraja", "O" }, { "11", "bicho", "", "", "A" }, { "12", "baraja", "", "", "B" }, { "13", "uruguaya", "baraja", "samara", "AB" }, { "14", "samara", "", "", "O" }, { "34", "XX", "", "baraja", "" } };
		Object[][] r = new Object[9][];
		for (int i = 0; i < 9; i++) {
			r[i] = new Object[] { v[i][0], i == 8 ? DesignKit.strong("XX") : v[i][1], v[i][2].isEmpty() ? no : v[i][2], v[i][3].isEmpty() ? no : v[i][3], v[i][4].isEmpty() ? unknown() : v[i][4] };
		}
		JComponent table = MebnLearningMockups.table(new int[] { 60, 190, 140, 140 }, 34, 8, new String[] { "ID", "NAME", "FATHER", "MOTHER", UP }, r);
		JComponent right = CoreMockups.inspector("XX ", DesignKit.strong(UP), g(6), PlugInKit.say(t("It is empty, so UnBBayes can calculate it.", "Está vazio, então o UnBBayes pode calcular."), PlugInKit.TEXT), g(12), DesignKit.row(0, DesignKit.primary(t("See its beliefs", "Ver as crenças dele")), DesignKit.push()), g(22),
				CoreMockups.head(t("Depends on", "Depende de"), t("Edit in Model", "Editar no Modelo")), g(4), through("baraja", "B"), g(4), PlugInKit.quiet(t("XX's mother, and known.", "A mãe de XX, e conhecido."), PlugInKit.TEXT), g(22),
				DesignKit.strong(t("What will be used", "O que será usado")), g(6), PlugInKit.say(t("3 people: XX, the mother baraja, and bacteria cabeluda, another child of baraja.", "3 pessoas: XX, a mãe baraja e bacteria cabeluda, que também tem baraja como mãe."), PlugInKit.TEXT));
		return PlugInKit.app(true, DB, PlugInKit.document(bar(1, true, see()), rowClasses(t("Tables", "Tabelas"), new String[] { "PERSON", t("9 rows", "9 linhas") }),
				grid(rowTools(true), table, t("A link shows the name of the row, not its number. The rows are the database's and can't be changed here.", "Uma ligação mostra o nome da linha, não o número. As linhas são do banco de dados e não podem ser mudadas aqui.")), right), t("PERSON: 9 rows, 5 known blood types", "PERSON: 9 linhas, 5 tipos sanguíneos conhecidos"), null);
	}

	// ---- beliefs ----

	static Object[][] of(String[] s, double... v) {
		Object[][] r = new Object[4][];
		for (int i = 0; i < 4; i++) {
			r[i] = new Object[] { s[i], v[i] };
		}
		return r;
	}

	static JComponent known(String n, String v) {
		return DesignKit.item(0, CoreMockups.seenIcon(), n, v, false);
	}

	/** Mode 0: nothing observed; 1: Mary is O; 2: Mary = B was refused. */
	static JComponent beliefs(int mode) {
		boolean o = mode == 1;
		String who = mode == 2 ? "Mary" : GW;
		PlugInKit.Node a = new PlugInKit.Node("a", "Augustine · " + BT, CH, .22, .5).rows(of(TYPES, .75, 0, 0, .25)), m = new PlugInKit.Node("m", "Mary · " + BT, CH, .73, .15).rows(o ? of(TYPES, 0, 0, 0, 1) : of(TYPES, .75, 0, 0, .25)),
				x = new PlugInKit.Node("x", "Mary · " + BT, CH, .73, .5).rows(o ? of(TYPES, 0, 0, 0, 1) : of(TYPES, .75, 0, 0, .25)), w = new PlugInKit.Node("w", GW + " · " + BT, CH, .46, .85).rows(o ? of(TYPES, .375, 0, 0, .625) : of(TYPES, .609375, 0, 0, .390625));
		x.mark = "AuxPerson";
		if (o) {
			m.seen(3);
		}
		(mode == 2 ? m : w).sel();
		PlugInKit.Graph net = new PlugInKit.Graph(List.of(a, m, x, w), List.of(new PlugInKit.Arc("m", "x", PlugInKit.Look.PLAIN, t("same person", "mesma pessoa"), mode == 2), new PlugInKit.Arc("a", "w", PlugInKit.Look.PLAIN, t("the Father", "o Father"), mode != 2), new PlugInKit.Arc("x", "w", PlugInKit.Look.PLAIN, t("the Mother", "a Mother"), mode != 2)));
		net.cardW = 210;
		List<JComponent> s = new ArrayList<>(List.of(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption(o ? "1" : "0")), g(6)));
		s.add(o ? known("Mary", "O   ×") : PlugInKit.quiet(t("Click a state on the canvas to say what you observed.", "Clique em um estado na rede para dizer o que você observou."), 215));
		s.addAll(List.of(g(18), DesignKit.section(t("Asked", "Perguntado")), g(6), DesignKit.item(0, DesignKit.glyph(CH), GW, o ? "O  62" + t(".", ",") + "5%" : "A  60" + t(".", ",") + "9%", mode != 2), g(18), DesignKit.section(t("Used to answer", "Usados para responder")), g(6), DesignKit.item(0, DesignKit.glyph(CH), "Augustine", "A  75" + t(".", ",") + "0%", false)));
		if (!o) {
			s.add(DesignKit.item(0, DesignKit.glyph(CH), "Mary", "A  75" + t(".", ",") + "0%", mode == 2));
		}
		s.add(DesignKit.item(0, DesignKit.glyph(CH), t("Mary, in AuxPerson", "Mary, em AuxPerson"), o ? "O  100%" : "A  75" + t(".", ",") + "0%", false));
		JComponent right, centre = net;
		if (mode == 0) {
			right = CoreMockups.inspector(GW + " ", DesignKit.strong(BT), g(8), MebnLearningMockups.draw(250, 100, g -> MebnLearningMockups.bars(g, 262, of(TYPES, .609375, 0, 0, .390625), 34)), g(12), DesignKit.strong(t("Why these numbers", "Por que estes números")), g(6),
					PlugInKit.say(t("Nobody's blood type is known. Augustine's and Mary's own parents aren't in the data, so UnBBayes used two parents of type A for each of them.", "Não se sabe o tipo sanguíneo de ninguém. Os pais de Augustine e de Mary não estão nos dados, então o UnBBayes usou pai e mãe do tipo A para cada um."), PlugInKit.TEXT), g(8), DesignKit.row(0, DesignKit.link(t("Use something else…", "Usar outra coisa…")), DesignKit.push()), g(20),
					CoreMockups.head(t("Depends on", "Depende de"), t("Edit in Model", "Editar no Modelo")), g(4), through("Augustine", "A  " + DesignKit.percent(.75)), through("Mary", "A  " + DesignKit.percent(.75)));
		} else if (mode == 1) {
			right = CoreMockups.inspector(GW + " ", DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), g(8), PlugInKit.change(new Object[] { "A", .609375, .375 }, new Object[] { "B", 0d, 0d }, new Object[] { "AB", 0d, 0d }, new Object[] { "O", .390625, .625 }), g(8), DesignKit.caption(t("│ before any evidence", "│ antes das evidências")), g(8),
					PlugInKit.say(t("The observation raised <b>O</b> from 39.1% to 62.5%. A mother of type O always passes on an O gene.", "A observação aumentou <b>O</b> de 39,1% para 62,5%. Uma mãe do tipo O sempre passa um gene O."), PlugInKit.TEXT), g(22),
					DesignKit.strong(t("Mary is O", "Mary é O")), g(6), PlugInKit.say(t("You observed it here. Your data still say it is unknown.", "Você observou aqui. Nos seus dados continua desconhecido."), PlugInKit.TEXT), g(8), DesignKit.row(0, DesignKit.button(t("Write it in the data", "Gravar nos dados")), DesignKit.push()));
		} else {
			right = CoreMockups.inspector("Mary ", DesignKit.strong(t("What do you know about it?", "O que você sabe sobre ele?")), g(6), CoreMockups.radio(t("Nothing yet", "Nada ainda"), true), CoreMockups.radio(t("It is ", "É ") + "A", false), CoreMockups.radio(t("It is ", "É ") + "B", false), CoreMockups.radio(t("It is ", "É ") + "AB", false), CoreMockups.radio(t("It is ", "É ") + "O", false), CoreMockups.radio(t("Uncertain evidence…", "Evidência incerta…"), false), g(14),
					DesignKit.note(t("<b>“B” wasn't added.</b> Mary's parents aren't in the data, so UnBBayes used two parents of type A. A child of theirs can't be B.", "<b>“B” não foi adicionado.</b> Os pais de Mary não estão nos dados, então o UnBBayes usou pai e mãe do tipo A. Um filho deles não pode ser B."), 178, true), g(12), DesignKit.strong(t("To allow it", "Para permitir")), g(6),
					PlugInKit.say(t("Say how common each blood type is among people whose parents you don't know.", "Diga a frequência de cada tipo sanguíneo entre pessoas cujos pais você não conhece."), PlugInKit.TEXT), g(10), DesignKit.row(0, DesignKit.button(t("Say how common each type is…", "Dizer a frequência de cada tipo…")), DesignKit.push()));
			centre = CoreStatesMockups.banner(t("In this model, Mary's BloodType can't be B. It wasn't added.", "Neste modelo, o BloodType de Mary não pode ser B. Não foi adicionado."), net, DesignKit.text("×", Font.PLAIN, 18f, DesignKit.p.mutedText()));
		}
		return PlugInKit.app(true, FILE, PlugInKit.document(bar(2, false, DesignKit.button(t("Clear evidence", "Limpar evidências"))), CoreMockups.top(DesignKit.all(s)), centre, right),
				o ? t("Mary's BloodType observed as O", "BloodType de Mary observado como O") : mode == 2 ? t("Not added: Mary's BloodType = B", "Não adicionado: BloodType de Mary = B") : t("4 nodes, built from the rows George Washington's BloodType depends on", "4 nós, montados com as linhas de que o BloodType de George Washington depende"), "100%");
	}

	static JComponent xx() {
		String[] st = { "A", "AB", "B", "O" };
		PlugInKit.Graph net = new PlugInKit.Graph(List.of(new PlugInKit.Node("m", "baraja · " + UP, CH, .5, .24).rows(of(st, 0, 0, 1, 0)).seen(2), new PlugInKit.Node("s", "bacteria cabeluda · " + UP, CH, .25, .68).rows(of(st, 0, 0, 0, 1)).seen(3), new PlugInKit.Node("x", "XX · " + UP, CH, .76, .68).rows(of(st, .1, .1, .7, .1)).sel()),
				List.of(new PlugInKit.Arc("m", "s", PlugInKit.Look.PLAIN, t("the MOTHER", "a MOTHER"), false), new PlugInKit.Arc("m", "x", PlugInKit.Look.PLAIN, t("the MOTHER", "a MOTHER"), true)));
		net.cardW = 210;
		JComponent side = CoreMockups.top(DesignKit.column(DesignKit.row(0, DesignKit.section(t("Evidence", "Evidências")), DesignKit.push(), DesignKit.caption("2")), g(4), DesignKit.caption(t("From the database", "Do banco de dados")), g(4), known("baraja", "B"), known("bacteria cabeluda", "O"), g(18), DesignKit.section(t("Asked", "Perguntado")), g(6), DesignKit.item(0, DesignKit.glyph(CH), "XX", "B  " + DesignKit.percent(.7), true)));
		JComponent right = CoreMockups.inspector("XX ", DesignKit.strong(t("What the evidence changed", "O que as evidências mudaram")), g(8), PlugInKit.change(new Object[] { "A", .22, .1 }, new Object[] { "AB", .22, .1 }, new Object[] { "B", .22, .7 }, new Object[] { "O", .34, .1 }), g(8), DesignKit.caption(t("│ before any evidence", "│ antes das evidências")), g(8),
				PlugInKit.say(t("The database raised <b>B</b> from 22.0% to 70.0%, because XX's mother is <b>B</b>.", "O banco de dados aumentou <b>B</b> de 22,0% para 70,0%, porque a mãe de XX é <b>B</b>."), PlugInKit.TEXT), g(10),
				PlugInKit.quiet(t("Knowing that bacteria cabeluda is O changes nothing. It could only tell us about the mother, whose type is known.", "Saber que bacteria cabeluda é O não muda nada. Só diria algo sobre a mãe, e o tipo dela já é conhecido."), PlugInKit.TEXT), g(22),
				CoreMockups.head(t("Depends on", "Depende de"), t("Edit in Model", "Editar no Modelo")), g(4), through("baraja", "B"));
		return PlugInKit.app(true, DB, PlugInKit.document(bar(2, true, DesignKit.button(t("Clear evidence", "Limpar evidências"))), side, net, right), t("3 nodes, built from the rows XX's BLOODTYPE depends on", "3 nós, montados com as linhas de que o BLOODTYPE de XX depende"), "100%");
	}
}
