package unbbayes.prs.mebn.compiler.lpd;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregate;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Arm;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bin;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bins;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Block;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Case;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Cause;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Compare;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Comparison;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Entry;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Holds;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Let;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ListLiteral;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Noisy;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ParentCount;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Row;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Script;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Truth;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Value;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;

/** LPD 2's parser and formatter (#3162): every form of the grammar, the design's examples, and the errors. */
public class Lpd2ParserTest {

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

	// ---- helpers

	private static Script parse(String script) {
		Lpd2Parser.Result result = Lpd2Parser.parse(script);
		assertTrue(script + "\n" + result.getErrors(), result.getErrors().isEmpty());
		return result.getScript();
	}

	/** Parses the body, and checks that its tree survives the formatter. */
	private static Body body(String body) {
		Script tree = parse("lpd2 " + body);
		String text = Lpd2Formatter.format(tree);
		Script again = parse(text);
		assertEquals(text, dump(tree), dump(again));
		assertEquals(text, Lpd2Formatter.format(again));
		return tree.body.distribution;
	}

	private static Expression value(String expression) {
		return ((Value) body(expression)).expression;
	}

	private static Condition guard(String condition) {
		return ((Case) body("case { " + condition + " -> a; else -> b }")).arms.get(0).guard;
	}

	/** Writes the classes and fields of a tree, without the positions. It uses reflection so that it can't share an error with the formatter. */
	private static String dump(Object o) {
		if (o instanceof Collection) {
			StringBuilder out = new StringBuilder("[");
			for (Object each : (Collection<?>) o) {
				out.append(dump(each)).append(' ');
			}
			return out.append(']').toString();
		}
		if (!(o instanceof Node)) {
			return String.valueOf(o);
		}
		StringBuilder out = new StringBuilder(o.getClass().getSimpleName()).append('(');
		try {
			for (Field field : o.getClass().getFields()) {
				if (!Modifier.isStatic(field.getModifiers()) && field.getDeclaringClass() == o.getClass()) {
					out.append(field.getName()).append('=').append(dump(field.get(o))).append(' ');
				}
			}
		} catch (IllegalAccessException e) {
			throw new AssertionError(e);
		}
		return out.append(')').toString();
	}

	/** Checks the errors of a script: "line:column CODE" for each, in order. */
	private static List<LpdDiagnostic> errors(String script, String... expected) {
		Lpd2Parser.Result result = Lpd2Parser.parse(script);
		List<String> found = new ArrayList<String>();
		for (LpdDiagnostic error : result.getErrors()) {
			found.add(error.getLine() + ":" + error.getColumn() + " " + error.getCode());
		}
		assertEquals(result.getErrors().toString(), Arrays.asList(expected), found);
		assertNull(result.getScript());
		return result.getErrors();
	}

	// ---- the design page

	/** Every LPD 2 example of the design page: the whole scripts, and the bodies of the model file's nodes. */
	@Test
	public void theDesignsExamples() throws Exception {
		File page = new File("../../docs/design/lpd2.md");
		String text = new String(Files.readAllBytes(page.toPath()), StandardCharsets.UTF_8).replace("\r", "");
		Matcher block = Pattern.compile("```lpd\n(.*?)```", Pattern.DOTALL).matcher(text);
		int scripts = 0;
		int nodes = 0;
		while (block.find()) {
			if (Lpd2Parser.isLpd2(block.group(1))) {
				body(block.group(1).trim().substring("lpd2".length()));
				scripts++;
			} else {
				Matcher node = Pattern.compile("resident [^~=]*[~=](.*?);\n(?=  resident|\\})", Pattern.DOTALL).matcher(block.group(1));
				while (node.find()) {
					body(node.group(1));
					nodes++;
				}
			}
		}
		assertEquals(3, scripts);
		assertEquals(4, nodes);
	}

