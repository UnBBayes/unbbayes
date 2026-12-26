package unbbayes.prs.mebn.kb;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.exception.SecondFindingException;
import unbbayes.prs.mebn.kb.FindingsLoad.Choice;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.OVInstance;

/** A number as a finding: on the node, in the knowledge base and in a .plm file (#2595). */
public class NumberFindingsTest {

	private static final File MODEL = new File("examples/mebn/StarTrek/StarTrek.ubf");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final Map<ModelController, MultiEntityBayesianNetwork> models = new LinkedHashMap<ModelController, MultiEntityBayesianNetwork>();
	private ModelController controller;
	/** StarshipClass(st) had names as its states, IsOwnStarship(st) had true and false. */
	private ResidentNode real, whole;

	@Before
	public void open() throws Exception {
		controller = open("Real[-50..150]", "Int");
		real = node(controller, "StarshipClass");
		whole = node(controller, "IsOwnStarship");
	}

	/** PowerLoom is one for the whole program. */
	@After
	public void takeTheKnowledgeBasesAway() {
		for (ModelController one : models.keySet()) {
			if (one.getKnowledgeBaseInUse() != null) {
				((PowerLoomKB) one.getKnowledgeBase()).destroy();
			}
		}
	}

	private ModelController open(String type, String wholeType) throws Exception {
		MultiEntityBayesianNetwork model = new UbfIO().loadMebn(MODEL);
		for (String[] one : new String[][] { { "StarshipClass", type }, { "IsOwnStarship", wholeType } }) {
			ResidentNode node = model.getDomainResidentNode(one[0]);
			node.removeAllPossibleValues();
			node.setNumber(new NodeNumber(NumericType.parse(one[1]).withUnit("km")));
		}
		ModelController opened = new ModelController(model);
		models.put(opened, model);
		return opened;
	}

	private ResidentNode node(ModelController controller, String name) {
		return models.get(controller).getDomainResidentNode(name);
	}

	private ObjectEntityInstance ship(ModelController controller, String name) throws Exception {
		MultiEntityBayesianNetwork model = models.get(controller);
		ObjectEntityInstance known = model.getObjectEntityContainer().getEntityInstanceByName(name);
		if (known == null) {
			known = model.getObjectEntityContainer().getObjectEntityByName("Starship").addInstance(name);
			model.getObjectEntityContainer().addEntityInstance(known);
		}
		return known;
	}

	private void add(ResidentNode node, String ship, Entity value) throws Exception {
		controller.addFinding(node, new ObjectEntityInstance[] { ship(controller, ship) }, value);
	}

	private String refusal(ResidentNode node, Entity value) throws Exception {
		int before = node.getRandomVariableFindingList().size();
		try {
			add(node, "NS1", value);
		} catch (IllegalArgumentException e) {
			assertEquals(before, node.getRandomVariableFindingList().size());
			return e.getMessage();
		}
		fail(node.getName() + " took " + value);
		return null;
	}

	private File file(String... lines) throws Exception {
		File file = folder.newFile();
		Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static List<String> findings(ResidentNode node) {
		List<String> all = new ArrayList<String>();
		for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
			assertTrue(finding.toString(), finding.getState() instanceof NumberEntity);
			all.add(finding.toString().replace(" (Starship)", ""));
		}
		Collections.sort(all);
		return all;
	}

	@Test
	public void aNumberIsReadAndComparedExactly() {
		for (String text : new String[] { "28.4", "-3", "30", "12.000000000000002", "1.234567890123E-5", "2147483648", "0" }) {
			assertEquals(text, NumberEntity.read(text).getName());
			assertEquals(Double.parseDouble(text), NumberEntity.read(text).getValue(), 0);
		}
		assertEquals("30", NumberEntity.read(" 30.0 ").getName());
		assertEquals("0", NumberEntity.of(-0.0).getName());
		assertEquals(NumberEntity.of(0), NumberEntity.of(-0.0));
		for (String text : new String[] { null, "", "28,4", "NaN", "Infinity", "1d", "0x1p3", "1e999", "warm", "1 2" }) {
			assertNull(text, NumberEntity.read(text));
		}
		assertNotEquals("as a float they are the same", NumberEntity.of(28.4), NumberEntity.of(28.400000001));
		assertTrue(NumberEntity.of(28.4).compareTo(NumberEntity.of(28.400000001)) < 0);
		assertEquals(NumberEntity.of(28.4), NumberEntity.read("28.40"));
		assertEquals(NumberEntity.of(28.4).hashCode(), NumberEntity.read("28.40").hashCode());
	}

