package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.LoadWarning;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;

/** As the test of the same name in the PR-OWL 2 plug-in: a class whose parent never becomes an entity doesn't freeze the reader (#3333). */
public class ClassWithoutItsParentTest {

	/** Without the fix the reader never ends. A model opens in a few seconds. */
	private static final long TIME_LIMIT = 40000;

	private static final String DECISION = "http://www.pr-owl.org/pr-owl-decision.owl";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();

	/** The MEBN window can make such a model: an entity with the name of an MFrag, and one below it. */
	@Test(timeout = TIME_LIMIT)
	public void parentWithTheNameOfAnMFrag() throws Exception {
		ObjectEntityContainer entities = open(subclass("#FastThing", "#Speed_MFrag"));
		assertTrue(entities.getParentsOfObjectEntity(entities.getObjectEntityByName("FastThing"))
				.contains(entities.getObjectEntityByName("Speed_MFrag")));
		assertEquals(Collections.emptyList(), codes());
	}

	/** Two classes are each below the other, and a message names both. */
	@Test(timeout = TIME_LIMIT)
	public void parentsInACircle() throws Exception {
		ObjectEntityContainer entities = open(subclass("#A1", "#A2") + subclass("#A2", "#A1"));
		assertNotNull(entities.getObjectEntityByName("A1"));
		assertNotNull(entities.getObjectEntityByName("A2"));
		assertEquals(Collections.singletonList(ReadingWarnings.SAME_TYPE), codes());
		assertTrue(io.getLoadWarnings().get(0).getMessage().contains(": A1, A2."));
	}

	/** Two names of one individual are read as two entities, and a message names them, also through a third name (#4267). */
	@Test(timeout = TIME_LIMIT)
	public void severalNamesOfOneIndividual() throws Exception {
		ObjectEntityContainer entities = open(individual("#North") + individual("#Nord") + individual("#Norte")
				+ same("#North", "#Nord") + same("#Norte", "#Nord"));
		assertNotNull(entities.getEntityInstanceByName("North"));
		assertNotNull(entities.getEntityInstanceByName("Nord"));
		assertEquals(Collections.singletonList(ReadingWarnings.SEVERAL_NAMES), codes());
		assertTrue(io.getLoadWarnings().get(0).getMessage().contains(": Nord = Norte = North."));
	}

	/** A link through a name that is no entity counts; names that differ only in case are one entity (#4267). */
	@Test(timeout = TIME_LIMIT)
	public void namesThroughAnotherAndInAnotherCase() throws Exception {
		open(individual("#North") + individual("#Nord") + individual("#East") + individual("#EAST")
				+ same("#North", "#Hidden") + same("#Hidden", "#Nord") + same("#East", "#EAST"));
		assertEquals(Collections.singletonList(ReadingWarnings.SEVERAL_NAMES), codes());
		assertTrue(io.getLoadWarnings().get(0).getMessage().contains(": Nord = North."));
	}

	/** A long group is cut, as other lists are. */
	@Test(timeout = TIME_LIMIT)
	public void manyNamesOfOneIndividual() throws Exception {
		StringBuilder axioms = new StringBuilder(individual("#R10"));
		for (int i = 11; i < 30; i++) {
			axioms.append(individual("#R" + i)).append(same("#R10", "#R" + i));
		}
		open(axioms.toString());
		assertTrue(io.getLoadWarnings().get(0).getMessage().contains("R19 = R20 and 9 more"));
	}

	private static String individual(String name) {
		return "<Declaration><NamedIndividual IRI=\"" + name + "\"/></Declaration>\n<ClassAssertion><Class IRI=\"#Region\"/>"
				+ "<NamedIndividual IRI=\"" + name + "\"/></ClassAssertion>\n";
	}

	private static String same(String one, String other) {
		return "<SameIndividual><NamedIndividual IRI=\"" + one + "\"/><NamedIndividual IRI=\"" + other + "\"/></SameIndividual>\n";
	}

