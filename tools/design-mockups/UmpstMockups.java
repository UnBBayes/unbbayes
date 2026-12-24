import java.awt.*;
import java.util.*;
import java.util.List;

import javax.swing.*;

/**
 * Pictures of the UMP-ST polish (#2213). Never shipped.
 *
 * <p>The goals and hypotheses are those of the plug-in's example procurement.ump, with the spelling corrected. The
 * entities, relationships, rules and groups are those of its other example, RelatedToPreviousParticipants.ump. Where each
 * relationship ends up in the MEBN model follows FirstCriterionOfSelection: one group means a resident node there, and more
 * than one leaves it open. The suggestion for an open one, the group whose rule has it as its effect, is new.</p>
 */
public final class UmpstMockups {
	static final DesignKit.Kind EN = DesignKit.Kind.ENTITY, RE = DesignKit.Kind.RESIDENT, CO = DesignKit.Kind.CONTEXT, VA = DesignKit.Kind.VARIABLE, IN = DesignKit.Kind.INPUT, MF = DesignKit.Kind.MFRAG;
	static final String A = "procurement.ump", B = "RelatedToPreviousParticipants.ump";

	static String t(String en, String pt) {
		return DesignKit.t(en, pt);
	}

	static JComponent g(int h) {
		return DesignKit.gap(h);
	}

	public static void main(String[] a) throws Exception {
		PlugInKit.run(a, s -> {
			s.put("01-start", UmpstMockups::start);
			s.put("02-goals", UmpstMockups::goals);
			s.put("03-hypothesis", UmpstMockups::hypothesis);
			s.put("04-entities", UmpstMockups::entities);
			s.put("05-rule", () -> rule(false));
			s.put("06-condition", () -> rule(true));
			s.put("07-groups", UmpstMockups::groups);
			s.put("08-model", UmpstMockups::model);
			s.put("09-goals-pt", UmpstMockups::goals);
		});
	}

	// ---- the frame of every view ----

	static JComponent bar(int on, boolean ready) {
		JButton make = DesignKit.primary(t("Create the MEBN model…", "Criar o modelo MEBN…"));
		make.setEnabled(ready);
		return DesignKit.row(8, DesignKit.segments(on, t("Goals", "Objetivos"), t("Entities", "Entidades"), t("Rules", "Regras"), t("Groups", "Grupos")), DesignKit.push(), DesignKit.fixed(DesignKit.search(t("Search the project", "Buscar no projeto")), 280), make);
	}

	static JComponent view(int on, boolean ready, String file, JComponent centre, JComponent right, String status) {
		return PlugInKit.app(on > 0 || right != null, file, PlugInKit.document(bar(on, ready), null, DesignKit.pad(centre, 18, 24, 18, 24), right), status, null);
	}

	/** The centre: a title, what this view is for, its tools and its content. */
	static JComponent centre(String title, String line, JComponent tools, JComponent c) {
		JPanel x = DesignKit.filled(new BorderLayout(0, 14), DesignKit.p.canvas());
		x.add(DesignKit.column(DesignKit.text(title, Font.BOLD, DesignKit.TITLE, DesignKit.p.text()), g(4), DesignKit.text(line, Font.PLAIN, DesignKit.BODY, DesignKit.p.mutedText()), g(12), tools), BorderLayout.NORTH);
		JPanel n = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		n.add(c, BorderLayout.NORTH);
		x.add(n);
		return x;
	}

	static JComponent bare(int indent, String s, boolean bold) {
		return DesignKit.pad(DesignKit.text(s, bold ? Font.BOLD : Font.PLAIN, DesignKit.BODY, DesignKit.p.text()), 0, indent, 0, 0);
	}

	static JComponent muted(String s) {
		return DesignKit.text(s, Font.PLAIN, 12.5f, DesignKit.p.mutedText());
	}

