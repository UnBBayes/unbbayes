package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

import org.junit.Before;
import org.junit.Test;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.parameters.Imports;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/** An observation that the user removes or changes comes out of the ontology, and nothing else does (#4947). */
public class OntologyFollowsObservationsTest {

	private File ubf;
	private MultiEntityBayesianNetwork model;
	private PROWL2KnowledgeBase knowledgeBase;

	@Before
	public void open() throws Exception {
		File folder = Files.createTempDirectory("vehicles").toFile();
		for (File file : new File(getClass().getResource("/VehicleIdentification").toURI()).listFiles()) {
			Files.copy(file.toPath(), new File(folder, file.getName()).toPath());
		}
		ubf = new File(folder, "VehicleIdentification.ubf");
		reopen();
	}

	private void reopen() throws Exception {
		model = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(ubf);
		knowledgeBase = (PROWL2KnowledgeBase) new PROWL2KnowledgeBaseBuilder().buildKB(model, null);
	}

	private void save() {
		controller().saveFindings(null);
	}

	@Test
	public void askingAndSavingKeepsTheFactsOfTheFile() throws Exception {
		Set<String> facts = facts();
		answer();
		answer();
		save();
		reopen();
		answer();
		assertEquals(facts, facts());
	}

	/** The individual of a renamed entity is renamed with it (#5107), so nothing is stated twice or left behind. */
	@Test
	public void aRenamedEntityLeavesNoFactBehind() throws Exception {
		answer();
		Set<String> facts = facts();
		ObjectEntityInstance region = model.getObjectEntityContainer().getEntityInstanceByName("Rgn1");
		controller().renameEntityInstance(region, "North");
		controller().takeOutRemovedFindings();
		save();
		Set<String> renamed = new TreeSet<String>();
		facts.forEach(fact -> renamed.add(fact.replace("#Rgn1>", "#North>")));
		assertEquals("renamed", renamed, facts());
		RandomVariableFinding terrain = finding("TerrainType", "North");
		controller().removeFinding(terrain);
		controller().takeOutRemovedFindings();
		assertEquals("removed after the rename", facts.size() - 1, facts().size());
		controller().addFinding(terrain.getNode(), terrain.getArguments(), terrain.getState());
		save();
		assertEquals("added back", renamed, facts());
		controller().removeFinding(finding("TerrainType", "North"));
		controller().renameEntityInstance(region, "South");
		controller().takeOutRemovedFindings();
		assertEquals("removed, then renamed", facts.size() - 1, facts().size());
		controller().addFinding(terrain.getNode(), terrain.getArguments(), terrain.getState());
		save();
		Set<String> south = new TreeSet<String>();
		facts.forEach(fact -> south.add(fact.replace("#Rgn1>", "#South>")));
		assertEquals("added after the rename", south, facts());
	}

	/** The record isn't emptied: a removal is dealt with once, and what the user states again in the ontology stays. */
	@Test
	public void aFactThatTheUserPutsBackInTheOntologyStays() throws Exception {
		answer();
		Set<String> facts = facts();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		answer();
		answer();
		save();
		assertEquals(facts.size() - 1, facts().size());
		ontology().getOWLOntologyManager().addAxiom(ontology(), stated);
		answer();
		save();
		assertEquals(facts, facts());
	}

	/** As the editor's Undo and Redo do. */
	@Test
	public void removeUndoAndRedoFollowTheModel() throws Exception {
		String before = answer();
		Set<String> facts = facts();
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		controller().removeFinding(terrain);
		String without = answer();
		controller().addFinding(terrain.getNode(), terrain.getArguments(), terrain.getState());
		assertEquals(before, answer());
		save();
		assertEquals(facts, facts());
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		assertEquals(without, answer());
		assertEquals(facts.size() - 1, facts().size());
	}

	/** "Load evidence" after a removal is the way back, also when a question had the fact taken out of the ontology. */
	@Test
	public void loadingEvidenceBringsARemovedObservationBack() throws Exception {
		Set<String> facts = facts();
		controller().loadFindings((File) null);
		int count = model.getDomainResidentNode("TerrainType").getRandomVariableFindingList().size();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		controller().loadFindings((File) null);
		finding("TerrainType", "Rgn1");
		answer();
		assertEquals("without a question in between", facts, facts());
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		controller().loadFindings(FindingsLoad.read(model, knowledgeBase, null), FindingsLoad.Choice.REPLACE); // the new editor
		finding("TerrainType", "Rgn1");
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		answer();
		controller().loadFindings(new File(ubf.getParentFile(), "VehicleIdentification.owl"));
		assertEquals("from the model's own file", count,
				model.getDomainResidentNode("TerrainType").getRandomVariableFindingList().size());
		answer();
		assertEquals(facts.size(), facts().size());
	}

