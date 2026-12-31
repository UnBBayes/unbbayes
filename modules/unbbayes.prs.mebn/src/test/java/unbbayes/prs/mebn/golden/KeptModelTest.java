package unbbayes.prs.mebn.golden;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import com.hp.hpl.jena.rdf.model.Model;
import com.hp.hpl.jena.rdf.model.ModelFactory;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.KeptModel;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/**
 * Nodes of every example are deleted and put back (#4820): the model then has the same content, saves the same file and gives
 * the same answer as before. A Build deletes every node of the examples in {@link #ALL_NODES} and one of each kind of the
 * others; the nightly Build ({@code -Dunbbayes.test.full=true}) does all of it on every example.
 */
@RunWith(Parameterized.class)
public class KeptModelTest {

	/** Small examples that together have every kind of node. */
	private static final List<String> ALL_NODES = Arrays.asList("StarTrek", "VehicleIdentification", "WineAndPizza");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final JSONObject example;

	public KeptModelTest(String id, JSONObject example) {
		this.example = example;
	}

	@Parameters(name = "{0}")
	public static Collection<Object[]> examples() throws Exception {
		return MebnExampleGoldenTest.cases();
	}

	@Test
	public void deletedNodesComeBack() throws Exception {
		File kb = example.isNull("kb") || !example.has("kb") ? null : new File(GoldenCases.REPO, example.getString("kb"));
		HeadlessMebn.Model loaded = HeadlessMebn.load(new File(GoldenCases.REPO, example.getString("model")), kb);
		MultiEntityBayesianNetwork model = loaded.getMebn();
		model.startTrackingChanges();
		ModelController controller = new ModelController(model);
		if (!Boolean.getBoolean("unbbayes.test.full") && !ALL_NODES.contains(example.getString("id"))) {
			for (Node node : oneOfEachKind(model)) {
				KeptModel before = KeptModel.of(model);
				controller.delete(node);
				before.again();
				before.restore();
				assertFalse("content after Undo of " + node.getName(), model.hasUnsavedChanges());
			}
			return;
		}
		Map<String, List<String>> entities = GoldenCases.entities(example);
		String[] question = GoldenCases.questions(model, kb, entities, 1, 1).get(0);
		String answer = ask(loaded, entities, question);
		Saved file = save(model); // from here on the model counts as saved, so hasUnsavedChanges compares its content with now
		List<Object> nodes = nodes(model);

		// each node by itself: delete, undo, redo, undo. Saving is slow, so the file is compared for one node of each kind
		Set<Class<?>> saved = new HashSet<Class<?>>();
		for (Node node : deletable(model)) {
			String what = node.getClass().getSimpleName() + " " + node.getName();
			KeptModel before = KeptModel.of(model);
			controller.delete(node);
			KeptModel after = before.again();
			before.restore();
			assertFalse("content after Undo of " + what, model.hasUnsavedChanges());
			assertEquals("the same objects after Undo of " + what, nodes, nodes(model));
			if (saved.add(node.getClass())) {
				assertSameFile("file after Undo of " + what, file, save(model));
			}
			after.restore();
			assertTrue("Redo of " + what, model.hasUnsavedChanges());
			before.restore();
			assertFalse("content after the second Undo of " + what, model.hasUnsavedChanges());
		}

		// all of them one after the other, as a list of Undo holds them
		List<KeptModel[]> steps = new ArrayList<KeptModel[]>();
		for (Node node : deletable(model)) {
			KeptModel before = KeptModel.of(model);
			controller.delete(node);
			steps.add(new KeptModel[] { before, before.again() });
		}
		Saved emptied = save(model);
		for (int i = steps.size() - 1; i >= 0; i--) {
			steps.get(i)[0].restore();
		}
		assertSameFile("file after undoing all", file, save(model));
		for (KeptModel[] step : steps) {
			step[1].restore();
		}
		assertSameFile("file after redoing all", emptied, save(model));
		for (int i = steps.size() - 1; i >= 0; i--) {
			steps.get(i)[0].restore();
		}
		assertEquals(nodes, nodes(model));
		assertSameFile("file at the end", file, save(model));
		assertEquals("the answer to " + Arrays.toString(question), answer, ask(loaded, entities, question));
	}

	private static List<Node> oneOfEachKind(MultiEntityBayesianNetwork model) {
		Map<Class<?>, Node> out = new LinkedHashMap<Class<?>, Node>();
		for (Node node : deletable(model)) {
			out.putIfAbsent(node.getClass(), node);
		}
		return new ArrayList<Node>(out.values());
	}

	/** @return the nodes of each MFrag that a person can delete */
	private static List<Node> deletable(MultiEntityBayesianNetwork model) {
		List<Node> out = new ArrayList<Node>();
		for (MFrag mfrag : model.getDomainMFragList()) {
			out.addAll(mfrag.getContextNodeList());
			out.addAll(mfrag.getInputNodeList());
			out.addAll(mfrag.getResidentNodeList());
			out.addAll(mfrag.getOrdinaryVariableList());
		}
		return out;
	}

	/**
	 * @return the nodes and arcs themselves, to compare by identity (a node compares by its name, so each is wrapped), and what
	 *         the content and the file don't show: the names in use and where each MFrag finds a node by its name
	 */
	private static List<Object> nodes(MultiEntityBayesianNetwork model) {
		List<Object> out = new ArrayList<Object>();
		out.add(new ArrayList<String>(model.getNamesUsed()));
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (Node node : mfrag.getNodes()) {
				out.add(System.identityHashCode(node));
				out.add(model.getNodeIndex(node.getName()));
			}
			for (Object edge : mfrag.getEdges()) {
				out.add(System.identityHashCode(edge));
			}
		}
		return out;
	}

	/** What a model writes to disk: the text of the .ubf file and the statements of its ontology. */
	private static final class Saved {

		private final String ubf;
		private final Model owl = ModelFactory.createDefaultModel();

		Saved(File ubfFile, File owlFile) throws IOException {
			ubf = new String(Files.readAllBytes(ubfFile.toPath()), StandardCharsets.ISO_8859_1);
			try (InputStream in = Files.newInputStream(owlFile.toPath())) {
				owl.read(in, null);
			}
		}
	}

	/** The saver doesn't write the statements of an ontology in the same order twice, so they are compared as a set. */
	private static void assertSameFile(String what, Saved expected, Saved actual) {
		assertEquals(what + " (.ubf)", expected.ubf, actual.ubf);
		assertTrue(what + " (.owl)", expected.owl.isIsomorphicWith(actual.owl));
	}

	private Saved save(MultiEntityBayesianNetwork model) throws IOException {
		File file = new File(folder.getRoot(), "model.ubf");
		new UbfIO().saveMebn(file, model);
		model.markSaved();
		return new Saved(file, new File(folder.getRoot(), "model.owl"));
	}

	private static String ask(HeadlessMebn.Model model, Map<String, List<String>> entities, String[] q) {
		try {
			HeadlessMebn.Question question = new HeadlessMebn.Question(q[0], Arrays.copyOfRange(q, 1, q.length));
			HeadlessMebn.Result result = HeadlessMebn.query(model, entities, null, Collections.singletonList(question),
					new HeadlessMebn.Options().maxCells(1000000L));
			return result.getSsbnNodes() + " " + result.getAnswers().get(0).getStates() + " "
					+ Arrays.toString(result.getAnswers().get(0).getMarginals());
		} catch (HeadlessMebn.HeadlessMebnException e) {
			return e.getCode().name();
		}
	}
}