	/** What the page's text and tables show in passing. */
	@Test
	public void theDesignsShortForms() {
		for (String form : new String[] { "normal(mean: 85, sd: 10)", "truncate(normal(85, 10), 0, 200)", "normal(exp(X1) / X2, sd)",
				"normal(c0 + c1*X1 + c2*X2, sd)", "case { X < 3.5 -> low; X < 7 -> mid; else -> high }", "bernoulli(logistic(a*X + b))",
				"bernoulli(probit(a*X + b))", "categorical(softmax([a1*X + b1, a2*X + b2, 0]))", "0.5 * `Oil temperature`", "2 * W",
				"case { IsFaulty = true -> a; else -> b }", "case { any { st } and all { st : Friendly(st) } -> a; else -> b }",
				"case { all { st where IsClose(st) : Friendly(st) } -> a; else -> b }",
				"case { count { y where y != x : C(y) } >= 1 -> a; else -> b }", "let n = parent_count; min(0.10, 0.025 * n)" }) {
			body(form);
		}
	}

	// ---- the marker and the tokens

	@Test
	public void theMarkerTellsTheLanguages() {
		assertTrue(Lpd2Parser.isLpd2("lpd2 a"));
		assertTrue(Lpd2Parser.isLpd2("// a comment\n\t lpd2\nb"));
		assertTrue(Lpd2Parser.isLpd2("lpd2"));
		assertFalse(Lpd2Parser.isLpd2(null));
		assertFalse(Lpd2Parser.isLpd2(""));
		assertFalse(Lpd2Parser.isLpd2("[ a = 1 ]"));
		assertFalse(Lpd2Parser.isLpd2("// lpd2\n[ a = 1 ]"));
		assertFalse(Lpd2Parser.isLpd2("lpd2x a"));
		assertFalse(Lpd2Parser.isLpd2("LPD2 a"));
		errors("[ a = 1 ]", "1:1 EXPECTED");
		errors(null, "1:1 EXPECTED");
	}

	@Test
	public void commentsAndNumbers() {
		Row row = (Row) body("{ // first\r\n a: .5, b: 1., // rest: 0\n c: 0.25 }//");
		assertEquals(3, row.entries.size());
		assertEquals(".5", ((NumberLiteral) row.entries.get(0).value).text);
		assertEquals("1.", ((NumberLiteral) row.entries.get(1).value).text);
		assertEquals("0.25", ((NumberLiteral) row.entries.get(2).value).text);
	}

	@Test
	public void backQuotesMakeAnyTextAName() {
		Row row = (Row) body("{ `rest`: .1, `1.5 L`: .2, `// no comment`: .3, `não`: .1, `simple`: .1, rest }");
		assertEquals("rest", row.entries.get(0).state);
		assertFalse(row.entries.get(0).isRest());
		assertEquals("1.5 L", row.entries.get(1).state);
		assertEquals("// no comment", row.entries.get(2).state);
		assertTrue(row.entries.get(5).isRest());
		assertTrue(row.toString(), row.toString().contains("`rest`: .1") && row.toString().contains(", simple: .1"));
		errors("lpd2 { rest: .5 }", "1:12 EXPECTED");
		errors("lpd2 { `open: .5 }", "1:8 EXPECTED");
	}

	@Test
	public void theFormatterRefusesWhatItCannotWrite() {
		for (Node node : new Node[] { new NameValue(0, 0, "a`b"), new NameValue(0, 0, ""), new NameValue(0, 0, "a\nb"),
				LpdParser.parse("[ a = 1 ]").getScript().body }) {
			try {
				fail(Lpd2Formatter.format(node));
			} catch (IllegalArgumentException e) {
				// as it should
			}
		}
	}

	@Test
	public void aggregateNamesAreNotReserved() {
		assertEquals(Aggregate.COUNT, ((Aggregated) value("count { x : A(x) }")).kind);
		assertEquals("count", ((NameValue) value("count")).name);
		assertEquals("count", ((Application) value("count(x)")).name);
		assertEquals("min", ((Application) value("min(a, b)")).name);
		assertEquals("mean", ((Application) value("normal(mean: 85, sd: 1)")).args.get(0).name);
		assertTrue(guard("count(x)") instanceof Holds);
		Row row = (Row) body("{ count: .1, sum: .1, mean: .1, min: .1, max: .1, mode: .1, leak: .1, inf: .1, true: .1, false: .1 }");
		assertEquals(10, row.entries.size());
	}

