package unbbayes.io.mebn.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.LoadWarning;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;

/**
 * A PR-OWL 2 model with a class whose parent class never becomes an entity opens: the reader used to put the class back
 * at the end of its list for ever, and UnBBayes froze (#3333). None of these models has decisions.
 */
public class ClassWithoutItsParentTest {

	/** Without the fix the reader never ends. A model opens in a few seconds. */
	private static final long TIME_LIMIT = 40000;

	private static final String PROWL2 = "http://www.pr-owl.org/pr-owl2.owl";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();

	/** The MEBN window can make such a model: an entity with the name of an MFrag, and one below it. */
	@Test(timeout = TIME_LIMIT)
	public void parentWithTheNameOfAnMFrag() throws Exception {
		MultiEntityBayesianNetwork mebn = open(subclass("#FastThing", "#Speed_MFrag"));
		ObjectEntityContainer entities = mebn.getObjectEntityContainer();
		assertNotNull(mebn.getMFragByName("Speed_MFrag"));
		assertTrue(entities.getParentsOfObjectEntity(entities.getObjectEntityByName("FastThing"))
				.contains(entities.getObjectEntityByName("Speed_MFrag")));
		assertEquals(Collections.emptyList(), warnings());
	}

	/** Such a model keeps both the entities and the MFrag with its nodes when it is saved and opened again. */
	@Test(timeout = TIME_LIMIT)
	public void theNameOfAnMFragSurvivesASave() throws Exception {
		MultiEntityBayesianNetwork before = open(subclass("#FastThing", "#Speed_MFrag"));
		File saved = new File(folder.getRoot(), "saved.owl");
		io.saveMebn(saved, before);
		io.setLastOWLOntology(null);
		io.setLastOWLReasoner(null);
		MultiEntityBayesianNetwork after = io.loadMebn(saved);
		assertEquals(describe(before), describe(after));
		assertTrue(describe(after).contains("FastThing below [Speed_MFrag"));
		assertTrue(describe(after).contains("MFrag Speed_MFrag: ["));
	}

