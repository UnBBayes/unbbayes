package unbbayes.prm.controller.dao.imp;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Comparator;

import org.apache.ddlutils.model.Column;
import org.apache.ddlutils.model.Table;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prm.model.Attribute;
import unbbayes.prm.model.AttributeStates;
import unbbayes.prm.model.ParentRel;

/**
 * {@link DBControllerImp} binds row values as SQL parameters instead of writing them into the query (issue #321).
 * <p>
 * Each test runs on a fresh embedded Derby database with one self-referencing table,
 * {@code PERSON(ID, NAME, BLOODTYPE, MOTHER -> PERSON.ID)}, whose ids and states contain a single quote. Before
 * the fix every query below wrapped the value in quotes and concatenated it, so a {@code '} made Derby reject the
 * statement, and a crafted id such as {@code x' OR '1'='1} matched rows it should not.
 */
public class DBControllerImpSqlParametersTest {

	/** An id with a quote, the case the old string-built SQL could not query. */
	private static final String OBRIEN = "o'brien";

	/** An id that rewrote the old WHERE clause into one that is always true. */
	private static final String INJECTION = "x' OR '1'='1";

	/** Folder of this test's database, under {@code target/} so {@code mvn clean} removes it. */
	private File dbFolder;

	/** The controller under test, connected to {@link #dbFolder}. */
	private DBControllerImp controller;

	/** The PERSON table as DdlUtils reads it from the database. */
	private Table person;

	/**
	 * Creates the database and its rows with plain JDBC, then connects the controller to it.
	 *
	 * @throws Exception if Derby cannot create the database
	 */
	@Before
	public void setUp() throws Exception {
		dbFolder = new File("target", "derby-321-" + System.nanoTime());
		String url = "jdbc:derby:" + dbFolder.getPath();
		Class.forName("org.apache.derby.jdbc.EmbeddedDriver");
		try (Connection connection = DriverManager.getConnection(url + ";create=true");
				Statement statement = connection.createStatement()) {
			statement.executeUpdate("CREATE TABLE PERSON (ID VARCHAR(20) NOT NULL PRIMARY KEY, "
					+ "NAME VARCHAR(40), BLOODTYPE VARCHAR(10), MOTHER VARCHAR(20))");
			statement.executeUpdate("ALTER TABLE PERSON ADD CONSTRAINT PERSON_MOTHER "
					+ "FOREIGN KEY (MOTHER) REFERENCES PERSON (ID)");
			// A mother whose id has a quote, her two children, and a fourth person; one blood type has a quote too.
			statement.executeUpdate("INSERT INTO PERSON VALUES ('o''brien', 'Mary O''Brien', 'A''', NULL)");
			statement.executeUpdate("INSERT INTO PERSON VALUES ('kid1', 'Ann', 'B', 'o''brien')");
			statement.executeUpdate("INSERT INTO PERSON VALUES ('kid2', 'Bob', 'B', 'o''brien')");
			statement.executeUpdate("INSERT INTO PERSON VALUES ('other', 'Carl', 'B', NULL)");
		}
		controller = new DBControllerImp();
		controller.init(url);
		person = controller.getRelSchema().findTable("PERSON");
		assertNotNull("DdlUtils should read the PERSON table", person);
	}

	/**
	 * Closes the controller's connection and deletes the database folder.
	 */
	@After
	public void tearDown() {
		try {
			controller.end();
		} catch (RuntimeException e) {
			// Derby reports a successful shutdown as an exception; nothing to do.
		}
		try {
			DriverManager.getConnection("jdbc:derby:" + dbFolder.getPath() + ";shutdown=true");
		} catch (SQLException expectedOnShutdown) {
			// Derby always signals a shutdown with an SQLException.
		}
		delete(dbFolder);
	}

	/** The id-to-value lookup finds a row whose id has a quote. */
	@Test
	public void specificValueByIdWithAQuote() {
		assertEquals("Mary O'Brien", controller.getSpecificValue(column("NAME"), attribute("ID"), OBRIEN));
	}