	// ---- the forms of the grammar

	@Test
	public void letsAndCase() {
		Script tree = parse("lpd2 let a = 1; let b = a / 2; case { P(x) -> let c = b; { s: c, rest }; Q() -> s; else -> t; }");
		assertEquals(2, tree.body.lets.size());
		assertEquals("b", tree.body.lets.get(1).name);
		Case cases = (Case) tree.body.distribution;
		assertEquals(2, cases.arms.size());
		assertEquals(1, cases.arms.get(0).body.lets.size());
		assertEquals("lpd2\nlet a = 1;\nlet b = a / 2;\ncase {\n  P(x) ->\n    let c = b;\n    { s: c, rest };\n  Q() -> s;\n  else -> t\n}\n",
				tree.toString());
		assertEquals(0, ((Case) body("case { else -> t }")).arms.size());
		assertTrue(((Case) body("case { a = b -> case { else -> t }; else -> case { else -> u } }")).arms.get(0).body.distribution instanceof Case);
	}

	@Test
	public void rows() {
		assertFalse(((Row) body("{ a: 1 }")).normalized);
		assertTrue(((Row) body("normalize { a: 2, b: 1 }")).normalized);
	}

	@Test
	public void noisy() {
		Noisy or = (Noisy) body("noisy_or { leak: 0.001, for sen in Sensor where Monitors(sen, b) : Triggered(sen) -> 0.30, Cold() -> x * 2 }");
		assertFalse(or.max);
		assertTrue(or.leak instanceof NumberLiteral);
		assertEquals("Sensor", or.causes.get(0).variables.get(0).type);
		assertTrue(or.causes.get(0).where instanceof Holds);
		assertTrue(or.causes.get(1).variables.isEmpty());
		assertNull(or.causes.get(1).where);
		Noisy max = (Noisy) body("noisy_max { leak: { no: 1 }, for a, b : A(a) and B(b) = c -> { no: .5, rest } }");
		assertTrue(max.max);
		assertTrue(max.leak instanceof Row);
		assertEquals(2, max.causes.get(0).variables.size());
		assertTrue(max.causes.get(0).effect instanceof Row);
		assertTrue(((Noisy) body("noisy_or { leak: 0 }")).causes.isEmpty());
	}

	@Test
	public void binsAndRanges() {
		Bins bins = (Bins) body("bins { -inf..-5: .1, -5..0: .2, 0..200: .3, 200..2.5: .1, 1.5...5: .1, 3 .. inf: p / 2 }");
		assertEquals(6, bins.bins.size());
		assertEquals("-inf", bins.bins.get(0).low);
		assertEquals("-5", bins.bins.get(0).high);
		assertEquals("0", bins.bins.get(2).low);
		assertEquals("200", bins.bins.get(2).high);
		assertEquals(".5", bins.bins.get(4).high);
		assertEquals("inf", bins.bins.get(5).high);
	}

	@Test
	public void distributionsAndLists() {
		Application categorical = (Application) value("categorical(p: [a, 1 - a], q: softmax([0, b]), r: normal(sd: 1))");
		assertTrue(categorical.isDistribution());
		assertEquals(2, ((ListLiteral) categorical.args.get(0).value).items.size());
		assertFalse(((Application) value("f(x, min(1, 2))")).isDistribution());
		assertTrue(((Application) value("f(g([1]))")).isDistribution());
	}

