package unbbayes.prm.controller.dao.imp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Iterator;

import org.apache.commons.beanutils.DynaBean;
import org.apache.ddlutils.model.Database;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * {@link DBControllerImp#getRelSchema()} reads the schema once per connection (#2694): queries reuse it, and a new
 * {@link DBControllerImp#init(String)} reads it again. On an embedded Derby database under {@code target/}.
 */
public class DBControllerImpSchemaCacheTest {

	private File dbFolder;
	private String url;
	private DBControllerImp controller;

	@Before
	public void setUp() throws Exception {
		dbFolder = new File("target", "derby-2694-" + System.nanoTime());
		url = "jdbc:derby:" + dbFolder.getPath();
		Class.forName("org.apache.derby.jdbc.EmbeddedDriver");
		try (Connection connection = DriverManager.getConnection(url + ";create=true");
				Statement statement = connection.createStatement()) {
			statement.executeUpdate("CREATE TABLE PERSON (ID VARCHAR(20) NOT NULL PRIMARY KEY, NAME VARCHAR(40))");
			statement.executeUpdate("INSERT INTO PERSON VALUES ('p1', 'Ann')");
		}
		controller = new DBControllerImp();
		controller.init(url);
	}

	@After
	public void tearDown() {
		try {
			controller.end();
		} catch (RuntimeException e) {
			// Derby reports a successful shutdown as an exception; nothing to do.
		}
		try {
			DriverManager.getConnection(url + ";shutdown=true");
		} catch (SQLException expectedOnShutdown) {
			// Derby always signals a shutdown with an SQLException.
		}
		delete(dbFolder);
	}

	/** The same schema object comes back, and queries that use it still read the rows. */
	@Test
	public void theSchemaIsReadOnceAndQueriesStillWork() {
		Database first = controller.getRelSchema();
		assertNotNull(first.findTable("PERSON"));
		assertSame(first, controller.getRelSchema());
		Iterator<DynaBean> rows = controller.getTableValues(first.findTable("PERSON"));
		assertEquals("Ann", rows.next().get("NAME"));
		assertSame("a query does not read the schema again", first, controller.getRelSchema());
	}

	/** A table added while connected is seen after the next init, which reads the schema again. */
	@Test
	public void initReadsTheSchemaAgain() throws Exception {
		Database before = controller.getRelSchema();
		assertNull(before.findTable("SHIP"));
		try (Connection connection = DriverManager.getConnection(url);
				Statement statement = connection.createStatement()) {
			statement.executeUpdate("CREATE TABLE SHIP (ID VARCHAR(20) NOT NULL PRIMARY KEY)");
		}
		assertSame("kept until init", before, controller.getRelSchema());
		controller.init(url);
		Database after = controller.getRelSchema();
		assertNotSame(before, after);
		assertNotNull(after.findTable("SHIP"));
	}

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
