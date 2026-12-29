package unbbayes.learning.gui.extension.virtualevidence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.controller.FileHistoryController;
import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.impl.UniformTableFunction;
import unbbayes.util.ResourceController;

/**
 * The Virtual Evidence Learning module is a wizard started from the Tools menu. It must not claim
 * any file type: before issue #565 it claimed every network format, so File &gt; Open asked every
 * Learning plug-in user to choose between it and the Bayesian network editor for each .net file.
 */
public class LikelihoodParameterLearningModuleTest {

	@Test
	public void claimsNoFileForFileOpen() {
		LikelihoodParameterLearningModule module = new LikelihoodParameterLearningModule();
		try {
			assertFalse(".net must open in the network editor only",
					module.getIO().supports(new File("asia.net"), true));
			assertFalse(module.getIO().supports(new File("asia.xml"), true));
			assertEquals(0, module.getSupportedFileExtensions(true).length);
		} finally {
			module.dispose();
		}
	}

	@Test
	public void wizardStillLoadsNetworks() {
		LikelihoodParameterLearningModule module = new LikelihoodParameterLearningModule();
		try {
			// the wizard loads the network to train through the learning component's own I/O
			assertTrue(module.getLearningComponent().getNetworkIO().supports(new File("asia.net"), true));
		} finally {
			module.dispose();
		}
	}

	/**
	 * The way of the Tools menu (#4521): the wizard loads the network through {@code getNetworkIO()}, then the CSV
	 * file, and trains. Only the two file choosers are left out. The data is the example of the tutorial.
	 */
	@Test
	public void theMenuTrainsTheTutorialsExample() throws Exception {
		File net = folder.newFile("vehicle.net");
		Files.write(net.toPath(), TUTORIAL_NET.getBytes(StandardCharsets.UTF_8));
		final File csv = folder.newFile("vehicle.csv");
		Files.write(csv.toPath(), "Kind,Fast,Large\ncar,0.9,0.2\ncar,0.7,0.1\ntruck,0.2,0.95\n".getBytes(StandardCharsets.UTF_8));
		LikelihoodParameterLearningModule module = new LikelihoodParameterLearningModule() {
			@Override
			protected File chooseTrainingData(FileHistoryController history) {
				return csv;
			}
		};
		try {
			ProbabilisticNetwork trained = (ProbabilisticNetwork) module.runWizard(net);
			PotentialTable fast = (PotentialTable) ((ProbabilisticNode) trained.getNode("Fast")).getProbabilityFunction();
			// car, true: (1 + 0.9 + 0.7) / (2 + 2)
			assertEquals(0.65f, fast.getValue(1), 1e-5f);
		} finally {
			module.dispose();
		}
	}

	/** A program that gives the data first still gets a trained network from load (#4521). */
	@Test
	public void loadTrainsWhenTheDataWasGivenFirst() throws Exception {
		File net = folder.newFile("vehicle.net");
		Files.write(net.toPath(), TUTORIAL_NET.getBytes(StandardCharsets.UTF_8));
		CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance(null, new ByteArrayInputStream("Kind,Fast,Large\ncar,0.9,0.2\ncar,0.7,0.1\ntruck,0.2,0.95\n"
						.getBytes(StandardCharsets.UTF_8)));
		ProbabilisticNetwork trained = (ProbabilisticNetwork) learner.load(net);
		PotentialTable fast = (PotentialTable) ((ProbabilisticNode) trained.getNode("Fast")).getProbabilityFunction();
		assertEquals(0.65f, fast.getValue(1), 1e-5f);
	}

	private static final String TUTORIAL_NET = "net\n{\n}\n"
			+ "node Kind\n{\n  states = (\"car\" \"truck\");\n}\n"
			+ "node Fast\n{\n  states = (\"false\" \"true\");\n}\n"
			+ "node Large\n{\n  states = (\"false\" \"true\");\n}\n"
			+ "potential (Kind)\n{\n  data = (0.5 0.5);\n}\n"
			+ "potential (Fast | Kind)\n{\n  data = ((0.5 0.5)(0.5 0.5));\n}\n"
			+ "potential (Large | Kind)\n{\n  data = ((0.5 0.5)(0.5 0.5));\n}\n";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/** After training, the window names the class states without a record and the skipped cells (#4238, #374). */
	@Test
	public void theMessageAfterTrainingNamesWhatIsMissing() throws Exception {
		assertEquals(null, LikelihoodParameterLearningModule.warnings(trained("D,E\nyes,0.9\nno,0.9\n")));
		String message = LikelihoodParameterLearningModule.warnings(trained("D,E\nyes,0.9\nyes,abc\n"));
		assertTrue(message, message.contains(": no."));
		assertTrue(message, message.contains("row 2, column 2 (E)"));
	}

