package unbbayes.prm.controller.dao.imp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.apache.derby.jdbc.EmbeddedDataSource;
import org.junit.Test;

/**
 * Parsing of the JDBC URL in {@link DBControllerImp#init(String)} (#175). The
 * parsing tests need no database. {@link #testInitOpensDerbyDatabase()}
 * creates a throwaway embedded Derby database under <code>target/</code>.
 */
public class DBControllerImpUrlTest {

	@Test
	public void testDerbyUrlWithoutAttributes() {
		String url = "jdbc:derby:examples/movies/MovieTest.db";
		assertEquals("examples/movies/MovieTest.db",
				DBControllerImp.getDerbyDatabaseName(url));
		assertNull(DBControllerImp.getDerbyConnectionAttributes(url));

		// one-character name: the old code returned an empty name
		assertEquals("a", DBControllerImp.getDerbyDatabaseName("jdbc:derby:a"));
	}

	@Test
	public void testDerbyUrlWithAttributes() {
		String url = "jdbc:derby:examples/movies/MovieTest.db;create=true";
		assertEquals("examples/movies/MovieTest.db",
				DBControllerImp.getDerbyDatabaseName(url));
		assertEquals("create=true",
				DBControllerImp.getDerbyConnectionAttributes(url));

		url = "jdbc:derby:foo;create=true;user=app";
		assertEquals("foo", DBControllerImp.getDerbyDatabaseName(url));
		assertEquals("create=true;user=app",
				DBControllerImp.getDerbyConnectionAttributes(url));

		// a trailing ';' has no attributes
		url = "jdbc:derby:foo;";
		assertEquals("foo", DBControllerImp.getDerbyDatabaseName(url));
		assertNull(DBControllerImp.getDerbyConnectionAttributes(url));
	}

	@Test
	public void testDerbyUrlWithQuestionMark() {
		// Derby does not use '?', but the old code accepted it
		String url = "jdbc:derby:examples/movies/MovieTest.db?foo=bar";
		assertEquals("examples/movies/MovieTest.db",
				DBControllerImp.getDerbyDatabaseName(url));
		assertNull(DBControllerImp.getDerbyConnectionAttributes(url));
	}

	@Test
	public void testDerbyUrlWithColonInName() {
		// Windows path: the old code cut at the last ':'
		assertEquals("C:/data/MovieTest.db", DBControllerImp
				.getDerbyDatabaseName("jdbc:derby:C:/data/MovieTest.db"));
		// Derby subsubprotocol, part of the database name
		assertEquals("directory:data/MovieTest.db", DBControllerImp
				.getDerbyDatabaseName("jdbc:derby:directory:data/MovieTest.db"));
	}

	/**
	 * Creates a Derby database with ";create=true", then opens it again with
	 * a URL that has no attributes and no '?'. Before #175 was fixed, the
	 * second URL lost its last character.
	 */
	@Test
	public void testInitOpensDerbyDatabase() throws Exception {
		File dir = new File("target", "derby175").getAbsoluteFile();
		File db = new File(dir, "test.db");
		dir.mkdirs();
		// keep derby.log out of the source tree
		String logBackup = System.getProperty("derby.stream.error.file");
		System.setProperty("derby.stream.error.file",
				new File(dir, "derby.log").getPath());
		try {
			String path = db.getPath().replace(File.separatorChar, '/');

			DBControllerImp controller = new DBControllerImp();
			controller.init("jdbc:derby:" + path + ";create=true");
			EmbeddedDataSource ds = (EmbeddedDataSource) controller.platform
					.getDataSource();
			assertEquals(path, ds.getDatabaseName());
			assertEquals("create=true", ds.getConnectionAttributes());
			assertNotNull(controller.getRelSchema());
			assertTrue(db.isDirectory());

			controller = new DBControllerImp();
			controller.init("jdbc:derby:" + path);
			ds = (EmbeddedDataSource) controller.platform.getDataSource();
			assertEquals(path, ds.getDatabaseName());
			assertNull(ds.getConnectionAttributes());
			assertNotNull(controller.getRelSchema());
		} finally {
			if (logBackup == null) {
				System.clearProperty("derby.stream.error.file");
			} else {
				System.setProperty("derby.stream.error.file", logBackup);
			}
		}
	}
}
