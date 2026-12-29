package unbbayes.prm.controller.prm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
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
import unbbayes.prm.view.resources.Texts;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The PRM (RU) compiler on the plug-in's example {@code BloodType.db}, against a sum over all the worlds of the whole
 * database, written here from the tables alone (#3095). Each person's blood type is asked after it is erased from a copy
 * of the database, with one dependency (mother) and with two (mother and father).
 * <p>
 * The model that the sum uses: a person depends on the mother's and the father's types. A parent that isn't in the data
 * is unknown, with the "no parent" table of its dependency. A person with no parent in the data has the "no parent"
 * table: of the dependency through which they are a parent, if only one, else the first one.
 */
public class PrmAgainstEnumerationTest {

	private static final String[] PARENTS = { "MOTHER", "FATHER" };
	/** A different table for each dependency, so that taking one for the other shows. */
	private static final float[][] NO_PARENT = { { .1f, .2f, .3f, .4f }, { .4f, .3f, .2f, .1f } };

	private Path folder;
	private DBControllerImp db;
	private String url;
	/** The states of BLOODTYPE as the plug-in reads them: a type that nobody has is none. */
	private String[] states;

	@Before
	public void makeAFolder() throws IOException {
		folder = Files.createTempDirectory(new File("target").toPath(), "bloodtype-3095-");
	}

	@After
	public void delete() throws IOException {
		close();
		try (Stream<Path> walk = Files.walk(folder)) {
			walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
		}
	}

	private void close() {
		if (db != null) {
			db.end();
			db = null;
		}
	}

	/** Opens a new copy of the example database, without the blood type of {@code erased}. */
	private void open(String erased) throws Exception {
		close();
		Path dbCopy = Files.createTempDirectory(folder, "db-").resolve("BloodType.db");
		List<Path> all = new ArrayList<Path>();
		Path from = new File("examples/bloodType/BloodType.db").toPath();
		try (Stream<Path> walk = Files.walk(from)) {
			walk.forEach(all::add);
		}
		for (Path each : all) {
			Path target = dbCopy.resolve(from.relativize(each).toString());
			if (Files.isDirectory(each)) {
				Files.createDirectories(target);
			} else {
				Files.copy(each, target, StandardCopyOption.REPLACE_EXISTING);
			}
		}
		Files.createDirectories(dbCopy.resolve("log")); // git keeps no empty folder, and Derby wants this one
		url = "jdbc:derby:" + dbCopy.toAbsolutePath();
		if (erased != null) { // before the plug-in's connection, which keeps read locks
			try (Connection connection = DriverManager.getConnection(url); Statement statement = connection.createStatement()) {
				statement.executeUpdate("UPDATE PERSON SET BLOODTYPE = NULL WHERE ID = " + erased);
			}
		}
		db = new DBControllerImp();
		db.init(url);
		states = db.getPossibleValues(bloodType());
	}

	/** @return the first numbers of {@code table}, as many as there are states, adding to 1 */
	private float[] noParent(int dependency) {
		float[] out = Arrays.copyOf(NO_PARENT[dependency], states.length);
		float sum = 0;
		for (float each : out) {
			sum += each;
		}
		for (int i = 0; i < out.length; i++) {
			out[i] /= sum;
		}
		return out;
	}

	@Test
	public void oneDependency() throws Exception {
		askEveryone(1);
	}

	@Test
	public void theMothersAndTheFathers() throws Exception {
		askEveryone(2);
	}

	/** A row with no related row gets the "no parent" table, not a uniform answer. */
	@Test
	public void aPersonWithNoRelativeGetsTheNoParentTable() throws Exception {
		open("1");
		float[] shares = { .2f, .2f, .2f, .4f };
		assertEquals(shares.length, states.length);
		ProbabilisticNetwork net = compile(model(1, shares, conditional(1)), "1");
		ProbabilisticNode pedro = (ProbabilisticNode) net.getNode("PERSON 1 BLOODTYPE");
		for (int i = 0; i < states.length; i++) {
			assertEquals(states[i], shares[i], pedro.getMarginalAt(i), 1e-4f);
		}
	}

	/** Several rows are parents through one dependency (a mother's children): their columns are averaged (#4648). */
	@Test
	public void theMeanOfThreeAndFourParentsIsTheirAverage() throws Exception {
		for (int parents = 3; parents <= 4; parents++) {
			// every other row in turn is the child that isn't known
			for (int unknown = 0; unknown < parents; unknown++) {
				open(null);
				List<String> ids = new ArrayList<String>(rows().keySet());
				String mother = ids.get(0);
				List<String> children = ids.subList(1, parents + 1);
				makeChildren(mother, children, children.get(unknown));
				Map<String, String[]> rows = rows();
				float[] conditional = conditional(1);
				int n = states.length;
				// the sum over every state of the unknown child of its share times the average of the parents' columns
				double[] expected = new double[n];
				for (int guess = 0; guess < n; guess++) {
					for (String child : children) {
						int state = rows.get(child)[2] == null ? guess : Arrays.asList(states).indexOf(rows.get(child)[2]);
						for (int i = 0; i < n; i++) {
							expected[i] += noParent(0)[guess] * conditional[i + n * state] / parents;
						}
					}
				}
				ProbabilisticNetwork net = compile(childrenModel(AggregateFunctionName.mean, conditional), mother);
				ProbabilisticNode node = (ProbabilisticNode) net.getNode("PERSON " + mother + " BLOODTYPE");
				assertEquals(parents, node.getParentNodes().size());
				for (int i = 0; i < n; i++) {
					assertEquals(parents + " parents, " + states[i], expected[i], node.getMarginalAt(i), 1e-4f);
				}
			}
		}
	}

	/** The rows have no order, so there is no difference of several of them. */
	@Test
	public void subtractIsRefusedForMoreThanOneParent() throws Exception {
		for (int parents = 2; parents <= 3; parents++) {
			open(null);
			List<String> ids = new ArrayList<String>(rows().keySet());
			makeChildren(ids.get(0), ids.subList(1, parents + 1), null);
			try {
				compile(childrenModel(AggregateFunctionName.subtract, conditional(1)), ids.get(0));
				fail("subtract of " + parents + " parents");
			} catch (Exception e) {
				assertEquals(Texts.get("subtractManyParents"), e.getMessage());
			}
		}
	}

	/** Makes {@code children} the only relatives in the database, and erases the mother's type and the unknown one. */
	private void makeChildren(String mother, List<String> children, String unknown) throws Exception {
		try (Connection connection = DriverManager.getConnection(url); Statement statement = connection.createStatement()) {
			statement.executeUpdate("UPDATE PERSON SET MOTHER = NULL, FATHER = NULL");
			// every type stays in the database, so that the tables keep their size
			int person = 0;
			for (String id : rows().keySet()) {
				statement.executeUpdate("UPDATE PERSON SET BLOODTYPE = '" + states[person++ % states.length] + "' WHERE ID = " + id);
			}
			for (String child : children) {
				statement.executeUpdate("UPDATE PERSON SET MOTHER = " + mother + " WHERE ID = " + child);
			}
			statement.executeUpdate("UPDATE PERSON SET BLOODTYPE = NULL WHERE ID = " + mother);
			if (unknown != null) {
				statement.executeUpdate("UPDATE PERSON SET BLOODTYPE = NULL WHERE ID = " + unknown);
			}
		}
		// the plug-in orders the types as it finds them in the rows, and the tables must follow
		states = db.getPossibleValues(bloodType());
	}

	/** The person's type depends on those of their children. */
	private PrmController childrenModel(AggregateFunctionName function, float[] conditional) {
		PrmController prm = model(1, noParent(0), conditional);
		ParentRel rel = prm.parentsOf(bloodType())[0];
		String id = rel.getIdRelationsShip();
		rel.setPath(pathNamed("PERSON.BLOODTYPE PERSON.MOTHER PERSON.ID PERSON.BLOODTYPE"));
		rel.setAggregateFunction(function);
		assertEquals(id, rel.getIdRelationsShip());
		return prm;
	}

	private void askEveryone(int dependencies) throws Exception {
		open(null);
		List<String> everyone = new ArrayList<String>(rows().keySet());
		assertEquals("the example has nine people", 9, everyone.size());
		for (String id : everyone) {
			open(id);
			float[] expected = enumerate(dependencies, id, conditional(dependencies));
			ProbabilisticNetwork net = compile(model(dependencies, noParent(0), conditional(dependencies)), id);
			ProbabilisticNode node = (ProbabilisticNode) net.getNode("PERSON " + id + " BLOODTYPE");
			assertNotNull(node);
			for (int i = 0; i < states.length; i++) {
				assertEquals(dependencies + " dependencies, person " + id + ", " + states[i], expected[i], node.getMarginalAt(i), 1e-4f);
			}
		}
	}

	/** @return P(child | parents), with the child as the fastest variable and then the parents in order */
	private float[] conditional(int parents) {
		Random random = new Random(3095);
		float[] table = new float[(int) Math.pow(states.length, parents + 1)];
		for (int first = 0; first < table.length; first += states.length) {
			float sum = 0;
			for (int i = first; i < first + states.length; i++) {
				table[i] = 1 + random.nextInt(9);
				sum += table[i];
			}
			for (int i = first; i < first + states.length; i++) {
				table[i] /= sum;
			}
		}
		return table;
	}

	/** The model as the window stores it: the tables "no parent" of each dependency, then the conditional one. */
	private PrmController model(int dependencies, float[] firstNoParent, float[] conditional) {
		PrmController prm = new PrmController();
		Attribute bloodType = bloodType();
		List<ParentRel> rels = new ArrayList<ParentRel>();
		for (int d = 0; d < dependencies; d++) {
			ParentRel rel = new ParentRel(bloodType, bloodType);
			rel.setPath(path(PARENTS[d]));
			rel.setAggregateFunction(AggregateFunctionName.values()[0]);
			prm.addParent(rel);
			rels.add(rel);
		}
		List<PotentialTable> tables = new ArrayList<PotentialTable>();
		for (int d = 0; d < dependencies; d++) {
			ProbabilisticNode node = node(null);
			PotentialTable table = node.getProbabilityFunction();
			table.addVariable(node);
			for (int i = 0; i < states.length; i++) {
				table.setValue(i, d == 0 ? firstNoParent[i] : noParent(d)[i]);
			}
			tables.add(table);
		}
		ProbabilisticNode child = node(null);
		PotentialTable table = child.getProbabilityFunction();
		table.addVariable(child);
		for (ParentRel rel : rels) {
			table.addVariable(node(rel.getIdRelationsShip()));
		}
		for (int i = 0; i < conditional.length; i++) {
			table.setValue(i, conditional[i]);
		}
		tables.add(table);
		prm.setCPD(bloodType, tables.toArray(new PotentialTable[0]));
		return prm;
	}

	private ProbabilisticNetwork compile(PrmController prm, String id) throws Exception {
		Table person = bloodType().getTable();
		return (ProbabilisticNetwork) new PrmCompiler(prm, db).compile(person, person.findColumn("ID"), id, bloodType().getAttribute(), null);
	}

	/** @return the probability of each type of {@code asked}, summed over every world that agrees with the database */
	private float[] enumerate(int dependencies, String asked, float[] conditional) throws Exception {
		Map<String, String[]> rows = rows();
		List<String> ids = new ArrayList<String>(rows.keySet());
		List<String> unknown = new ArrayList<String>();
		for (String id : ids) {
			if (rows.get(id)[2] == null) {
				unknown.add(id);
			}
		}
		Map<String, Integer> state = new LinkedHashMap<String, Integer>();
		for (String id : ids) {
			if (rows.get(id)[2] != null) {
				state.put(id, Arrays.asList(states).indexOf(rows.get(id)[2]));
			}
		}
		double[] sum = new double[states.length];
		int worlds = (int) Math.pow(states.length, unknown.size());
		for (int world = 0; world < worlds; world++) {
			for (int i = 0, rest = world; i < unknown.size(); i++, rest /= states.length) {
				state.put(unknown.get(i), rest % states.length);
			}
			double p = 1;
			for (String id : ids) {
				p *= chance(dependencies, id, rows, state, conditional);
			}
			sum[state.get(asked)] += p;
		}
		double total = Arrays.stream(sum).sum();
		float[] out = new float[states.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = (float) (sum[i] / total);
		}
		return out;
	}

	private double chance(int dependencies, String id, Map<String, String[]> rows, Map<String, Integer> state, float[] conditional) {
		int child = state.get(id);
		boolean any = false;
		for (int d = 0; d < dependencies; d++) {
			any |= rows.get(id)[d] != null;
		}
		if (!any) {
			List<Integer> through = new ArrayList<Integer>();
			for (int d = 0; d < dependencies; d++) {
				for (String[] row : rows.values()) {
					if (id.equals(row[d])) {
						through.add(d);
						break;
					}
				}
			}
			return noParent(through.size() == 1 ? through.get(0) : 0)[child];
		}
		double p = 0;
		int combinations = (int) Math.pow(states.length, dependencies);
		for (int combination = 0; combination < combinations; combination++) {
			double weight = 1;
			for (int d = 0, rest = combination; d < dependencies; d++, rest /= states.length) {
				String parent = rows.get(id)[d];
				int value = rest % states.length;
				weight *= parent == null ? noParent(d)[value] : state.get(parent) == value ? 1 : 0;
			}
			p += weight * conditional[child + states.length * combination];
		}
		return p;
	}

	/** @return by id: the mother's id, the father's id and the blood type, each null if empty */
	private Map<String, String[]> rows() throws Exception {
		Map<String, String[]> rows = new LinkedHashMap<String, String[]>();
		try (Connection connection = DriverManager.getConnection(url); Statement statement = connection.createStatement();
				ResultSet result = statement.executeQuery("SELECT ID, MOTHER, FATHER, BLOODTYPE FROM PERSON ORDER BY ID")) {
			while (result.next()) {
				rows.put(result.getString(1), new String[] { result.getString(2), result.getString(3), result.getString(4) });
			}
		}
		return rows;
	}

	private Attribute bloodType() {
		Table person = db.getRelSchema().findTable("PERSON");
		return new Attribute(person, person.findColumn("BLOODTYPE"));
	}

	private Attribute[] path(String key) {
		return pathNamed("PERSON.BLOODTYPE PERSON.ID PERSON." + key + " PERSON.BLOODTYPE");
	}

	private Attribute[] pathNamed(String wanted) {
		for (Attribute[] path : new PathFinderAlgorithm().getPossiblePaths(db.getRelSchema(), bloodType(), bloodType())) {
			if (wanted.equals(PathFinderAlgorithm.pathToString(path).trim())) {
				return path;
			}
		}
		throw new AssertionError("no path " + wanted);
	}

	private ProbabilisticNode node(String description) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("BLOODTYPE");
		node.setDescription(description);
		for (String state : states) {
			node.appendState(state);
		}
		return node;
	}
}
