package unbbayes.gui.mebn.extension.protege;

import unbbayes.gui.mebn.plugin.ontology.ExampleFact;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLDataProperty;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.swing.JComponent;
import javax.swing.JMenuBar;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.model.AddAxiom;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.gui.mebn.plugin.ontology.ImportRefusedException;
import unbbayes.gui.mebn.plugin.ontology.ImportedOntology;
import unbbayes.gui.mebn.plugin.ontology.OwlProperty;
import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.protege.Protege41CompatiblePROWL2IO;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/** What the tabs of the MEBN 2.0 editor get from a model that Protégé opened (#2217). The tabs themselves are tested in PR-OWL 2's module. */
public class ProtegeTabsTest {

	private static MultiEntityBayesianNetwork model;

	/** Once, because Protégé takes a while to start, and starts once in a program (#618). */
	@BeforeClass
	public static void open() throws Exception {
		model = Protege41CompatiblePROWL2IO.newInstance().loadMebn(
				new File(ProtegeTabsTest.class.getResource("/VehicleIdentification/VehicleIdentification.owl").toURI()));
	}

	private static OWLOntology ontology() {
		return ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee();
	}

	/** The classes and both languages' names of what plugin.xml adds to the MEBN 2.0 editor. */
	@Test
	public void thePlugInNamesItsTabs() throws Exception {
		String id = "unbbayes.gui.mebn.ontology.protege";
		String descriptor = new String(Files.readAllBytes(new File("plugins/" + id + "/plugin.xml").toPath()), "UTF-8");
		Matcher tabs = Pattern.compile("point-id=\"Editor(?:SideBar)?Tab\" id=\"(\\w+)\">\\s*<parameter id=\"class\" value=\"([^\"]+)\"").matcher(descriptor);
		int found = 0;
		for (; tabs.find(); found++) {
			assertTrue(Class.forName(tabs.group(2)).newInstance() instanceof EditorPanel);
			String english = names("").getProperty(tabs.group(1) + ".name");
			assertNotNull(tabs.group(1), english);
			String portuguese = names("_pt").getProperty(tabs.group(1) + ".name");
			assertNotNull(tabs.group(1), portuguese);
			assertNotEquals(english, portuguese);
		}
		assertEquals(4, found);
	}

	private static Properties names(String language) throws Exception {
		Properties names = new Properties();
		try (InputStream in = ProtegeTabsTest.class.getResourceAsStream("/unbbayes/gui/mebn/ontology/protege/PluginResources" + language + ".properties")) {
			names.load(in);
		}
		return names;
	}

	@Test
	public void theTabsAreForModelsInAnOntologyOnly() {
		assertTrue(new ProtegeTabs.Entities().isFor(model));
		assertTrue(new ProtegeTabs.Imports().isFor(model));
		assertTrue(new ProtegeTabs.PropertiesToNodes().isFor(model));
		assertTrue(new ProtegeTabs.OwlProperties().isFor(model));
		MultiEntityBayesianNetwork plain = new MultiEntityBayesianNetwork("Plain");
		assertFalse(new ProtegeTabs.Entities().isFor(plain));
		assertFalse(new ProtegeTabs.Imports().isFor(plain));
	}

	@Test
	public void propertiesHaveTheirKindAndIcon() {
		List<OwlProperty> properties = ProtegeOntology.of(model).getProperties();
		assertFalse(properties.isEmpty());
		for (OwlProperty property : properties) {
			assertNotNull(property.getName(), property.getIcon());
		}
		assertTrue(properties.stream().anyMatch(one -> one.getKind() == OwlProperty.Kind.OBJECT));
		assertTrue(properties.stream().anyMatch(one -> one.getKind() == OwlProperty.Kind.DATA));
	}

	@Test
	public void aNodesLinkAndItsArgumentsCanBeChanged() {
		ProtegeOntology ontology = ProtegeOntology.of(model);
		ResidentNode node = model.getDomainResidentNodes().stream().filter(one -> !one.getArgumentList().isEmpty()).findFirst().get();
		Argument argument = node.getArgumentList().get(0);
		String before = ontology.getProperty(node);
		Collection<String> subjects = ontology.getSubjectOf(argument);
		Collection<String> objects = ontology.getObjectOf(argument);
		try {
			model.startTrackingChanges();
			ontology.setProperty(node, "http://example.org/a#b");
			assertEquals("http://example.org/a#b", ontology.getProperty(node));
			assertTrue(model.hasUnsavedChanges());
			ontology.setProperty(node, null);
			assertNull(ontology.getProperty(node));
			ontology.clear(argument);
			assertTrue(isEmpty(ontology.getSubjectOf(argument)));
			assertTrue(isEmpty(ontology.getObjectOf(argument)));
		} finally {
			ontology.setProperty(node, before);
			for (String one : subjects == null ? new ArrayList<String>() : subjects) {
				IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(model, argument, IRI.create(one));
			}
			for (String one : objects == null ? new ArrayList<String>() : objects) {
				IRIAwareMultiEntityBayesianNetwork.addObjectToMEBN(model, argument, IRI.create(one));
			}
		}
		assertFalse("as it was", model.hasUnsavedChanges());
	}

