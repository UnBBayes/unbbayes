package unbbayes.prm.controller.prm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;

import org.apache.ddlutils.model.Table;
import org.junit.After;
import org.junit.Test;

import unbbayes.prm.controller.dao.imp.DBControllerImp;
import unbbayes.prm.model.AggregateFunctionName;
import unbbayes.prm.model.Attribute;
import unbbayes.prm.model.ParentRel;
import unbbayes.prm.util.PathFinderAlgorithm;
import unbbayes.prm.view.resources.Texts;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TablesRefusedException;

/**
 * Observations that can't all be true give an exception with a message, not a network of zeros (#4824): with linked
 * tables and with a family tree, on databases in memory where each child is for certain what its parent is.
 */
public class ImpossibleObservationsTest {

	private static int databases;

	private DBControllerImp db;
	private String url;

	@After
	public void drop() {
		if (db != null) {
			db.end();
			db = null;
		}
		try {
			DriverManager.getConnection(url + ";drop=true");
		} catch (SQLException dropped) {
			// Derby says in an exception that it dropped the database
		}
	}

	@Test
	public void linkedTables() throws Exception {
		openLinkedTables("'b'");
		assertMessage("CHILD r X", "CHILD r X = b", "PARENT r X = a", "CHILD.X, PARENT.X");
	}

	@Test
	public void possibleObservationsCompileAsBefore() throws Exception {
		openLinkedTables("NULL");
		ProbabilisticNetwork net = compile(linkedModel(1, 0, 0, 1), "CHILD");
		assertEquals(1f, ((ProbabilisticNode) net.getNode("CHILD r X")).getMarginalAt(0), 1e-6f);
	}

