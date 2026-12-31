package unbbayes.gui;

import static org.junit.Assert.fail;
import java.util.Collections;
import java.util.ResourceBundle;
import java.util.concurrent.CancellationException;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericFinding;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.ActionRegistry;
import unbbayes.controller.SENController;
import unbbayes.controller.resources.ControllerResources;
import unbbayes.gui.assistant.EditorWorkspace;
import unbbayes.io.DneEvidenceTest;
import unbbayes.io.DneIO;
import unbbayes.io.LoadWarning;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ResourceController;

/** The window enters the evidence of a Netica file with the first <i>Compile</i> (#4119). The values are by hand, see {@link DneEvidenceTest}. */
public class FileEvidenceInWindowTest {

	private NetworkWindow window;
	private SENController sen;
	private final List<String> messages = new ArrayList<String>();

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private interface Step {
		void run() throws Exception;
	}

	private void open(String test, String treat, Step steps) throws Throwable {
		File file = new File(folder.newFolder(), "test.dne");
		Files.write(file.toPath(), DneEvidenceTest.network(DneEvidenceTest.diagram(test, treat)).getBytes(StandardCharsets.ISO_8859_1));
		EdtTestSupport.runOnEdt(() -> {
			window = (NetworkWindow) new NetworkWindow(new ProbabilisticNetwork("empty")).openFile(file);
			sen = window.getController().getSENController();
			sen.setErrorReporter((title, message) -> messages.add(message.replace('\n', ' ')));
			steps.run();
		});
		EdtTestSupport.runOnEdt(() -> { }); // the messages come later
	}

	private void compile() {
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
	}

	private Node node(String name) {
		return window.getSingleEntityNetwork().getNode(name);
	}

	private void assertAnswer(String name, double... expected) {
		double[] is = new double[expected.length];
		for (int i = 0; i < is.length; i++) {
			is[i] = ((TreeVariable) node(name)).getMarginalAt(i);
		}
		assertArrayEquals(name, expected, is, 1e-3);
	}

