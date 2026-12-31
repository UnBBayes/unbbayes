package unbbayes.prs.mebn.kb.powerloom;

import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import java.util.Collections;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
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

	/** PowerLoom makes Concept of Class, or takes a module of its own for the name: an observation was lost without a word (#5064). */
	@Test
	public void namesPowerLoomWouldLoseAsInstancesAndStates() throws Exception {
		for (String name : new String[] { "Class", "class", "Null", "Common-Lisp", "Cyc-Frame-Ontology", "IDL-Theory",
				"IDL-User-Theory", "KIF-Frame-Ontology", "Logic", "Loom-API", "PL-Anonymous", "PL-Kernel-KB", "PL-User", "PLI",
				"Root-Module", "stella" }) {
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

	/** An instance called not, as an ontology can have one, took negation away from every false observation (#5064). */
	@Test
	public void aFalseObservationWithAnInstanceNamedLikeAnOperator() throws Exception {
		for (String name : new String[] { "not", "And", "or", "forall", "exists" }) {
			setUp();
			MultiEntityBayesianNetwork m = new MultiEntityBayesianNetwork("plain");
			ObjectEntity type = m.getObjectEntityContainer().createObjectEntity("Step");
			MFrag f = new MFrag("f", m);
			m.addDomainMFrag(f);
			ResidentNode node = new ResidentNode("first", f);
			f.addResidentNode(node);
			node.setTypeOfStates(ResidentNode.BOOLEAN_RV_STATES);
			OrdinaryVariable ov = new OrdinaryVariable("t", type.getType(), f);
			f.addOrdinaryVariable(ov);
			node.addArgument(ov, false);
			ObjectEntityInstance step = type.addInstance("T1");
			m.getObjectEntityContainer().addEntityInstance(step);
			ObjectEntityInstance other = type.addInstance(name);
			m.getObjectEntityContainer().addEntityInstance(other);
			kb.createGenerativeKnowledgeBase(m);
			kb.insertEntityInstance(other);
			kb.insertEntityInstance(step);

			kb.insertRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { step },
					m.getBooleanStatesEntityContainer().getFalseStateEntity(), m));

			assertTrue(name, kb.existEntity(name));
		}
	}

	/** A file saved before has the name as a bare word; it is that instance and that state still, and the file's own "not" stays (#5064). */
	@Test
	public void aFileSavedWithABareOperatorAsANameStillLoads() throws Exception {
		for (String name : new String[] { "not", "or", "and", "forall", "exists" }) {
			setUp();
			ResidentNode rnx = addNonBooleanResident("rn x", name, "high");
			ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
			insertWithItsState(rnx, name);
			File file = File.createTempFile("old", ".plm");
			file.deleteOnExit();
			kb.saveFindings(mebn, file);
			String now = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
			String old = now.replaceAll("~U00[0-9A-F]{2}~" + name.substring(1).toUpperCase(), name)
					.replaceAll("(?m)^;.*$", "") // a file from before has no spelling comment
					+ System.lineSeparator() + "( ASSERT ( not (= (|rn x| " + name + ") HIGH)))";
			assertTrue(now, !old.startsWith(now));
			Files.write(file.toPath(), old.getBytes(StandardCharsets.ISO_8859_1));

			kb = PowerLoomKB.getNewInstanceKB();
			kb.createGenerativeKnowledgeBase(mebn);
			kb.loadModule(file, true);

			List<String> listed = kb.getEntityByType("my type_label");
			assertEquals(name + " in " + listed, 1, listed.size());
			assertTrue(name + " in " + listed, listed.get(0).equalsIgnoreCase(name));
			StateLink read = kb.searchFinding(rnx, Collections.singletonList(OVInstance.getInstance(
					rnx.getOrdinaryVariableList().get(0), LiteralEntityInstance.getInstance(name, myType.getType()))));
			assertTrue(name, read != null && read.getState().getName().equalsIgnoreCase(name));
		}
	}

	/** With an instance and a state called not, "= false" is taken, read back, saved and loaded, and "not" still negates. */
	@Test
	public void negationStaysWithAStateAndAnInstanceCalledNot() throws Exception {
		for (String name : new String[] { "not", "Not" }) {
			setUp();
			MFrag mFrag = mebn.getDomainMFragList().get(0);
			ResidentNode first = new ResidentNode("first", mFrag);
			mFrag.addResidentNode(first);
			first.setTypeOfStates(ResidentNode.BOOLEAN_RV_STATES);
			first.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			first.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
			ResidentNode rnx = addNonBooleanResident("rn x", name, "high");
			ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
			OrdinaryVariable ov = rnx.getOrdinaryVariableList().get(0);
			first.addArgument(ov, false);
			kb = PowerLoomKB.getNewInstanceKB();
			kb.createGenerativeKnowledgeBase(mebn);
			insertWithItsState(rnx, name);
			ObjectEntityInstance step = insertInstance(myType, "s1");
			kb.insertRandomVariableFinding(new RandomVariableFinding(first, new ObjectEntityInstance[] { step },
					mebn.getBooleanStatesEntityContainer().getFalseStateEntity(), mebn));

			ContextNode context = new ContextNode("cx", mFrag);
			NodeFormulaTree not = new NodeFormulaTree("not", EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, new BuiltInRVNot());
			ResidentNodePointer pointer = new ResidentNodePointer(first, context);
			pointer.addOrdinaryVariable(ov, 0);
			not.addChild(new NodeFormulaTree("first", EnumType.OPERAND, EnumSubType.NODE, pointer));
			context.setFormulaTree(not);
			List<OVInstance> bound = Collections.singletonList(
					OVInstance.getInstance(ov, LiteralEntityInstance.getInstance("s1", myType.getType())));
			assertEquals(name, Boolean.TRUE, kb.evaluateContextNodeFormula(context, bound));

			File file = File.createTempFile("not", ".plm");
			file.deleteOnExit();
			kb.saveFindings(mebn, file);
			kb = PowerLoomKB.getNewInstanceKB();
			kb.createGenerativeKnowledgeBase(mebn);
			kb.loadModule(file, true);

			assertEquals(name, Boolean.TRUE, kb.evaluateContextNodeFormula(context, bound));
			StateLink read = kb.searchFinding(first, bound);
			assertEquals(name, "false", read.getState().getName());
			rnx.cleanRandomVariableFindingList();
			kb.fillFindings(rnx);
			assertEquals(name, 1, rnx.getRandomVariableFindingList().size());
			assertTrue(name, rnx.getRandomVariableFindingList().get(0).getState().getName().equalsIgnoreCase(name));
		}
	}

	/** A condition of a context node writes the name as the finding does (#5064). */
	@Test
	public void aConditionOnSuchAStateOrInstanceHolds() throws Exception {
		for (String name : new String[] { "Class", "Null", "stella" }) {
			setUp();
			ResidentNode rnx = addNonBooleanResident("rn x", name);
			insertWithItsState(rnx, name);
			ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
			MFrag mFrag = rnx.getMFrag();
			OrdinaryVariable ov = new OrdinaryVariable("t", myType.getType(), mFrag);
			mFrag.addOrdinaryVariable(ov);
			ContextNode context = new ContextNode("cx", mFrag);
			NodeFormulaTree equals = new NodeFormulaTree("=", EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO,
					new BuiltInRVEqualTo());
			ResidentNodePointer pointer = new ResidentNodePointer(rnx, context);
			pointer.addOrdinaryVariable(ov, 0);
			NodeFormulaTree call = new NodeFormulaTree("rn x", EnumType.OPERAND, EnumSubType.NODE, pointer);
			NodeFormulaTree state = new NodeFormulaTree(name, EnumType.OPERAND, EnumSubType.ENTITY,
					mebn.getCategoricalStatesEntityContainer().getCategoricalState(name));
			equals.addChild(call);
			equals.addChild(state);
			context.setFormulaTree(equals);
			OVInstance bound = OVInstance.getInstance(ov,
					LiteralEntityInstance.getInstance(name, myType.getType()));
			assertEquals(name, Boolean.TRUE, kb.evaluateContextNodeFormula(context, Collections.singletonList(bound)));
		}
	}

	/** A file saved before has a bare Null, and the name an instance that the model doesn't hold: the file gives it. */
	@Test
	public void aFileSavedBeforeGivesTheNameOfItsInstance() throws Exception {
		for (String[] saved : new String[][] { { "Class", "CONCEPT" }, { "Null", "NULL" } }) {
			setUp();
			ResidentNode rnx = addNonBooleanResident("rn x", "high");
			ObjectEntity myType = mebn.getObjectEntityContainer().getObjectEntityByName("my type");
			ObjectEntityInstance instance = insertInstance(myType, saved[0]);
			kb.insertRandomVariableFinding(new RandomVariableFinding(rnx, new ObjectEntityInstance[] { instance },
					mebn.getCategoricalStatesEntityContainer().getCategoricalState("high"), mebn));
			File file = File.createTempFile("old", ".plm");
			file.deleteOnExit();
			kb.saveFindings(mebn, file);
			String now = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
			String old = now.replaceAll("~U00[0-9A-F]{2}~" + saved[0].substring(1).toUpperCase(), saved[1]);
			assertTrue(now, !old.equals(now));
			Files.write(file.toPath(), old.getBytes(StandardCharsets.ISO_8859_1));
			mebn.getObjectEntityContainer().removeEntityInstance(instance);

			kb = PowerLoomKB.getNewInstanceKB();
			kb.createGenerativeKnowledgeBase(mebn);
			kb.loadModule(file, true);

			assertTrue(saved[0], kb.existEntity(saved[0]));
			List<String> listed = kb.getEntityByType("my type_label");
			assertEquals(saved[0] + " in " + listed, 1, listed.size());
			assertTrue(saved[0] + " in " + listed, listed.get(0).equalsIgnoreCase(saved[0]));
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
