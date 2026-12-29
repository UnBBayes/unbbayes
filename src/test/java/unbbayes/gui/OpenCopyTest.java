package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.Action;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.resources.ControllerResources;
import unbbayes.controller.CompilationThread;
import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.MainController;
import unbbayes.controller.SENController;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Node;
import unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ResourceController;
import unbbayes.prs.bn.inference.extension.edge.AbstractEdgeStrengthAlgorithm;
import unbbayes.prs.bn.numeric.DistributionRefusedTest;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.extension.IPluginNode;

/** <i>Open a copy</i> (#2991): everything in the network and its evidence, in a window that counts as unsaved. */
public class OpenCopyTest {

	/** No format of Core can bring it back. */
	public static final class NodeOfAPlugin extends ProbabilisticNode implements IPluginNode {
		private static final long serialVersionUID = 1L;

		@Override
		public Node getNode() {
			return this;
		}
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;
	private Locale locale;
	private final List<String> messages = Collections.synchronizedList(new ArrayList<String>());

	@Before
	public void openFrame() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		locale = Locale.getDefault();
		EdtTestSupport.runOnEdt(() -> frame = new MainController().getScreen());
	}

	@After
	public void close() throws Throwable {
		if (frame != null) {
			EdtTestSupport.runOnEdt(() -> frame.dispose());
			Locale.setDefault(locale);
		}
	}

	private static <T extends ProbabilisticNode> T node(ProbabilisticNetwork network, T node, String name, int states) {
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	/** Cause has the children Effect, Other (three states) and Last. */
	private static ProbabilisticNetwork four() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("four");
		ProbabilisticNode cause = node(network, new ProbabilisticNode(), "Cause", 2);
		ProbabilisticNode effect = node(network, new ProbabilisticNode(), "Effect", 2);
		ProbabilisticNode other = node(network, new ProbabilisticNode(), "Other", 3);
		ProbabilisticNode last = node(network, new ProbabilisticNode(), "Last", 2);
		int x = 40;
		for (Node child : new Node[] { effect, other, last }) {
			network.addEdge(new Edge(cause, child));
			child.setPosition(x += 90, 200);
		}
		cause.setPosition(130, 60);
		cause.getProbabilityFunction().setValues(new float[] { .2f, .8f });
		effect.getProbabilityFunction().setValues(new float[] { .9f, .1f, .3f, .7f });
		other.getProbabilityFunction().setValues(new float[] { .6f, .3f, .1f, .2f, .3f, .5f });
		last.getProbabilityFunction().setValues(new float[] { .5f, .5f, .1f, .9f });
		return network;
	}

	private NetworkWindow open(ProbabilisticNetwork network) throws Throwable {
		NetworkWindow[] window = new NetworkWindow[1];
		EdtTestSupport.runOnEdt(() -> {
			window[0] = new NetworkWindow(network);
			frame.addWindow(window[0]);
			report(window[0]);
		});
		return window[0];
	}

	private void report(NetworkWindow window) {
		window.getController().getSENController().setErrorReporter((title, message) -> messages.add(String.valueOf(message)));
	}

	/** Compiled with the algorithm, and with this evidence. */
	private NetworkWindow compiled(JunctionTreeAlgorithm algorithm, Consumer<NetworkWindow> evidence) throws Throwable {
		NetworkWindow window = open(four());
		EdtTestSupport.runOnEdt(() -> {
			window.getController().setInferenceAlgorithm(algorithm);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			evidence.accept(window);
			window.getController().propagate();
		});
		return window;
	}

	private NetworkWindow copy(NetworkWindow window) throws Throwable {
		NetworkWindow[] copy = new NetworkWindow[1];
		EdtTestSupport.runOnEdt(() -> {
			OpenCopyAction action = new OpenCopyAction(window);
			assertTrue(String.valueOf(action.getValue(Action.SHORT_DESCRIPTION)), action.isEnabled());
			action.actionPerformed(null);
			copy[0] = (NetworkWindow) frame.getDesktop().getSelectedFrame();
			assertNotSame(window, copy[0]);
			report(copy[0]);
		});
		if (window.isCompiled()) {
			CompilationThread.t.join(20000);
			EdtTestSupport.settle();
			assertTrue(copy[0].isCompiled());
		}
		return copy[0];
	}

	private static TreeVariable in(NetworkWindow window, String name) {
		return (TreeVariable) window.getSingleEntityNetwork().getNode(name);
	}