	private static boolean isEmpty(Collection<String> some) {
		return some == null || some.isEmpty();
	}

	/** As the panel of a node matches an argument: what was said before goes, whichever side it was. */
	@Test
	public void anArgumentIsTheSubjectOrTheValueAndNotBoth() {
		ProtegeOntology tabs = ProtegeOntology.of(model);
		ResidentNode node = model.getDomainResidentNodes().stream().filter(one -> !one.getArgumentList().isEmpty()).findFirst().get();
		Argument argument = node.getArgumentList().get(0);
		tabs.setSubjectOf(argument, "http://example.org/a#one");
		tabs.setObjectOf(argument, "http://example.org/a#two");
		assertTrue(tabs.getSubjectOf(argument) == null || tabs.getSubjectOf(argument).isEmpty());
		assertEquals("[http://example.org/a#two]", tabs.getObjectOf(argument).toString());
		tabs.setSubjectOf(argument, "http://example.org/a#three");
		assertEquals("[http://example.org/a#three]", tabs.getSubjectOf(argument).toString());
		assertTrue(tabs.getObjectOf(argument) == null || tabs.getObjectOf(argument).isEmpty());
		tabs.clear(argument);
	}

	/** The panel shows one fact of the file when it suggests how an argument fits. */
	@Test
	public void theExampleFactIsTheFirstOne() {
		ProtegeOntology tabs = ProtegeOntology.of(model);
		OWLOntology ontology = ontology();
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLDataFactory factory = manager.getOWLDataFactory();
		OWLObjectProperty carries = factory.getOWLObjectProperty(IRI.create("http://example.org/a#carries"));
		OWLDataProperty weighs = factory.getOWLDataProperty(IRI.create("http://example.org/a#weighs"));
		assertNull(tabs.getExample(carries.getIRI().toString()));
		List<OWLAxiom> facts = new ArrayList<OWLAxiom>();
		for (String truck : new String[] {"b", "a"}) {
			OWLNamedIndividual subject = factory.getOWLNamedIndividual(IRI.create("http://example.org/a#" + truck));
			facts.add(factory.getOWLObjectPropertyAssertionAxiom(carries, subject,
					factory.getOWLNamedIndividual(IRI.create("http://example.org/a#load_" + truck))));
			facts.add(factory.getOWLDataPropertyAssertionAxiom(weighs, subject, 7));
		}
		try {
			facts.forEach(fact -> manager.addAxiom(ontology, fact));
			assertEquals(new ExampleFact("http://example.org/a#a", "http://example.org/a#load_a"), tabs.getExample(carries.getIRI().toString()));
			assertEquals(new ExampleFact("http://example.org/a#a", "7"), tabs.getExample(weighs.getIRI().toString()));
		} finally {
			facts.forEach(fact -> manager.removeAxiom(ontology, fact));
		}
	}

	/** Such as a class that the user adds in <i>OWL 2 entities</i>. */
	@Test
	public void aChangeOfTheOntologyIsHeardAndUnsaved() {
		model.startTrackingChanges();
		assertFalse(model.hasUnsavedChanges());
		int[] heard = {0};
		Runnable listener = () -> heard[0]++;
		ProtegeOntology tabs = ProtegeOntology.of(model);
		tabs.addListener(listener);
		OWLDataFactory factory = ontology().getOWLOntologyManager().getOWLDataFactory();
		AddAxiom add = new AddAxiom(ontology(), factory.getOWLDeclarationAxiom(factory.getOWLClass(IRI.create("http://example.org/a#Ship"))));
		ontology().getOWLOntologyManager().applyChange(add);
		assertEquals(1, heard[0]);
		assertTrue(model.hasUnsavedChanges());
		tabs.removeListener(listener);
		ontology().getOWLOntologyManager().removeAxiom(ontology(), add.getAxiom());
		assertEquals(1, heard[0]);
		assertFalse(model.hasUnsavedChanges());
	}