	/** The statements that the text mode draws no facts from are named in one warning (#4994). */
	@Test(timeout = TIME_LIMIT)
	public void statementsThatQuestionsDoNotUseAreNamed() throws Exception {
		open(classes("Car", "Auto", "Owner", "Driver") + properties("owns", "uses", "in", "p", "s")
				+ "<EquivalentClasses><Class IRI=\"#Car\"/><Class IRI=\"#Auto\"/></EquivalentClasses>\n"
				+ "<EquivalentClasses><Class IRI=\"#Owner\"/><ObjectSomeValuesFrom><ObjectProperty IRI=\"#owns\"/><Class IRI=\"#Car\"/>"
				+ "</ObjectSomeValuesFrom></EquivalentClasses>\n"
				+ "<SubClassOf><ObjectSomeValuesFrom><ObjectProperty IRI=\"#uses\"/><Class IRI=\"#Car\"/></ObjectSomeValuesFrom>"
				+ "<Class IRI=\"#Driver\"/></SubClassOf>\n"
				+ "<SubObjectPropertyOf><ObjectProperty IRI=\"#owns\"/><ObjectProperty IRI=\"#uses\"/></SubObjectPropertyOf>\n"
				+ "<TransitiveObjectProperty><ObjectProperty IRI=\"#in\"/></TransitiveObjectProperty>\n"
				+ "<SubObjectPropertyOf><ObjectPropertyChain><ObjectProperty IRI=\"#p\"/><ObjectProperty IRI=\"#owns\"/>"
				+ "</ObjectPropertyChain><ObjectProperty IRI=\"#s\"/></SubObjectPropertyOf>\n");
		int at = codes().indexOf(ReadingWarnings.FACTS_NOT_USED);
		assertTrue(codes().toString(), at >= 0);
		String message = io.getLoadWarnings().get(at).getMessage();
		assertTrue(message, message.contains(" about Auto, Car, Driver, in, Owner, s, uses."));
	}

	/** A disjoint union, equivalent data properties, and two names that differ only in case (#4994). */
	@Test(timeout = TIME_LIMIT)
	public void theOtherRulesAreNamedToo() throws Exception {
		open(classes("Vehicle", "Car", "Bike", "Owner") + properties("owner")
				+ "<DisjointUnion><Class IRI=\"#Vehicle\"/><Class IRI=\"#Car\"/><Class IRI=\"#Bike\"/></DisjointUnion>\n"
				+ "<Declaration><DataProperty IRI=\"#n\"/></Declaration>\n<Declaration><DataProperty IRI=\"#m\"/></Declaration>\n"
				+ "<EquivalentDataProperties><DataProperty IRI=\"#n\"/><DataProperty IRI=\"#m\"/></EquivalentDataProperties>\n"
				+ "<TransitiveObjectProperty><ObjectProperty IRI=\"#owner\"/></TransitiveObjectProperty>\n"
				+ "<EquivalentClasses><Class IRI=\"#Owner\"/><Class IRI=\"#Car\"/></EquivalentClasses>\n");
		int at = codes().indexOf(ReadingWarnings.FACTS_NOT_USED);
		assertTrue(codes().toString(), at >= 0);
		String message = io.getLoadWarnings().get(at).getMessage();
		assertTrue(message, message.contains(" about Car, m, n, Owner, owner, Vehicle."));
	}

