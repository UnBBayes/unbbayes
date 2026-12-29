package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.MessageFormat;
import unbbayes.gui.HierarchicTree;
import unbbayes.gui.option.JunctionTreeAlgorithmGUIListener;
import unbbayes.io.NetIO;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.inference.extension.edge.AbstractEdgeStrengthAlgorithm;
import java.util.function.Supplier;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.java.plugin.registry.PluginRegistry;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.NetworkController;
import unbbayes.controller.SENController;
import unbbayes.gui.EvidenceTree;
import unbbayes.gui.LikelihoodEvidenceDialogBuilder;
import unbbayes.gui.SoftEvidenceDialogBuilder;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.TablesRefusedException;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;
import unbbayes.controller.INetworkMediator;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Keeps "Move your plug-in from UnBBayes 4 to 5" and its Portuguese version (#1050) in step with the code: people outside the
 * project change their plug-ins by what these pages say.
 */
public class PluginMigrationPageTest {

	private static final String ENGLISH = "docs/developer/migrate-plug-in-to-5.md";
	private static final String PORTUGUESE = "docs/pt/migrar-plug-in-para-5.md";
	private static final String CORE = "unbbayes.util.extension.core";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** The line that the page tells people to write is loaded by a core 5, and each of the others is refused, as its table says. */
	@Test
	public void theImportOnThePageIsTheOneThatFiveLoads() throws Exception {
		String shown = find("(<import plugin-id=[^>]*/>)", text(ENGLISH));
		assertTrue(loads("5.0.0", shown));
		assertTrue("any later 5.x", loads("5.3.0", shown));
		assertFalse("a 4.x version", loads("5.0.0", shown.replace("5.0.0", "4.54.0")));
		assertFalse("greater-or-equal", loads("5.0.0", shown.replace("5.0.0", "4.54.0").replace("compatible", "greater-or-equal")));
		assertFalse("no version", loads("5.0.0", "<import plugin-id=\"" + CORE + "\"/>"));
		assertFalse("no import of the core", loads("5.0.0", ""));
	}

	/** Somebody who has the versions for 4 and for 5 gets the one that fits, on both. */
	@Test
	public void withBothVersionsInstalledTheRightOneIsLoaded() throws Exception {
		String five = find("(<import plugin-id=[^>]*/>)", text(ENGLISH));
		String four = five.replace("5.0.0", "4.50.0");
		assertEquals("2.0.0", loaded("5.0.0", four, five));
		assertEquals("1.0.0", loaded("4.54.0", four, five));
	}

	/** The Java level on the page is the one that the core is compiled for. */
	@Test
	public void theJavaLevelIsTheCores() throws Exception {
		String level = "<maven.compiler.release>(\\d+)</maven.compiler.release>";
		String core = find(level, text("pom.xml"));
		assertEquals(core, find(level, text(ENGLISH)));
		assertEquals("class files of Java n have version n + 44", String.valueOf(Integer.parseInt(core) + 44),
				find("wrong version (\\d+)\\.0", text(ENGLISH)));
	}

	/** The message is quoted as the window shows it, in the language of each page. */
	@Test
	public void theMessageIsTheOneInTheWindow() throws Exception {
		assertQuotesTheMessage(ENGLISH, Locale.ENGLISH);
		assertQuotesTheMessage(PORTUGUESE, new Locale("pt", "BR"));
	}

	/** What the page tells people to call or override is there, with these parameters. */
	@Test
	public void theClassesAndMethodsOnThePageExist() throws Exception {
		assertNotNull(NormalizeTableFunction.class.getMethod("applyFunction", PotentialTable.class));
		assertNotNull(NetworkController.class.getMethod("setNodeName", Node.class, String.class));
		assertNotNull(SENController.class.getMethod("setInferenceAlgorithm", IInferenceAlgorithm.class));
		assertNotNull(CountCompatibleNetIO.class.getField("DEFAULT_COUNT_TABLE_PREFIX"));
		assertTrue(IllegalStateException.class.isAssignableFrom(TablesRefusedException.class));
		assertTrue(IInferenceAlgorithm.class.getMethod("takesNewProbabilities").isDefault());
		assertTrue(IInferenceAlgorithm.class.getMethod("getNewProbabilities", INode.class).isDefault());
		assertTrue(IInferenceAlgorithm.class.getMethod("propagationChangesNetwork").isDefault());
		assertTrue(IInferenceAlgorithm.class.getMethod("getNodesToBeRemoved").isDefault());
		assertTrue(IInferenceAlgorithm.class.getMethod("getStatusNotice").isDefault());
		assertTrue(IInferenceAlgorithm.class.getMethod("evidenceRemoved", INode.class).isDefault());
		assertTrue(IInferenceAlgorithm.class.getMethod("returnToEditing").isDefault());
		// the page says these are gone (#54)
		for (String name : new String[] {"setMediator", "getMediator"}) {
			assertFalse(name, hasMethod(IInferenceAlgorithm.class, name));
			assertFalse(name, hasMethod(AbstractEdgeStrengthAlgorithm.class, name));
		}
		for (String name : new String[] {"getOptionPanel", "setOptionPanel", "getResource", "setResource"}) {
			assertFalse(name, hasMethod(JunctionTreeAlgorithm.class, name));
		}
		for (String name : new String[] {"getHierarchicTree", "setHierarchicTree"}) {
			assertFalse(name, hasMethod(SingleEntityNetwork.class, name));
		}
		for (String name : new String[] {"loadHierarchicTree", "saveHierarchicTree", "processTreeNode"}) {
			assertFalse(name, hasMethod(NetIO.class, name));
		}
		assertFalse(hasMethod(JunctionTreeAlgorithmGUIListener.class, "getInstance"));
		// and what it says to use instead is there
		assertNotNull(JunctionTreeAlgorithmGUIListener.class.getMethod("install", IInferenceAlgorithm.class, Supplier.class));
		assertNotNull(AbstractEdgeStrengthAlgorithm.class.getMethod("setNetworkRestoredAction", Runnable.class));
		assertNotNull(SingleEntityNetwork.class.getMethod("getNodeHierarchy"));
		assertNotNull(HierarchicTree.class.getMethod("createView", NodeHierarchy.class));
		assertNotNull(InferenceAlgorithmOptionPanel.class.getMethod("getMediator"));
		assertNotNull(PotentialTable.class.getMethod("opTab", PotentialTable.class, int.class, INode.class));
		for (String name : new String[] {"simulate", "sampleWithEvidence", "weighDependentEvidence", "getSampledStatesMatrix"}) {
			assertTrue(name, hasMethod(LikelihoodWeightingSampling.class, name));
		}
	}

	/** What the rows say about tables: run() and compile() refuse them in different ways, and both accept small rounding. */
	@Test
	public void runAndCompileRefuseTablesAsThePageSays() throws Exception {
		try {
			new JunctionTreeAlgorithm(network(2, 6)).run();
			fail("run() should refuse a column that adds up to 8");
		} catch (TablesRefusedException expected) {
			// as the page says
		}
		try {
			network(2, 6).compile();
			fail("compile() should refuse a column that adds up to 8");
		} catch (Exception e) {
			assertFalse("not the exception itself", e instanceof TablesRefusedException);
			assertTrue("but its cause", e.getCause() instanceof TablesRefusedException);
		}
		new JunctionTreeAlgorithm(network(0.333f, 0.666f)).run();
		network(0.333f, 0.666f).compile();

		ProbabilisticNetwork repaired = network(2, 6);
		new NormalizeTableFunction().applyFunction(((ProbabilisticNode) repaired.getNode("x")).getProbabilityFunction());
		new JunctionTreeAlgorithm(repaired).run();
		assertEquals(0.25, ((ProbabilisticNode) repaired.getNode("x")).getMarginalAt(0), 1e-6);
	}

	/** What the rows of issue #37 say about a variable that a table lacks, and about removing the node of a copy. */
	@Test
	public void tablesAndCopiesBehaveAsThePageSays() {
		ProbabilisticNetwork one = network(0.5f, 0.5f);
		ProbabilisticNetwork other = network(0.5f, 0.5f);
		PotentialTable table = ((ProbabilisticNode) one.getNode("x")).getProbabilityFunction();
		ProbabilisticNode stranger = new ProbabilisticNode();
		stranger.setName("y");
		stranger.appendState("s0");
		ProbabilisticTable larger = new ProbabilisticTable();
		larger.addVariable(one.getNode("x"));
		larger.addVariable(stranger);
		try {
			table.opTab(larger, PotentialTable.PRODUCT_OPERATOR);
			fail("opTab should refuse a variable that the table lacks");
		} catch (IllegalArgumentException expected) {
			// as the page says
		}
		table.opTab(larger, PotentialTable.PRODUCT_OPERATOR, stranger);
		try {
			table.removeVariable(stranger);
			fail("removeVariable should refuse a variable that isn't in the table");
		} catch (IllegalArgumentException expected) {
			// as the page says
		}
		assertEquals("the page says to ask this first", -1, table.getVariableIndex((Node) stranger));

		ProbabilisticNode child = new ProbabilisticNode();
		child.setName("y");
		child.appendState("s0");
		one.addNode(child);
		try {
			one.addEdge(new Edge(one.getNode("x"), child));
		} catch (InvalidParentException e) {
			throw new IllegalStateException(e);
		}
		one.removeNode(other.getNode("x"));
		assertTrue(one.getEdges().isEmpty());
	}

	/** Without an algorithm that takes new probabilities, setting the window for them changes nothing, as the page warns. */
	@Test
	public void theWindowForUncertainEvidenceFollowsTheAlgorithm() {
		EvidenceTree tree = new EvidenceTree(network(0.5f, 0.5f), null);
		SoftEvidenceDialogBuilder forNewProbabilities = new SoftEvidenceDialogBuilder();
		tree.setLikelihoodEvidenceDialogBuilder(forNewProbabilities);
		assertNotSame(forNewProbabilities, tree.getLikelihoodEvidenceDialogBuilder());
		LikelihoodEvidenceDialogBuilder forLikelihoods = new LikelihoodEvidenceDialogBuilder();
		tree.setLikelihoodEvidenceDialogBuilder(forLikelihoods);
		assertSame(forLikelihoods, tree.getLikelihoodEvidenceDialogBuilder());
	}

	/** Both pages show the same code and the same rows, and link each other. */
	@Test
	public void bothLanguagesSayTheSame() throws Exception {
		assertEquals(code(ENGLISH), code(PORTUGUESE));
		assertEquals(firstCells(ENGLISH), firstCells(PORTUGUESE));
		assertTrue(text(ENGLISH).contains("](../pt/migrar-plug-in-para-5.md)"));
		assertTrue(text(PORTUGUESE).contains("](../developer/migrate-plug-in-to-5.md)"));
	}

	private static void assertQuotesTheMessage(String page, Locale locale) throws IOException {
		ResourceBundle resource = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), locale);
		String text = text(page);
		String expected = resource.getString("pluginRefusedHeader") + "\n\n" + resource.getString("pluginRefusedAdvice") + "\n\n"
				+ "- unbbayes.plugin.module.stub 1.0.0: " + MessageFormat.format(resource.getString("pluginRefusedMadeFor"), "4");
		assertTrue(page + " should quote:\n" + expected, text.contains(expected));
	}

	/** The fenced blocks except the message, which is in the page's language. */
	private static List<String> code(String page) throws IOException {
		List<String> blocks = TutorialPagesTest.fencedBlocks(TutorialPage.read(page));
		assertEquals(page + ": blocks of code", 6, blocks.size());
		return blocks.stream().filter(block -> !block.contains("- unbbayes.plugin.module.stub 1.0.0:")).collect(Collectors.toList());
	}

	/** The names of classes and methods in the first cell of each row. */
	private static List<String> firstCells(String page) throws IOException {
		List<String> cells = text(page).lines().filter(line -> line.startsWith("| `"))
				.map(line -> Pattern.compile("`[^`]+`").matcher(line.split("\\|")[1]).results().map(r -> r.group())
						.collect(Collectors.joining(" ")))
				.collect(Collectors.toList());
		assertTrue(page + ": rows", cells.size() >= 11);
		return cells;
	}

	/** One node, x, with these numbers in the only column of its table. */
	private static ProbabilisticNetwork network(float first, float second) {
		ProbabilisticNetwork network = new ProbabilisticNetwork("test");
		ProbabilisticNode x = new ProbabilisticNode();
		x.setName("x");
		x.appendState("a");
		x.appendState("b");
		PotentialTable table = x.getProbabilityFunction();
		table.addVariable(x);
		table.setValue(0, first);
		table.setValue(1, second);
		network.addNode(x);
		return network;
	}

	private static boolean hasMethod(Class<?> type, String name) {
		for (Class<?> each = type; each != null; each = each.getSuperclass()) {
			for (java.lang.reflect.Method method : each.getDeclaredMethods()) {
				if (method.getName().equals(name) && !java.lang.reflect.Modifier.isPrivate(method.getModifiers())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean loads(String core, String imports) throws IOException {
		return loaded(core, imports) != null;
	}

	/**
	 * @param imports what each version of one plug-in imports: 1.0.0, then 2.0.0
	 * @return the version that a core loads, or null
	 */
	private String loaded(String core, String... imports) throws IOException {
		File plugins = tmp.newFolder();
		write(plugins, CORE, core, "");
		for (int i = 0; i < imports.length; i++) {
			write(plugins, "test.mine", (i + 1) + ".0.0", imports[i]);
		}
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.setUserPluginsDirectory(tmp.newFolder()); // never the plug-ins of the person who runs the test
		PrintStream original = System.err;
		System.setErr(new PrintStream(new ByteArrayOutputStream(), true, "UTF-8"));
		try {
			holder.publishPlugins();
		} finally {
			System.setErr(original);
		}
		PluginRegistry registry = holder.getPluginManager().getRegistry();
		return registry.isPluginDescriptorAvailable("test.mine") ? registry.getPluginDescriptor("test.mine").getVersion().toString() : null;
	}

	private static void write(File plugins, String id, String version, String imports) throws IOException {
		File folder = new File(plugins, id + "-" + version);
		assertTrue(folder.mkdirs());
		String xml = "<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"" + version + "\">"
				+ (imports.isEmpty() ? "" : "<requires>" + imports + "</requires>") + "</plugin>\n";
		Files.write(new File(folder, "plugin.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
	}

	private static String find(String regex, String text) {
		Matcher m = Pattern.compile(regex).matcher(text);
		assertTrue("no " + regex, m.find());
		return m.group(1);
	}

	private static String text(String path) throws IOException {
		return new String(Files.readAllBytes(TutorialPage.projectFile(path).toPath()), StandardCharsets.UTF_8);
	}
}