	/** Every entity with its parents and every MFrag with its nodes, in alphabetical order. */
	private static String describe(MultiEntityBayesianNetwork mebn) {
		TreeSet<String> lines = new TreeSet<String>();
		ObjectEntityContainer entities = mebn.getObjectEntityContainer();
		for (ObjectEntity entity : entities.getListEntity()) {
			TreeSet<String> parents = new TreeSet<String>();
			for (ObjectEntity parent : entities.getParentsOfObjectEntity(entity)) {
				parents.add(parent.getName());
			}
			lines.add(entity.getName() + " below " + parents);
		}
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			TreeSet<String> nodes = new TreeSet<String>();
			for (Node node : mfrag.getNodes()) {
				nodes.add(node.getClass().getSimpleName() + " " + node.getName());
			}
			lines.add("MFrag " + mfrag.getName() + ": " + nodes);
		}
		return String.join("\n", lines);
	}

	/** The parents of the classes go round in a circle, and the reader has no reasoner that would notice it. */
	@Test(timeout = TIME_LIMIT)
	public void parentsInACircle() throws Exception {
		io.setToInitializeReasoner(false);
		ObjectEntityContainer entities = open(subclass("#A1", "#A2") + subclass("#A2", "#A3") + subclass("#A3", "#A1"))
				.getObjectEntityContainer();
		for (String name : new String[] { "A1", "A2", "A3" }) {
			assertNotNull(name, entities.getObjectEntityByName(name));
		}
		assertEquals("one of them is read without its parent", 1, io.getLoadWarnings().size());
	}

	/** Two classes are each below the other: the reasoner finds that they are the same, and a message names both. */
	@Test(timeout = TIME_LIMIT)
	public void twoClassesBelowEachOther() throws Exception {
		useTheReasoner();
		ObjectEntityContainer entities = open(subclass("#A1", "#A2") + subclass("#A2", "#A1")).getObjectEntityContainer();
		assertNotNull(entities.getObjectEntityByName("A1"));
		assertNotNull(entities.getObjectEntityByName("A2"));
		assertOneMessageNames("A1, A2");
	}

	/** One message for the whole circle, and none for the class below it, which keeps its parent. */
	@Test(timeout = TIME_LIMIT)
	public void aCircleOfThreeAndAClassBelowIt() throws Exception {
		useTheReasoner();
		ObjectEntityContainer entities = open(subclass("#A1", "#A2") + subclass("#A2", "#A3") + subclass("#A3", "#A1")
				+ subclass("#B", "#A2")).getObjectEntityContainer();
		assertOneMessageNames("A1, A2, A3");
		TreeSet<String> parents = new TreeSet<String>();
		for (ObjectEntity parent : entities.getParentsOfObjectEntity(entities.getObjectEntityByName("B"))) {
			parents.add(parent.getName());
		}
		assertTrue(parents.toString(), parents.contains("A1") || parents.contains("A2") || parents.contains("A3"));
	}

	/** UnBBayes reads with HermiT. An assertion of its own fails on valid models, and assertions are only on in tests. */
	private void useTheReasoner() {
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader()
				.setClassAssertionStatus(org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		io.setToInitializeReasoner(true);
	}

	private void assertOneMessageNames(String types) {
		assertEquals(1, io.getLoadWarnings().size());
		assertEquals(ReadingWarnings.SAME_TYPE, io.getLoadWarnings().get(0).getCode());
		assertTrue(io.getLoadWarnings().get(0).getMessage(), io.getLoadWarnings().get(0).getMessage().contains(": " + types + "."));
	}

	/** The reader of PR-OWL 1 models, which is the one above, has a loop of its own. */
	@Test(timeout = TIME_LIMIT)
	public void theReaderAboveEndsToo() throws Exception {
		io.setToInitializeReasoner(false);
		open(subclass("#FastThing", "#Speed_MFrag") + subclass("#OwnNode", PROWL2 + "#DomainResidentNode")
				+ subclass("#A1", "#A2") + subclass("#A2", "#A1"));
		MultiEntityBayesianNetwork mebn = IRIAwareMultiEntityBayesianNetwork.getInstance("again");
		mebn.getNamesUsed().add("Speed_MFrag");
		new OWLAPICompatiblePROWLIO() {
			void read() {
				setNonPROWLClassExtractor(io.getNonPROWLClassExtractor());
				setLastOWLOntology(io.getLastOWLOntology());
				setLastOWLReasoner(io.getLastOWLReasoner());
				loadObjectEntity(io.getLastOWLOntology(), mebn);
			}
		}.read();
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("FastThing"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("OwnNode"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("A1"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("A2"));
	}

	/** With the reasoner, the reader above names the classes of a circle too. */
	@Test(timeout = TIME_LIMIT)
	public void theReaderAboveNamesThemToo() throws Exception {
		useTheReasoner();
		open(subclass("#A1", "#A2") + subclass("#A2", "#A1"));
		MultiEntityBayesianNetwork mebn = IRIAwareMultiEntityBayesianNetwork.getInstance("again");
		OWLAPICompatiblePROWLIO above = new OWLAPICompatiblePROWLIO();
		above.setNonPROWLClassExtractor(io.getNonPROWLClassExtractor());
		above.setLastOWLOntology(io.getLastOWLOntology());
		above.setLastOWLReasoner(io.getLastOWLReasoner());
		above.loadObjectEntity(io.getLastOWLOntology(), mebn);
		assertEquals(1, above.getLoadWarnings().size());
		assertTrue(above.getLoadWarnings().get(0).getMessage().contains(": A1, A2."));
	}

	/** The parent is a class of PR-OWL 2 itself, which is never an entity. */
	@Test(timeout = TIME_LIMIT)
	public void parentFromPrOwl() throws Exception {
		ObjectEntityContainer entities = open(subclass("#OwnNode", PROWL2 + "#DomainResidentNode")).getObjectEntityContainer();
		assertNotNull(entities.getObjectEntityByName("OwnNode"));
		assertEquals(Collections.emptyList(), warnings());
	}

	/** What the sample has without the added classes stays as it was. */
	@Test(timeout = TIME_LIMIT)
	public void theRestOfTheModelIsTheSame() throws Exception {
		MultiEntityBayesianNetwork before = open("");
		assertEquals("an ordinary model has no warnings", Collections.emptyList(), warnings());
		MultiEntityBayesianNetwork after = open(subclass("#FastThing", "#Region"));
		assertEquals(before.getMFragCount(), after.getMFragCount());
		assertEquals(before.getObjectEntityContainer().getListEntity().size() + 1,
				after.getObjectEntityContainer().getListEntity().size());
	}

	/** The code and the first name of each warning. */
	private List<String> warnings() {
		List<String> found = new ArrayList<String>();
		for (LoadWarning warning : io.getLoadWarnings()) {
			String name = warning.getMessage().replaceFirst("^(The type|O tipo) (\\S+) .*", "$2");
			found.add(warning.getCode() + " " + name);
		}
		return found;
	}

	private static String subclass(String child, String parent) {
		return "<Declaration><Class IRI=\"" + child + "\"/></Declaration>\n<Declaration><Class IRI=\"" + parent
				+ "\"/></Declaration>\n<SubClassOf><Class IRI=\"" + child + "\"/><Class IRI=\"" + parent
				+ "\"/></SubClassOf>\n";
	}

	/** @param axioms added to the sample model, in OWL/XML */
	private MultiEntityBayesianNetwork open(String axioms) throws Exception {
		File sample = new File(getClass()
				.getResource("/VehicleIdentificationTBox/VehicleIdentificationTBoxHierarchySample.owl").toURI());
		String text = new String(Files.readAllBytes(sample.toPath()), StandardCharsets.UTF_8);
		assertTrue(text.contains("</Ontology>"));
		File file = folder.newFile();
		Files.write(file.toPath(), text.replace("</Ontology>", axioms + "</Ontology>").getBytes(StandardCharsets.UTF_8));
		io.setLastOWLOntology(null);
		io.setLastOWLReasoner(null);
		return io.loadMebn(file);
	}
}