	/** Clear means "answer without them": a question leaves them out, and no save takes them from the file (#5126). */
	@Test
	public void clearedFactsStayInTheFile() throws Exception {
		UbfIO2Simple.getInstance().save(ubf, model); // File > Save writes the definitions its own way
		reopen();
		answer();
		Set<String> facts = facts();
		controller().clearFindings();
		save(); // without a question in between
		assertEquals(facts, facts());
		controller().takeOutRemovedFindings(); // as before a question
		assertTrue(facts().size() < facts.size());
		save();
		assertEquals("Save evidence after a question", facts, facts());
		controller().takeOutRemovedFindings();
		assertTrue("left out again", facts().size() < facts.size());
		UbfIO2Simple.getInstance().save(ubf, model);
		reopen();
		answer();
		assertEquals("File > Save after a question", facts, facts());
	}

	@Test
	public void loadingEvidenceAfterClearBringsEverythingBack() throws Exception {
		String before = answer();
		Set<String> facts = facts();
		int individuals = model.getObjectEntityContainer().getListEntityInstances().size();
		long observations = observations();
		for (boolean asked : new boolean[] { false, true }) {
			controller().clearFindings();
			if (asked) {
				controller().takeOutRemovedFindings();
			}
			controller().loadFindings((File) null);
			assertEquals(individuals, model.getObjectEntityContainer().getListEntityInstances().size());
			assertEquals(observations, observations());
			assertEquals(before, answer());
			assertEquals(facts, facts());
		}
	}

	/** A value observed after Clear replaces the cleared one in the file, and a removal before a Clear still leaves it. */
	@Test
	public void aNewValueWinsOverAClearedOneAndARemovalStays() throws Exception {
		answer();
		Set<String> facts = facts();
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		RandomVariableFinding first = finding("isFirstTimeStep", "T0");
		controller().removeFinding(first);
		controller().clearFindings();
		controller().takeOutRemovedFindings();
		ObjectEntity type = terrain.getArguments()[0].getInstanceOf();
		ObjectEntityInstance region = type.addInstance("Rgn1");
		model.getObjectEntityContainer().addEntityInstance(region);
		controller().takeOutRemovedFindings();
		assertFalse("a cleared fact doesn't count for an entity added again", facts().stream().anyMatch(one -> one.contains("#TerrainType> <") && one.contains("#Rgn1>")));
		Entity other = terrain.getNode().getPossibleValueListIncludingEntityInstances().stream()
				.filter(one -> !one.getName().equals(terrain.getState().getName()) && !one.getName().equals("absurd")).findFirst()
				.get();
		controller().addFinding(terrain.getNode(), new ObjectEntityInstance[] { region }, other);
		save();
		assertEquals("one removed, one changed", facts.size() - 1, facts().size());
		assertNotEquals(facts, facts());
	}

	@Test
	public void aSecondClearTakesNothingFromTheFile() throws Exception {
		answer();
		Set<String> facts = facts();
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		ObjectEntity type = terrain.getArguments()[0].getInstanceOf();
		for (boolean asked : new boolean[] { false, true }) {
			controller().clearFindings();
			ObjectEntityInstance region = type.addInstance("Rgn1");
			model.getObjectEntityContainer().addEntityInstance(region);
			model.getNamesUsed().add("Rgn1");
			Entity other = terrain.getNode().getPossibleValueListIncludingEntityInstances().stream()
					.filter(one -> !one.getName().equals(terrain.getState().getName()) && !one.getName().equals("absurd"))
					.findFirst().get();
			controller().addFinding(terrain.getNode(), new ObjectEntityInstance[] { region }, other);
			if (asked) {
				controller().takeOutRemovedFindings();
			}
			controller().clearFindings();
			save();
			assertEquals(facts, facts());
			controller().loadFindings((File) null);
		}
	}