	@Test
	public void conditions() {
		Or or = (Or) guard("a = b or c = d and not e(x) or true");
		assertEquals(3, or.operands.size());
		assertTrue(or.operands.get(1) instanceof And);
		assertTrue(or.operands.get(2) instanceof Truth);
		assertTrue(((And) guard("(a = b or c = d) and P(x)")).operands.get(0) instanceof Or);
		assertTrue(((And) guard("(a = b and c = d) and P(x)")).operands.get(0) instanceof And);
		assertTrue(((Not) guard("not not P(x)")).operand instanceof Not);
		assertTrue(((Not) guard("not a = b")).operand instanceof Compare);
		for (Comparison op : Comparison.values()) {
			assertEquals(op, ((Compare) guard("P(x) " + op.symbol + " -1")).op);
		}
		assertTrue(((Compare) guard("P(x) = true")).right instanceof NameValue);
		assertTrue(((Compare) guard("true = P(x)")).left instanceof NameValue);
		assertTrue(((Compare) guard("P(x, y) != Q(v)")).right instanceof Application);
	}

	/** After "(", the text may be a condition or a value; only what follows its ")" tells. */
	@Test
	public void parenthesesInConditions() {
		assertTrue(guard("(a = b)") instanceof Compare);
		assertTrue(guard("((P(x)))") instanceof Holds);
		assertTrue(((Compare) guard("(n + 1) * 2 > 4")).left instanceof Binary);
		assertTrue(((Compare) guard("(n) >= 1")).left instanceof NameValue);
		assertTrue(((Compare) guard("((n + 1) * 2 > 4)")).left instanceof Binary);
		assertTrue(((Compare) guard("((n)) = (m)")).right instanceof NameValue);
		assertTrue(guard("(a = b) and (n + 1) < 2") instanceof And);
	}

	@Test
	public void sets() {
		Quantified any = (Quantified) guard("any { st in Starship, `t 1` where Near(st) or Far(st) : A(st) = b and B(st) }");
		assertEquals(Aggregate.ANY, any.kind);
		assertEquals("Starship", any.set.variables.get(0).type);
		assertEquals("t 1", any.set.variables.get(1).name);
		assertTrue(any.set.where instanceof Or);
		assertTrue(any.set.head instanceof And);
		assertNull(((Quantified) guard("all { st }")).set.head);
		for (Aggregate kind : Aggregate.values()) {
			if (!kind.isCondition()) {
				String head = kind == Aggregate.COUNT ? "Load(m) > 2" : "Load(m) / 2";
				Aggregated aggregated = (Aggregated) ((Binary) value("1 + " + kind.word() + " { m : " + head + " }")).right;
				assertEquals(kind, aggregated.kind);
			}
		}
	}

	@Test
	public void arithmetic() {
		assertEquals("a - b - c", value("(a - b) - c").toString().replaceAll("[()]", ""));
		for (String each : new String[] { "a - (b - c)", "a - b - c", "(a + b) * c", "a + b * c", "a / (b * c)", "-(a + b)", "-a * b", "a * (-b)",
				"a + (-b)", "-(-a)", "-f(x)", "parent_count + 1" }) {
			assertEquals(each, Lpd2Formatter.format(value(each)));
		}
		assertTrue(value("+a") instanceof NameValue);
		assertTrue(((Binary) value("a - -b")).right instanceof Negate);
	}

	/** Every node knows its text: read by itself, that text gives the node again. */
	@Test
	public void positions() {
		String script = "lpd2\nlet n = 1 + 2;\ncase { any { x : A(x) } -> { a: n, rest };\n else -> b }";
		Script tree = parse(script);
		Case cases = (Case) tree.body.distribution;
		assertEquals("let n = 1 + 2;", at(script, tree.body.lets.get(0)));
		assertEquals("1 + 2", at(script, tree.body.lets.get(0).value));
		assertEquals("any { x : A(x) }", at(script, cases.arms.get(0).guard));
		assertEquals("any { x : A(x) } -> { a: n, rest }", at(script, cases.arms.get(0)));
		assertEquals("{ a: n, rest }", at(script, cases.arms.get(0).body.distribution));
		assertEquals("rest", at(script, ((Row) cases.arms.get(0).body.distribution).entries.get(1)));
		assertEquals("b", at(script, cases.otherwise));
		assertEquals(script, at(script, tree));
	}

	private static String at(String script, Node node) {
		return script.substring(node.start, node.end);
	}

