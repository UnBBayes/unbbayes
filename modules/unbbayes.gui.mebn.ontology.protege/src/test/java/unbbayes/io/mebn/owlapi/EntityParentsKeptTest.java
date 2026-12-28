package unbbayes.io.mebn.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.util.SimpleIRIMapper;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO2;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ontology.owlapi.OWLAPIObjectEntityContainer;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;

/**
 * The entities of a model have the same parents after it is saved with PR-OWL 2 and opened, whatever the file and its folder are
 * called (#3598). Before, the parents could be lost without a word, and an entity that was renamed or removed came back.
 */
public class EntityParentsKeptTest {

	/** The name and the folder decided whether a parent was lost, so the tests run with several of both. */
	private static final String[] FILES = {"a/hier-old.owl", "a/hier-new.owl", "My models/a.owl", "My models/3 cars.owl",
			"deep/er/Truck.owl", "deep/er/hier-old.owl", "a/x(2).owl", "2024 plan.owl"};

	private static final String SAVED = "{Pickup=[Truck], Place=[Thing], Truck=[Vehicle], Vehicle=[Thing]}";

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private final List<File> files = new ArrayList<File>();

	@Before
	public void chooseFiles() {
		for (String name : FILES) {
			File file = new File(temporary.getRoot(), name);
			file.getParentFile().mkdirs();
			files.add(file);
		}
	}

	private static OWLAPICompatiblePROWL2IO io() {
		return (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
	}

	private static MultiEntityBayesianNetwork open(File file) throws Exception {
		return io().loadMebn(file);
	}

	private static ObjectEntity entity(MultiEntityBayesianNetwork mebn, String name) {
		return mebn.getObjectEntityContainer().getObjectEntityByName(name);
	}

	/** Makes an entity as the MEBN window does: first with a name of its own, which the user then changes. */
	private static ObjectEntity add(MultiEntityBayesianNetwork mebn, String name, ObjectEntity parent) throws Exception {
		ModelController edits = new ModelController(mebn);
		ObjectEntity entity = edits.createObjectEntity(parent);
		edits.renameObjectEntity(entity, name);
		return entity;
	}

	/** Vehicle, Truck below it, Pickup below Truck, and Place; every vehicle has a speed. */
	private static MultiEntityBayesianNetwork newModel() throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Vehicles");
		ObjectEntity vehicle = add(mebn, "Vehicle", null);
		ObjectEntity truck = add(mebn, "Truck", vehicle);
		add(mebn, "Pickup", truck);
		add(mebn, "Place", null);
		ModelController edits = new ModelController(mebn);
		edits.createEntityInstance(vehicle, "V1");
		edits.createEntityInstance(truck, "T1");
		MFrag mFrag = new MFrag("Speed_MFrag", mebn);
		mebn.addDomainMFrag(mFrag);
		OrdinaryVariable variable = new OrdinaryVariable("v", vehicle.getType(), mFrag);
		mFrag.addOrdinaryVariable(variable);
		ResidentNode speed = new ResidentNode("Speed", mFrag);
		mFrag.addResidentNode(speed);
		speed.addArgument(variable, true);
		edits.addPossibleValue(speed, "Slow");
		edits.addPossibleValue(speed, "Fast");
		speed.setTableFunction("[ Slow = 0.7, Fast = 0.3 ]");
		return mebn;
	}

	/** Every entity with its parents, in alphabetical order, without the root. */
	private static String parents(MultiEntityBayesianNetwork mebn) {
		Map<String, TreeSet<String>> all = new TreeMap<String, TreeSet<String>>();
		ObjectEntityContainer entities = mebn.getObjectEntityContainer();
		for (ObjectEntity entity : entities.getListEntity()) {
			TreeSet<String> names = new TreeSet<String>();
			for (ObjectEntity parent : entities.getParentsOfObjectEntity(entity)) {
				names.add(parent.getName());
			}
			all.put(entity.getName(), names);
		}
		all.remove(entities.getRootObjectEntity().getName());
		return all.toString();
	}

	private static OWLOntology read(File file) throws Exception {
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		manager.addIRIMapper(new SimpleIRIMapper(IRI.create("http://www.pr-owl.org/pr-owl2.owl"),
				IRI.create(new File("pr-owl/pr-owl2.owl"))));
		return manager.loadOntologyFromOntologyDocument(file);
	}