	/** No warning for what is used, for OWL's top property, or for domains and ranges, which nearly every ontology states. */
	@Test(timeout = TIME_LIMIT)
	public void otherStatementsGiveNoWarning() throws Exception {
		open(classes("Car", "Vehicle") + properties("owns", "has", "ownedBy", "next")
				+ "<SubClassOf><Class IRI=\"#Car\"/><Class IRI=\"#Vehicle\"/></SubClassOf>\n"
				+ "<InverseObjectProperties><ObjectProperty IRI=\"#owns\"/><ObjectProperty IRI=\"#ownedBy\"/></InverseObjectProperties>\n"
				+ "<EquivalentObjectProperties><ObjectProperty IRI=\"#owns\"/><ObjectProperty IRI=\"#has\"/></EquivalentObjectProperties>\n"
				+ "<SymmetricObjectProperty><ObjectProperty IRI=\"#next\"/></SymmetricObjectProperty>\n"
				+ "<SubObjectPropertyOf><ObjectProperty IRI=\"#owns\"/><ObjectProperty IRI=\"http://www.w3.org/2002/07/owl#topObjectProperty\"/>"
				+ "</SubObjectPropertyOf>\n"
				+ "<ObjectPropertyDomain><ObjectProperty IRI=\"#owns\"/><Class IRI=\"#Car\"/></ObjectPropertyDomain>\n"
				+ "<ObjectPropertyRange><ObjectProperty IRI=\"#owns\"/><Class IRI=\"#Vehicle\"/></ObjectPropertyRange>\n");
		assertEquals(Collections.emptyList(), codes());
	}

	private static String classes(String... names) {
		StringBuilder ret = new StringBuilder();
		for (String name : names) {
			ret.append("<Declaration><Class IRI=\"#" + name + "\"/></Declaration>\n");
		}
		return ret.toString();
	}

	private static String properties(String... names) {
		StringBuilder ret = new StringBuilder();
		for (String name : names) {
			ret.append("<Declaration><ObjectProperty IRI=\"#" + name + "\"/></Declaration>\n");
		}
		return ret.toString();
	}

	/** The classes of PR-OWL 2 Decision describe nodes: they aren't types of the model. */
	@Test(timeout = TIME_LIMIT)
	public void theClassesOfDecisionsAreNotTypes() throws Exception {
		ObjectEntityContainer entities = open(subclass(DECISION + "#DomainDecisionNode", "http://www.pr-owl.org/pr-owl2.owl#DomainResidentNode"));
		assertNull(entities.getObjectEntityByName("DomainDecisionNode"));
		assertNotNull(entities.getObjectEntityByName("Region"));
		assertEquals(Collections.emptyList(), codes());
	}

	/** A decision node is read as an ordinary one, so the user is told. */
	@Test(timeout = TIME_LIMIT)
	public void aDecisionNodeIsNamed() throws Exception {
		open(subclass(DECISION + "#DomainDecisionNode", "http://www.pr-owl.org/pr-owl2.owl#DomainResidentNode")
				+ "<ClassAssertion><Class IRI=\"" + DECISION + "#DomainDecisionNode\"/><NamedIndividual IRI=\"#Domain_Res.Speed\"/></ClassAssertion>\n");
		assertEquals(Collections.singletonList(ReadingWarnings.DECISION_NODES), codes());
		assertTrue(io.getLoadWarnings().get(0).getMessage().contains("Speed"));
	}

	private List<String> codes() {
		List<String> found = new ArrayList<String>();
		for (LoadWarning warning : io.getLoadWarnings()) {
			found.add(warning.getCode());
		}
		return found;
	}

	private static String subclass(String child, String parent) {
		return "<Declaration><Class IRI=\"" + child + "\"/></Declaration>\n<SubClassOf><Class IRI=\"" + child
				+ "\"/><Class IRI=\"" + parent + "\"/></SubClassOf>\n";
	}

	/** @param axioms added to the sample model, in OWL/XML */
	private ObjectEntityContainer open(String axioms) throws Exception {
		File sample = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		String text = new String(Files.readAllBytes(sample.toPath()), StandardCharsets.UTF_8);
		assertTrue(text.contains("</Ontology>"));
		File file = folder.newFile("model.owl");
		Files.write(file.toPath(), text.replace("</Ontology>", axioms + "</Ontology>").getBytes(StandardCharsets.UTF_8));
		return io.loadMebn(file).getObjectEntityContainer();
	}
}
