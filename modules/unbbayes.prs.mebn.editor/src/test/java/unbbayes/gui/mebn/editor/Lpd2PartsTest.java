package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.Test;

import unbbayes.gui.mebn.editor.ScriptParts.Insertion;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Checker;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;

/** Everything that <i>Insert</i> offers passes <i>Check</i> at a place where it fits, in both languages (#3805). It needs no display. */
public class Lpd2PartsTest {

	private static final String STAR_TREK = "examples/mebn/StarTrek/StarTrek.ubf";
	private static final String SERVER_ROOM = "examples/mebn/ServerRoom/ServerRoom.ubf";
	private static final String MSO = "../../examples/mebn/MSO/MSO.ubf";
	private static final String NO_ARGUMENTS = "src/test/resources/noArgumentNode.ubf";

	private final Words words = new Words(Locale.ENGLISH);
	/** The labels that were tried, so that none is left out without a word. */
	private final Set<String> tried = new LinkedHashSet<>();

	private static List<ResidentNode> nodes(String file) throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(new File(file));
		List<ResidentNode> nodes = new ArrayList<>();
		for (MFrag mfrag : model.getDomainMFragList()) {
			nodes.addAll(mfrag.getResidentNodeList());
		}
		return nodes;
	}

	private static ResidentNode node(String file, String name) throws Exception {
		return nodes(file).stream().filter(node -> node.getName().equals(name)).findFirst().get();
	}

	private void passes(ResidentNode node, String script) {
		TableCheck check = TableCheck.of(node, script, words);
		String found = check.getFindings().isEmpty() ? "" : check.getFindings().get(0).message;
		assertFalse(node.getName() + ":\n" + script + "\n" + found, check.isRefused());
	}

	/** Puts it at the bar in a script, and what the user would type at the cursor. */
	private static String put(Lpd2Parts.Part part, String around, String typed) {
		int at = around.indexOf('|');
		String script = around.replace("|", "");
		Insertion made = part.maker.make(script, at, at);
		return script.substring(0, at) + made.text.substring(0, made.cursor) + typed + made.text.substring(made.cursor) + script.substring(at);
	}

	private void tryAll(ResidentNode node) {
		Lpd2Parts parts = new Lpd2Parts(node);
		assertFalse(node.getName(), parts.getDistributions().isEmpty());
		String row = put(parts.getDistributions().get(0), "|", "");
		String cases = "lpd2 case {\n  | -> " + row + ";\n  else -> " + row + "\n}", value = "lpd2 let n = |; " + row;
		for (Lpd2Parts.Part part : parts.getDistributions()) {
			assertFalse(part.label + " says what it does", words.get(part.hint).isEmpty());
			passes(node, put(part, "lpd2\n|", ""));
			passes(node, put(part, "lpd2|", ""));
			tried.add(part.label);
		}
		for (String state : parts.getStates()) {
			passes(node, "lpd2 " + state);
		}
		for (Lpd2Parts.Part part : parts.getConditions()) {
			tried.add(part.label);
			switch (part.label) {
			case "case":
				passes(node, put(part, "lpd2\n|", "true"));
				passes(node, put(part, cases.replace("| -> " + row, "true -> |"), "true"));
				break;
			case "\u2026 -> \u2026":
				passes(node, put(part, "lpd2 case {\n  |\n  else -> " + row + "\n}", "true"));
				passes(node, put(part, "lpd2 case {|\n  else -> " + row + "\n}", "true"));
				passes(node, put(part, "lpd2 case {\n  true -> " + row + ";|\n  else -> " + row + "\n}", "true"));
				passes(node, put(part, "lpd2 case {\n  true -> " + row + ";\n  |else -> " + row + "\n}", "true"));
				break;
			case "count":
				passes(node, put(part, cases.replace("|", "| >= 2"), "true"));
				passes(node, put(part, value, "true"));
				break;
			default:
				passes(node, put(part, cases, "true"));
			}
		}
		for (Lpd2Parts.Part part : parts.getFunctions()) {
			tried.add(part.label);
			if (part.label.equals("let")) {
				passes(node, put(part, "lpd2\n|\n" + row, "n"));
				passes(node, put(part, "lpd2|" + row, "n"));
				passes(node, put(part, "lpd2 let m = 1;|\n" + row, "n"));
			} else {
				passes(node, put(part, value, part.label.equals("parent_count") ? "" : "1").replace(", )", ", 2)"));
			}
		}
		for (String parent : parts.getParents()) {
			tryParent(node, parts, parent, cases);
		}
	}

	/** Alone if it is true or false, and compared with each state that is offered then. */
	private void tryParent(ResidentNode node, Lpd2Parts parts, String parent, String cases) {
		Lpd2Parts.Part any = parts.getConditions().stream().filter(part -> part.label.equals("any")).findFirst().orElse(null);
		String place = any == null ? cases : put(any, cases, "|");
		String name = parts.parentBefore(parent, parent.length());
		List<String> states = parts.statesOfParent(name);
		if (states.contains("true")) {
			passes(node, place.replace("|", parent));
		}
		for (String state : states) {
			passes(node, place.replace("|", parent + " = " + state));
		}
		if (states.isEmpty()) { // a number, or an entity
			boolean number = TableCheck.of(node, place.replace("|", parent + " = Nobody"), words).isRefused();
			passes(node, place.replace("|", parent + (number ? " > 1" : " = Nobody")));
		}
	}

	@Test
	public void everythingPassesInLpd2() throws Exception {
		int nodes = 0;
		for (String file : new String[] { STAR_TREK, SERVER_ROOM, NO_ARGUMENTS }) {
			for (ResidentNode node : nodes(file)) {
				tryAll(node);
				nodes++;
			}
		}
		for (String type : new String[] { "Real", "Real[-50..150]", "Real[0..inf]", "Real[-inf..0]", "Int", "Int[0..10]" }) {
			ResidentNode danger = node(STAR_TREK, "DangerToSelf");
			danger.removeAllPossibleValues(); // a number has no states
			danger.setNumber(new NodeNumber(NumericType.parse(type)));
			tryAll(danger);
		}
		assertTrue(nodes > 15);
		Set<String> all = new LinkedHashSet<>(Lpd2Checker.getFunctions());
		all.addAll(Arrays.asList("{ \u2026 }", "case", "\u2026 -> \u2026", "any", "all", "count", "let", "sum", "mean", "parent_count", "uniform", "normal",
				"truncate", "bins"));
		assertEquals("each was tried, and no other is offered", all, new LinkedHashSet<>(sorted(tried, all)));
	}

	/** The states are locations, and the file has none: they come with the evidence. */
	@Test
	public void aTypeWithoutEntitiesYetHasTheRest() throws Exception {
		ResidentNode departure = node(MSO, "DeparturePoint");
		assertEquals("lpd2 { rest }", put(new Lpd2Parts(departure).getDistributions().get(0), "lpd2 |", ""));
		tryAll(departure);
	}

	/** As after <i>New node</i>: there is no distribution to write yet, so nothing that needs one is offered. */
	@Test
	public void aNodeWithoutStatesHasNoRow() throws Exception {
		ResidentNode danger = node(STAR_TREK, "DangerToSelf");
		danger.removeAllPossibleValues();
		Lpd2Parts parts = new Lpd2Parts(danger);
		assertTrue(parts.getDistributions().isEmpty());
		assertEquals("[any, all, count]", parts.getConditions().stream().map(part -> part.label).collect(Collectors.toList()).toString());
		danger.addPossibleValueLink(node(STAR_TREK, "DangerToSelf").getPossibleValueLinkList().get(0).getState());
		tryAll(danger);
	}

	private static List<String> sorted(Set<String> found, Set<String> all) {
		List<String> list = new ArrayList<>(all);
		list.retainAll(found);
		found.stream().filter(label -> !all.contains(label)).forEach(list::add);
		return list;
	}

	@Test
	public void everythingPassesInTodaysLanguage() throws Exception {
		int conditions = 0;
		for (String file : new String[] { STAR_TREK, NO_ARGUMENTS }) {
			for (ResidentNode node : nodes(file)) {
				ScriptParts parts = new ScriptParts(node);
				assertEquals(node.getName(), !parts.getParents().isEmpty(), parts.hasConditions());
				if (parts.getStates().isEmpty()) {
					continue; // the entities of a type have no row to write yet
				}
				for (String parent : parts.getParents()) {
					for (String state : parts.statesOfParent(parent)) {
						for (boolean any : new boolean[] { true, false }) {
							Insertion made = parts.condition(any, "", 0);
							String script = made.text.substring(0, made.cursor) + parent + " = " + state + made.text.substring(made.cursor);
							passes(node, script + parts.otherwise(script, script.length()).text);
							conditions++;
						}
					}
				}
			}
		}
		assertTrue(conditions > 20);
	}

	/** <i>Insert</i> wrote <code>if any  have ( NoArgumentNode = true )</code>, which can't be read. */
	@Test
	public void aParentWithoutArgumentsHasACondition() throws Exception {
		ResidentNode node = node(NO_ARGUMENTS, "MyNode");
		assertTrue(new ScriptParts(node).condition(true, "", 0).text.startsWith("if any x have ( "));
		Lpd2Parts parts = new Lpd2Parts(node);
		assertEquals(Arrays.asList("NoArgumentNode()"), new ArrayList<>(parts.getParents()));
		assertFalse("no set is needed", parts.getConditions().stream().anyMatch(part -> part.label.equals("any")));
	}

	@Test
	public void whatIsPutInKeepsItsPlace() throws Exception {
		Lpd2Parts parts = new Lpd2Parts(node(STAR_TREK, "DangerToSelf"));
		assertTrue(parts.getParents().containsAll(Arrays.asList("HarmPotential(st, t)", "OperatorSpecies(st)")));
		assertEquals("in the order of the node", new ScriptParts(node(STAR_TREK, "DangerToSelf")).getStates(), parts.getStates());
		String row = "{ Hi: 0.25, Low: 0.25, Medium: 0.25, Un: 0.25 }";
		assertEquals("  case {\n    x -> " + row + ";\n    else -> " + row + "\n  }", put(parts.getConditions().get(0), "  |", "x"));
		assertEquals("case {\n  x -> " + row + ";\n  else -> Low }", put(parts.getConditions().get(1), "case {|else -> Low }", "x"));
		assertEquals("any { st : x }", put(parts.getConditions().get(2), "|", "x"));
		String script = "any { st : OperatorSpecies(st) = Romulan";
		assertEquals("OperatorSpecies", parts.parentBefore(script, script.length()));
		assertTrue(parts.statesOfParent("OperatorSpecies").contains("Romulan"));
		assertNull("a comment names nothing", parts.parentBefore("// OperatorSpecies", 18));
	}

	@Test
	public void aNewTableIsInLpd2WhereItCanBe() throws Exception {
		ResidentNode danger = node(STAR_TREK, "DangerToSelf");
		assertTrue(Lpd2Parts.isFor(danger));
		assertFalse("only the marker is no script yet", TableCheck.of(danger, "lpd2\n", words).isRefused());
		ResidentNode harm = node(STAR_TREK, "HarmPotential"); // the option is only for a node that is true or false
		harm.setToLimitQuantityOfParentsInstances(true);
		assertFalse(Lpd2Parts.isFor(harm));
		danger.setCompiler(new Compiler() {
			// as a plug-in's
		});
		assertFalse(Lpd2Parts.isFor(danger));
	}

	/** A new keyword of the parser needs nothing here. */
	@Test
	public void theKeywordsAreTheParsers() {
		assertTrue(Lpd2Parser.getKeywords().containsAll(Arrays.asList("case", "let", "rest", "normalize")));
		for (String keyword : Lpd2Parser.getKeywords()) {
			assertFalse(keyword, Lpd2Parser.parse("lpd2 let " + keyword + " = 1; x").getErrors().isEmpty());
		}
	}
}