	/** The names of the classes in the file, one for each address: an entity with two classes is there twice. */
	private static String classes(File file) throws Exception {
		List<String> names = new ArrayList<String>();
		for (OWLClass one : read(file).getClassesInSignature()) {
			if (!one.isOWLThing() && !one.getIRI().toString().startsWith("http://www.pr-owl.org/")) {
				names.add(one.getIRI().toString().replaceAll(".*#", ""));
			}
		}
		Collections.sort(names);
		return names.toString();
	}

	@Test
	public void aNewModelKeepsTheParents() throws Exception {
		for (File file : files) {
			MultiEntityBayesianNetwork mebn = newModel();
			for (int save = 1; save <= 2; save++) { // the second save starts with the ontology of the first
				io().saveMebn(file, mebn);
				assertEquals(file + ", save " + save, SAVED, parents(open(file)));
				assertEquals(file + ", save " + save, "[Pickup, Place, Truck, Vehicle]", classes(file));
			}
		}
	}

	@Test
	public void anEntityAddedToASavedOrOpenedModelKeepsItsParent() throws Exception {
		for (File file : files) {
			for (boolean opened : new boolean[] {false, true}) {
				MultiEntityBayesianNetwork mebn = saved(file, opened);
				add(mebn, "Van", entity(mebn, "Truck"));
				add(mebn, "Ferry", add(mebn, "Boat", null));
				io().saveMebn(file, mebn);
				assertEquals(file + ", opened: " + opened, "{Boat=[Thing], Ferry=[Boat], Pickup=[Truck], Place=[Thing], "
						+ "Truck=[Vehicle], Van=[Truck], Vehicle=[Thing]}", parents(open(file)));
				assertEquals("[Boat, Ferry, Pickup, Place, Truck, Van, Vehicle]", classes(file));
			}
		}
	}

	private static MultiEntityBayesianNetwork saved(File file, boolean opened) throws Exception {
		MultiEntityBayesianNetwork mebn = newModel();
		io().saveMebn(file, mebn);
		return opened ? open(file) : mebn;
	}

	@Test
	public void aRenamedEntityKeepsItsNewName() throws Exception {
		for (boolean opened : new boolean[] {false, true}) {
			File file = files.get(0);
			MultiEntityBayesianNetwork mebn = saved(file, opened);
			new ModelController(mebn).renameObjectEntity(entity(mebn, "Truck"), "Lorry");
			add(mebn, "Truck", entity(mebn, "Place")); // the old name is free again
			io().saveMebn(file, mebn);
			MultiEntityBayesianNetwork after = open(file);
			assertEquals("{Lorry=[Vehicle], Pickup=[Lorry], Place=[Thing], Truck=[Place], Vehicle=[Thing]}", parents(after));
			assertEquals("[Lorry, Pickup, Place, Truck, Vehicle]", classes(file));
			assertEquals("T1 is still a lorry", 1, entity(after, "Lorry").getInstanceList().size());
		}
	}

	/** An entity is removed with those below it, as in the window. */
	@Test
	public void aRemovedEntityStaysAway() throws Exception {
		for (boolean opened : new boolean[] {false, true}) {
			File file = files.get(1);
			MultiEntityBayesianNetwork mebn = saved(file, opened);
			new ModelController(mebn).removeObjectEntity(entity(mebn, "Truck"));
			io().saveMebn(file, mebn);
			assertEquals("{Place=[Thing], Vehicle=[Thing]}", parents(open(file)));
			assertEquals("[Place, Vehicle]", classes(file));
		}
	}

	/** The old PR-OWL 2 plug-in wrote two classes for each entity. The parents are in the file, so they come back. */
	@Test
	public void aFileOfAnOlderVersionGetsItsParentsBack() throws Exception {
		for (File file : files) {
			io().saveMebn(file, newModel());
			divideAsTheOldVersionDid(file);
			assertEquals("the old file", "[Pickup, Pickup, Place, Truck, Truck, Vehicle, Vehicle]", classes(file));
			File moved = new File(temporary.getRoot(), "Moved and renamed.owl"); // the addresses inside are still the old ones
			assertTrue(moved.delete() || !moved.exists());
			assertTrue(file.renameTo(moved));
			MultiEntityBayesianNetwork mebn = open(moved);
			assertEquals(file.toString(), SAVED, parents(mebn));
			assertEquals(1, entity(mebn, "Truck").getInstanceList().size());
			io().saveMebn(moved, mebn);
			assertEquals(file.toString(), "[Pickup, Place, Truck, Vehicle]", classes(moved));
			assertEquals(file.toString(), SAVED, parents(open(moved)));
		}
	}