	/** As the 2.0 editor loads: it reads, the model stays as it was, then the user confirms. */
	@Test
	public void readingEvidenceAfterClearBringsEverythingBack() throws Exception {
		answer();
		int individuals = model.getObjectEntityContainer().getListEntityInstances().size();
		long observations = observations();
		controller().clearFindings();
		controller().takeOutRemovedFindings();
		controller().readFindings(null); // the user cancels
		assertEquals(0, model.getObjectEntityContainer().getListEntityInstances().size());
		assertEquals(0, observations());
		controller().loadFindings(controller().readFindings(null), null);
		assertEquals(individuals, model.getObjectEntityContainer().getListEntityInstances().size());
		assertEquals(observations, observations());
	}

	@Test
	public void individualsOfADeletedTypeStayAway() throws Exception {
		answer();
		ObjectEntity type = finding("TerrainType", "Rgn1").getArguments()[0].getInstanceOf();
		controller().clearFindings();
		model.getObjectEntityContainer().removeEntity(type);
		controller().loadFindings((File) null);
		assertTrue(model.getObjectEntityContainer().getListEntityInstances().stream().noneMatch(one -> one.getInstanceOf() == type));
	}

	@Test
	public void theSameValueClearedTwiceStillDoesNotCount() throws Exception {
		String right = askAfterClearingAndAddingAgain(false);
		reopen();
		assertEquals(right, askAfterClearingAndAddingAgain(true));
	}

	private String askAfterClearingAndAddingAgain(boolean observedAgain) throws Exception {
		answer();
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		ObjectEntity region = terrain.getArguments()[0].getInstanceOf();
		controller().clearFindings();
		controller().takeOutRemovedFindings(); // what a question does first
		if (observedAgain) {
			controller().addFinding(terrain.getNode(), new ObjectEntityInstance[] { add(region, "Rgn1") }, terrain.getState());
			controller().clearFindings();
			controller().takeOutRemovedFindings();
		}
		save();
		RemovedObservations.of(model).takeBackIndividuals(); // all the entities, none of the observations
		return answer();
	}

	/** Deleting an individual that was added again after Clear takes it from the file, as without the Clear. */
	@Test
	public void anIndividualDeletedAfterClearLeavesTheFile() throws Exception {
		answer();
		ObjectEntity region = finding("TerrainType", "Rgn1").getArguments()[0].getInstanceOf();
		controller().clearFindings();
		controller().takeOutRemovedFindings(); // the facts that name it are out of the ontology at this moment
		controller().removeEntityInstance(add(region, "Rgn1"));
		UbfIO2Simple.getInstance().save(ubf, model);
		assertFalse("no fact keeps its name", facts().stream().anyMatch(one -> one.contains("#Rgn1>")));
		reopen();
		answer();
		assertTrue(model.getObjectEntityContainer().getEntityInstanceByName("Rgn1") == null);
	}

	private ObjectEntityInstance add(ObjectEntity type, String name) throws Exception {
		ObjectEntityInstance instance = type.addInstance(name);
		model.getObjectEntityContainer().addEntityInstance(instance);
		model.getNamesUsed().add(name);
		return instance;
	}

	private long observations() {
		return model.getDomainResidentNodes().stream().mapToLong(node -> node.getRandomVariableFindingList().size()).sum();
	}

	/** The record stays with the model, so another knowledge base takes out what was removed under this one. */
	@Test
	public void aRemovalOutlivesAChangeOfKnowledgeBase() throws Exception {
		answer();
		Set<String> facts = facts();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		knowledgeBase = (PROWL2KnowledgeBase) new PROWL2KnowledgeBaseBuilder().buildKB(model, null);
		answer();
		assertEquals(facts.size() - 1, facts().size());
	}

	/** A file from "Save evidence" has the IRI of the model's ontology, and is another ontology all the same. */
	@Test
	public void anEvidenceFileWithTheSameIriIsFollowedOnItsOwn() throws Exception {
		answer();
		int count = facts().size();
		File without = new File(ubf.getParentFile(), "without.owl");
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		controller().saveFindings(without);
		reopen();
		String before = answer();
		save(); // the first ontology states the fact
		controller().emptyFindings();
		controller().loadFindings(without);
		assertEquals(count - 1, facts().size());
		ResidentNode node = model.getDomainResidentNode("TerrainType");
		ObjectEntityInstance region = model.getObjectEntityContainer().getEntityInstanceByName("Rgn1");
		controller().addFinding(node, new ObjectEntityInstance[] { region }, node.getPossibleValueListIncludingEntityInstances()
				.stream().filter(one -> one.getName().equals("VeryRough")).findFirst().get());
		assertEquals(before, answer());
		assertEquals("after a question", count, facts().size());
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		answer();
		assertEquals("after a removal", count - 1, facts().size());
	}