	// ---- errors

	@Test
	public void aMissingElse() {
		LpdDiagnostic error = errors("lpd2\n case { P(x) -> a }", "2:2 MISSING_ELSE").get(0);
		assertEquals("Line 2, column 2: this \"case\" has no \"else\". Its last arm must be \"else -> …\", for when no condition holds.",
				error.getMessage());
		errors("lpd2 case { P(x) -> case { Q(x) -> a }; else -> b }", "1:21 MISSING_ELSE");
	}

	@Test
	public void theMessageSaysWhatIsNeeded() {
		assertEquals("Line 1, column 14: ',' or '}' expected, but found the end of the script.", errors("lpd2 { a: .5 ", "1:14 EXPECTED").get(0)
				.getMessage());
		assertEquals("a comparison, such as '=' or '<'", errors("lpd2 case { Faulty -> a; else -> b }", "1:20 EXPECTED").get(0).getExpected());
		assertEquals("a name (a keyword needs back-quotes to be one)", errors("lpd2 let case = 1; a", "1:10 EXPECTED").get(0).getExpected());
	}

	/** One call finds the errors of separate places, and nothing that only follows from them. */
	@Test
	public void everyMistakeIsReported() {
		errors("lpd2\nlet a = ;\nlet 2 = 3;\ncase {\n  P(x -> { s: };\n  Q(x) = -> { s: 1 t: 2 };\n  else -> { s: 1, : 2, u 3 }\n}",
				"2:9 EXPECTED", "3:5 EXPECTED", "5:7 EXPECTED", "5:15 EXPECTED", "6:10 EXPECTED", "6:20 EXPECTED", "7:19 EXPECTED", "7:26 EXPECTED");
		errors("lpd2 noisy_or { leak 1, for : A(x) -> 1, B( -> 2, C(x) -> }", "1:22 EXPECTED", "1:29 EXPECTED", "1:45 EXPECTED", "1:59 EXPECTED");
		errors("lpd2 bins { 0-1: .5, 1..x: .5, 2..3 .5 }", "1:14 EXPECTED", "1:25 EXPECTED", "1:37 EXPECTED");
		errors("lpd2 normal(mean 1, sd: )", "1:18 EXPECTED", "1:25 EXPECTED");
	}

	/** A bracket that is not closed, or a ";" that is missing, spoils its own part only. */
	@Test
	public void oneMistakeGivesOneError() {
		errors("lpd2 case { any { x : P(x) -> a; else -> b }", "1:28 EXPECTED");
		errors("lpd2 case { P(x) -> { s: 1; else -> b }", "1:27 EXPECTED");
		errors("lpd2 case { P(x) -> a else -> b }", "1:23 EXPECTED");
		errors("lpd2 let a = min(1, 2; b", "1:22 EXPECTED");
		errors("lpd2 let a = 1 let b = 2; c", "1:16 EXPECTED");
		errors("lpd2 let a = 1 case { else -> c }", "1:16 EXPECTED");
		errors("lpd2 case { P(x)) -> a; else -> b }", "1:17 EXPECTED");
		errors("lpd2 case { P(x) == a -> a; else -> b }", "1:19 EXPECTED");
		errors("lpd2 case { a < b < c -> a; else -> b }", "1:19 EXPECTED");
		errors("lpd2 case { else -> a; else -> b }", "1:24 EXPECTED");
		errors("lpd2 case { P(x) -> a; else -> b", "1:33 EXPECTED");
		errors("lpd2 a b", "1:8 EXPECTED");
		errors("lpd2", "1:5 EXPECTED");
		errors("lpd2 { a: 1, }", "1:14 EXPECTED");
		errors("lpd2 { }", "1:8 EXPECTED");
	}