	/** The address that the old version gave its classes. It is made here by hand, because OWL API's versions cut addresses differently. */
	private static String oldStart(OWLOntology ontology) {
		String address = ontology.getOntologyID().getOntologyIRI().toString();
		return address.substring(0, address.lastIndexOf('/') + 1) + "#";
	}

	/** Moves the parents to classes whose address has no file name, which is what is in the old files. */
	private static void divideAsTheOldVersionDid(File file) throws Exception {
		OWLOntology ontology = read(file);
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLDataFactory factory = manager.getOWLDataFactory();
		String address = ontology.getOntologyID().getOntologyIRI().toString();
		String old = oldStart(ontology);
		for (String[] pair : new String[][] {{"Truck", "Vehicle"}, {"Pickup", "Truck"}}) {
			OWLClass child = factory.getOWLClass(IRI.create(address + "#" + pair[0]));
			manager.removeAxiom(ontology, factory.getOWLSubClassOfAxiom(child, factory.getOWLClass(IRI.create(address + "#" + pair[1]))));
			manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(child, factory.getOWLThing()));
			manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(factory.getOWLClass(IRI.create(old + pair[0])),
					factory.getOWLClass(IRI.create(old + pair[1]))));
		}
		manager.addAxiom(ontology, factory.getOWLSubClassOfAxiom(factory.getOWLClass(IRI.create(address + "#Vehicle")),
				factory.getOWLThing()));
		manager.saveOntology(ontology, IRI.create(file));
	}

	/** The window opens a .ubf, whose .owl Protégé reads: the parents of an old file come back there too. */
	@Test
	public void theWindowsFileKeepsTheParents() throws Exception {
		File ubf = new File(temporary.getRoot(), "My vehicles.ubf");
		File owl = new File(temporary.getRoot(), "My vehicles.owl");
		UbfIO2.getInstance().saveMebn(ubf, newModel());
		assertEquals("[Pickup, Place, Truck, Vehicle]", classes(owl));
		assertEquals(SAVED, parents(UbfIO2.getInstance().loadMebn(ubf)));
		divideAsTheOldVersionDid(owl);
		assertEquals(SAVED, parents(UbfIO2.getInstance().loadMebn(ubf)));
	}

	/** Only a class that has a second one is changed: another one may be somebody's own. */
	@Test
	public void aClassWithoutASecondOneIsLeftAlone() throws Exception {
		File file = files.get(0);
		io().saveMebn(file, newModel());
		OWLOntology ontology = read(file);
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		OWLClass alone = factory.getOWLClass(IRI.create(oldStart(ontology) + "Alone"));
		ontology.getOWLOntologyManager().addAxiom(ontology, factory.getOWLSubClassOfAxiom(alone, factory.getOWLThing()));
		int axioms = ontology.getAxiomCount();
		OWLAPIObjectEntityContainer.joinDividedClasses(ontology);
		assertEquals(axioms, ontology.getAxiomCount());
		assertTrue(ontology.containsClassInSignature(alone.getIRI()));
	}

	/** The nodes use Vehicle, and T1 is a truck. */
	@Test
	public void aQuestionHasTheSameAnswer() throws Exception {
		File file = files.get(2);
		MultiEntityBayesianNetwork mebn = newModel();
		String[] before = {ask(mebn, "V1"), ask(mebn, "T1")};
		io().saveMebn(file, mebn);
		MultiEntityBayesianNetwork after = open(file);
		assertEquals("Speed__T1 Fast=0.3000 Slow=0.7000", before[1]);
		assertEquals(before[0], ask(after, "V1"));
		assertEquals(before[1], ask(after, "T1"));
	}

	/** The nodes of the answer with their probabilities, without the state absurd, which only an opened model has (always 0). */
	private static String ask(MultiEntityBayesianNetwork mebn, String vehicle) throws Exception {
		ModelController model = new ModelController(mebn);
		model.setPolymorphismEnabled(true);
		ProbabilisticNetwork network = model.query(Collections.singletonList(
				new MEBNQueryService().createQuery(mebn, "Speed", vehicle))).getProbabilisticNetwork();
		StringBuilder answer = new StringBuilder();
		for (Node node : network.getNodes()) {
			answer.append(node.getName());
			for (int state = 0; state < node.getStatesSize(); state++) {
				if (!"absurd".equals(node.getStateAt(state))) {
					answer.append(String.format(Locale.ROOT, " %s=%.4f", node.getStateAt(state),
							((ProbabilisticNode) node).getMarginalAt(state)));
				}
			}
		}
		return answer.toString();
	}
}
