package unbbayes.gui.mebn.extension.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

public class Prowl2FactsTest {

	private static MultiEntityBayesianNetwork open(String name) throws Exception {
		return (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance()
				.load(new File(Prowl2FactsTest.class.getResource(name.startsWith("Vehicle") ? "/" + name + "/" + name + ".ubf" : "/" + name + ".ubf").toURI()));
	}

	@Test
	public void aModelWithFactsOpensWithTheKnowledgeBaseThatReadsThem() throws Exception {
		MultiEntityBayesianNetwork model = open("VehicleIdentification");
		Prowl2Facts facts = new Prowl2Facts();
		KnowledgeBase knowledgeBase = facts.getKnowledgeBaseFor(model);
		assertNotNull(knowledgeBase);
		assertTrue(facts.isFor(knowledgeBase));
		assertTrue("asking adds no findings", model.getDomainMFragList().stream()
				.flatMap(mfrag -> mfrag.getResidentNodeList().stream())
				.allMatch(node -> node.getRandomVariableFindingList().isEmpty()));
	}

	/** It keeps MEBN's own, so the evidence files beside it can still be loaded. */
	@Test
	public void aModelWithoutFactsKeepsMebnsOwn() throws Exception {
		assertNotNull(Prowl2Ontology.of(open("DefaultDistributionTest")));
		assertNull(new Prowl2Facts().getKnowledgeBaseFor(open("DefaultDistributionTest")));
	}

	@Test
	public void aModelThatIsInNoOntologyIsNotThisPlugins() throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		assertNull(new Prowl2Facts().getKnowledgeBaseFor(model));
	}

	/** The question of picture 9, with the knowledge base set on opening and with the one chosen in the options. */
	@Test
	public void theAnswerIsTheSameAsWithTheKnowledgeBaseChosenInTheOptions() throws Exception {
		MultiEntityBayesianNetwork chosen = open("VehicleIdentification");
		String expected = answer(chosen, new PROWL2KnowledgeBaseBuilder().buildKB(chosen, null));

		MultiEntityBayesianNetwork opened = open("VehicleIdentification");
		KnowledgeBase knowledgeBase = new Prowl2Facts().getKnowledgeBaseFor(opened);
		assertEquals(expected, answer(opened, knowledgeBase));
		assertEquals("a second question", expected, answer(opened, knowledgeBase));

		ResidentNode mti = opened.getDomainResidentNode("MTI");
		RandomVariableFinding finding = mti.getRandomVariableFindingList().get(0);
		mti.removeRandomVariableFinding(finding);
		answer(opened, knowledgeBase);
		mti.addRandomVariableFinding(finding);
		assertEquals("after evidence was taken back and added again", expected, answer(opened, knowledgeBase));
	}

	/** An observation that the user removes doesn't count with the knowledge base set on opening either (#4947). */
	@Test
	public void aRemovedObservationDoesNotCount() throws Exception {
		MultiEntityBayesianNetwork model = open("VehicleIdentification");
		KnowledgeBase knowledgeBase = new Prowl2Facts().getKnowledgeBaseFor(model);
		String all = answer(model, knowledgeBase);
		ResidentNode terrain = model.getDomainResidentNode("TerrainType");
		ModelController controller = new ModelController(model);
		controller.setKnowledgeBase(knowledgeBase);
		controller.removeFinding(terrain.getRandomVariableFindingList().stream()
				.filter(one -> one.getArguments()[0].getName().equals("Rgn1")).findFirst().get());
		controller.takeOutRemovedFindings(); // as the editor does before a question
		String without = answer(model, knowledgeBase);
		assertTrue(all + " then " + without, without.contains("=0.0168") && without.contains("=0.8609") && without.contains("=0.1223"));
	}

	/** MEBN's own, chosen back after a question, takes the facts, though the model has an instance called not (#5064). */
	@Test
	public void mebnsOwnKnowledgeBaseCanBeChosenBack() throws Exception {
		MultiEntityBayesianNetwork model = open("VehicleIdentification");
		String expected = answer(model, new Prowl2Facts().getKnowledgeBaseFor(model));

		KnowledgeBase own = PowerLoomKB.getNewInstanceKB();
		new MEBNQueryService().fillKnowledgeBase(model, own);
		assertEquals(expected, answer(model, own));
	}

	/** Clear, ask, save: with the knowledge base set on opening, the file still has every fact (#5126). */
	@Test
	public void clearingAndSavingKeepsTheFactsInTheFile() throws Exception {
		File folder = Files.createTempDirectory("prowl2-facts").toFile();
		File from = new File(Prowl2FactsTest.class.getResource("/VehicleIdentification").toURI());
		for (File file : from.listFiles()) {
			Files.copy(file.toPath(), new File(folder, file.getName()).toPath());
		}
		File ubf = new File(folder, "VehicleIdentification.ubf");
		MultiEntityBayesianNetwork model = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(ubf);
		KnowledgeBase knowledgeBase = new Prowl2Facts().getKnowledgeBaseFor(model);
		String expected = answer(model, knowledgeBase);
		Set<String> facts = observations(model);
		assertFalse(facts.isEmpty());

		ModelController controller = new ModelController(model);
		controller.setKnowledgeBase(knowledgeBase);
		controller.clearFindings();
		controller.takeOutRemovedFindings(); // as the editor does before a question
		assertTrue(observations(model).isEmpty());
		UbfIO2Simple.getInstance().save(ubf, model);

		MultiEntityBayesianNetwork reopened = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(ubf);
		assertEquals(expected, answer(reopened, new Prowl2Facts().getKnowledgeBaseFor(reopened)));
		assertEquals(facts, observations(reopened));
	}

	private static Set<String> observations(MultiEntityBayesianNetwork model) {
		return model.getDomainResidentNodes().stream().flatMap(node -> node.getRandomVariableFindingList().stream())
				.map(one -> one.getNode().getName() + Arrays.toString(one.getArguments()) + "=" + one.getState().getName())
				.collect(Collectors.toCollection(TreeSet::new));
	}

	/** The marginal of ObjectType(Obj1), with the nodes it was found with. */
	private static String answer(MultiEntityBayesianNetwork model, KnowledgeBase knowledgeBase) throws Exception {
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		ProbabilisticNetwork net = service.executeQuery(model, knowledgeBase, new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()),
				Collections.singletonList(service.createQuery(model, "ObjectType", "Obj1"))).getProbabilisticNetwork();
		ProbabilisticNode query = (ProbabilisticNode) net.getNode("ObjectType__Obj1");
		StringBuilder line = new StringBuilder(net.getNodes().size() + " nodes:");
		for (int i = 0; i < query.getStatesSize(); i++) {
			line.append(String.format(" %s=%.4f", query.getStateAt(i), query.getMarginalAt(i)));
		}
		return line.toString();
	}
}
