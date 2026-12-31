package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * Entity names with special characters go into PowerLoom as one name, and come back as that name (#342).
 * <p>
 * {@link PowerLoomKB} used to concatenate names into its commands. An instance called {@code x) (EX2_label y}
 * then asserted a second instance {@code y}, {@code a#b} was stored as {@code a}, and {@code bob smith}
 * broke the command. The model is the one of {@link PowerLoomKBInsertFindingsTest}: entities EX1 and EX2,
 * and the boolean node RX2(OX2), OX2 of type EX2.
 */
public class PowerLoomKBNameEscapingTest {

	/** Names the STELLA reader would split, cut or misread if written bare. */
	private static final String[] NAMES = { "x) (EX2_label y", "bob smith", "a#b", "a|b", "a,b", "a/b", "plain2" };

	private MultiEntityBayesianNetwork mebn;
	private PowerLoomKB kb;

	/** Opens the model and a new knowledge base with its generative part. */
	@Before
	public void setUp() throws Exception {
		mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File(getClass().getResource("/PowerLoomKBInsertFindingsTest.ubf").toURI()));
		assertNotNull(mebn);
		kb = PowerLoomKB.getNewInstanceKB();
		kb.createGenerativeKnowledgeBase(mebn);
	}

	/**
	 * @param name a name
	 * @return a new instance of EX2 with that name, in the model and in the knowledge base
	 */
	private ObjectEntityInstance insertEX2(String name) throws Exception {
		ObjectEntityInstance instance = mebn.getObjectEntityContainer().getObjectEntityByName("EX2").addInstance(name);
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		kb.insertEntityInstance(instance);
		return instance;
	}

	/** Each name is one instance, found by its exact name; nothing else is asserted. */
	@Test
	public void instancesKeepTheirNames() throws Exception {
		for (String name : NAMES) {
			insertEX2(name);
		}
		List<String> instances = kb.getEntityByType("EX2_label");
		assertEquals("one instance per name, no more: " + instances, NAMES.length, instances.size());
		HashSet<String> found = new HashSet<String>(instances);
		for (String name : NAMES) {
			if (PowerLoomNames.isPlainSymbol(name)) {
				// a bare name comes back as PowerLoom printed it, upper-cased, as before
				assertTrue(name + " in " + instances, found.contains(name.toUpperCase()));
			} else {
				assertTrue(name + " in " + instances, found.contains(name));
				assertTrue(name + " exists", kb.existEntity(name));
			}
		}
		assertFalse("the text after ')' was not asserted as an instance", kb.existEntity("y"));
		assertFalse("a#b was not stored as a", kb.existEntity("a"));
	}

	/** A finding on an instance with special characters is stored on that instance and found again. */
	@Test
	public void findingsOnSpecialNames() throws Exception {
		ResidentNode rx2 = mebn.getDomainResidentNode("RX2");
		ObjectEntityInstance bob = insertEX2("bob smith");
		ObjectEntityInstance other = insertEX2("x) (EX2_label y");
		kb.insertRandomVariableFinding(new RandomVariableFinding(rx2, new ObjectEntityInstance[] { bob },
				mebn.getBooleanStatesEntityContainer().getTrueStateEntity(), mebn));
		kb.insertRandomVariableFinding(new RandomVariableFinding(rx2, new ObjectEntityInstance[] { other },
				mebn.getBooleanStatesEntityContainer().getFalseStateEntity(), mebn));

		OrdinaryVariable ox2 = rx2.getOrdinaryVariableList().get(0);
		StateLink bobValue = kb.searchFinding(rx2, Arrays.asList(OVInstance.getInstance(ox2,
				LiteralEntityInstance.getInstance("bob smith", ox2.getValueType()))));
		assertNotNull("RX2(bob smith) has a finding", bobValue);
		assertEquals("true", bobValue.getState().getName());
		StateLink otherValue = kb.searchFinding(rx2, Arrays.asList(OVInstance.getInstance(ox2,
				LiteralEntityInstance.getInstance("x) (EX2_label y", ox2.getValueType()))));
		assertNotNull("RX2(x) (EX2_label y) has a finding", otherValue);
		assertEquals("false", otherValue.getState().getName());
	}

	/** PowerLoom makes Concept of Class and doesn't find Null again: an observation was lost without a word (#5064). */
	@Test
	public void classAndNullAsInstancesAndStates() throws Exception {
		for (String name : new String[] { "Class", "class", "Null" }) {
			setUp();
			ResidentNode rnx = addNonBooleanResident("rn x", name);
			insertWithItsState(rnx, name);
			List<String> listed = kb.getEntityByType("my type_label");
			assertEquals(name + " in " + listed, 1, listed.size());
			assertTrue(name + " in " + listed, listed.get(0).equalsIgnoreCase(name));
			assertTrue(name, kb.existEntity(name));
			assertReadBack(rnx, name);
		}
	}

	/** A file saved before has Concept where the instance is Class; it is that instance still (#5064). */
	@Test
	public void aFileSavedWithConceptForClassStillLoads() throws Exception {
		ResidentNode rnx = addNonBooleanResident("rn x", "high");
		ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
		ObjectEntityInstance instance = insertInstance(myType, "Class");
		kb.insertRandomVariableFinding(new RandomVariableFinding(rnx, new ObjectEntityInstance[] { instance },
				mebn.getCategoricalStatesEntityContainer().getCategoricalState("high"), mebn));
		File file = File.createTempFile("old", ".plm");
		file.deleteOnExit();
		kb.saveFindings(mebn, file);
		String saved = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
		String old = saved.replace("~U0043~LASS", "CONCEPT");
		assertTrue(saved, !old.equals(saved));
		Files.write(file.toPath(), old.getBytes(StandardCharsets.ISO_8859_1));

		kb = PowerLoomKB.getNewInstanceKB();
		kb.createGenerativeKnowledgeBase(mebn);
		kb.loadModule(file, true);

		rnx.cleanRandomVariableFindingList();
		kb.fillFindings(rnx);
		assertEquals(1, rnx.getRandomVariableFindingList().size());
		assertEquals("Class", rnx.getRandomVariableFindingList().get(0).getArguments()[0].getName());
	}

	private void insertWithItsState(ResidentNode rnx, String name) throws Exception {
		ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
		ObjectEntityInstance instance = insertInstance(myType, name);
		kb.insertRandomVariableFinding(new RandomVariableFinding(rnx, new ObjectEntityInstance[] { instance },
				mebn.getCategoricalStatesEntityContainer().getCategoricalState(name), mebn));
	}

	private void assertReadBack(ResidentNode rnx, String name) throws Exception {
		rnx.cleanRandomVariableFindingList();
		kb.fillFindings(rnx);
		List<RandomVariableFinding> read = rnx.getRandomVariableFindingList();
		assertEquals(name + ": " + read, 1, read.size());
		assertTrue(name + ": " + read, read.get(0).getArguments()[0].getName().equalsIgnoreCase(name));
		assertTrue(name + ": " + read, read.get(0).getState().getName().equalsIgnoreCase(name));
	}

	/**
	 * Adds, before the knowledge base is built, an entity {@code my type} and a non-boolean resident
	 * {@code rn x(ov)}, ov of type {@code my type}, with states {@code high} and {@code low}. Both names need
	 * bars, and a barred name is case-sensitive: an upper-cased {@code |RN X|} is another, undeclared, name.
	 *
	 * @return the resident {@code rn x}
	 */
	private ResidentNode addNonBooleanResidentOnAnOddType() throws Exception {
		return addNonBooleanResident("rn x", "high", "low");
	}

	private ResidentNode addNonBooleanResidentOnAnOddType(String state) throws Exception {
		return addNonBooleanResident("rn x", state);
	}

	private ResidentNode addNonBooleanResident(String nodeName, String... states) throws Exception {
		ObjectEntity myType = mebn.getObjectEntityContainer().createObjectEntity("my type");
		MFrag mfrag = mebn.getDomainMFragList().get(0);
		OrdinaryVariable ov = new OrdinaryVariable("ov", myType.getType(), mfrag);
		mfrag.addOrdinaryVariable(ov);
		ResidentNode rnx = new ResidentNode(nodeName, mfrag);
		mfrag.addResidentNode(rnx);
		rnx.addArgument(ov, true);
		rnx.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
		for (String state : states) {
			CategoricalStateEntity value = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(state);
			rnx.addPossibleValueLink(value);
			value.addNodeToListIsPossibleValueOf(rnx);
		}
		kb = PowerLoomKB.getNewInstanceKB();
		kb.createGenerativeKnowledgeBase(mebn);
		return rnx;
	}

	/**
	 * @param type the entity
	 * @param name a name
	 * @return a new instance of that entity with that name, in the model and in the knowledge base
	 */
	private ObjectEntityInstance insertInstance(ObjectEntity type, String name) throws Exception {
		ObjectEntityInstance instance = type.addInstance(name);
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		kb.insertEntityInstance(instance);
		return instance;
	}

	/** fillFindings reads back a finding of a non-boolean resident whose name needs bars. */
	@Test
	public void fillFindingsOfANonBooleanResidentWithAnOddName() throws Exception {
		ResidentNode rnx = addNonBooleanResidentOnAnOddType();
		ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
		ObjectEntityInstance i1 = insertInstance(myType, "i1");
		kb.insertRandomVariableFinding(new RandomVariableFinding(rnx, new ObjectEntityInstance[] { i1 },
				mebn.getCategoricalStatesEntityContainer().getCategoricalState("high"), mebn));
		rnx.cleanRandomVariableFindingList();

		kb.fillFindings(rnx);

		List<RandomVariableFinding> findings = rnx.getRandomVariableFindingList();
		assertEquals("one finding read back: " + findings, 1, findings.size());
		assertEquals("high", findings.get(0).getState().getName());
	}

	/** A wildcard finding on an argument whose type needs bars is presumed for every instance of the type. */
	@Test
	public void wildcardFindingOnAnOddType() throws Exception {
		ResidentNode rnx = addNonBooleanResidentOnAnOddType();
		ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
		ObjectEntityInstance any = myType.addInstance(kb.getWildCardSymbol() + "w");
		kb.insertRandomVariableFinding(new RandomVariableFinding(rnx, new ObjectEntityInstance[] { any },
				mebn.getCategoricalStatesEntityContainer().getCategoricalState("low"), mebn));
		insertInstance(myType, "i2");

		OrdinaryVariable ov = rnx.getOrdinaryVariableList().get(0);
		StateLink value = kb.searchFinding(rnx, Arrays.asList(OVInstance.getInstance(ov,
				LiteralEntityInstance.getInstance("i2", ov.getValueType()))));
		assertNotNull("rn x(i2) is presumed from the wildcard finding", value);
		assertEquals("low", value.getState().getName());
	}
}