	private static float[] beliefs(NetworkWindow window) {
		float[] all = new float[9];
		int next = 0;
		for (String name : new String[] { "Cause", "Effect", "Other", "Last" }) {
			for (int i = 0; i < in(window, name).getStatesSize(); i++) {
				all[next++] = in(window, name).getMarginalAt(i);
			}
		}
		return all;
	}

	private static void enterAll(NetworkWindow window) {
		in(window, "Last").addFinding(0);
		in(window, "Other").addFinding(1, true);
		in(window, "Effect").addLikeliHood(new float[] { .7f, .3f });
	}

	private void assertSameAnswer(NetworkWindow window) throws Throwable {
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.emptyList(), messages);
			assertArrayEquals(beliefs(window), beliefs(copy), 1e-4f);
			assertEquals(window.getSingleEntityNetwork().getNodeCount(), copy.getSingleEntityNetwork().getNodeCount());
			assertSame(window.getController().getInferenceAlgorithm().getClass(), copy.getController().getInferenceAlgorithm().getClass());
			float[] before = beliefs(window);
			copy.getController().initialize(); // the copy is no part of the original
			assertFalse(java.util.Arrays.equals(before, beliefs(copy)));
			assertArrayEquals(before, beliefs(window), 0);
		});
	}

	@Test
	public void theSameEvidence() throws Throwable {
		NetworkWindow window = compiled(new JunctionTreeAlgorithm(), OpenCopyTest::enterAll);
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.emptyList(), messages);
			assertArrayEquals(beliefs(window), beliefs(copy), 1e-4f);
			assertTrue("not this state", in(copy, "Other").isNegativeFinding());
			assertEquals(0, in(copy, "Last").getEvidence());
			SENController there = copy.getController().getSENController();
			assertTrue(there.canUndoEvidence());
			there.undoEvidence();
			assertEquals(.2f, in(copy, "Cause").getMarginalAt(0), 1e-4f);
			assertTrue("the original keeps its evidence", in(window, "Last").hasEvidence());
		});
	}

	@Test
	public void theSameAlgorithm() throws Throwable {
		assertSameAnswer(compiled(new EqualWeightHeuristicsJunctionTreeAlgorithm(), OpenCopyTest::enterAll));
	}

	/** The same numbers would mean something else to the usual algorithm. */
	@Test
	public void newProbabilitiesStayNewProbabilities() throws Throwable {
		JunctionTreeAlgorithm soft = new JunctionTreeAlgorithm();
		soft.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		NetworkWindow window = compiled(soft, each -> in(each, "Effect").addLikeliHood(new float[] { .7f, .3f }));
		assertEquals(.7f, in(window, "Effect").getMarginalAt(0), 1e-4f);
		assertSameAnswer(window);
		// also after the Assistant changes another finding in the copy (#4361)
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			SENController there = copy.getController().getSENController();
			assertTrue(there.getEvidence().isNewProbabilities());
			there.showOnly(there.getEvidence().with(in(copy, "Last"), unbbayes.controller.Observation.is(0)));
			assertEquals(1, in(copy, "Last").getMarginalAt(0), 1e-4f);
			assertEquals(.7f, in(copy, "Effect").getMarginalAt(0), 1e-4f);
			assertArrayEquals(new float[] { .7f, .3f }, there.getEvidence().getUncertain((Node) in(copy, "Effect")), 0);
			assertFalse("the original has no part in it", in(window, "Last").hasEvidence());
		});
	}

	@Test
	public void likelihoodsWithAnotherNode() throws Throwable {
		assertSameAnswer(compiled(new JunctionTreeAlgorithm(), window -> in(window, "Effect").addLikeliHood(
				new float[] { .7f, .3f, .2f, .9f }, Collections.<INode>singletonList(in(window, "Cause")))));
	}

	@Test
	public void anObservedNumber() throws Throwable {
		ProbabilisticNetwork oven = DistributionRefusedTest.oven();
		NetworkWindow window = open(oven);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			assertNull(window.getController().getSENController().observe((ProbabilisticNode) oven.getNode("Temperature"),
					NumericFinding.value(70)));
		});
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(1, in(copy, "Alarm").getMarginalAt(0), 1e-4);
			NumericFinding there = copy.getController().getSENController().getAnswer().getObserved((Node) in(copy, "Temperature"));
			assertEquals(70, there.getLow(), 0);
		});
	}

	/** Also right after it opened, in the view where the original is. */
	@Test
	public void itCountsAsUnsavedAndHasNoFile() throws Throwable {
		NetworkWindow window = open(four());
		File file = new File(folder.getRoot(), "asia.net");
		List<String> recent = new ArrayList<String>(ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles());
		EdtTestSupport.runOnEdt(() -> {
			window.setFile(file);
			window.setDecimals(3);
		});
		NetworkWindow copy = copy(window);
		NetworkWindow second = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(window.hasUnsavedChanges());
			assertFalse(copy.isCompiled());
			assertTrue(copy.hasUnsavedChanges());
			assertNull(copy.getFile());
			assertEquals(3, copy.getDecimals());
			String word = "pt".equals(Locale.getDefault().getLanguage()) ? "c\u00f3pia" : "copy";
			assertEquals("asia (" + word + ")", copy.getTitle());
			assertEquals("asia (" + word + " 2)", second.getTitle());
			assertEquals(new File(folder.getRoot(), "asia (" + word + ").net"), frame.suggestedFileForExample(copy));
			assertEquals(new File(folder.getRoot(), "asia (" + word + " 2).net"), frame.suggestedFileForExample(second));
			assertEquals(recent, ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles());
			File saved = new File(folder.getRoot(), "saved.net");
			new CountCompatibleNetIO().save(saved, copy.getSingleEntityNetwork());
			copy.markSaved(new CountCompatibleNetIO(), saved);
			assertFalse(copy.hasUnsavedChanges());
		});
	}

	/** Also of one that was saved under the name that Save offers. */
	@Test
	public void copiesOfACopyCountFromTheOriginal() throws Throwable {
		NetworkWindow window = open(four());
		EdtTestSupport.runOnEdt(() -> window.setFile(new File(folder.getRoot(), "asia.v2.net")));
		NetworkWindow copy = copy(window);
		NetworkWindow second = copy(copy);
		String word = "pt".equals(Locale.getDefault().getLanguage()) ? "c\u00f3pia" : "copy";
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("asia.v2 (" + word + " 2)", second.getTitle());
			assertEquals(new File(folder.getRoot(), "asia.v2 (" + word + " 2).net"), frame.suggestedFileForExample(second));
			copy.setFile(frame.suggestedFileForExample(copy));
		});
		NetworkWindow third = copy(copy);
		EdtTestSupport.runOnEdt(() -> assertEquals("asia.v2 (" + word + " 3)", third.getTitle()));
	}

	/** It never had a file: the name is the network's, and a dot in it is no extension. */
	@Test
	public void savesACopyOfANewNetwork() throws Throwable {
		ProbabilisticNetwork network = four();
		network.setName("v1.2 a/b");
		NetworkWindow copy = copy(open(network));
		String word = "pt".equals(Locale.getDefault().getLanguage()) ? "c\u00f3pia" : "copy";
		EdtTestSupport.runOnEdt(() -> {
			String offered = frame.suggestedFileForExample(copy).getName();
			assertTrue(offered, offered.matches("v1\\.2 a_b \\(" + word + "\\)(-\\d+)?\\.\\w+"));
		});
	}

	/** The original still shows the beliefs without it. */
	@Test
	public void evidenceThatWaitsKeepsWaiting() throws Throwable {
		NetworkWindow window = compiled(new JunctionTreeAlgorithm(), each -> in(each, "Last").addFinding(0));
		float propagated = in(window, "Cause").getMarginalAt(0);
		EdtTestSupport.runOnEdt(() -> {
			in(window, "Effect").addFinding(1);
			in(window, "Other").addLikeliHood(new float[] { .7f, .3f, .1f });
		});
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.emptyList(), messages);
			assertEquals(propagated, in(copy, "Cause").getMarginalAt(0), 1e-4f);
			assertArrayEquals(beliefs(window), beliefs(copy), 1e-4f);
			assertTrue(copy.getController().getSENController().canUndoEvidence());
			window.getController().propagate();
			copy.getController().propagate();
			assertArrayEquals(beliefs(window), beliefs(copy), 1e-4f);
			assertTrue(Math.abs(propagated - in(copy, "Cause").getMarginalAt(0)) > .01);
		});
	}

	/** Nothing was propagated yet, and it would have no answer. The original says nothing, so the copy doesn't either. */
	@Test
	public void impossibleEvidenceThatWaits() throws Throwable {
		ProbabilisticNetwork network = four();
		((ProbabilisticNode) network.getNode("Effect")).getProbabilityFunction().setValues(new float[] { 1, 0, 0, 1 });
		((ProbabilisticNode) network.getNode("Last")).getProbabilityFunction().setValues(new float[] { 1, 0, 0, 1 });
		NetworkWindow window = open(network);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			in(window, "Effect").addFinding(0);
			in(window, "Last").addFinding(1);
		});
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.emptyList(), messages);
			assertArrayEquals(beliefs(window), beliefs(copy), 1e-4f);
			copy.getController().propagate();
			assertEquals(1, messages.size());
		});
	}

	/** Turns the arc to an observed node round in the network itself, as the Bayes factors of the arcs do. */
	public static final class TurnsArcs extends AbstractEdgeStrengthAlgorithm {
		private final JunctionTreeAlgorithm tree = new JunctionTreeAlgorithm();

		public TurnsArcs(String name) { // like the others, it can't be made without an argument
		}

		@Override
		public void run() {
			tree.setNetwork(getNetwork());
			tree.run();
		}

		@Override
		public void reset() {
			tree.reset();
		}

		@Override
		public void propagate() {
			tree.propagate();
			ProbabilisticNetwork network = (ProbabilisticNetwork) getNetwork();
			backupAndCloneNet(network, false);
			ProbabilisticNode cause = (ProbabilisticNode) network.getNode("Cause"), effect = (ProbabilisticNode) network.getNode("Effect");
			try {
				network.removeEdge(network.getEdge(cause, effect));
				network.addEdge(new Edge(effect, cause));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
			cause.getProbabilityFunction().setValues(new float[] { .2f, .8f, .2f, .8f });
			effect.getProbabilityFunction().setValues(new float[] { .6f, .4f });
		}

		@Override
		public String getName() {
			return "turns";
		}

		@Override
		public String getDescription() {
			return "turns";
		}
	}

	@Test
	public void theArcsThatWereDrawn() throws Throwable {
		NetworkWindow window = open(four());
		EdtTestSupport.runOnEdt(() -> {
			TurnsArcs turns = new TurnsArcs("");
			turns.setNetworkRestoredAction(() -> window.getController().getScreen().getGraphPane().resetGraph());
			window.getController().setInferenceAlgorithm(turns);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			in(window, "Effect").addFinding(1);
			window.getController().propagate();
			assertEquals("the original shows it turned", 1, ((Node) in(window, "Cause")).getParentNodes().size());
		});
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.emptyList(), messages);
			assertTrue(((Node) in(copy, "Cause")).getParentNodes().isEmpty());
			assertArrayEquals(new float[] { .9f, .1f, .3f, .7f }, java.util.Arrays.copyOf(
					((ProbabilisticNode) in(copy, "Effect")).getProbabilityFunction().getValues(), 4), 1e-6f);
			assertArrayEquals(beliefs(window), beliefs(copy), 1e-4f);
			assertEquals(.02 / .58, in(copy, "Cause").getMarginalAt(0), 1e-4);
			assertEquals("nothing changes there", 1, ((Node) in(window, "Cause")).getParentNodes().size());
		});
	}

	/** The XML format alone would lose the counts. */
	@Test
	public void countsAndWhereTheNumbersComeFrom() throws Throwable {
		File file = new File(folder.getRoot(), "counts.net");
		java.nio.file.Files.write(file.toPath(), ("net { UnBBayes_Count_Tables = \"A\"; }\nnode A { states = (\"yes\" \"no\"); position = (50 50); }\n"
				+ "potential (A) { data = (3 9); }\n").getBytes("US-ASCII"));
		ProbabilisticNetwork network = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
		String note = "{\"columns\":[\"A\"]}";
		LearnedFromFile.setText(network, note);
		NetworkWindow copy = copy(open(network));
		SingleEntityNetwork there = copy.getSingleEntityNetwork();
		assertEquals(LearnedFromFile.textOf(network), LearnedFromFile.textOf(there));
		File again = new File(folder.getRoot(), "again.net");
		new CountCompatibleNetIO().save(again, there);
		String text = new String(java.nio.file.Files.readAllBytes(again.toPath()), "US-ASCII");
		assertTrue(text, text.contains("UnBBayes_Count_Tables"));
		assertTrue(text, text.matches("(?s).*data = \\(\\s*3(\\.0)?\\s+9(\\.0)?.*"));
	}

	@Test
	public void offWithAPluginsNode() throws Throwable {
		ProbabilisticNetwork network = four();
		node(network, new NodeOfAPlugin(), "Strange", 2).getProbabilityFunction().setValues(new float[] { .5f, .5f });
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = new NetworkWindow(network); // not on the desktop: nothing there can draw the node
			window.setUnbbayesFrame(frame);
			int windows = frame.getDesktop().getAllFrames().length;
			OpenCopyAction action = new OpenCopyAction(window);
			assertFalse(action.isEnabled());
			String reason = (String) action.getValue(Action.SHORT_DESCRIPTION);
			assertTrue(reason, reason.endsWith(": Strange"));
			assertFalse(reason, reason.contains("''"));
			action.actionPerformed(null); // from a program: nothing opens
			assertEquals(windows, frame.getDesktop().getAllFrames().length);
			network.removeNode(network.getNode("Strange"));
			action.refresh();
			assertTrue(action.isEnabled());
			assertNull(action.getValue(Action.SHORT_DESCRIPTION));
		});
	}

	/** A junction tree that says its update changes the network, so that all evidence waits (#2989). */
	public static final class Changing extends JunctionTreeAlgorithm {
		@Override
		public boolean propagationChangesNetwork() {
			return true;
		}
	}

	@Test
	public void aCopySaysThatEvidenceWaits() throws Throwable {
		String waits = ResourceController.newInstance().getBundle(ControllerResources.class.getName()).getString("fileEvidenceWaits");
		NetworkWindow window = open(four());
		EdtTestSupport.runOnEdt(() -> {
			window.getController().setInferenceAlgorithm(new Changing());
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			in(window, "Last").addFinding(0);
		});
		NetworkWindow copy = copy(window);
		String settings = MessageFormat.format(ResourceController.newInstance().getBundle(ControllerResources.class.getName())
				.getString("copyUsualSettings"), new Changing().getName());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(settings + " " + waits, copy.getStatus().getText());
			copy.getController().getSENController().showFindings(false); // as at any change of the evidence
			assertFalse(copy.getStatus().getText(), copy.getStatus().getText().contains(waits));
			assertFalse(copy.getStatus().getText(), copy.getStatus().getText().contains(settings));
		});
	}

	/** A Netica file's findings wait for the first compilation, in the copy too. */
	@Test
	public void evidenceOfTheFileThatWaits() throws Throwable {
		File file = new File(folder.getRoot(), "found.dne");
		java.nio.file.Files.write(file.toPath(), ("bnet found {\nnode A {\n kind = NATURE;\n discrete = TRUE;\n states = (yes, no);\n parents = ();\n"
				+ " probs = (0.3, 0.7);\n evidence = yes;\n };\n};\n").getBytes("US-ASCII"));
		unbbayes.io.DneIO io = new unbbayes.io.DneIO();
		NetworkWindow window = open((ProbabilisticNetwork) io.load(file));
		assertFalse(io.getEvidence().isEmpty());
		window.getController().getSENController().setFileEvidence(io.getEvidence());
		NetworkWindow copy = copy(window);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(copy.getController().compileNetwork());
			copy.changeToPNCompilationPane();
			assertEquals(1, in(copy, "A").getMarginalAt(0), 1e-4);
			assertFalse(window.getController().getSENController().getFileEvidence().isEmpty());
		});
	}

	/** The menu has to open all the same. */
	@Test
	public void offWithAPluginsNodeThatCannotBeRead() throws Throwable {
		ProbabilisticNetwork network = four();
		NodeOfAPlugin node = node(network, new NodeOfAPlugin(), "Strange", 2);
		node.getProbabilityFunction().setValues(new float[] { 1 }); // too few
		EdtTestSupport.runOnEdt(() -> {
			OpenCopyAction action = new OpenCopyAction(new NetworkWindow(network));
			assertFalse(action.isEnabled());
			String reason = (String) action.getValue(Action.SHORT_DESCRIPTION);
			assertTrue(reason, reason.endsWith(": Strange"));
		});
	}

	@Test
	public void offWhileItCalculates() throws Throwable {
		NetworkWindow window = open(four());
		EdtTestSupport.runOnEdt(() -> {
			window.setCompiling(true);
			OpenCopyAction action = new OpenCopyAction(window);
			assertFalse(action.isEnabled());
			window.setCompiling(false);
			action.refresh();
			assertTrue(action.isEnabled());
		});
	}
}