	/** An individual that the user adds, or a value of one, was lost at closing without a question (#3842). */
	@Test
	public void anIndividualOfTheUserIsUnsavedAndAFindingIsNot() {
		OWLOntologyManager manager = ontology().getOWLOntologyManager();
		OWLDataFactory factory = manager.getOWLDataFactory();
		OWLNamedIndividual mine = factory.getOWLNamedIndividual(IRI.create("http://example.org/a#Mine"));
		Set<OWLAxiom> before = new HashSet<OWLAxiom>(ontology().getAxioms());
		try {
			model.startTrackingChanges();
			for (OWLAxiom axiom : new OWLAxiom[] {factory.getOWLDeclarationAxiom(mine), factory.getOWLClassAssertionAxiom(factory.getOWLThing(), mine),
					factory.getOWLDataPropertyAssertionAxiom(factory.getOWLDataProperty(IRI.create("http://example.org/a#length")), mine, 3)}) {
				assertFalse(model.hasUnsavedChanges());
				manager.addAxiom(ontology(), axiom);
				assertTrue(axiom.toString(), model.hasUnsavedChanges());
				manager.removeAxiom(ontology(), axiom);
			}

			OWLAxiom finding = factory.getOWLClassAssertionAxiom(factory.getOWLThing(), mine);
			IRIAwareMultiEntityBayesianNetwork.noteKnowledgeBaseAxioms(model, ontology(), Collections.singleton(finding));
			manager.addAxiom(ontology(), finding);
			assertFalse("the knowledge base wrote it", model.hasUnsavedChanges());

			OWLAxiom own = ontology().getAxioms().stream().filter(one -> !one.getIndividualsInSignature().isEmpty() && !one.equals(finding)).findFirst().get();
			IRIAwareMultiEntityBayesianNetwork.noteKnowledgeBaseAxioms(model, ontology(), Collections.singleton(own));
			assertFalse(model.hasUnsavedChanges());
			manager.removeAxiom(ontology(), own);
			assertTrue("it was there before the knowledge base wrote it again", model.hasUnsavedChanges());
		} finally {
			for (OWLAxiom axiom : new HashSet<OWLAxiom>(ontology().getAxioms())) {
				if (!before.contains(axiom)) {
					manager.removeAxiom(ontology(), axiom);
				}
			}
			manager.addAxioms(ontology(), before);
		}
		assertFalse("as it was", model.hasUnsavedChanges());
	}

	private static File ontology(File folder, String name) throws Exception {
		File file = new File(folder, name + ".owl");
		file.deleteOnExit();
		Files.write(file.toPath(), ("<?xml version=\"1.0\"?><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
				+ "xmlns:owl=\"http://www.w3.org/2002/07/owl#\"><owl:Ontology rdf:about=\"http://example.org/" + name + "\"/></rdf:RDF>")
				.getBytes("UTF-8"));
		return file;
	}

	private static File folder(String name) throws Exception {
		File folder = Files.createTempDirectory(name).toFile();
		folder.deleteOnExit();
		return folder;
	}

	private static MultiEntityBayesianNetwork savedAndOpened(File file, MultiEntityBayesianNetwork saved) throws Exception {
		file.deleteOnExit();
		Protege41CompatiblePROWL2IO.newInstance().saveMebn(file, saved);
		saved.markSaved(); // as UbfIO2's save does: the model's own individuals were written again
		return Protege41CompatiblePROWL2IO.newInstance().loadMebn(file);
	}

	/** An import from another folder was saved by its address alone, and then the saved model didn't open. */
	@Test
	public void anImportIsThereAgainOrIsRefused() throws Exception {
		File folder = folder("model");
		File saved = new File(folder, "Vehicles.owl");
		MultiEntityBayesianNetwork copy = savedAndOpened(saved, model);
		ProtegeOntology tabs = ProtegeOntology.of(copy);
		List<String> before = addresses(tabs.getOntology());
		File elsewhere = ontology(folder("elsewhere"), "other");
		try {
			tabs.addImport(tabs.getOntology(), elsewhere.toURI());
			fail("it wouldn't be found");
		} catch (ImportRefusedException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(folder.getName()));
		}
		assertEquals(before, addresses(tabs.getOntology()));