	/** A crafted id is a value, not SQL: it matches no row. */
	@Test
	public void specificValueByIdIsNotInjectable() {
		assertNull(controller.getSpecificValue(column("NAME"), attribute("ID"), INJECTION));
	}

	/** The lookup through a foreign key binds the origin id: Ann's mother is found by Ann's id. */
	@Test
	public void specificValueThroughForeignKey() {
		assertEquals("Mary O'Brien", controller.getSpecificValue(column("NAME"), attribute("ID"),
				attribute("MOTHER"), attribute("ID"), "kid1"));
		assertNull(controller.getSpecificValue(column("NAME"), attribute("ID"), attribute("MOTHER"),
				attribute("ID"), INJECTION));
	}

	/** With no row of any state, every state is as likely, not impossible. */
	@Test
	public void statesThatNoRowHasAreEquallyLikely() {
		double[] shares = controller.getStateProbability(new AttributeStates(attribute("BLOODTYPE"), new String[] { "X", "Y", "Z", "W" }));
		assertArrayEquals(new double[] { 0.25, 0.25, 0.25, 0.25 }, shares, 1e-12);
	}

	/** State counts bind the state: "A'" is one of four rows, "B" three. */
	@Test
	public void stateProbabilityWithAQuoteInAState() {
		double[] probabilities = controller
				.getStateProbability(new AttributeStates(attribute("BLOODTYPE"), new String[] { "A'", "B" }));
		assertArrayEquals(new double[] { 0.25, 0.75 }, probabilities, 1e-9);
	}

	/**
	 * Parent instances along the slot chain BLOODTYPE -> MOTHER -> ID -> BLOODTYPE: the rows whose MOTHER is the
	 * given id, which has a quote.
	 */
	@Test
	public void parentRelatedInstancesWithAQuoteInTheId() {
		String[][] rows = sorted(controller.getParentRelatedInstances(motherRelationship(), OBRIEN));
		assertArrayEquals(new String[][] { { "kid1", "B" }, { "kid2", "B" } }, rows);
		assertEquals(0, controller.getParentRelatedInstances(motherRelationship(), INJECTION).length);
	}

	/** Child instances along the same chain bind both the key and the index value. */
	@Test
	public void childRelatedInstancesWithAQuoteInTheId() {
		String[][] rows = controller.getChildRelatedInstances(motherRelationship(), OBRIEN, column("ID"), OBRIEN);
		assertArrayEquals(new String[][] { { OBRIEN, "A'" } }, rows);
		assertEquals(0, controller.getChildRelatedInstances(motherRelationship(), INJECTION, column("ID"),
				INJECTION).length);
	}

	/** @return the relationship child BLOODTYPE, parent BLOODTYPE through MOTHER -> ID, as the PRM editor builds it */
	private ParentRel motherRelationship() {
		ParentRel relationship = new ParentRel(attribute("BLOODTYPE"), attribute("BLOODTYPE"));
		relationship.setPath(new Attribute[] { attribute("BLOODTYPE"), attribute("MOTHER"), attribute("ID"),
				attribute("BLOODTYPE") });
		return relationship;
	}

	/** @return the PERSON column with that name */
	private Column column(String name) {
		Column column = person.findColumn(name);
		assertNotNull("PERSON." + name, column);
		return column;
	}

	/** @return the PERSON attribute with that column name */
	private Attribute attribute(String name) {
		return new Attribute(person, column(name));
	}

	/** @return the rows sorted by their first cell, so the test does not depend on the database's order */
	private static String[][] sorted(String[][] rows) {
		String[][] copy = rows.clone();
		Arrays.sort(copy, Comparator.comparing((String[] row) -> row[0]));
		return copy;
	}

	/** Deletes a file or a folder and everything in it. */
	private static void delete(File file) {
		File[] children = file.listFiles();
		if (children != null) {
			for (File child : children) {
				delete(child);
			}
		}
		file.delete();
	}
}