	/**
	 * A column of zeros, as a model saved before #1413 can have: the core refuses the table and names it. It must not be
	 * reported as observations that can't be true.
	 */
	@Test
	public void aColumnOfZerosIsNotReportedAsImpossibleObservations() throws Exception {
		openLinkedTables("NULL");
		try {
			compile(linkedModel(1, 0, 0, 0), "CHILD");
			fail("the table has a column without a number");
		} catch (TablesRefusedException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("CHILD r X"));
		}
	}

	@Test
	public void aFamilyTree() throws Exception {
		open("CREATE TABLE PERSON (ID VARCHAR(5) NOT NULL PRIMARY KEY, MOTHER VARCHAR(5), X VARCHAR(5))",
				"ALTER TABLE PERSON ADD CONSTRAINT FK_M FOREIGN KEY (MOTHER) REFERENCES PERSON (ID)",
				"INSERT INTO PERSON VALUES ('m', NULL, 'a')", "INSERT INTO PERSON VALUES ('r', 'm', 'b')");
		Attribute type = attribute("PERSON");
		PrmController prm = new PrmController();
		ParentRel rel = rel(type, type, "PERSON.X PERSON.ID PERSON.MOTHER PERSON.X");
		prm.addParent(rel);
		prm.setCPD(type, new PotentialTable[] { table(null, .5f, .5f), table(rel, 1, 0, 0, 1) });
		try {
			compile(prm, "PERSON");
			fail("the values are impossible");
		} catch (ImpossibleEvidenceException expected) {
			String message = expected.getMessage();
			assertTrue(message, message.startsWith(Texts.get("impossibleObservations")));
			assertTrue(message, message.contains("PERSON m X = a") && message.contains("PERSON r X = b"));
		}
	}

	/** A database can give thousands of observations: the message lists the first ones and counts the rest. */
	@Test
	public void aLongListOfObservationsIsCutShort() throws Exception {
		String[] lines = messageOfAChain(PrmCompiler.LISTED_OBSERVATIONS + 5);
		// why, the columns, the listed observations, how many more
		assertEquals(PrmCompiler.LISTED_OBSERVATIONS + 3, lines.length);
		assertEquals(MessageFormat.format(Texts.get("moreObservations"), 5), lines[lines.length - 1]);
	}

	/** "and 1 more" would take the line that the observation itself needs, so all are listed. */
	@Test
	public void oneMoreThanTheLimitIsListed() throws Exception {
		String[] lines = messageOfAChain(PrmCompiler.LISTED_OBSERVATIONS + 1);
		assertEquals(PrmCompiler.LISTED_OBSERVATIONS + 3, lines.length);
		assertTrue(lines[lines.length - 1], lines[lines.length - 1].startsWith("PERSON "));
	}

	/**
	 * @param observed how many persons to observe, each the child of the one before; the first one's value rules out the
	 *            others'
	 * @return the lines of the message
	 */
	private String[] messageOfAChain(int observed) throws Exception {
		List<String> statements = new ArrayList<String>();
		statements.add("CREATE TABLE PERSON (ID VARCHAR(5) NOT NULL PRIMARY KEY, MOTHER VARCHAR(5), X VARCHAR(5))");
		statements.add("ALTER TABLE PERSON ADD CONSTRAINT FK_M FOREIGN KEY (MOTHER) REFERENCES PERSON (ID)");
		statements.add("INSERT INTO PERSON VALUES ('p0', NULL, 'b')");
		int ancestors = observed - 1;
		for (int i = 1; i <= ancestors; i++) {
			String id = i == ancestors ? "r" : "p" + i;
			statements.add("INSERT INTO PERSON VALUES ('" + id + "', 'p" + (i - 1) + "', 'a')");
		}
		open(statements.toArray(new String[0]));
		Attribute type = attribute("PERSON");
		PrmController prm = new PrmController();
		ParentRel rel = rel(type, type, "PERSON.X PERSON.ID PERSON.MOTHER PERSON.X");
		prm.addParent(rel);
		prm.setCPD(type, new PotentialTable[] { table(null, .5f, .5f), table(rel, 1, 0, 0, 1) });
		try {
			compile(prm, "PERSON");
			throw new AssertionError("the values are impossible");
		} catch (ImpossibleEvidenceException expected) {
			return expected.getMessage().split("\n");
		}
	}

	/** A parent observed as "a" and a child with the given value, which is for certain the same by the table. */
	private void openLinkedTables(String child) throws Exception {
		open("CREATE TABLE PARENT (ID VARCHAR(5) NOT NULL PRIMARY KEY, X VARCHAR(5))",
				"CREATE TABLE CHILD (ID VARCHAR(5) NOT NULL PRIMARY KEY, P VARCHAR(5), X VARCHAR(5))",
				"ALTER TABLE CHILD ADD CONSTRAINT FK_P FOREIGN KEY (P) REFERENCES PARENT (ID)",
				"INSERT INTO PARENT VALUES ('r', 'a')", "INSERT INTO PARENT VALUES ('o', 'b')",
				"INSERT INTO CHILD VALUES ('r', 'r', " + child + ")", "INSERT INTO CHILD VALUES ('o', NULL, 'a')",
				"INSERT INTO CHILD VALUES ('p', NULL, 'b')");
	}

	private void assertMessage(String... parts) throws Exception {
		try {
			compile(linkedModel(1, 0, 0, 1), "CHILD");
			fail("the values are impossible");
		} catch (ImpossibleEvidenceException expected) {
			String message = expected.getMessage();
			assertTrue(message, message.startsWith(Texts.get("impossibleObservations")));
			for (String part : parts) {
				assertTrue(part + " in " + message, message.contains(part));
			}
		}
	}

	private PrmController linkedModel(float... conditional) {
		PrmController prm = new PrmController();
		Attribute parent = attribute("PARENT");
		Attribute child = attribute("CHILD");
		ParentRel rel = rel(parent, child, "PARENT.X PARENT.ID CHILD.P CHILD.X");
		prm.addParent(rel);
		prm.setCPD(parent, new PotentialTable[] { table(null, .5f, .5f) });
		prm.setCPD(child, new PotentialTable[] { table(null, .5f, .5f), table(rel, conditional) });
		return prm;
	}

	private void open(String... statements) throws Exception {
		url = "jdbc:derby:memory:impossible" + ++databases;
		try (Connection connection = DriverManager.getConnection(url + ";create=true");
				Statement statement = connection.createStatement()) {
			for (String each : statements) {
				statement.executeUpdate(each);
			}
		}
		db = new DBControllerImp();
		db.init(url);
	}

	private Attribute attribute(String name) {
		Table table = db.getRelSchema().findTable(name);
		return new Attribute(table, table.findColumn("X"));
	}

	private ParentRel rel(Attribute parent, Attribute child, String through) {
		ParentRel rel = new ParentRel(parent, child);
		List<String> offered = new ArrayList<String>();
		for (Attribute[] path : new PathFinderAlgorithm().getPossiblePaths(db.getRelSchema(), child, parent)) {
			String name = PathFinderAlgorithm.pathToString(path).trim();
			if (name.equals(through)) {
				rel.setPath(path);
				rel.setAggregateFunction(AggregateFunctionName.values()[0]);
				return rel;
			}
			offered.add(name);
		}
		throw new AssertionError("no path " + through + " among " + offered);
	}

	/** @return the table of a node with the states a and b, with a parent through {@code rel} if it isn't null */
	private PotentialTable table(ParentRel rel, float... values) {
		ProbabilisticNode node = node(null);
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		if (rel != null) {
			table.addVariable(node(rel.getIdRelationsShip()));
		}
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
		return table;
	}

	private ProbabilisticNode node(String description) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("X");
		node.setDescription(description);
		node.appendState("a");
		node.appendState("b");
		return node;
	}

	private ProbabilisticNetwork compile(PrmController prm, String name) throws Exception {
		Table table = db.getRelSchema().findTable(name);
		return (ProbabilisticNetwork) new PrmCompiler(prm, db).compile(table, table.findColumn("ID"), "r",
				table.findColumn("X"), null);
	}
}