		File beside = ontology(folder, "other");
		tabs.addImport(tabs.getOntology(), beside.toURI());
		assertTrue(addresses(tabs.getOntology()).contains("http://example.org/other"));
		copy = savedAndOpened(saved, copy);
		ImportedOntology own = ProtegeOntology.of(copy).getOntology();
		ImportedOntology added = own.getImports().stream().filter(one -> one.getAddress().equals("http://example.org/other")).findFirst().get();
		ProtegeOntology.of(copy).removeImport(own, added);
		assertEquals(before, addresses(own));
	}

	/** Its link was found by the node's name, which had changed. */
	@Test
	public void aRenamedNodeKeepsItsProperty() throws Exception {
		IRI property = IRI.create("http://example.org/a#b");
		File file = new File(folder("renamed"), "Vehicles.owl");
		MultiEntityBayesianNetwork copy = savedAndOpened(file, model);
		ResidentNode node = copy.getDomainResidentNodes().get(0);
		String old = node.getName();
		ProtegeOntology.of(copy).setProperty(node, property.toString());
		node.setName("Renamed");
		assertEquals(property.toString(), ProtegeOntology.of(copy).getProperty(node));
		assertNull("another node with the same name", ProtegeOntology.of(copy).getProperty(new ResidentNode("Renamed", node.getMFrag())));
		copy = savedAndOpened(file, copy);
		assertNull(copy.getDomainResidentNode(old));
		assertEquals(property, IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(copy, copy.getDomainResidentNode("Renamed")));
	}

	private static List<String> addresses(ImportedOntology ontology) {
		return ontology.getImports().stream().map(ImportedOntology::getAddress).sorted().collect(Collectors.toList());
	}

	/** Prot&eacute;g&eacute;'s own window goes into the tab, of the ontology that the model has. */
	@Test
	public void theEntitiesTabShowsProtege() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		EditorContext context = (EditorContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {EditorContext.class},
				(proxy, method, arguments) -> method.getName().equals("getModel") ? model : null);
		OWLOntology before = ontology();
		JComponent[] content = new JComponent[1];
		SwingUtilities.invokeAndWait(() -> content[0] = new ProtegeTabs.Entities().create(context));
		assertTrue(content[0].getComponentCount() > 0);
		SwingUtilities.invokeAndWait(() -> {
			JMenuBar menu = menuBar(content[0]);
			UIManager.put("MenuBarUI", "com.apple.laf.AquaMenuBarUI"); // as FlatLaf does on a Mac
			try {
				if (System.getProperty("os.name").startsWith("Mac")) {
					menu.updateUI(); // as when the user changes the theme
				}
			} finally {
				UIManager.put("MenuBarUI", null);
			}
			menu.setSize(400, 30);
			menu.paint(new BufferedImage(400, 30, BufferedImage.TYPE_INT_RGB).createGraphics()); // threw on a Mac
			assertFalse(menu.getUI().getClass().getName().startsWith("com.apple."));
		});
		assertEquals("the same ontology, so its changes are the model's", before, ontology());
	}

	/** Saving puts a new model in an ontology, and then the tabs are for it. Its ontology isn't one that Prot&eacute;g&eacute; opened. */
	@Test
	public void aNewModelHasTheTabsOnceItIsSaved() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		MultiEntityBayesianNetwork fresh = new MultiEntityBayesianNetwork("Fresh");
		assertFalse(new ProtegeTabs.Entities().isFor(fresh));
		File file = File.createTempFile("fresh", ".owl");
		assertTrue(file.delete()); // as a file that the user names
		file.deleteOnExit();
		Protege41CompatiblePROWL2IO.newInstance().saveMebn(file, fresh);
		assertTrue(new ProtegeTabs.Entities().isFor(fresh));
		assertTrue(new ProtegeTabs.OwlProperties().isFor(fresh));
		assertNotNull(ProtegeOntology.of(fresh).getOntology().getAddress());

		// it isn't of the class that keeps the links, which were lost
		MFrag mfrag = new MFrag("Things_MFrag", fresh);
		fresh.addDomainMFrag(mfrag);
		ResidentNode node = new ResidentNode("Thing", mfrag);
		mfrag.addResidentNode(node);
		fresh.startTrackingChanges();
		assertFalse(fresh.hasUnsavedChanges());
		ProtegeOntology.of(fresh).setProperty(node, "http://example.org/a#b");
		assertTrue("only a link", fresh.hasUnsavedChanges());
		MultiEntityBayesianNetwork again = savedAndOpened(file, fresh);
		assertEquals("http://example.org/a#b", ProtegeOntology.of(again).getProperty(again.getDomainResidentNode("Thing")));

		EditorContext context = (EditorContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {EditorContext.class},
				(proxy, method, arguments) -> method.getName().equals("getModel") ? fresh : null);
		SwingUtilities.invokeAndWait(() -> assertTrue(new ProtegeTabs.Entities().create(context).getComponentCount() > 0));
	}

	private static JMenuBar menuBar(Container parent) {
		for (Component child : parent.getComponents()) {
			JMenuBar found = child instanceof JMenuBar ? (JMenuBar) child : child instanceof Container ? menuBar((Container) child) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