	/** Uncertain evidence is written as "true", so there is nothing to take out of the ontology and nothing to report. */
	@Test
	public void trueReplacedByUncertainEvidenceDoesNotStopAQuestion() throws Exception {
		answer();
		Set<String> facts = facts();
		RandomVariableFinding first = finding("isFirstTimeStep", "T0");
		controller().removeFinding(first);
		SoftEvidenceEntity unsure = new SoftEvidenceEntity("soft evidence", Arrays.asList(0.3f, 0.7f, 0f), false);
		controller().addFinding(first.getNode(), first.getArguments(), unsure);
		controller().takeOutRemovedFindings();
		save();
		assertEquals(facts, facts());
		controller().removeFinding(finding("isFirstTimeStep", "T0"));
		save();
		assertEquals("then removed", facts.size() - 1, facts().size());
	}

	/** As with a yes-or-no node of three or more arguments, whose statements don't say which value it has. */
	@Test
	public void aChangeThatWritesTheSameStatementsIsNotReported() throws Exception {
		answer();
		Set<String> facts = facts();
		RandomVariableFinding was = finding("TerrainType", "Rgn1");
		Set<OWLAxiom> written = Collections.singleton((OWLAxiom) statedTerrain());
		Entity road = was.getNode().getPossibleValueListIncludingEntityInstances().stream()
				.filter(state -> state.getName().equals("Road")).findFirst().get();
		controller().removeFinding(was);
		controller().addFinding(was.getNode(), was.getArguments(), road);
		new OntologyObservations().takeOut(model, RemovedObservations.of(model).get(), UnaryOperator.identity(), finding -> written,
				knowledgeBase.getDefaultOWLReasoner(), () -> {
				});
		assertEquals(facts, facts());
	}