	private static CSVLikelihoodEvidenceParameterLearning trained(String data) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		for (String name : new String[] { "D", "E" }) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.appendState("no");
			node.appendState("yes");
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
		}
		net.addEdge(new Edge(net.getNode("D"), net.getNode("E")));
		for (Node node : net.getNodes()) {
			new UniformTableFunction().applyFunction(((ProbabilisticNode) node).getProbabilityFunction());
		}
		CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance(net, new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)));
		learner.run();
		return learner;
	}

	private static final Pattern KEY_USE = Pattern.compile("LearningWindows\\.text\\(\"([A-Za-z0-9]+)\"\\)");

	private static Set<String> keys(ListResourceBundle bundle) {
		return new TreeSet<String>(Collections.list(bundle.getKeys()));
	}

	/** The dialogs of the wizard read their texts from the Learning bundles, in EN and PT (#1668). */
	@Test
	public void everyKeyTheModuleUsesIsInBothBundles() throws IOException {
		// surefire runs in the module's folder
		File source = new File(
				"src/main/java/unbbayes/learning/gui/extension/virtualevidence/LikelihoodParameterLearningModule.java");
		Matcher m = KEY_USE.matcher(new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8));
		Set<String> used = new TreeSet<String>();
		while (m.find()) {
			used.add(m.group(1));
		}
		assertFalse("the wizard uses the Learning bundles", used.isEmpty());
		Set<String> en = keys(new unbbayes.learning.resources.Resources());
		Set<String> pt = keys(new unbbayes.learning.resources.Resources_pt());
		for (String key : used) {
			assertTrue("EN lacks " + key, en.contains(key));
			assertTrue("PT lacks " + key, pt.contains(key));
		}
		// the error title comes from the core GuiResources, which also has it in both languages
		ClassLoader loader = unbbayes.gui.resources.GuiResources.class.getClassLoader();
		ResourceBundle guiEn = ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName(), Locale.ENGLISH, loader);
		ResourceBundle guiPt = ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName(), new Locale("pt"), loader);
		assertEquals("Error", guiEn.getString("error"));
		assertEquals("Erro", guiPt.getString("error"));
	}

	/** setName is also what the Tools menu shows: it must follow the interface's language (#1668). */
	@Test
	public void menuNameComesFromTheBundleInBothLanguages() {
		ResourceController controller = ResourceController.newInstance();
		Locale original = controller.getDefaultLocale();
		try {
			controller.setDefaultLocale(Locale.ENGLISH);
			LikelihoodParameterLearningModule en = new LikelihoodParameterLearningModule();
			try {
				assertEquals(new unbbayes.learning.resources.Resources().getString("likelihoodParameterLearningName"),
						en.getName());
			} finally {
				en.dispose();
			}
			controller.setDefaultLocale(new Locale("pt"));
			LikelihoodParameterLearningModule pt = new LikelihoodParameterLearningModule();
			try {
				assertEquals(new unbbayes.learning.resources.Resources_pt().getString("likelihoodParameterLearningName"),
						pt.getName());
			} finally {
				pt.dispose();
			}
		} finally {
			controller.setDefaultLocale(original);
		}
	}

	/** The menu asks nothing when the true state is clear, and once, before any table changes, when it isn't (#4532). */
	@Test
	public void theMenuAsksOnlyWhenTheTrueStateIsNotClear() throws Exception {
		assertEquals(Collections.emptyList(), menu("\"present\" \"absent\"", true).asked);
		Menu continued = menu("\"low\" \"high\"", true);
		assertEquals(Collections.singletonList("{Fast=high}"), continued.asked);
		assertEquals(0.65f, continued.fastIsTheLastState(), 1e-5f);

		Menu cancelled = menu("\"low\" \"high\"", false);
		assertEquals(Collections.singletonList("{Fast=high}"), cancelled.asked);
		assertEquals("nothing opens", null, cancelled.trained);
		assertEquals("no table changes", 0.5f, cancelled.fastIsTheLastState(), 1e-5f);
	}

	/** The question names each clue with its state. */
	@Test
	public void theQuestionNamesTheCluesAndTheirStates() {
		String question = LikelihoodParameterLearningModule.guessedStatesQuestion(Collections.singletonMap("Fast", "high"));
		assertTrue(question, question.contains("Fast: high"));
	}

	private static class Menu {
		final java.util.List<String> asked = new java.util.ArrayList<String>();
		Object trained;
		ProbabilisticNetwork net;

		float fastIsTheLastState() {
			PotentialTable table = (PotentialTable) ((ProbabilisticNode) net.getNode("Fast")).getProbabilityFunction();
			return table.getValue(1); // car, last state
		}
	}

	/** The wizard on the tutorial's example with other states for Fast, the answer to the question given. */
	private Menu menu(String fastStates, final boolean answer) throws Exception {
		File net = folder.newFile();
		File renamed = new File(net.getPath() + ".net");
		Files.write(renamed.toPath(), TUTORIAL_NET.replaceFirst("(node Fast\\n\\{\\n  states = \\()\"false\" \"true\"", "$1" + fastStates)
				.getBytes(StandardCharsets.UTF_8));
		final File csv = folder.newFile();
		Files.write(csv.toPath(), "Kind,Fast,Large\ncar,0.9,0.2\ncar,0.7,0.1\ntruck,0.2,0.95\n".getBytes(StandardCharsets.UTF_8));
		final Menu result = new Menu();
		final CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance();
		LikelihoodParameterLearningModule module = new LikelihoodParameterLearningModule() {
			@Override
			protected File chooseTrainingData(FileHistoryController history) {
				return csv;
			}

			@Override
			protected boolean confirmGuessedStates(java.util.Map<String, String> guesses) {
				result.asked.add(guesses.toString());
				return answer;
			}
		};
		module.setLearningComponent(learner);
		try {
			result.trained = module.runWizard(renamed);
			result.net = learner.getNet();
		} finally {
			module.dispose();
		}
		return result;
	}
}