	static JComponent area(String s, int lines) {
		JTextArea x = new JTextArea(s, lines, 10);
		x.setLineWrap(true);
		x.setWrapStyleWord(true);
		x.setBackground(UIManager.getColor("TextField.background"));
		x.setFont(DesignKit.font(Font.PLAIN, DesignKit.BODY));
		x.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(DesignKit.p.arc()), BorderFactory.createEmptyBorder(6, 8, 6, 8)));
		int h = lines * x.getFontMetrics(x.getFont()).getHeight() + 14;
		x.setPreferredSize(new Dimension(100, h));
		x.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
		x.setAlignmentX(0);
		return x;
	}

	static JComponent label(String s) {
		return DesignKit.row(0, DesignKit.caption(s), DesignKit.push());
	}

	// ---- start ----

	static JComponent start() {
		String[][] steps = { { t("Goals", "Objetivos"), t("The questions the model must help answer, and the hypotheses that settle them.", "As perguntas que o modelo deve ajudar a responder, e as hipóteses que as decidem.") },
				{ t("Entities", "Entidades"), t("The things the model talks about, their attributes, and how they relate.", "As coisas de que o modelo fala, seus atributos e como se relacionam.") },
				{ t("Rules", "Regras"), t("What makes something more or less likely, in plain sentences.", "O que torna algo mais ou menos provável, em frases simples.") },
				{ t("Groups", "Grupos"), t("Which rules and relationships belong together. Each group becomes a part of the MEBN model.", "Quais regras e relações andam juntas. Cada grupo vira uma parte do modelo MEBN.") } };
		List<JComponent> c = new ArrayList<>();
		for (int i = 0; i < steps.length; i++) {
			c.add(DesignKit.row(12, DesignKit.chip(String.valueOf(i + 1)), DesignKit.fixed(DesignKit.strong(steps[i][0]), 80), DesignKit.body(steps[i][1]), DesignKit.push()));
			c.add(g(i < 3 ? 12 : 0));
		}
		JTextField first = DesignKit.field("", t("For example: Identify whether a procurement should be audited", "Por exemplo: Identificar se uma licitação deve ser auditada"));
		JComponent box = MebnLearningMockups.card(DesignKit.section(t("What must the model help you decide?", "O que o modelo deve ajudar você a decidir?")), g(6),
				DesignKit.row(0, DesignKit.body(t("Write one question or goal. You can change it later.", "Escreva uma pergunta ou um objetivo. Você pode mudar depois.")), DesignKit.push()), g(10), first, g(12), DesignKit.row(8, DesignKit.primary(t("Add the goal", "Adicionar o objetivo")), DesignKit.push()));
		JComponent how = MebnLearningMockups.card(DesignKit.section(t("The four parts of a project", "As quatro partes de um projeto")), g(14), DesignKit.all(c), g(14), DesignKit.row(0, DesignKit.caption(t("You can go back and forth between them at any time.", "Você pode ir e voltar entre elas quando quiser.")), DesignKit.push()));
		JComponent ex = MebnLearningMockups.card(DesignKit.section(t("Or look at an example first", "Ou veja um exemplo antes")), g(12),
				DesignKit.row(12, DesignKit.fixed(DesignKit.strong(A), 260), muted(t("2 goals, 6 hypotheses", "2 objetivos, 6 hipóteses")), DesignKit.push(), DesignKit.link(t("Open", "Abrir"))), g(10),
				DesignKit.row(12, DesignKit.fixed(DesignKit.strong(B), 260), muted(t("3 entities, 7 relationships, 2 rules, 4 groups ", "3 entidades, 7 relações, 2 regras, 4 grupos ")), DesignKit.push(), DesignKit.link(t("Open", "Abrir"))));
		JComponent all = centre(t("Write down what your model is for", "Escreva para que serve o seu modelo"), t("UMP-ST is the step before a MEBN model: plain sentences first, nodes and probabilities later.", "O UMP-ST é o passo antes de um modelo MEBN: primeiro frases simples, depois nós e probabilidades."), g(0), DesignKit.column(DesignKit.wide(box), g(16), DesignKit.wide(how), g(16), DesignKit.wide(ex)));
		return view(0, false, t("New project", "Projeto novo"), DesignKit.pad(all, 0, 130, 0, 130), null, t("Nothing written yet.", "Nada escrito ainda."));
	}

	// ---- goals ----

	static String goal(int i) {
		return i == 0 ? t("Identify whether a given procurement should be inspected or audited", "Identificar se uma licitação deve ser inspecionada ou auditada")
				: t("Identify whether the committee of a given procurement should be changed", "Identificar se a comissão de uma licitação deve ser trocada");
	}

	static String[] hypotheses() {
		return new String[] { t("Is there any relation between the committee and the enterprises that participated?", "Há alguma relação entre a comissão e as empresas que participaram?"), t("Is the person responsible for the winner enterprise a front?", "A pessoa responsável pela empresa vencedora é laranja?"),
				t("Was that person responsible for an enterprise that has been suspended?", "Essa pessoa foi responsável por uma empresa que foi suspensa?"), t("Was competition compromised?", "A concorrência foi comprometida?"),
				t("Is there any member of the committee who doesn't have a clean history?", "Há algum membro da comissão sem ficha limpa?"), t("Is any member related to enterprises of previous procurements?", "Algum membro tem relação com empresas de licitações anteriores?") };
	}

	static String date(int d) {
		return d == 0 ? t("Nov 23, 2013", "23/11/2013") : t("Dec 2, 2013", "02/12/2013");
	}

	static JComponent goalTable(int sel) {
		String[] h = hypotheses();
		int[] when = { 0, 1, 1, 1, 1, 1 };
		Object[][] r = new Object[8][];
		int k = 0;
		for (int i = 0; i < 2; i++) {
			r[k++] = new Object[] { tree(true, goal(i)), muted(t("Goal", "Objetivo")), muted(date(i)) };
			for (int j = i == 0 ? 0 : 4; j < (i == 0 ? 4 : 6); j++) {
				r[k++] = new Object[] { bare(34, h[j], false), muted(t("Hypothesis", "Hipótese")), muted(date(when[j])) };
			}
		}
		return MebnLearningMockups.table(new int[] { 660, 110 }, 40, sel, new String[] { t("Goals and their hypotheses", "Objetivos e suas hipóteses"), t("Kind", "Tipo"), t("Changed", "Alterado") }, r);
	}

	static JComponent tree(boolean open, String s) {
		JLabel l = DesignKit.strong(s);
		l.setIcon(DesignKit.chevron());
		l.setIconTextGap(8);
		return l;
	}

	static JComponent goalTools() {
		return DesignKit.row(8, DesignKit.button(t("Add goal", "Adicionar objetivo")), DesignKit.button(t("Add sub-goal", "Adicionar subobjetivo")), DesignKit.button(t("Add hypothesis", "Adicionar hipótese")), DesignKit.button(t("Delete", "Excluir")), DesignKit.push());
	}

	static JComponent goals() {
		JComponent c = centre(t("Goals", "Objetivos"), t("The questions the model must help answer. A hypothesis is a statement that helps to settle a goal.", "As perguntas que o modelo deve ajudar a responder. Uma hipótese é uma afirmação que ajuda a decidir um objetivo."), goalTools(), goalTable(0));
		JComponent right = CoreMockups.inspector(EN, t("Goal 1", "Objetivo 1"), label(t("Description", "Descrição")), g(3), area(goal(0), 3), g(14), label(t("Comments", "Comentários")), g(3), area(t("Evidence suggests further analysis is needed.", "As evidências sugerem que é preciso analisar mais."), 3), g(20),
				CoreMockups.head(t("Hypotheses", "Hipóteses") + "   4", t("Add", "Adicionar")), g(4), PlugInKit.quiet(t("Already in this project? <b>Add</b> can also reuse one you wrote for another goal.", "Já está no projeto? <b>Adicionar</b> também pode reusar uma que você escreveu para outro objetivo."), PlugInKit.TEXT), g(18),
				CoreMockups.head(t("Sub-goals", "Subobjetivos") + "   0", t("Add", "Adicionar")), g(18), CoreMockups.head(t("Used by", "Usado por"), null), g(4), PlugInKit.quiet(t("No entity or group points to this goal yet.", "Nenhuma entidade ou grupo aponta para este objetivo ainda."), PlugInKit.TEXT), g(18), DesignKit.row(0, DesignKit.link(t("Author and date", "Autor e data")), DesignKit.push()));
		return view(0, false, A, c, right, t("2 goals, 6 hypotheses. Saved.", "2 objetivos, 6 hipóteses. Salvo."));
	}

	static JComponent hypothesis() {
		String[] h = hypotheses();
		JComponent c = centre(t("Goals", "Objetivos"), t("The questions the model must help answer. A hypothesis is a statement that helps to settle a goal.", "As perguntas que o modelo deve ajudar a responder. Uma hipótese é uma afirmação que ajuda a decidir um objetivo."), goalTools(), DesignKit.column(goalTable(4), g(16),
				DesignKit.note(t("<b>Next: entities.</b> None of the 6 hypotheses names an entity yet. Pick the things they talk about, such as a procurement, an enterprise or a person.", "<b>Depois: entidades.</b> Nenhuma das 6 hipóteses cita uma entidade ainda. Escolha as coisas de que elas falam, como uma licitação, uma empresa ou uma pessoa."), 640, false)));
		JComponent right = CoreMockups.inspector(EN, t("Hypothesis 4", "Hipótese 4"), label(t("Description", "Descrição")), g(3), area(h[3], 2), g(14), label(t("Comments", "Comentários")), g(3), area("", 3), g(20), CoreMockups.head(t("Helps to settle", "Ajuda a decidir"), t("Change", "Mudar")), g(6), PlugInKit.say(goal(0), PlugInKit.TEXT), g(18),
				CoreMockups.head(t("Sub-hypotheses", "Sub-hipóteses") + "   0", t("Add", "Adicionar")), g(18), CoreMockups.head(t("Used by", "Usado por"), null), g(4), PlugInKit.quiet(t("Nothing yet. A hypothesis that nothing uses won't be in the model.", "Nada ainda. Uma hipótese que ninguém usa não estará no modelo."), PlugInKit.TEXT), g(8),
				DesignKit.row(0, DesignKit.button(t("Add an entity it needs…", "Adicionar uma entidade…")), DesignKit.push()), g(18), DesignKit.row(0, DesignKit.link(t("Author and date", "Autor e data")), DesignKit.push()));
		return view(0, false, A, c, right, t("2 goals, 6 hypotheses. Saved.", "2 objetivos, 6 hipóteses. Salvo."));
	}

	// ---- entities ----

	/** Name, arguments, groups that have it, rules that use it. */
	static final String[][] REL = { { "livesAtSameAddress", "Person, Person", "PersonalInfo", "1" }, { "isRelated", "Person, Person", "PersonalInfo, RelatedToPreviousParticipants", "1, 2" }, { "isMemberOfCommittee", "Person, Procurement", "ProcurementInfo, RelatedToPreviousParticipants", "2" },
			{ "isProcurementFinished", "Procurement", "ProcurementInfo, RelatedToPreviousParticipants", "2" }, { "isParticipantIn", "Enterprise, Procurement", "ProcurementInfo, RelatedToPreviousParticipants", "2" }, { "isResponsibleFor", "Person, Enterprise", "EnterpriseInfo, RelatedToPreviousParticipants", "2" },
			{ "wasRelatedToPreviousParticipants", "Person", "RelatedToPreviousParticipants", "2" } };

	static JComponent icon(DesignKit.Kind k, String s, boolean bold) {
		JLabel l = DesignKit.text(s, bold ? Font.BOLD : Font.PLAIN, DesignKit.BODY, DesignKit.p.text());
		l.setIcon(DesignKit.glyph(k));
		l.setIconTextGap(8);
		return l;
	}

	static JComponent entities() {
		String[][] e = { { "Person", "5", "4", "1, 2" }, { "Enterprise", "2", "3", "2" }, { "Procurement", "3", "2", "2" } };
		Object[][] er = new Object[3][], rr = new Object[REL.length][];
		for (int i = 0; i < 3; i++) {
			er[i] = new Object[] { icon(EN, e[i][0], true), muted("0"), e[i][1], e[i][2], e[i][3] };
		}
		for (int i = 0; i < REL.length; i++) {
			rr[i] = new Object[] { icon(RE, REL[i][0], true), REL[i][1], t(REL[i][3].length() > 1 ? "Rules " : "Rule ", REL[i][3].length() > 1 ? "Regras " : "Regra ") + REL[i][3] };
		}
		JComponent c = centre(t("Entities and relationships", "Entidades e relações"), t("The things the model talks about, and what can be true of them.", "As coisas de que o modelo fala, e o que pode ser verdade sobre elas."), DesignKit.row(8, DesignKit.button(t("Add entity", "Adicionar entidade")), DesignKit.button(t("Add attribute", "Adicionar atributo")), DesignKit.button(t("Add relationship", "Adicionar relação")), DesignKit.button(t("Delete", "Excluir")), DesignKit.push()),
				DesignKit.column(MebnLearningMockups.table(new int[] { 330, 130, 130, 130 }, 38, 1, new String[] { t("Entity", "Entidade"), t("Attributes", "Atributos"), t("Relationships", "Relações"), t("Groups", "Grupos"), t("Rules", "Regras") }, er), g(18),
						MebnLearningMockups.table(new int[] { 330, 260 }, 36, -1, new String[] { t("Relationship", "Relação"), t("Between", "Entre"), t("Used in", "Usada em") }, rr)));
		JComponent right = CoreMockups.inspector(EN, "Enterprise", label(t("Name", "Nome")), g(3), DesignKit.field("Enterprise", ""), g(14), label(t("Comments", "Comentários")), g(3), area("", 2), g(18),
				CoreMockups.head(t("Attributes", "Atributos") + "   0", t("Add", "Adicionar")), g(18), CoreMockups.head(t("Relationships", "Relações") + "   2", t("Add", "Adicionar")), g(6), DesignKit.item(0, DesignKit.glyph(RE), "isParticipantIn", null, false), DesignKit.item(0, DesignKit.glyph(RE), "isResponsibleFor", null, false), g(16),
				CoreMockups.head(t("Comes from", "Vem de"), t("Link a goal…", "Ligar a um objetivo…")), g(4), PlugInKit.quiet(t("No goal or hypothesis asks for this entity. This project has none.", "Nenhum objetivo ou hipótese pede esta entidade. Este projeto não tem nenhum."), PlugInKit.TEXT), g(16),
				CoreMockups.head(t("Used in", "Usada em"), null), g(6), DesignKit.item(0, null, t("Rule 2", "Regra 2"), null, false), DesignKit.item(0, DesignKit.glyph(MF), "ProcurementInfo", null, false), DesignKit.item(0, DesignKit.glyph(MF), "EnterpriseInfo", null, false), DesignKit.item(0, DesignKit.glyph(MF), "RelatedToPreviousParticipants", null, false));
		return view(1, true, B, c, right, t("3 entities, 7 relationships. Saved.", "3 entidades, 7 relações. Salvo."));
	}

	// ---- rules ----

	static JComponent term(DesignKit.Kind k, String name, String args) {
		JLabel l = DesignKit.text(name + "(" + args + ")", Font.PLAIN, DesignKit.BODY, DesignKit.p.text());
		l.setIcon(DesignKit.glyph(k));
		l.setIconTextGap(8);
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), DesignKit.outline(), 8);
		x.setLayout(new BorderLayout(12, 0));
		x.add(l);
		x.add(DesignKit.text("×", Font.PLAIN, 15f, DesignKit.p.mutedText()), BorderLayout.EAST);
		DesignKit.pad(x, 6, 10, 6, 10);
		return DesignKit.row(0, x, DesignKit.push());
	}

	static JComponent part(String title, String line, String add, JComponent... c) {
		List<JComponent> x = new ArrayList<>(List.of(DesignKit.row(10, DesignKit.section(title), DesignKit.caption(line), DesignKit.push(), DesignKit.link(add)), g(8)));
		for (int i = 0; i < c.length; i++) {
			x.add(c[i]);
			x.add(g(i < c.length - 1 ? 6 : 0));
		}
		JPanel k = MebnLearningMockups.card(x.toArray(new JComponent[0]));
		return DesignKit.wide(DesignKit.pad(k, 10, 14, 11, 14));
	}

	static JComponent variable(String n, String e) {
		return DesignKit.chip(n + ": " + e);
	}

	static JComponent rule(boolean adding) {
		String r2 = t("If a member of the committee doesn't have a clean history, or was related to previous participants, then the procurement has a suspicious committee.", "Se um membro da comissão não tem ficha limpa, ou teve relação com participantes anteriores, então a licitação tem uma comissão suspeita.");
		JComponent who = part(t("For every", "Para cada"), t("the variables of the rule", "as variáveis da regra"), t("Add variable", "Adicionar variável"), DesignKit.row(6, variable("person", "Person"), variable("member", "Person"), variable("previousProcurement", "Procurement"), variable("enterprise", "Enterprise"), DesignKit.push()));
		List<JComponent> cond = new ArrayList<>(List.of(term(CO, "isMemberOfCommittee", "member, previousProcurement"), term(CO, "isProcurementFinished", "previousProcurement"), term(CO, "isParticipantIn", "enterprise, previousProcurement")));
		if (adding) {
			cond.add(builder());
		} else {
			cond.add(term(CO, "isResponsibleFor", "person, enterprise"));
		}
		JComponent when = part(t("When all of these are true", "Quando tudo isto é verdade"), t("the necessary conditions", "as condições necessárias"), t("Add condition", "Adicionar condição"), cond.toArray(new JComponent[0]));
		JComponent cause = part(t("This", "Isto"), t("the cause", "a causa"), t("Add cause", "Adicionar causa"), term(IN, "isRelated", "member, person"));
		JComponent effect = part(t("Changes how likely this is", "Muda a chance disto"), t("the effect", "o efeito"), t("Add effect", "Adicionar efeito"), term(RE, "wasRelatedToPreviousParticipants", "member"));
		JComponent text = MebnLearningMockups.card(DesignKit.row(8, DesignKit.section(t("In your words", "Nas suas palavras")), DesignKit.push(), DesignKit.fixed(DesignKit.combo(t("Uncertain (probabilities)", "Incerta (probabilidades)"), t("Always true (deterministic)", "Sempre verdadeira (determinística)")), 230)), g(8), DesignKit.wrapped(r2, 470, DesignKit.BODY, DesignKit.p.text()));
		DesignKit.pad((JPanel) text, 10, 14, 11, 14);
		JComponent two = DesignKit.column(cause, g(8), effect);
		JPanel c = DesignKit.filled(new BorderLayout(0, 12), DesignKit.p.canvas());
		c.add(DesignKit.row(8, DesignKit.text(t("Rule 2", "Regra 2"), Font.BOLD, DesignKit.TITLE, DesignKit.p.text()), DesignKit.push()), BorderLayout.NORTH);
		JPanel n = DesignKit.filled(new BorderLayout(), DesignKit.p.canvas());
		n.add(DesignKit.column(DesignKit.wide(text), g(8), who, g(8), when, g(8), DesignKit.wide(two)), BorderLayout.NORTH);
		c.add(n);
		JComponent list = CoreMockups.top(DesignKit.column(DesignKit.row(0, DesignKit.section(t("Rules", "Regras")), DesignKit.push(), DesignKit.link(t("Add", "Adicionar"))), g(10),
				ruleItem(t("Rule 1", "Regra 1"), t("If two different people live at the same address, they are related.", "Se duas pessoas diferentes moram no mesmo endereço, elas têm relação."), false), g(6), ruleItem(t("Rule 2", "Regra 2"), r2, true)));
		JComponent right = CoreMockups.inspector(EN, t("What you can use", "O que você pode usar"), PlugInKit.quiet(t("Drag one into the rule, or click it.", "Arraste para a regra, ou clique."), PlugInKit.TEXT), g(10), DesignKit.search(t("Filter relationships", "Filtrar relações")), g(10), DesignKit.all(rels()), g(16), CoreMockups.head(t("Entities", "Entidades"), t("Add", "Adicionar")), g(6),
				DesignKit.item(0, DesignKit.glyph(EN), "Person", null, false), DesignKit.item(0, DesignKit.glyph(EN), "Enterprise", null, false), DesignKit.item(0, DesignKit.glyph(EN), "Procurement", null, false), g(16), CoreMockups.head(t("Belongs to", "Pertence a"), t("Change", "Mudar")), g(6), DesignKit.item(0, DesignKit.glyph(MF), "RelatedToPreviousParticipants", null, false));
		return PlugInKit.app(true, B, PlugInKit.document(bar(2, true), list, DesignKit.pad(c, 10, 18, 8, 18), right), adding ? t("Choose a relationship for the new condition.", "Escolha uma relação para a condição nova.") : t("2 rules. Saved.", "2 regras. Salvo."), null);
	}

	static List<JComponent> rels() {
		List<JComponent> x = new ArrayList<>();
		for (String[] r : REL) {
			x.add(DesignKit.item(0, DesignKit.glyph(RE), r[0], null, false));
		}
		return x;
	}

	static JComponent ruleItem(String name, String text, boolean on) {
		JPanel x = new DesignKit.Rounded(on ? DesignKit.p.selectionFill() : null, null, 8);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.column(DesignKit.strong(name), g(3), DesignKit.wrapped(text, 155, 12f, DesignKit.p.mutedText())));
		return DesignKit.wide(DesignKit.pad(x, 8, 10, 8, 10));
	}

	/** A condition being written: today a dialog with a formula tree and three more lists. */
	static JComponent builder() {
		JComponent words = DesignKit.row(6, DesignKit.fixed(DesignKit.combo(t("It is true that", "É verdade que")), 150), DesignKit.fixed(DesignKit.combo("isResponsibleFor"), 190), DesignKit.body("("), DesignKit.fixed(DesignKit.combo("person"), 120), DesignKit.body(","), DesignKit.fixed(DesignKit.combo("enterprise"), 130), DesignKit.body(")"), DesignKit.push());
		JPanel x = new DesignKit.Rounded(DesignKit.p.selectionFill(), DesignKit.p.accent(), 8);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.column(words, g(10), label(t("Only variables of the right kind are offered: Person, then Enterprise.", "Só aparecem variáveis do tipo certo: Person, depois Enterprise.")), g(10),
				DesignKit.row(8, DesignKit.link(t("and…", "e…")), DesignKit.link(t("or…", "ou…")), DesignKit.link(t("for all…", "para todo…")), DesignKit.link(t("there is…", "existe…")), DesignKit.link(t("Write it as a formula", "Escrever como fórmula")), DesignKit.push(), DesignKit.button(t("Cancel", "Cancelar")), DesignKit.primary(t("Add condition", "Adicionar condição")))));
		return DesignKit.wide(DesignKit.pad(x, 12, 12, 12, 12));
	}

	// ---- groups ----

	static final String[][] GROUPS = { { "PersonalInfo", "Person", "1", "livesAtSameAddress", "isRelated" }, { "ProcurementInfo", "Person, Enterprise, Procurement", "", "isMemberOfCommittee", "isProcurementFinished", "isParticipantIn" }, { "EnterpriseInfo", "Person, Enterprise", "", "isResponsibleFor" },
			{ "RelatedToPreviousParticipants", "Person, Enterprise, Procurement", "2", "isRelated", "isMemberOfCommittee", "isProcurementFinished", "isParticipantIn", "isResponsibleFor", "wasRelatedToPreviousParticipants" } };

	static JComponent groupCard(String[] q, boolean on) {
		List<JComponent> c = new ArrayList<>(List.of(DesignKit.row(8, new JLabel(DesignKit.glyph(MF)), DesignKit.section(q[0]), DesignKit.push()), g(4), label(q[1] + (q[2].isEmpty() ? "" : "  ·  " + t("Rule ", "Regra ") + q[2])), g(8)));
		for (int i = 3; i < q.length; i++) {
			c.add(DesignKit.item(0, DesignKit.glyph(RE), q[i], null, false));
		}
		JPanel x = new DesignKit.Rounded(DesignKit.panel(), on ? DesignKit.p.accent() : DesignKit.outline(), 10);
		x.setLayout(new BorderLayout());
		x.add(DesignKit.all(c), BorderLayout.NORTH);
		return DesignKit.pad(x, 12, 14, 12, 14);
	}

	static JComponent groups() {
		JComponent c = centre(t("Groups", "Grupos"), t("What belongs together. Each group becomes one MFrag, a part of the MEBN model.", "O que anda junto. Cada grupo vira um MFrag, uma parte do modelo MEBN."), DesignKit.row(8, DesignKit.button(t("Add group", "Adicionar grupo")), DesignKit.button(t("Delete", "Excluir")), DesignKit.push()),
				MebnLearningMockups.grid(2, 14, groupCard(GROUPS[0], false), groupCard(GROUPS[1], false), groupCard(GROUPS[2], false), groupCard(GROUPS[3], true)));
		String[] q = GROUPS[3];
		List<JComponent> rel = new ArrayList<>();
		for (int i = 3; i < q.length; i++) {
			rel.add(DesignKit.item(0, DesignKit.glyph(RE), q[i], "×", false));
		}
		JComponent right = CoreMockups.inspector(MF, t("Group 4", "Grupo 4"), label(t("Name", "Nome")), g(3), DesignKit.field(q[0], ""), g(16), CoreMockups.head(t("Rules", "Regras") + "   1", t("Add", "Adicionar")), g(6), DesignKit.item(0, null, t("Rule 2", "Regra 2"), "×", false), g(14),
				CoreMockups.head(t("Relationships", "Relações") + "   6", t("Add", "Adicionar")), g(6), DesignKit.all(rel), g(14), CoreMockups.head(t("Entities", "Entidades") + "   3", t("Add", "Adicionar")), g(6), DesignKit.item(0, DesignKit.glyph(EN), "Person", "×", false), DesignKit.item(0, DesignKit.glyph(EN), "Enterprise", "×", false), DesignKit.item(0, DesignKit.glyph(EN), "Procurement", "×", false), g(14),
				CoreMockups.head(t("Goals and hypotheses", "Objetivos e hipóteses") + "   0", t("Add", "Adicionar")));
		return view(3, true, B, c, right, t("4 groups. Saved.", "4 grupos. Salvo."));
	}

	// ---- the model ----

	static JComponent warn(String s) {
		JLabel l = DesignKit.body(s);
		l.setIcon(MebnLearningMockups.warnIcon());
		l.setIconTextGap(6);
		return l;
	}

	static JComponent model() {
		Object[][] r = new Object[REL.length][];
		String[] home = { "PersonalInfo", "PersonalInfo", "ProcurementInfo", "ProcurementInfo", "ProcurementInfo", "EnterpriseInfo", "RelatedToPreviousParticipants" };
		String[] why = { t("It is in this group only", "Só está neste grupo"), t("Suggested: rule 1 there says what makes it likely", "Sugestão: a regra 1 de lá diz o que a torna provável"), t("Choose: no rule has it as an effect", "Escolha: nenhuma regra a tem como efeito"), t("Choose: no rule has it as an effect", "Escolha: nenhuma regra a tem como efeito"), t("Choose: no rule has it as an effect", "Escolha: nenhuma regra a tem como efeito"),
				t("Choose: no rule has it as an effect", "Escolha: nenhuma regra a tem como efeito"), t("It is in this group only", "Só está neste grupo") };
		for (int i = 0; i < r.length; i++) {
			boolean sure = i == 0 || i == 6;
			JComponent place = sure ? DesignKit.body(home[i]) : new JPanel(new GridBagLayout());
			if (!sure) {
				place.setOpaque(false);
				GridBagConstraints k = new GridBagConstraints();
				k.weightx = 1;
				k.fill = GridBagConstraints.HORIZONTAL;
				place.add(DesignKit.combo(i == 1 ? home[i] : t("Choose a group", "Escolha um grupo")), k);
			}
			r[i] = new Object[] { icon(RE, REL[i][0], true), place, sure ? muted("   " + why[i]) : i == 1 ? DesignKit.body("   " + why[i]) : warn(why[i]) };
		}
		JComponent c = centre(t("Create the MEBN model", "Criar o modelo MEBN"), t("Each group becomes an MFrag. Each relationship gets its probabilities in one of them, its home.", "Cada grupo vira um MFrag. Cada relação tem suas probabilidades em um deles, a sua casa."), g(0),
				DesignKit.column(MebnLearningMockups.table(new int[] { 300, 270 }, 42, -1, new String[] { t("Relationship", "Relação"), t("Its home", "Sua casa"), t("Why", "Por quê") }, r), g(16),
						DesignKit.note(t("<b>4 relationships need a home.</b> They are in two groups, and nothing in the project says which one defines them. In the other group, each becomes an input or a condition.", "<b>4 relações precisam de uma casa.</b> Elas estão em dois grupos, e nada no projeto diz qual deles as define. No outro grupo, cada uma vira uma entrada ou uma condição."), 640, true)));
		JButton open = DesignKit.primary(t("Open in the MEBN editor", "Abrir no editor MEBN"));
		open.setEnabled(false);
		List<JComponent> parts = new ArrayList<>();
		for (String[] q : GROUPS) {
			parts.add(DesignKit.item(0, DesignKit.glyph(MF), q[0], null, false));
		}
		JComponent right = CoreMockups.inspector(MF, t("The new model", "O modelo novo"), DesignKit.strong("4 MFrags"), g(6), DesignKit.all(parts), g(16), DesignKit.strong(t("3 entity types", "3 tipos de entidade")), g(6), DesignKit.item(0, DesignKit.glyph(EN), "Person", null, false), DesignKit.item(0, DesignKit.glyph(EN), "Enterprise", null, false), DesignKit.item(0, DesignKit.glyph(EN), "Procurement", null, false), g(16),
				PlugInKit.quiet(t("You write the probabilities in the MEBN editor. Each node keeps a link to the rule it came from.", "Você escreve as probabilidades no editor MEBN. Cada nó guarda um link para a regra de onde veio."), PlugInKit.TEXT), g(18), DesignKit.row(0, open, DesignKit.push()), g(6), PlugInKit.quiet(t("Ready when each relationship has a home.", "Pronto quando cada relação tiver uma casa."), PlugInKit.TEXT), g(12), DesignKit.row(0, DesignKit.button(t("Back to the project", "Voltar ao projeto")), DesignKit.push()));
		return view(3, false, B, c, right, t("3 of 7 relationships have a home.", "3 de 7 relações têm uma casa."));
	}
}