	/** File > Save, with no question and no saved evidence in between: each form of a fact, and only what was removed. */
	@Test
	public void fileSaveLeavesOutARemovedObservation() throws Exception {
		for (String[] observation : new String[][] { { "TerrainType", "Rgn1" }, { "MTI", "Rpt1" }, { "ReportedObject", "Rpt1" } }) {
			reopen();
			answer(); // which reads the observations of the file
			Set<String> facts = observed();
			controller().removeFinding(finding(observation[0], observation[1]));
			fileSave();
			Set<String> left = observed();
			assertTrue(observation[0] + " is left out", left.size() < facts.size() && facts.containsAll(left));
			reopen();
			assertEquals(observation[0] + " in the file", left, observed());
			Files.copy(Paths.get(getClass().getResource("/VehicleIdentification/VehicleIdentification.owl").toURI()),
					new File(ubf.getParentFile(), "VehicleIdentification.owl").toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
	}

	@Test
	public void fileSaveKeepsWhatWasAddedBackAndWhatAnImportStates() throws Exception {
		answer();
		Set<String> facts = observed();
		RandomVariableFinding was = finding("TerrainType", "Rgn1");
		controller().removeFinding(was);
		controller().addFinding(was.getNode(), was.getArguments(), was.getState());
		fileSave();
		assertEquals(facts, observed());
		stateTerrainOnlyInAnImport();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		fileSave();
		assertEquals("the file never had it", facts.size() - 1, observed().size());
	}

	/** The facts about the entities of the situation: File > Save writes the model's own ones again. */
	private Set<String> observed() {
		Set<String> observed = facts();
		observed.removeIf(fact -> fact.contains("<http://www.pr-owl.org/pr-owl"));
		return observed;
	}

	@Test
	public void fileSaveWritesWhatWasAddedBackAfterAnEarlierSave() throws Exception {
		answer();
		Set<String> facts = observed();
		RandomVariableFinding was = finding("TerrainType", "Rgn1");
		controller().removeFinding(was);
		fileSave();
		controller().addFinding(was.getNode(), was.getArguments(), was.getState());
		fileSave();
		assertEquals(facts, observed());
		reopen();
		assertEquals("in the file", facts, observed());
		answer();
		finding("TerrainType", "Rgn1");
	}

	@Test
	public void fileSaveWritesAChangedValue() throws Exception {
		answer();
		RandomVariableFinding was = finding("MTI", "Rpt1");
		Entity other = was.getNode().getPossibleValueListIncludingEntityInstances().stream()
				.filter(state -> state != was.getState() && !state.getName().equals("absurd")).findFirst().get();
		controller().removeFinding(was);
		controller().addFinding(was.getNode(), was.getArguments(), other);
		fileSave();
		reopen();
		answer();
		assertEquals(other.getName(), finding("MTI", "Rpt1").getState().getName());
	}

	/** Each one keeps an index of the ontology and listens to it as long as the model is open. */
	@Test
	public void fileSaveUsesOneKnowledgeBaseForAModel() throws Exception {
		assertSame(PROWL2KnowledgeBase.writerFor(model), PROWL2KnowledgeBase.writerFor(model));
	}

	/** A fact that the user puts back into the ontology by hand, after it was taken out, is theirs: File, Save keeps it. */
	@Test
	public void fileSaveKeepsAFactPutBackByHand() throws Exception {
		answer();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		answer();
		ontology().getOWLOntologyManager().addAxiom(ontology(), stated);
		knowledgeBase.getDefaultOWLReasoner().flush();
		fileSave();
		assertTrue("in memory", ontology().containsAxiom(stated));
		reopen();
		assertTrue("in the file", ontology().containsAxiom(stated));
	}

	/** File, Save takes out too what no question has taken out, and counts it as done: what is put back afterwards stays. */
	@Test
	public void fileSaveKeepsAFactPutBackByHandAfterAnEarlierSave() throws Exception {
		answer();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		fileSave();
		assertFalse("taken out", ontology().containsAxiom(stated));
		ontology().getOWLOntologyManager().addAxiom(ontology(), stated);
		fileSave();
		assertTrue("kept", ontology().containsAxiom(stated));
	}

	private void fileSave() throws Exception {
		UbfIO2Simple.getInstance().saveMebn(ubf, model);
	}

	/** Two observations that the conditions read, unlike TerrainType (#4947). */
	@Test
	public void anObservationAddedBackCountsInTheFirstQuestion() throws Exception {
		for (String[] observation : new String[][] { { "ReportedObject", "Rpt1" }, { "PreviousTime", "T1" } }) {
			String before = ask();
			RandomVariableFinding was = finding(observation[0], observation[1]);
			controller().removeFinding(was);
			try {
				ask();
			} catch (MEBNException e) {
				// without PreviousTime(T1), the model can't be answered
				assertTrue(e.getMessage(), observation[0].equals("PreviousTime"));
			}
			controller().addFinding(was.getNode(), was.getArguments(), was.getState());
			assertEquals(observation[0], before, ask());
		}
	}

	/** As the editors ask. */
	private String ask() throws Exception {
		ModelController controller = controller();
		controller.setSSBNGenerator(new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()));
		MEBNQueryService service = new MEBNQueryService();
		return describe(controller.query(Collections.singletonList(service.createQuery(model, "ObjectType", "Obj1")))
				.getProbabilisticNetwork());
	}

	@Test
	public void loadingAfterClearWorks() throws Exception {
		answer();
		controller().clearFindings();
		controller().loadFindings((File) null); // the entities that Clear took come back with their facts (#5126)
		save();
		assertFalse(model.getDomainResidentNode("TerrainType").getRandomVariableFindingList().isEmpty());
	}

	/** A property with one argument. */
	@Test
	public void aRemovedObservationNoLongerCounts() throws Exception {
		String before = answer();
		Set<String> facts = facts();
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		controller().removeFinding(terrain);
		String without = answer();
		assertNotEquals(before, without);
		reopen();
		ontology().getOWLOntologyManager().removeAxiom(ontology(), statedTerrain()); // as if the file never had it
		assertEquals(without, answer());
		reopen();
		answer();
		RandomVariableFinding again = finding("TerrainType", "Rgn1");
		controller().removeFinding(again);
		assertEquals(without, answer());
		save();
		reopen();
		assertEquals(without, answer());
		assertEquals(facts.size() - 1, facts().size());

		ResidentNode node = model.getDomainResidentNode("TerrainType");
		ObjectEntityInstance region = model.getObjectEntityContainer().getEntityInstanceByName("Rgn1");
		Entity state = node.getPossibleValueListIncludingEntityInstances().stream()
				.filter(one -> one.getName().equals("VeryRough")).findFirst().get();
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { region }, state, model));
		assertEquals("added back", before, answer());
		save();
		reopen();
		assertEquals(before, answer());
	}

	/** "Load evidence" reads the facts of the file before the first question. */
	@Test
	public void anObservationRemovedBeforeTheFirstQuestionStaysRemoved() throws Exception {
		Set<String> facts = facts();
		for (ResidentNode resident : model.getDomainResidentNodes()) {
			knowledgeBase.fillFindings(resident);
		}
		assertEquals("reading changes nothing", facts, facts());
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		controller().removeFinding(terrain);
		answer();
		assertEquals(facts.size() - 1, facts().size());
		assertTrue(terrain.getNode().getRandomVariableFindingList().stream()
				.noneMatch(one -> one.getArguments()[0].getName().endsWith("Rgn1")));
	}

	/** As the new editor does: it shows what the file has, and may be cancelled. */
	@Test
	public void showingTheFactsOfTheFileAndCancellingChangesNothing() throws Exception {
		Set<String> facts = facts();
		FindingsLoad.read(model, knowledgeBase, null);
		answer();
		save();
		assertEquals(facts, facts());
		FindingsLoad.read(model, knowledgeBase, null);
		answer();
		assertEquals("also after the first question", facts, facts());
	}

	@Test
	public void anObservationRemovedAfterALoadStaysRemoved() throws Exception {
		Set<String> facts = facts();
		controller().loadFindings(FindingsLoad.read(model, knowledgeBase, null), FindingsLoad.Choice.REPLACE);
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		controller().removeFinding(terrain);
		answer();
		assertEquals(facts.size() - 1, facts().size());
		assertTrue(terrain.getNode().getRandomVariableFindingList().stream()
				.noneMatch(one -> one.getArguments()[0].getName().endsWith("Rgn1")));
	}

	/** A load keeps one of two values and says that the other was left out: that one stays in the file. */
	@Test
	public void aFactThatALoadLeftOutStays() throws Exception {
		OWLOntology ontology = ontology();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		OWLAxiom second = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLObjectPropertyAssertionAxiom(
				stated.getProperty(), stated.getSubject(), ontology.getOWLOntologyManager().getOWLDataFactory()
						.getOWLNamedIndividual(IRI.create(ontology.getOntologyID().getOntologyIRI() + "#Road")));
		ontology.getOWLOntologyManager().addAxiom(ontology, second);
		knowledgeBase.getDefaultOWLReasoner().flush();
		controller().loadFindings((File) null);
		answer();
		save();
		assertTrue(ontology().containsAxiom(stated));
		assertTrue(ontology().containsAxiom((OWLAxiom) second));
	}

	@Test
	public void aChangedValueThatAnImportedOntologyStatesStopsEveryTime() throws Exception {
		answer();
		stateTerrainOnlyInAnImport();
		RandomVariableFinding was = finding("TerrainType", "Rgn1");
		Entity road = was.getNode().getPossibleValueListIncludingEntityInstances().stream()
				.filter(state -> state.getName().equals("Road")).findFirst().get();
		controller().removeFinding(was);
		was.getNode().addRandomVariableFinding(new RandomVariableFinding(was.getNode(), was.getArguments(), road, model));
		for (int time = 0; time < 2; time++) {
			try {
				answer();
				fail("the old value still holds");
			} catch (IllegalStateException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("old values"));
				assertTrue(e.getMessage(), e.getMessage().contains("TerrainType(Rgn1) = VeryRough"));
			}
		}
		assertEquals("Road", finding("TerrainType", "Rgn1").getState().getName());
	}

	@Test
	public void renamingAnEntityOrANodeKeepsTheCommentsOfTheFile() throws Exception {
		OWLDataFactory factory = ontology().getOWLOntologyManager().getOWLDataFactory();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		OWLAxiom commented = stated.getAnnotatedAxiom(Collections.singleton(
				factory.getOWLAnnotation(factory.getRDFSComment(), factory.getOWLLiteral("seen from the air"))));
		ontology().getOWLOntologyManager().removeAxiom(ontology(), stated);
		ontology().getOWLOntologyManager().addAxiom(ontology(), commented);
		knowledgeBase.getDefaultOWLReasoner().flush();
		answer();
		model.getObjectEntityContainer().getEntityInstanceByName("Rgn1").setName("North");
		model.getDomainResidentNode("TerrainType").setName("GroundType");
		save();
		// the individual is renamed with its entity (#5107), and the comment stays on what is said about it
		assertTrue(ontology().getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION).stream()
				.anyMatch(axiom -> axiom.toString().contains("#North>") && axiom.toString().contains("seen from the air")));
	}

	@Test
	public void deletingANodeKeepsItsFacts() throws Exception {
		answer();
		Set<String> facts = facts();
		model.getDomainResidentNode("MTI").delete();
		save();
		assertEquals(facts, facts());
	}

	@Test
	public void clearingEverythingBringsNoObservationBackOnARemovedEntity() throws Exception {
		answer();
		stateTerrainOnlyInAnImport();
		controller().clearFindings();
		try {
			save();
			fail("the imported fact still holds");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("TerrainType(Rgn1) = VeryRough"));
		}
		assertTrue(model.getDomainResidentNode("TerrainType").getRandomVariableFindingList().isEmpty());
		save();
	}

	@Test
	public void aLongListOfObservationsIsCut() {
		assertEquals("a; b; c; d; e; f", OntologyObservations.list(Arrays.asList("a", "b", "c", "d", "e", "f")));
		Locale locale = Locale.getDefault();
		try {
			Locale.setDefault(Locale.ENGLISH);
			assertEquals("a; b; c; d; e; and 2 more", OntologyObservations.list(Arrays.asList("a", "b", "c", "d", "e", "f", "g")));
		} finally {
			Locale.setDefault(locale);
		}
	}

	/** One written as a group of statements, under a name that isn't the one the knowledge base gives. */
	@Test
	public void aChangedObservationWithMoreArgumentsIsSavedOnce() throws Exception {
		answer();
		int count = model.getDomainResidentNode("MTI").getRandomVariableFindingList().size();
		RandomVariableFinding was = finding("MTI", "Rpt1", "T0");
		Entity fast = was.getNode().getPossibleValueListIncludingEntityInstances().stream()
				.filter(state -> state.getName().equals("Fast")).findFirst().get();
		controller().removeFinding(was);
		was.getNode().addRandomVariableFinding(new RandomVariableFinding(was.getNode(), was.getArguments(), fast, model));
		String changed = answer();
		save();
		reopen();
		assertEquals(changed, answer());
		assertEquals(count, model.getDomainResidentNode("MTI").getRandomVariableFindingList().size());
		assertEquals("Fast", finding("MTI", "Rpt1", "T0").getState().getName());
	}

	/** A true-or-false property. */
	@Test
	public void aRemovedTrueOrFalseObservationStaysRemoved() throws Exception {
		answer();
		RandomVariableFinding first = finding("isFirstTimeStep", "T2");
		controller().removeFinding(first);
		save();
		reopen();
		answer();
		assertTrue(model.getDomainResidentNode("isFirstTimeStep").getRandomVariableFindingList().stream()
				.noneMatch(one -> one.getArguments()[0].getName().endsWith("T2")));
	}

	/** A fact that the knowledge base doesn't read, here a negative one, is the user's and stays. */
	@Test
	public void removingEverythingLeavesWhatWasNeverRead() throws Exception {
		answer();
		controller().clearFindings();
		save();
		assertTrue(ontology().getAxioms(AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION).size() > 0);
	}

	@Test
	public void anObservationStatedInAnImportedOntologyIsSaidToCount() throws Exception {
		answer();
		stateTerrainOnlyInAnImport();
		assertSaidToCount();
	}

	private void stateTerrainOnlyInAnImport() throws Exception {
		OWLOntologyManager manager = ontology().getOWLOntologyManager();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		IRI imported = IRI.create("http://example.org/terrain");
		manager.addAxiom(manager.createOntology(imported), stated);
		manager.applyChange(new AddImport(ontology(), manager.getOWLDataFactory().getOWLImportsDeclaration(imported)));
		manager.removeAxiom(ontology(), stated);
	}

	@Test
	public void anObservationThatStillFollowsIsSaidToCount() throws Exception {
		answer();
		OWLOntology ontology = ontology();
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		OWLObjectProperty seen = factory.getOWLObjectProperty(IRI.create(ontology.getOntologyID().getOntologyIRI() + "#isTerrainOf"));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLInverseObjectPropertiesAxiom(seen, stated.getProperty()));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(seen, stated.getObject(), stated.getSubject()));
		knowledgeBase.getDefaultOWLReasoner().flush();
		assertSaidToCount();
	}

	/** File, Save asks no reasoner, so the question after it still has to say so. */
	@Test
	public void anObservationThatStillFollowsIsSaidToCountAfterFileSave() throws Exception {
		answer();
		OWLOntology ontology = ontology();
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		OWLObjectProperty seen = factory.getOWLObjectProperty(IRI.create(ontology.getOntologyID().getOntologyIRI() + "#isTerrainOf"));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLInverseObjectPropertiesAxiom(seen, stated.getProperty()));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(seen, stated.getObject(), stated.getSubject()));
		knowledgeBase.getDefaultOWLReasoner().flush();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		fileSave();
		assertQuestionSaysItCounts();
	}

	private void assertSaidToCount() throws Exception {
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		assertQuestionSaysItCounts();
	}

	private void assertQuestionSaysItCounts() throws Exception {
		try {
			answer();
			fail("the observation still holds");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("TerrainType(Rgn1) = VeryRough"));
		}
		finding("TerrainType", "Rgn1"); // it is back in the model
		answer();
	}

	private OWLObjectPropertyAssertionAxiom statedTerrain() {
		return ontology().getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION).stream()
				.filter(axiom -> axiom.toString().contains("#TerrainType>") && axiom.getSubject().toString().contains("Rgn1"))
				.findFirst().get();
	}

	/** This model has individuals called not, and and or: MEBN's own knowledge base takes a false observation anyway. */
	@Test
	public void mebnsOwnKnowledgeBaseTakesAFalseObservation() throws Exception {
		unbbayes.prs.mebn.kb.powerloom.PowerLoomKB own = unbbayes.prs.mebn.kb.powerloom.PowerLoomKB.getNewInstanceKB();
		own.createGenerativeKnowledgeBase(model);
		for (ObjectEntityInstance instance : model.getObjectEntityContainer().getListEntityInstances()) {
			own.insertEntityInstance(instance);
		}
		ResidentNode node = model.getDomainResidentNode("isFirstTimeStep");
		own.insertRandomVariableFinding(new unbbayes.prs.mebn.RandomVariableFinding(node,
				new ObjectEntityInstance[] { model.getObjectEntityContainer().getEntityInstanceByName("T1") },
				model.getBooleanStatesEntityContainer().getFalseStateEntity(), model));
	}

	private ModelController controller() {
		ModelController controller = new ModelController(model);
		controller.setKnowledgeBase(knowledgeBase);
		return controller;
	}

	private OWLOntology ontology() {
		return knowledgeBase.getDefaultOWLReasoner().getRootOntology();
	}

	/** The statements about individuals, without the names that the knowledge base gives to a group of them. */
	private Set<String> facts() {
		Set<String> facts = new TreeSet<String>();
		for (OWLAxiom axiom : ontology().getABoxAxioms(Imports.EXCLUDED)) {
			if (axiom.getAxiomType() == AxiomType.OBJECT_PROPERTY_ASSERTION
					|| axiom.getAxiomType() == AxiomType.DATA_PROPERTY_ASSERTION
					|| axiom.getAxiomType() == AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION) {
				if (!axiom.toString().contains("hasUID")) {
					facts.add(axiom.toString());
				}
			}
		}
		return facts;
	}

	private RandomVariableFinding finding(String node, String... arguments) {
		return model.getDomainResidentNode(node).getRandomVariableFindingList().stream().filter(finding -> {
			for (int i = 0; i < arguments.length; i++) {
				if (!finding.getArguments()[i].getName().endsWith(arguments[i])) {
					return false;
				}
			}
			return true;
		}).findFirst().get();
	}

	/** The marginal of ObjectType(Obj1), with the nodes it was found with. */
	private String answer() throws Exception {
		controller().takeOutRemovedFindings(); // as the editors do before a question
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		ProbabilisticNetwork net = service.executeQuery(model, knowledgeBase,
				new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()),
				Collections.singletonList(service.createQuery(model, "ObjectType", "Obj1"))).getProbabilisticNetwork();
		return describe(net);
	}

	private String describe(ProbabilisticNetwork net) {
		ProbabilisticNode query = (ProbabilisticNode) net.getNode("ObjectType__Obj1");
		StringBuilder line = new StringBuilder(net.getNodes().size() + " nodes:");
		for (int i = 0; i < query.getStatesSize(); i++) {
			line.append(String.format(" %s=%.4f", query.getStateAt(i), query.getMarginalAt(i)));
		}
		return line.toString();
	}
}