	@Test
	public void aDistributionIsNotANumber() {
		errors("lpd2 let d = normal(mean: 1); d", "1:14 DISTRIBUTION_IN_FORMULA");
		errors("lpd2 normal(mean: 1) + 1", "1:6 DISTRIBUTION_IN_FORMULA");
		errors("lpd2 1 + truncate(normal(mean: 1), 0, 2)", "1:19 DISTRIBUTION_IN_FORMULA");
		errors("lpd2 case { f([1]) > 1 -> a; else -> b }", "1:13 DISTRIBUTION_IN_FORMULA");
	}

	/** The messages exist in Portuguese. */
	@Test
	public void portuguese() {
		Locale.setDefault(new Locale("pt"));
		String message = errors("lpd2 { a: 1 ", "1:13 EXPECTED").get(0).getMessage();
		assertEquals("Linha 1, coluna 13: ',' ou '}' era esperado, mas foi encontrado o fim do script.", message);
	}

	// ---- random scripts

	/** Random trees of every kind of node come back from their text unchanged. */
	@Test
	public void randomTreesSurviveTheFormatter() {
		for (int seed = 0; seed < 3000; seed++) {
			Script tree = new Trees(seed).script();
			String text = Lpd2Formatter.format(tree);
			assertEquals("seed " + seed + "\n" + text, dump(tree), dump(parse(text)));
		}
	}

	/** A damaged script gives a tree or errors inside the text, and the parser always ends. */
	@Test(timeout = 60000)
	public void damagedScripts() {
		Random random = new Random(1);
		Pattern token = Pattern.compile("`[^`]*`|\\w+|->|\\.\\.|\\s+|.");
		int broken = 0;
		for (int seed = 0; seed < 3000; seed++) {
			List<String> tokens = new ArrayList<String>();
			Matcher matcher = token.matcher(Lpd2Formatter.format(new Trees(seed).script()));
			while (matcher.find()) {
				tokens.add(matcher.group());
			}
			for (int i = random.nextInt(3); i >= 0 && tokens.size() > 1; i--) {
				int at = random.nextInt(tokens.size());
				String other = tokens.get(random.nextInt(tokens.size()));
				switch (random.nextInt(3)) {
				case 0:
					tokens.remove(at);
					break;
				case 1:
					tokens.add(at, other);
					break;
				default:
					tokens.set(at, other);
				}
			}
			String text = String.join("", tokens);
			Lpd2Parser.Result result = Lpd2Parser.parse(text);
			assertEquals(text, result.getErrors().isEmpty(), result.getScript() != null);
			for (LpdDiagnostic error : result.getErrors()) {
				assertTrue(text, 0 <= error.getStart() && error.getStart() <= error.getEnd() && error.getEnd() <= text.length());
			}
			if (result.getScript() == null) {
				broken++;
			} else {
				assertEquals(text, dump(result.getScript()), dump(parse(Lpd2Formatter.format(result.getScript()))));
			}
		}
		assertTrue("only " + broken + " were broken", broken > 1500);
	}

	/** Makes random trees of the shapes that the grammar allows. */
	private static final class Trees {
		private static final String[] NAMES = { "x", "st", "count", "min", "rest", "true", "case", "1.5 L", "leak", "inf", "lpd2", "_a1" };
		private final Random random;

		Trees(long seed) {
			random = new Random(seed);
		}

		private String name() {
			return NAMES[random.nextInt(NAMES.length)];
		}

		private <T> List<T> some(int least, Supplier<T> one) {
			List<T> out = new ArrayList<T>();
			for (int i = least + random.nextInt(3); i > 0; i--) {
				out.add(one.get());
			}
			return out;
		}

		Script script() {
			return new Script(0, 0, block(3));
		}

		private Block block(int depth) {
			return new Block(0, 0, some(0, () -> new Let(0, 0, name(), expression(depth))), distribution(depth));
		}

		private Body distribution(int depth) {
			switch (random.nextInt(depth > 0 ? 6 : 4)) {
			case 0:
				return row(depth, random.nextBoolean());
			case 1:
				return new Bins(0, 0, some(1, () -> new Bin(0, 0, limit(), limit(), expression(depth))));
			case 2:
				return new Value(0, 0, family(depth));
			case 3:
				return new Value(0, 0, expression(depth));
			case 4:
				boolean max = random.nextBoolean();
				return new Noisy(0, 0, max, max ? row(depth, false) : expression(depth), some(0, () -> cause(depth - 1)));
			default:
				return new Case(0, 0, some(0, () -> new Arm(0, 0, condition(depth), block(depth - 1))), block(depth - 1));
			}
		}

