package unbbayes.prs.oobn.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/**
 * A node that several instances share has its table exactly once, and the table is that of the right node (#4408, #4409, #4410). The
 * right numbers are worked out by hand, or come from the same classes with other names. Each node has the states yes and no.
 */
public class OOBNSharedNodesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** A class with an input i and an output n: 80 % after yes, 10 % after no. */
	private static final String CHILD = type("Child", "i", "n", node("i", "0.5 0.5") + node("n | i", "0.8 0.2 0.1 0.9"));
	/** A class with a node that has no arc. */
	private static final String SOURCE = type("Source", "", "n", node("n", "0.9 0.1"));

	/** @param name the node, and after a | its parents. In the table the first parent changes slowest. */
	private static String node(String name, String table) {
		return "@node " + name.split(" ")[0] + "\n{\nstates = ( \"yes\" \"no\" );\nposition = (100 100);\n}\n"
				+ "#potential (" + name + ")\n{\ndata = ( " + table + " );\n}\n";
	}

	/** @param connections such as "i = a; x_n = n": first the inputs, then the outputs */
	private static String instance(String name, String type, String connections) {
		return "@instance " + name + " : " + type + " (" + connections + ")\n{\nposition = (200 200);\n}\n";
	}

	/** In a file the tables come after all nodes. A part starts with # if it is a table, and otherwise with @. */
	private static String type(String name, String inputs, String outputs, String... parts) {
		StringBuilder nodes = new StringBuilder();
		StringBuilder tables = new StringBuilder();
		for (String part : parts) {
			for (String each : part.split("(?=[@#])")) {
				(each.startsWith("#") ? tables : nodes).append(each.replaceFirst("[@#]", ""));
			}
		}
		return "class " + name + "\n{\ninputs = ( " + inputs + " );\noutputs = ( " + outputs + " );\nnode_size = (40 40);\nname = \"" + name
				+ "\";\n" + nodes + tables + "}\n";
	}

	/** Writes the classes as files, and compiles the last one. */
	private SingleAgentMSBN compiled(String... classes) throws Exception {
		File place = folder.newFolder();
		File last = null;
		for (String each : classes) {
			last = new File(place, each.split("\\s+")[1] + ".oobn");
			Files.write(last.toPath(), each.getBytes(StandardCharsets.UTF_8));
		}
		IObjectOrientedBayesianNetwork oobn = ObjectOrientedBayesianNetwork.newInstance("");
		DefaultOOBNIO.newInstance(oobn).loadOOBN(last);
		for (IOOBNClass each : oobn.getOOBNClassList()) {
			if (last.getName().equals(each.getClassName() + ".oobn")) {
				SingleAgentMSBN msbn = (SingleAgentMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, each);
				msbn.compile();
				return msbn;
			}
		}
		throw new AssertionError("no class " + last);
	}

	/** The probability of yes, in every section that has the node. */
	private static void assertYes(SingleAgentMSBN msbn, String name, double expected) throws Exception {
		boolean isThere = false;
		for (int i = 0; i < msbn.getNetCount(); i++) {
			SubNetwork section = msbn.getNetAt(i);
			msbn.shiftAttention(section);
			Node node = section.getNode(name);
			if (node != null) {
				isThere = true;
				assertEquals(name + " in " + section.getName(), expected, ((TreeVariable) node).getMarginalAt(0), 1e-5);
			}
		}
		assertTrue(name, isThere);
	}

	private static void findYes(SingleAgentMSBN msbn, String name) throws Exception {
		for (int i = 0; i < msbn.getNetCount(); i++) {
			SubNetwork section = msbn.getNetAt(i);
			if (section.getNode(name) != null) {
				msbn.shiftAttention(section);
				((TreeVariable) section.getNode(name)).addFinding(0);
				new JunctionTreeAlgorithm(section).propagate();
				return;
			}
		}
		fail("no node " + name);
	}

	/** The example of #4408: x_n showed 50 % and y 45 %. */
	@Test
	public void anOutputThatIsAloneInItsClass() throws Exception {
		SingleAgentMSBN msbn = compiled(SOURCE, type("Top", "", "", instance("x", "Source", "; x_n = n"), node("y | x_n", "0.8 0.2 0.1 0.9")));
		assertYes(msbn, "x_n", 0.9);
		assertYes(msbn, "y", 0.73);
		findYes(msbn, "y");
		assertYes(msbn, "x_n", 0.72 / 0.73);
	}

	/** The class has other nodes, with an arc. */
	@Test
	public void anOutputThatIsAloneInALargerClass() throws Exception {
		SingleAgentMSBN msbn = compiled(type("Source", "", "n k", node("m", "0.3 0.7"), node("k | m", "0.6 0.4 0.2 0.8"), node("n", "0.9 0.1")),
				type("Top", "", "", instance("x", "Source", "; x_n = n, x_k = k"), node("y | x_n", "0.8 0.2 0.1 0.9"),
						node("z | x_k y", "0.5 0.5 0.4 0.6 0.3 0.7 0.2 0.8")));
		double k = 0.3 * 0.6 + 0.7 * 0.2;
		assertYes(msbn, "x_n", 0.9);
		assertYes(msbn, "x_k", k);
		assertYes(msbn, "y", 0.73);
		assertYes(msbn, "z", k * (0.73 * 0.5 + 0.27 * 0.4) + (1 - k) * (0.73 * 0.3 + 0.27 * 0.2));
	}

	/** The output goes from one instance into another one, and the outer class has no arc of its own. */
	@Test
	public void anOutputThatIsAnInputElsewhere() throws Exception {
		SingleAgentMSBN msbn = compiled(SOURCE, CHILD,
				type("Top", "", "", instance("x", "Source", "; x_n = n"), instance("z", "Child", "i = x_n; z_n = n")));
		assertYes(msbn, "x_n", 0.9);
		assertYes(msbn, "z_n", 0.73);
	}

	/** The example of #4409: with two instances a showed 98.8 %. */
	/** The message names the instance, the two inputs and the node, whether or not the inputs share a child (#4458). */
	@Test
	public void oneNodeInTwoInputsOfAnInstanceIsRefusedByName() throws Exception {
		for (String[] parts : new String[][] { { node("n | a b", "0.8 0.2 0.5 0.5 0.4 0.6 0.1 0.9") },
				{ node("n | a", "0.8 0.2 0.1 0.9"), node("k | b", "0.6 0.4 0.3 0.7") } }) {
			List<String> all = new ArrayList<String>(Arrays.asList(node("a", "0.5 0.5"), node("b", "0.5 0.5")));
			all.addAll(Arrays.asList(parts));
			try {
				compiled(type("Two", "a, b", "n", all.toArray(new String[0])), type("Top", "", "", node("m", "0.9 0.1"),
						instance("x", "Two", "b = m, a = m; x_n = n")));
				fail("compiled");
			} catch (IllegalArgumentException e) {
				assertTrue(e.getMessage(), e.getMessage().matches("(?s).*\\bx\\b.*\"a\" .*\"b\" .*\"m\".*"));
			}
		}
	}

	@Test
	public void oneNodeIsTheInputOfSeveralInstances() throws Exception {
		for (int count = 1; count <= 3; count++) {
			String instances = "";
			for (int i = 1; i <= count; i++) {
				instances += instance("x" + i, "Child", "i = a; x" + i + "_n = n");
			}
			SingleAgentMSBN msbn = compiled(CHILD, type("Top", "", "", node("a", "0.9 0.1"), instances));
			assertYes(msbn, "a", 0.9);
			for (int i = 1; i <= count; i++) {
				assertYes(msbn, "x" + i + "_n", 0.73);
			}
			findYes(msbn, "x1_n");
			assertYes(msbn, "a", 0.72 / 0.73);
			if (count > 1) {
				assertYes(msbn, "x2_n", (0.72 * 0.8 + 0.01 * 0.1) / 0.73);
			}
		}
	}

	/** An input that is only handed on to an instance inside, and one that nothing is connected to. */
	@Test
	public void anInputThatIsHandedOn() throws Exception {
		String middle = type("Middle", "j", "", node("j", "0.6 0.4"), instance("w", "Child", "i = j; w_n = n"));
		SingleAgentMSBN msbn = compiled(CHILD, middle, type("Top", "", "", node("a", "0.9 0.1"), instance("x1", "Middle", "j = a; "),
				instance("x2", "Child", "i = a; x2_n = n")));
		assertYes(msbn, "a", 0.9);
		assertYes(msbn, "x1_w_n", 0.73);
		assertYes(msbn, "x2_n", 0.73);
		msbn = compiled(CHILD, middle);
		assertYes(msbn, "j", 0.6);
		assertYes(msbn, "w_n", 0.6 * 0.8 + 0.4 * 0.1);
	}

	/** The example of #4410: n in Top got the place of x_n in its own table, and showed 62.1 %. */
	@Test
	public void theSameNameInTheClassOfAnInstance() throws Exception {
		SingleAgentMSBN msbn = compiled(type("Part", "", "n", node("m", "0.9 0.1"), node("n | m", "0.8 0.2 0.1 0.9")),
				type("Top", "", "", instance("x", "Part", "; x_n = n"), node("n | x_n", "0.7 0.3 0.2 0.8")));
		assertYes(msbn, "x_m", 0.9);
		assertYes(msbn, "x_n", 0.73);
		assertYes(msbn, "n", 0.73 * 0.7 + 0.27 * 0.2);
	}

	/** Several parents, in any order: other names for the nodes of Top change nothing. */
	@Test
	public void theSameNamesWithSeveralParents() throws Exception {
		String part = type("Part", "", "n m", node("m", "0.9 0.1"), node("n | m", "0.8 0.2 0.1 0.9"));
		String table = "0.10 0.90 0.25 0.75 0.40 0.60 0.55 0.45 0.65 0.35 0.75 0.25 0.85 0.15 0.95 0.05";
		String[][] orders = {{"x_n", "x_m", "m"}, {"m", "x_n", "x_m"}, {"x_m", "m", "x_n"}};
		for (String[] parents : orders) {
			List<SingleAgentMSBN> both = new ArrayList<SingleAgentMSBN>();
			for (String[] names : new String[][] {{"n", "m"}, {"other", "another"}}) {
				String given = String.join(" ", parents).replaceAll("(?<!_)\\bm\\b", names[1]);
				both.add(compiled(part, type("Top", "", "", instance("x", "Part", "; x_n = n, x_m = m"), node(names[1], "0.35 0.65"),
						node(names[0] + " | " + given, table))));
			}
			double right = yes(both.get(1), "other");
			assertYes(both.get(0), "n", right);
			assertYes(both.get(0), "m", 0.35);
			assertYes(both.get(0), "x_n", 0.73);
			assertYes(both.get(0), "x_m", 0.9);
			assertTrue(right > 0.1 && right < 0.95);
		}
	}

	private void assertRefused(String english, String portuguese, String... classes) throws Exception {
		Locale before = Locale.getDefault();
		try {
			for (String language : new String[] {"en", "pt"}) {
				Locale.setDefault(new Locale(language));
				String expected = "en".equals(language) ? english : portuguese;
				try {
					compiled(classes);
					fail("it was compiled");
				} catch (IllegalArgumentException e) {
					assertTrue(e.getMessage(), expected.equals(e.getMessage()));
				}
			}
		} finally {
			Locale.setDefault(before);
		}
	}

	/** The example of #4422: x_m of Top and m inside x showed 79.4 %, where 30 % and 90 % are right. */
	@Test
	public void aNodeIsCalledLikeOneInsideAnInstance() throws Exception {
		String part = type("Part", "", "n", node("m", "0.9 0.1"), node("n | m", "0.8 0.2 0.1 0.9"));
		String instance = instance("x", "Part", "; x_n = n");
		assertRefused("Not compiled: two nodes would have the same name, x_m,\nbecause a node in an instance gets the name of the instance in front.\n"
				+ "They are \"x_m\" (Top) and \"m\" (x: Part).\nGive one of them, or its instance, another name.",
				"N\u00e3o compilada: dois n\u00f3s teriam o mesmo nome, x_m,\nporque um n\u00f3 de uma inst\u00e2ncia recebe o nome dela na frente.\n"
				+ "S\u00e3o \"x_m\" (Top) e \"m\" (x: Part).\nD\u00ea outro nome a um deles ou \u00e0 sua inst\u00e2ncia.",
				part, type("Top", "", "", node("x_m", "0.3 0.7"), instance, node("y | x_m x_n", "0.9 0.1 0.6 0.4 0.5 0.5 0.2 0.8")));
		// what the message says helps
		SingleAgentMSBN msbn = compiled(part, type("Top", "", "", node("other", "0.3 0.7"), instance,
				node("y | other x_n", "0.9 0.1 0.6 0.4 0.5 0.5 0.2 0.8")));
		assertYes(msbn, "other", 0.3);
		assertYes(msbn, "x_m", 0.9);
		assertYes(msbn, "y", 0.3 * (0.73 * 0.9 + 0.27 * 0.6) + 0.7 * (0.73 * 0.5 + 0.27 * 0.2));
	}

	/** The instance x_y, and the instance y inside x. */
	@Test
	public void twoInstancesWithTheSameFullName() throws Exception {
		String part = type("Part", "", "n", node("m", "0.9 0.1"), node("n | m", "0.8 0.2 0.1 0.9"));
		String middle = type("Middle", "", "k", instance("y", "Part", "; y_n = n"), node("k | y_n", "0.7 0.3 0.2 0.8"));
		String top = type("Top", "", "", instance("x_y", "Part", "; x_y_n = n"), instance("x", "Middle", "; x_k = k"),
				node("z | x_y_n x_k", "0.9 0.1 0.6 0.4 0.5 0.5 0.2 0.8"));
		try {
			compiled(part, middle, top);
			fail("it was compiled");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(" (x_y: Part)") && e.getMessage().contains(" (x.y: Part)"));
		}
		assertYes(compiled(part, middle, top.replace("x_y", "w")), "w_n", 0.73);
	}

	private static double yes(SingleAgentMSBN msbn, String name) {
		for (int i = 0; i < msbn.getNetCount(); i++) {
			if (msbn.getNetAt(i).getNode(name) != null) {
				return ((TreeVariable) msbn.getNetAt(i).getNode(name)).getMarginalAt(0);
			}
		}
		throw new AssertionError(name);
	}

	/** An instance that shares no node with the rest: the message said "Não forma Hiperárvore" in every language (#4459). */
	@Test
	public void anInstanceThatIsNotConnected() throws Exception {
		assertNotConnected("\"a\" (Top)", "\"x_", "(x)", CHILD,
				type("Top", "", "", node("a", "0.9 0.1"), node("b | a", "0.8 0.2 0.1 0.9"), instance("x", "Child", "; x_n = n")));
	}

	/** Two parts of one class, without instances. */
	@Test
	public void aClassInTwoParts() throws Exception {
		assertNotConnected("\"a\" (Top)", "\"c\"", "(Top)", type("Top", "", "", node("a", "0.9 0.1"), node("b | a", "0.8 0.2 0.1 0.9"),
				node("c", "0.9 0.1"), node("d | c", "0.8 0.2 0.1 0.9")));
	}

	private void assertNotConnected(String one, String other, String instance, String... classes) throws Exception {
		Locale before = Locale.getDefault();
		try {
			for (String language : new String[] {"en", "pt"}) {
				Locale.setDefault(new Locale(language));
				try {
					compiled(classes);
					fail("it was compiled");
				} catch (Exception e) {
					String message = e.getMessage();
					assertTrue(message, message.startsWith("en".equals(language) ? "Not compiled: the parts of the class aren't all connected.\n"
							: "N\u00e3o compilada: nem todas as partes da classe est\u00e3o ligadas.\n"));
					assertTrue(message, message.contains(one) && message.contains(other) && message.contains(instance)
							&& !message.contains("{") && !message.contains("section") && !message.contains("se\u00e7"));
				}
			}
		} finally {
			Locale.setDefault(before);
		}
	}

	/** x_n goes from x to y, and a goes to both x and y, but nothing in Top connects a with x_n. The message names instances (#4407). */
	@Test
	public void instancesInACircleAreRefused() throws Exception {
		String two = type("Two", "i j", "n", node("i", "0.5 0.5"), node("j", "0.5 0.5"), node("n | i j", "0.8 0.2 0.6 0.4 0.3 0.7 0.1 0.9"));
		String top = type("Top", "", "", node("a", "0.9 0.1"), node("b | a", "0.8 0.2 0.1 0.9"), instance("x", "Child", "i = b; x_n = n"),
				instance("y", "Two", "i = x_n, j = a; y_n = n"));
		Locale before = Locale.getDefault();
		try {
			for (String language : new String[] {"en", "pt"}) {
				Locale.setDefault(new Locale(language));
				try {
					compiled(CHILD, two, top);
					fail("it was compiled");
				} catch (Exception e) {
					String message = e.getMessage();
					assertTrue(message, message.startsWith("en".equals(language) ? "Not compiled: instances share their nodes in a circle, and this can't be calculated.\nThe node "
							: "N\u00e3o compilada: inst\u00e2ncias compartilham os n\u00f3s em c\u00edrculo"));
					assertTrue(message, message.contains("Top") && message.contains("x") && message.contains("y") && !message.contains("{")
							&& !message.contains("null") && !message.contains("section") && !message.contains("se\u00e7"));
				}
			}
		} finally {
			Locale.setDefault(before);
		}
	}
}
