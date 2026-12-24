package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.ref.SoftReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Case;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Compare;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Kind;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Let;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Row;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Script;

/** The syntax tree of LPD scripts (#2602): its shape, its errors, and that it reads the same language as {@link Compiler}. */
public class LpdParserTest {

	private Locale locale;

	/** The messages are checked in English. */
	@Before
	public void english() {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	private static Script script(String text) {
		LpdParser.Result r = LpdParser.parse(text);
		assertEquals(text, Collections.emptyList(), r.getErrors());
		return r.getScript();
	}

	/** Checks the errors' "line:column" and that there is no tree. */
	private static List<LpdDiagnostic> errors(String text, String... positions) {
		LpdParser.Result r = LpdParser.parse(text);
		List<String> actual = new ArrayList<String>();
		for (LpdDiagnostic d : r.getErrors()) {
			actual.add(d.getLine() + ":" + d.getColumn());
		}
		assertEquals(text + "\n" + r.getErrors(), Arrays.asList(positions), actual);
		assertNull(r.getScript());
		return r.getErrors();
	}

	@Test
	public void theTreeKeepsWhatTheAuthorWrote() {
		String text = "if any st.t have ( A(st,t) = b | ~C = d & (E = f | t = g) )\n [ x = .10, if ALL st have (C = d) [ p = x ] else [ p = 1 ] ]\n"
				+ "else if any st have (C = h) [ p = 1 - q, q = MIN(.2, 1/4) ] else [ q = CARDINALITY(st) ]";
		Case all = (Case) script(text).body;
		assertEquals(2, all.arms.size());
		assertEquals(Kind.ANY, all.arms.get(0).guard.kind);
		assertEquals(Arrays.asList("st", "t"), all.arms.get(0).guard.varset);
		Or or = (Or) all.arms.get(0).guard.head;
		assertEquals(Arrays.asList("st", "t"), ((Compare) or.operands.get(0)).left.args);
		And and = (And) or.operands.get(1);
		Compare c = (Compare) ((Not) and.operands.get(0)).operand;
		assertNull("written without arguments", c.left.args);
		assertTrue(and.operands.get(1) instanceof Or);
		Let let = (Let) all.arms.get(0).body;
		assertEquals(".10", let.entries.get(0).value.toString());
		assertEquals(Kind.ALL, let.body.arms.get(0).guard.kind);
		assertEquals(2, ((Row) all.arms.get(1).body).entries.size());
		assertEquals("only what is written: the other states are not filled in", 1, ((Row) all.otherwise).entries.size());
		assertEquals("A(st,t) = b", text.substring(or.operands.get(0).start, or.operands.get(0).end));
		assertEquals("x = .10", text.substring(let.entries.get(0).start, let.entries.get(0).end));
		assertEquals("[ q = CARDINALITY(st) ]", text.substring(all.otherwise.start, all.otherwise.end));
	}

	@Test
	public void operatorsGroupAsInTheCompiler() {
		assertEquals("[ a = ((1 - 2) - (3 * 4)) + (-x) ]", script("[ a = 1 - 2 - 3 * 4 + -x ]").toString());
		assertEquals("[ a = (1 / 2) / (3 + 4) ]", script("[a=1/2/(3+4)]").toString());
	}

	@Test
	public void anEmptyScriptHasNoBody() {
		assertNull(script("").body);
		assertNull(script(null).body);
	}

	@Test
	public void separatePlacesGiveSeparateErrors() {
		List<LpdDiagnostic> e = errors("if any st hav ( A = b )\n  [ x = .1 + , y = .2 ]\nelse if some st have ( A = b ) [ x = 1 ]\n"
				+ "else [ x = 0.5, y = (0.2 ]", "1:11", "2:14", "3:9", "4:26");
		assertEquals("Line 1, column 11: 'have' expected, but found 'hav'.", e.get(0).getMessage());
		assertEquals("Line 2, column 14: a number, a name or a function expected, but found ','.", e.get(1).getMessage());
		assertEquals("Line 3, column 9: 'any' or 'all' expected, but found 'some'.", e.get(2).getMessage());
		assertEquals("Line 4, column 26: ')' expected, but found ']'.", e.get(3).getMessage());
	}

	@Test
	public void aMissingElsePointsAtItsIf() {
		List<LpdDiagnostic> e = errors("if any st have ( A = b )\n [ if any t have ( C = d ) [ x = 1 ] ]\nelse [ x = 1 + ]", "2:4", "3:16");
		assertEquals(Code.MISSING_ELSE, e.get(0).getCode());
		errors("if any st have ( A = b ) [ x = 1 ]", "1:1");
	}

	@Test
	public void oneMistakeGivesOneError() {
		errors("[ a = .5 b = .5 ]", "1:10");
		errors("[ a = MIN(.5; , .2), b = .5 ]", "1:15");
		errors("[ a = MIN(.5), b = .5 ]", "1:13");
		errors("[ a = .5, b = .5", "1:17");
		errors("[ a = .5, ]", "1:11");
		errors("[ a = .5 ] ]", "1:12");
		errors("[ a = \"b ]", "1:7");
		errors("[ if = 1 ]", "1:6");
		errors("[ a = . ]", "1:7");
		errors("a = 1", "1:1");
		errors("  ", "1:3");
		errors("if any st, t have ( A = b ) [ a = 1 ] else [ a = 1 ]", "1:10");
		errors("if any st have ( A = b & ) [ a = 1 ] else [ a = 1 ]", "1:26");
		errors("if any st have ( A = b ) [ a = 1 ] else", "1:40");
		errors("if any st have ( A = b ) a = 1 ] else [ a = 1 ]", "1:26");
	}

	/** {@link #scripts()}, shared with {@link LpdCheckerTest}: loading the models takes most of both tests' time, and neither changes them. */
	private static SoftReference<Collection<ResidentNode>> scripts = new SoftReference<Collection<ResidentNode>>(null);

	/** @return the nodes with a script, one per different script, of every shipped example that loads (the golden tests' list) */
	static Collection<ResidentNode> scripts() throws Exception {
		Collection<ResidentNode> loaded = scripts.get();
		if (loaded == null) {
			loaded = Collections.unmodifiableCollection(loadScripts());
			scripts = new SoftReference<Collection<ResidentNode>>(loaded);
		}
		return loaded;
	}

	private static Collection<ResidentNode> loadScripts() throws Exception {
		JSONArray cases = new JSONObject(new String(Files.readAllBytes(Paths.get("src/test/resources/golden/cases.json")),
				StandardCharsets.UTF_8)).getJSONArray("cases");
		Set<String> models = new TreeSet<String>();
		for (int i = 0; i < cases.length(); i++) {
			models.add(cases.getJSONObject(i).getString("model"));
		}
		Map<String, ResidentNode> out = new LinkedHashMap<String, ResidentNode>();
		for (String model : models) {
			for (MFrag mfrag : UbfIO.getInstance().loadMebn(new File("../..", model)).getMFragList()) {
				for (ResidentNode node : mfrag.getResidentNodeList()) {
					if (node.getTableFunction() != null && !node.getTableFunction().isEmpty()) {
						out.putIfAbsent(node.getName() + " " + node.getTableFunction(), node);
					}
				}
			}
		}
		return out.values();
	}

	static boolean compiles(ResidentNode node, String script) {
		try {
			((Compiler) Compiler.getInstance(node)).parse(script);
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * On the shipped examples' scripts, and on those scripts with one token removed, doubled or replaced, the parser refuses nothing that
	 * the compiler accepts. The other way round is not checked: the compiler also refuses names that the model does not have.
	 *
	 * <p>Since the compiler reads the parser's tree (#2602), it can't accept what the parser refuses. What this still checks is that a tree
	 * printed as a script compiles, and that broken scripts give errors and nothing worse.</p>
	 */
	@Test
	public void whatTheCompilerAcceptsParses() throws Exception {
		Random random = new Random(2602);
		String[] others = { "(", ")", "[", "]", ",", ".", "=", "&", "|", "~", "+", "-", "*", "/", "if", "else", "any", "all", "have", ".5", "x" };
		int compiled = 0;
		int changedAndCompiled = 0;
		int refused = 0;
		for (ResidentNode node : scripts()) {
			String text = node.getTableFunction();
			if (compiles(node, text)) {
				compiled++;
				Script tree = script(text);
				assertTrue(node + ": what the tree prints\n" + tree, compiles(node, tree.toString()));
				assertEquals("printing is stable", tree.toString(), script(tree.toString()).toString());
			}
			String[] tokens = text.trim().split("(?<=\\W)|(?=\\W)");
			for (int i = 0; i < 40; i++) {
				String[] changed = tokens.clone();
				int at = random.nextInt(tokens.length);
				int how = random.nextInt(3);
				changed[at] = how == 0 ? "" : how == 1 ? changed[at] + " " + changed[at] : others[random.nextInt(others.length)];
				String mutant = String.join("", changed);
				boolean accepted = compiles(node, mutant);
				LpdParser.Result parsed = LpdParser.parse(mutant);
				assertEquals("a tree or errors", parsed.getScript() == null, !parsed.getErrors().isEmpty());
				if (accepted) {
					changedAndCompiled++;
					assertEquals(node + ": the compiler accepts\n" + mutant, Collections.emptyList(), parsed.getErrors());
				} else if (parsed.getScript() == null) {
					refused++;
				}
			}
		}
		assertTrue("the check must see many scripts of each sort: " + compiled + ", " + changedAndCompiled + ", " + refused,
				compiled > 150 && changedAndCompiled > 1000 && refused > 1000);
	}
}