		private Row row(int depth, boolean normalized) {
			return new Row(0, 0, normalized, some(1, () -> random.nextInt(5) == 0 ? new Entry(0, 0, null, null) : new Entry(0, 0, name(),
					expression(depth))));
		}

		private Cause cause(int depth) {
			List<Variable> variables = random.nextBoolean() ? some(1, this::variable) : new ArrayList<Variable>();
			Condition where = variables.isEmpty() || random.nextBoolean() ? null : condition(depth);
			return new Cause(0, 0, variables, where, condition(depth), random.nextBoolean() ? row(depth, false) : expression(depth));
		}

		private Variable variable() {
			return new Variable(0, 0, name(), random.nextBoolean() ? name() : null);
		}

		private String limit() {
			return (random.nextBoolean() ? "-" : "") + (random.nextBoolean() ? "inf" : number());
		}

		private String number() {
			return new String[] { "0", "1.", ".5", "2.25" }[random.nextInt(4)];
		}

		private Expression family(int depth) {
			return new Application(0, 0, name(), some(0, () -> new Argument(0, 0, random.nextBoolean() ? name() : null, argument(depth))));
		}

		private Expression argument(int depth) {
			switch (random.nextInt(depth > 0 ? 3 : 2)) {
			case 0:
				return new ListLiteral(0, 0, some(1, () -> expression(depth - 1)));
			case 1:
				return expression(depth - 1);
			default:
				return family(depth - 1);
			}
		}

		private Application parent() {
			return new Application(0, 0, name(), some(0, () -> new Argument(0, 0, null, new NameValue(0, 0, name()))));
		}

		private Lpd2Tree.Set set(int depth, boolean condition) {
			Node head = random.nextInt(3) == 0 ? null : condition ? condition(depth) : expression(depth);
			return new Lpd2Tree.Set(0, 0, some(1, this::variable), random.nextBoolean() ? null : condition(depth), head);
		}

		private Expression expression(int depth) {
			switch (random.nextInt(depth > 0 ? 9 : 4)) {
			case 0:
				return new NumberLiteral(0, 0, number());
			case 1:
				return new NameValue(0, 0, name());
			case 2:
				return new ParentCount(0, 0);
			case 3:
				return parent();
			case 4:
				return new Negate(0, 0, expression(depth - 1));
			case 5:
				Aggregate[] kinds = Aggregate.values();
				Aggregate kind = kinds[2 + random.nextInt(kinds.length - 2)];
				return new Aggregated(0, 0, kind, set(depth - 1, kind == Aggregate.COUNT));
			case 6:
				return new Application(0, 0, name(), some(1, () -> new Argument(0, 0, null, expression(depth - 1))));
			default:
				return new Binary(0, 0, "+-*/".charAt(random.nextInt(4)), expression(depth - 1), expression(depth - 1));
			}
		}

		private Condition condition(int depth) {
			switch (random.nextInt(depth > 0 ? 7 : 3)) {
			case 0:
				return new Truth(0, 0, random.nextBoolean());
			case 1:
				return new Holds(0, 0, parent());
			case 2:
				Comparison[] ops = Comparison.values();
				return new Compare(0, 0, expression(depth - 1), ops[random.nextInt(ops.length)], expression(depth - 1));
			case 3:
				return new Not(0, 0, condition(depth - 1));
			case 4:
				return new And(0, 0, some(2, () -> condition(depth - 1)));
			case 5:
				return new Or(0, 0, some(2, () -> condition(depth - 1)));
			default:
				return new Quantified(0, 0, random.nextBoolean() ? Aggregate.ANY : Aggregate.ALL, set(depth - 1, true));
			}
		}
	}
}
