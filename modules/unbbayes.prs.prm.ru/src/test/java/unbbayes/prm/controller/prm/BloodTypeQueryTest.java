package unbbayes.prm.controller.prm;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.apache.ddlutils.model.Table;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prm.controller.dao.imp.DBControllerImp;
import unbbayes.prm.model.AggregateFunctionName;
import unbbayes.prm.model.Attribute;
import unbbayes.prm.model.ParentRel;
import unbbayes.prm.util.PathFinderAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The PRM - RU query of the tutorial ({@code docs/tutorials/prm.md}, "Ask for XX's blood type", issue #2384), on the
 * plug-in's own example database {@code examples/bloodType/BloodType.db}.
 * <p>
 * The model is the one the reader builds in the window: one dependency, {@code PERSON.BLOODTYPE} depends on the
 * mother's {@code BLOODTYPE} through the foreign key {@code MOTHER}, with the tutorial's table
 * {@link #CHILD_GIVEN_MOTHER}. The query is the blood type of XX (id 34), whose own cell is empty and whose mother,
 * baraja (id 12), is B in the database. The network has three nodes, XX, baraja and baraja's other child, bacteria
 * cabeluda (id 10, O in the database); with the mother observed, XX's blood type is the table's column for a mother
 * of type B. The values asserted here are the ones the tutorial page and
 * {@code tools/first-use/expected.txt} pin.
 */
public class BloodTypeQueryTest {

	/**
	 * The states of {@code PERSON.BLOODTYPE} as the plug-in reads them from the database ({@code GROUP BY}, so in
	 * Derby's order): the order of the rows of every table below.
	 */
	static final String[] STATES = { "A", "AB", "B", "O" };

	/**
	 * The tutorial's table: P(child's blood type | mother's blood type), one column per mother's type, in the order
	 * of {@link #STATES}, rows in the same order. The numbers are made up for the tutorial (the child has the
	 * mother's type with 70 %, each other type with 10 %), not genetics: real inheritance needs both parents.
	 */
	static final float[][] CHILD_GIVEN_MOTHER = {
			// mother A: child A, AB, B, O
			{ 0.7f, 0.1f, 0.1f, 0.1f },
			// mother AB
			{ 0.1f, 0.7f, 0.1f, 0.1f },
			// mother B
			{ 0.1f, 0.1f, 0.7f, 0.1f },
			// mother O
			{ 0.1f, 0.1f, 0.1f, 0.7f } };

	/**
	 * The path the reader picks in the window's path dialog: from the mother's blood type, through her {@code ID}, to
	 * the child's {@code MOTHER} and blood type. The other path through {@code MOTHER} reads the relation the other
	 * way round (the child's children) and finds no one for XX.
	 */
	static final String MOTHER_PATH = "PERSON.BLOODTYPE PERSON.ID PERSON.MOTHER PERSON.BLOODTYPE";

	/** The copy of the example database this test opens: Derby writes into the folder it opens. */
	private Path dbCopy;

	private DBControllerImp db;

	private PrmController prm;

	/**
	 * Copies the example database under {@code target/} and connects to the copy.
	 *
	 * @throws Exception if the copy or the connection fails
	 */
	@Before
	public void setUp() throws Exception {
		dbCopy = Files.createTempDirectory(new File("target").toPath(), "bloodtype-2384-").resolve("BloodType.db");
		copyTree(new File("examples/bloodType/BloodType.db").toPath(), dbCopy);
		db = new DBControllerImp();
		db.init("jdbc:derby:" + dbCopy.toAbsolutePath());
		prm = new PrmController();
	}

	/**
	 * Shuts the database down and deletes the copy.
	 *
	 * @throws IOException if the copy cannot be deleted
	 */
	@After
	public void tearDown() throws IOException {
		if (db != null) {
			db.end();
		}
		Path folder = dbCopy.getParent();
		try (Stream<Path> walk = Files.walk(folder)) {
			walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
		}
	}

	/**
	 * The plug-in reads the four blood types from the example, in the order the tutorial's table uses.
	 */
	@Test
	public void statesComeFromTheDatabaseInTheTablesOrder() {
		assertArrayEquals(STATES, db.getPossibleValues(bloodType()));
	}

	/**
	 * Of the paths the window offers from a person's blood type to a person's blood type, {@link #MOTHER_PATH} is
	 * one: the one the reader picks.
	 */
	@Test
	public void theWindowOffersAPathThroughMother() {
		assertNotNull(motherPath());
	}

	/**
	 * XX's blood type, with the mother's B from the database as evidence: the table's column for a mother of type B.
	 *
	 * @throws Exception if the compilation fails
	 */
	@Test
	public void xxsBloodTypeFollowsHerMothersB() throws Exception {
		ProbabilisticNetwork net = compileForXX();

		// XX, her mother baraja, and baraja's other child, bacteria cabeluda (id 10), who is O in the database
		assertEquals("three nodes: XX, her mother and her mother's other child", 3, net.getNodeCount());
		ProbabilisticNode sibling = (ProbabilisticNode) net.getNode("PERSON 10 BLOODTYPE");
		assertNotNull(sibling);
		assertEquals("the other child's O is evidence", 1f, sibling.getMarginalAt(index("O")), 1e-4f);
		ProbabilisticNode mother = (ProbabilisticNode) net.getNode("PERSON 12 BLOODTYPE");
		assertNotNull(mother);
		assertEquals("the mother's B is evidence", 1f, mother.getMarginalAt(index("B")), 1e-4f);

		ProbabilisticNode xx = (ProbabilisticNode) net.getNode("PERSON 34 BLOODTYPE");
		assertNotNull(xx);
		float[] expected = CHILD_GIVEN_MOTHER[index("B")];
		for (int i = 0; i < STATES.length; i++) {
			assertEquals(STATES[i], STATES[i], xx.getStateAt(i));
			assertEquals("P(XX = " + STATES[i] + ")", expected[i], xx.getMarginalAt(i), 1e-4f);
		}
	}

	/**
	 * Before #2384 the compiler bound the text "null" of baraja's empty {@code MOTHER} to the INTEGER key and Derby
	 * failed the whole query; this test then threw instead of compiling. Both pages show the numbers the compiler
	 * gives: the XX row of the result table in {@code docs/tutorials/prm.md} and {@code docs/pt/prm.md}.
	 *
	 * @throws Exception if the compilation fails or a page cannot be read
	 */
	@Test
	public void bothPagesShowTheseNumbers() throws Exception {
		ProbabilisticNode xx = (ProbabilisticNode) compileForXX().getNode("PERSON 34 BLOODTYPE");
		StringBuilder row = new StringBuilder("| PERSON 34 BLOODTYPE (XX) |");
		for (int i = 0; i < STATES.length; i++) {
			row.append(String.format(java.util.Locale.ROOT, " %.2f %% |", xx.getMarginalAt(i) * 100));
		}
		for (String page : new String[] { "../../docs/tutorials/prm.md", "../../docs/pt/prm.md" }) {
			String text = new String(Files.readAllBytes(new File(page).toPath()), java.nio.charset.StandardCharsets.UTF_8);
			assertTrue(page + " should have the row " + row, text.contains(row.toString()));
		}
	}

	/**
	 * Builds the tutorial's model as the window does ({@code PRMProcessPanel}: the dependency, then the two tables of
	 * an attribute that depends on itself, the prior read from the data and the conditional one) and compiles it
	 * from XX's blood type, as clicking her empty cell does.
	 *
	 * @return the compiled network
	 * @throws Exception if the compilation fails
	 */
	ProbabilisticNetwork compileForXX() throws Exception {
		Attribute bloodType = bloodType();
		ParentRel rel = new ParentRel(bloodType, bloodType);
		rel.setPath(motherPath());
		rel.setAggregateFunction(AggregateFunctionName.values()[0]);
		prm.addParent(rel);

		// the prior: the share of each blood type among the people whose type is known, as the window fills it
		ProbabilisticNode priorNode = node("BLOODTYPE", null);
		PotentialTable prior = priorNode.getProbabilityFunction();
		prior.addVariable(priorNode);
		double[] shares = db.getStateProbability(new unbbayes.prm.model.AttributeStates(bloodType, STATES));
		for (int i = 0; i < STATES.length; i++) {
			prior.setValue(i, (float) shares[i]);
		}

		// the conditional table: rows the child's type, columns the mother's
		ProbabilisticNode child = node("BLOODTYPE", null);
		ProbabilisticNode parent = node("BLOODTYPE", rel.getIdRelationsShip());
		PotentialTable conditional = child.getProbabilityFunction();
		conditional.addVariable(child);
		conditional.addVariable(parent);
		for (int m = 0; m < STATES.length; m++) {
			for (int c = 0; c < STATES.length; c++) {
				conditional.setValue(m * STATES.length + c, CHILD_GIVEN_MOTHER[m][c]);
			}
		}
		prm.setCPD(bloodType, new PotentialTable[] { prior, conditional });

		Table person = bloodType.getTable();
		PrmCompiler compiler = new PrmCompiler(prm, db);
		return (ProbabilisticNetwork) compiler.compile(person, person.findColumn("ID"), "34",
				bloodType.getAttribute(), null);
	}

	private Attribute bloodType() {
		Table person = db.getRelSchema().findTable("PERSON");
		return new Attribute(person, person.findColumn("BLOODTYPE"));
	}

	/**
	 * @return {@link #MOTHER_PATH} among the paths the window offers, or {@code null}
	 */
	private Attribute[] motherPath() {
		Attribute bloodType = bloodType();
		List<Attribute[]> paths = new PathFinderAlgorithm().getPossiblePaths(db.getRelSchema(), bloodType, bloodType);
		for (Attribute[] path : paths) {
			if (MOTHER_PATH.equals(PathFinderAlgorithm.pathToString(path).trim())) {
				return path;
			}
		}
		return null;
	}

	private static ProbabilisticNode node(String name, String description) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(description);
		for (String state : STATES) {
			node.appendState(state);
		}
		return node;
	}

	private static int index(String state) {
		for (int i = 0; i < STATES.length; i++) {
			if (STATES[i].equals(state)) {
				return i;
			}
		}
		throw new IllegalArgumentException(state);
	}

	private static void copyTree(Path from, Path to) throws IOException {
		List<Path> all = new ArrayList<>();
		try (Stream<Path> walk = Files.walk(from)) {
			walk.forEach(all::add);
		}
		for (Path p : all) {
			Path target = to.resolve(from.relativize(p).toString());
			if (Files.isDirectory(p)) {
				Files.createDirectories(target);
			} else {
				Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
			}
		}
	}
}