	/** The new window says in its own words how many observations the file brought, also after a second Compile (#2992). */
	@Test
	public void theNewWindowSaysWhatTheFileBrought() throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			boolean pt = "pt".equals(Locale.getDefault().getLanguage());
			String time = (pt ? "\u00e1rvore de jun\u00e7\u00e3o" : "junction tree") + ", <?[0-9]+[.,][0-9]+ s";
			String[] treat = { "evidence = #0;\n", "" };
			String[] said = pt ? new String[] { "2 observa\u00e7\u00f5es do arquivo", "1 observa\u00e7\u00e3o do arquivo" }
					: new String[] { "2 observations from the file", "1 observation from the file" };
			for (int i = 0; i < treat.length; i++) {
				open("evidence = positive;\n", treat[i], () -> compile());
				awaitLine(said[i] + " \u00b7 " + time);
				EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
				EdtTestSupport.runOnEdt(() -> compile());
				awaitLine(time);
			}
		} finally {
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
		}
	}

	private void awaitLine(String expected) throws Throwable {
		String[] line = { "" };
		for (long end = System.currentTimeMillis() + 10000; System.currentTimeMillis() < end; Thread.sleep(20)) {
			EdtTestSupport.runOnEdt(() -> line[0] = window.getStatus().getText());
			if (line[0].matches(expected)) {
				return;
			}
		}
		fail(line[0]);
	}

	@Test
	public void theFirstCompileEntersIt() throws Throwable {
		open("evidence = positive;\n", "evidence = #0;\n", () -> {
			assertEquals(1, window.getLoadWarnings().size());
			assertEquals(LoadWarning.DNE_EVIDENCE_ENTERED, window.getLoadWarnings().get(0).getCode());
			compile();
			assertAnswer("Sick", 4 / 13., 9 / 13.);
			assertAnswer("Treat", 640 / 13., 0);
			assertTrue(window.getStatus().getText(), window.getStatus().getText().startsWith("2 findings of the file entered. "));
			assertTrue(sen.canUndoEvidence());
			sen.undoEvidence();
			assertAnswer("Sick", .1, .9);
			assertFalse(sen.canUndoEvidence());
			assertFalse(window.getStatus().getText(), window.getStatus().getText().contains("findings"));
			sen.redoEvidence();
			assertAnswer("Sick", 4 / 13., 9 / 13.);
			window.changeToPNEditionPane();
			compile();
			assertAnswer("Sick", .1, .9);
			assertFalse("only the first time", sen.canUndoEvidence());
		});
		assertEquals("[]", messages.toString());
	}

	/** <i>Reset</i>, of all or of one node, and evidence on another node: the status line no longer speaks of the file. */
	@Test
	public void theStatusLineFollowsTheEvidence() throws Throwable {
		for (int change = 0; change < 3; change++) {
			int which = change;
			open("evidence = positive;\n", "", () -> {
				compile();
				assertTrue(window.getStatus().getText(), window.getStatus().getText().contains("finding"));
				if (which == 0) {
					sen.initialize();
				} else if (which == 1) {
					sen.removeEvidence(node("Test"));
				} else {
					((TreeVariable) node("Treat")).addFinding(0);
					sen.propagate();
				}
				assertFalse(window.getStatus().getText(), window.getStatus().getText().contains("finding"));
				assertAnswer("Sick", which == 2 ? 4 / 13. : .1, which == 2 ? 9 / 13. : .9);
			});
		}
	}

	/** <i>Cancel</i> (#4649) isn't a failure: the file's findings stay entered, without a message, and wait. */
	@Test
	public void cancelKeepsTheEvidenceOfTheFile() throws Throwable {
		ResourceBundle texts = ResourceController.newInstance().getBundle(ControllerResources.class.getName());
		open("evidence = positive;\n", "", () -> {
			boolean[] cancels = { true };
			sen.setInferenceAlgorithm(canceledWhile(cancels));
			compile();
			assertEquals(texts.getString("fitCanceled"), window.getStatus().getText());
			assertTrue(((TreeVariable) node("Test")).hasEvidence());
			cancels[0] = false;
			sen.propagate();
			assertAnswer("Sick", 4 / 13., 9 / 13.);
		});
		assertEquals("[]", messages.toString());
	}

	/** After <i>Cancel</i> in <i>Undo</i>, <i>Redo</i> and what the assistant uses, the probabilities are those from before (#4649). */
	@Test
	public void cancelInTheHistoryKeepsTheProbabilities() throws Throwable {
		open("evidence = positive;\n", "", () -> {
			boolean[] cancels = { false };
			sen.setInferenceAlgorithm(canceledWhile(cancels));
			compile();
			cancels[0] = true;
			sen.undoEvidence();
			assertAnswer("Sick", 4 / 13., 9 / 13.);
			assertTrue("can be tried again", sen.canUndoEvidence());
			cancels[0] = false;
			sen.undoEvidence();
			assertAnswer("Sick", .1, .9);
			cancels[0] = true;
			sen.redoEvidence();
			assertAnswer("Sick", .1, .9);
			try {
				sen.showOnly(Collections.singletonMap(node("Test"), 0), Collections.<ProbabilisticNode, NumericFinding>emptyMap());
				fail("canceled");
			} catch (CancellationException expected) {
				assertAnswer("Sick", .1, .9);
				assertFalse(((TreeVariable) node("Test")).hasEvidence());
			}
			cancels[0] = false;
			sen.redoEvidence();
			assertAnswer("Sick", 4 / 13., 9 / 13.);
		});
	}

	/** @return an algorithm whose propagation the user cancels while the flag is set */
	private static JunctionTreeAlgorithm canceledWhile(boolean[] cancels) {
		return new JunctionTreeAlgorithm() {
			@Override
			public void propagate() {
				if (cancels[0]) {
					throw new CancellationException();
				}
				super.propagate();
			}
		};
	}

	/** With an algorithm whose update changes the network the evidence waits, and the status line says so (#2989). */
	@Test
	public void theStatusLineSaysThatEvidenceWaits() throws Throwable {
		String waits = ResourceController.newInstance().getBundle(ControllerResources.class.getName()).getString("fileEvidenceWaits");
		open("evidence = positive;\n", "", () -> {
			sen.setInferenceAlgorithm(new JunctionTreeAlgorithm() {
				@Override
				public boolean propagationChangesNetwork() {
					return true;
				}
			});
			compile();
			assertAnswer("Sick", .1, .9);
			assertEquals(waits, window.getStatus().getText());
			sen.propagate();
			assertFalse(window.getStatus().getText(), window.getStatus().getText().contains(waits));
		});
		assertEquals("[]", messages.toString());
	}

	@Test
	public void likelihoods() throws Throwable {
		open("evidence = (0.5, 0.1);\n", "", () -> {
			compile();
			assertAnswer("Sick", 7 / 34., 27 / 34.);
			sen.undoEvidence();
			assertAnswer("Sick", .1, .9);
			sen.redoEvidence();
			assertAnswer("Sick", 7 / 34., 27 / 34.);
		});
		assertEquals("[]", messages.toString());
	}

	/** With this option, the numbers would be the new probabilities of the node. */
	@Test
	public void likelihoodsThatWouldMeanSomethingElse() throws Throwable {
		open("evidence = (0.5, 0.1);\n", "evidence = treat;\n", () -> {
			((JunctionTreeAlgorithm) sen.getInferenceAlgorithm()).setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
			compile();
			assertAnswer("Sick", .1, .9);
			assertAnswer("Treat", 43, 0);
		});
		assertEquals(1, messages.size());
		assertTrue(messages.get(0), messages.get(0).startsWith("The likelihoods of the file for Test were not entered."));
	}

	@Test
	public void editedBeforeTheFirstCompile() throws Throwable {
		open("evidence = positive;\n", "evidence = treat;\n", () -> {
			node("Test").setName("Result");
			node("Treat").setStateAt("cure", 0);
			compile();
			assertAnswer("Sick", 4 / 13., 9 / 13.);
			assertAnswer("Treat", 640 / 13., 900 / 13.);
		});
		assertEquals("[The evidence of the file for Treat was not entered, because this node was deleted or got other states after the file"
				+ " was opened.]", messages.toString());
		messages.clear();
		open("evidence = positive;\n", "evidence = treat;\n", () -> {
			window.getSingleEntityNetwork().removeNode(node("Test"));
			compile();
			assertAnswer("Treat", 43, 0);
		});
		assertTrue(messages.toString(), messages.toString().startsWith("[The evidence of the file for Test was not entered"));
	}

	/** Then none of it is entered, also not the part that is possible, and new evidence counts as always. */
	@Test
	public void impossibleTogether() throws Throwable {
		open("evidence = positive;\n", "", () -> {
			unbbayes.prs.bn.PotentialTable table = ((unbbayes.prs.bn.ProbabilisticNode) node("Test")).getProbabilityFunction();
			for (int i = 0; i < 4; i++) {
				table.setValue(i, i % 2);
			}
			int nodes = window.getSingleEntityNetwork().getNodeCount();
			compile();
			assertAnswer("Sick", .1, .9);
			assertEquals(nodes, window.getSingleEntityNetwork().getNodeCount());
			assertFalse(sen.canUndoEvidence());
			((TreeVariable) node("Sick")).addFinding(0);
			sen.propagate();
			assertAnswer("Sick", 1, 0);
			assertAnswer("Treat", 70, 0);
		});
		assertEquals("[The evidence of the file is impossible in this network, so none of it was entered. The numbers shown do not include"
				+ " it.]", messages.toString());
	}

	/** The assistant reads the window's network: before the first <i>Compile</i>, its numbers don't count the evidence, and it says so. */
	@Test
	public void theAssistantSaysWhatIsNotCountedYet() throws Throwable {
		open("evidence = positive;\n", "", () -> {
			EditorWorkspace workspace = new EditorWorkspace(window, ActionRegistry.standard());
			JSONObject args = new JSONObject().put("targets", new JSONArray().put("Sick"));
			assertEquals("The file was saved with evidence on Test. The window enters it with its first Compile, which wasn't yet, so these"
					+ " numbers don't count it.", workspace.read("query", args).getData().getString("fileEvidenceNotCounted"));
			assertFalse(workspace.read("describe_network", new JSONObject()).getData().has("fileEvidenceNotCounted"));
			compile();
			assertFalse(workspace.read("query", args).getData().has("fileEvidenceNotCounted"));
			assertEquals("{\"Test\":\"positive\"}", workspace.windowState().getJSONObject("evidence").toString());
		});
	}

	@Test
	public void itIsNotSaved() throws Throwable {
		File saved = folder.newFile("saved.dne");
		open("evidence = positive;\n", "", () -> {
			compile();
			new DneIO().save(saved, window.getSingleEntityNetwork());
		});
		assertFalse(new String(Files.readAllBytes(saved.toPath()), StandardCharsets.ISO_8859_1).contains("evidence"));
	}
}