	@Test
	public void whatTheNodeCannotHaveIsRefused() throws Exception {
		assertEquals("StarshipClass can't be 200: its type is Real[-50..150] km.", refusal(real, NumberEntity.of(200)));
		assertEquals("IsOwnStarship can't be 7.5: its type is Int km.", refusal(whole, NumberEntity.of(7.5)));
		CategoricalStateEntity warm = models.get(controller).getCategoricalStatesEntityContainer()
				.createCategoricalEntity("Warm");
		assertEquals("StarshipClass is a number, so it can't be Warm.", refusal(real, warm));
		assertTrue(refusal(real, new SoftEvidenceEntity("soft", Arrays.asList(0.5f, 0.5f), true)).contains("normal(mean: StarshipClass, sd: 1)"));
		ResidentNode states = node(controller, "CloakMode");
		assertEquals("CloakMode has states, so it can't have the number 1.", refusal(states, NumberEntity.of(1)));
		real.setNumber(null);
		real.setNumberWithoutType(true);
		add(real, "NS1", NumberEntity.of(200)); // nobody knows the limits
		assertEquals(Arrays.asList("StarshipClass(NS1)=200"), findings(real));
	}

	@Test
	public void aSecondNumberForTheSameEntitiesIsRefused() throws Exception {
		add(real, "NS1", NumberEntity.of(28.4));
		add(real, "NS1", NumberEntity.read("28.40"));
		try {
			add(real, "NS1", NumberEntity.of(28.400000001));
			fail();
		} catch (SecondFindingException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("28.4"));
		}
		assertEquals(Arrays.asList("StarshipClass(NS1)=28.4"), findings(real));
	}

	@Test
	public void aSavedFileComesBackWithTheSameNumbers() throws Exception {
		double[] reals = { 28.4, -3, 30, 0, 12.000000000000002, 0.00001234567890123, 4.9E-324, 150, 0.1 };
		double[] wholes = { 7, -1, 2147483647, 2147483648L, -2147483648L, -2147483649L, 999999999999999L, 9007199254740991L };
		for (int i = 0; i < reals.length; i++) {
			add(real, "NS" + i, NumberEntity.of(reals[i]));
		}
		for (int i = 0; i < wholes.length; i++) {
			add(whole, "NS" + i, NumberEntity.of(wholes[i]));
		}
		File saved = new File(folder.getRoot(), "numbers.plm");
		controller.saveFindings(saved);

		ModelController other = open("Real[-50..150]", "Int");
		other.loadFindings(saved);
		assertEquals(findings(real), findings(node(other, "StarshipClass")));
		assertEquals(findings(whole), findings(node(other, "IsOwnStarship")));
		assertEquals("", other.describeLeftOut());

		ModelController third = open("Real[-50..150]", "Int");
		FindingsLoad load = third.readFindings(saved);
		assertEquals("[]", load.getProblems().toString());
		third.loadFindings(load, null);
		assertEquals(findings(real), findings(node(third, "StarshipClass")));
		assertEquals(findings(whole), findings(node(third, "IsOwnStarship")));
		File again = new File(folder.getRoot(), "again.plm");
		third.saveFindings(again);
		assertEquals(sortedAssertions(saved), sortedAssertions(again));

		OVInstance ship = OVInstance.getInstance(node(third, "StarshipClass").getOrdinaryVariableList().get(0), ship(third, "NS0"));
		StateLink known = third.getKnowledgeBase().searchFinding(node(third, "StarshipClass"), Collections.singleton(ship));
		assertEquals(NumberEntity.of(28.4), known.getState());
		OVInstance unknown = OVInstance.getInstance(node(third, "StarshipClass").getOrdinaryVariableList().get(0), ship(third, "NS99"));
		assertNull(third.getKnowledgeBase().searchFinding(node(third, "StarshipClass"), Collections.singleton(unknown)));
	}

	private static List<String> sortedAssertions(File file) throws Exception {
		List<String> lines = new ArrayList<String>();
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.ISO_8859_1)) {
			if (line.startsWith("(ASSERT")) {
				lines.add(line);
			}
		}
		Collections.sort(lines);
		assertFalse(lines.isEmpty());
		return lines;
	}

	@Test
	public void aLineThatDoesNotFitIsListedWithItsReason() throws Exception {
		File file = file("(ASSERT (STARSHIP_LABEL NS1))", "(ASSERT (STARSHIP_LABEL NS2))", "(ASSERT (STARSHIP_LABEL NS3))",
				"(ASSERT (STARSHIP_LABEL NS4))", "(ASSERT (= (STARSHIPCLASS NS1) 28.40))", "(ASSERT (= (STARSHIPCLASS NS1) 28.4))",
				"(ASSERT (= (STARSHIPCLASS NS2) 200))", "(ASSERT (= (STARSHIPCLASS NS3) WARM))", "(ASSERT (= (STARSHIPCLASS NS4) 1))",
				"(ASSERT (= (STARSHIPCLASS NS4) 2))", "(ASSERT (= (ISOWNSTARSHIP NS1) 7.5))", "(ASSERT (= (ISOWNSTARSHIP NS2) -7))");
		FindingsLoad load = controller.readFindings(file);
		List<String> said = new ArrayList<String>();
		for (FindingsLoad.Problem problem : load.getProblems()) {
			said.add(problem.getLines() + " " + problem);
		}
		assertEquals(Arrays.asList("[7] StarshipClass(NS2) = 200: doesn't fit Real[-50..150] km", "[8] StarshipClass(NS3) = WARM: not a number",
				"[9, 10] StarshipClass(NS4): the file has two values for it", "[11] IsOwnStarship(NS1) = 7.5: doesn't fit Int km"), said);
		controller.loadFindings(load, null);
		assertEquals(Arrays.asList("StarshipClass(NS1)=28.4"), findings(real));
		assertEquals(Arrays.asList("IsOwnStarship(NS2)=-7"), findings(whole));
	}

	@Test
	public void anotherNumberInTheModelNeedsAChoice() throws Exception {
		add(real, "NS1", NumberEntity.of(28.4));
		add(real, "NS2", NumberEntity.of(5));
		FindingsLoad load = controller.readFindings(file("(ASSERT (STARSHIP_LABEL NS1))", "(ASSERT (STARSHIP_LABEL NS2))",
				"(ASSERT (= (STARSHIPCLASS NS1) 28.400000001))", "(ASSERT (= (STARSHIPCLASS NS2) 5.0))"));
		assertEquals("[StarshipClass(NS1)=28.4 here, 28.400000001 in the file]", load.getDifferences().toString().replace(" (Starship)", ""));
		controller.loadFindings(load, Choice.REPLACE);
		assertEquals(Arrays.asList("StarshipClass(NS1)=28.400000001", "StarshipClass(NS2)=5"), findings(real));
	}

	/** An ontology, or a knowledge base of an older plug-in, would make 28.4 the name of an entity. */
	@Test
	public void aKnowledgeBaseWithoutNumbersIsNotGivenOne() throws Exception {
		final List<String> called = new ArrayList<String>();
		KnowledgeBase other = (KnowledgeBase) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { KnowledgeBase.class },
				(proxy, method, arguments) -> {
					called.add(method.getName());
					return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
				});
		add(real, "NS1", NumberEntity.of(28.4));
		try {
			new MEBNQueryService().fillKnowledgeBase(models.get(controller), other);
			fail();
		} catch (IllegalArgumentException e) {
			assertEquals("This knowledge base can't store a number, and StarshipClass has the finding 28.4. PowerLoom can store it.", e.getMessage());
		}
		assertEquals("it keeps what it had", Arrays.asList("keepsNumbers"), called);
		real.cleanRandomVariableFindingList();
		new MEBNQueryService().fillKnowledgeBase(models.get(controller), other);
		assertTrue(called.toString(), called.contains("createGenerativeKnowledgeBase"));
	}

	/** PowerLoom stops at this line if it reads it as it is, and the other lines would be lost too. */
	@Test
	public void aLongWholeNumberInAFileIsRead() throws Exception {
		FindingsLoad load = controller.readFindings(file("(ASSERT (STARSHIP_LABEL NS1))", "(ASSERT (STARSHIP_LABEL NS2))",
				"(ASSERT (= (ISOWNSTARSHIP NS1) 3000000000))", "(ASSERT (= (ISOWNSTARSHIP NS2) 4))", "(ASSERT (STARSHIP_LABEL NS3))",
				"(ASSERT (= (ISOWNSTARSHIP NS3) -2147483648))", "(ASSERT (STARSHIP_LABEL NS4))",
				"(ASSERT (= (ISOWNSTARSHIP NS4) 1" + String.join("", Collections.nCopies(400, "0")) + "))"));
		controller.loadFindings(load, null);
		assertEquals(Arrays.asList("IsOwnStarship(NS1)=3000000000", "IsOwnStarship(NS2)=4", "IsOwnStarship(NS3)=-2147483648"), findings(whole));
		assertEquals(1, load.getProblems().size()); // larger than every double
		assertEquals(FindingsLoad.Reason.NOT_A_NUMBER, load.getProblems().get(0).getReason());
	}
}
