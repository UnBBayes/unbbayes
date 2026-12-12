package unbbayes.prm.controller.dao.imp;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.stream.Stream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The example databases made with Derby 10.1 still open with the Derby the module uses now (issue #322).
 * <p>
 * Git and the plug-in ZIP keep no empty folders, so a checkout or an unpacked ZIP has
 * {@code examples/bloodType/BloodType.db} without its {@code log/} folder. Derby 10.14 refuses to boot such a
 * database ("Cannot create log file", XSLAQ); {@link DBControllerImp#init(String)} creates the folder first. The
 * "PRM.ru from Java" tutorial ({@code docs/tutorials/prm-api.md}, PrmRuSchema) opens a copy the same way.
 */
public class DBControllerImpOldDerbyExampleTest {

	/** The example as git keeps it: {@code seg0/} and {@code service.properties}, no {@code log/}. */
	private static final Path EXAMPLE = new File("examples/bloodType/BloodType.db").toPath();

	/** The copy this test opens, under {@code target/} so {@code mvn clean} removes it. */
	private Path copy;

	/** The controller under test. */
	private DBControllerImp controller;

	/**
	 * Copies the example, leaving out any {@code log/} a local run may have added.
	 *
	 * @throws IOException if the copy fails
	 */
	@Before
	public void copyExample() throws IOException {
		assertTrue("run from the module folder: " + EXAMPLE.toAbsolutePath(), Files.isDirectory(EXAMPLE));
		copy = new File("target", "bloodtype-322-" + System.nanoTime()).toPath().resolve("BloodType.db");
		try (Stream<Path> walk = Files.walk(EXAMPLE)) {
			for (Path source : (Iterable<Path>) walk::iterator) {
				Path relative = EXAMPLE.relativize(source);
				if (relative.startsWith("log")) {
					continue;
				}
				Path target = copy.resolve(relative.toString());
				if (Files.isDirectory(source)) {
					Files.createDirectories(target);
				} else {
					Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
		assertFalse("the copy starts without log/", Files.exists(copy.resolve("log")));
	}

	/** Shuts the database down and deletes the copy. */
	@After
	public void tearDown() throws IOException {
		if (controller != null) {
			try {
				controller.end();
			} catch (RuntimeException e) {
				// Derby reports a successful shutdown as an exception.
			}
		}
		try {
			DriverManager.getConnection("jdbc:derby:" + copy + ";shutdown=true");
		} catch (SQLException expectedOnShutdown) {
			// Derby always signals a shutdown with an SQLException.
		}
		try (Stream<Path> walk = Files.walk(copy.getParent())) {
			walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(p -> p.toFile().delete());
		}
	}

	/** The controller opens the 10.1 example and reads its PERSON table. */
	@Test
	public void opensTheExampleWithoutLogFolder() throws Exception {
		controller = new DBControllerImp();
		controller.init("jdbc:derby:" + copy);
		assertNotNull("PERSON table of the blood type example", controller.getRelSchema().findTable("PERSON", false));
		assertTrue("Derby wrote its log", Files.isDirectory(copy.resolve("log")));
	}

	/** The helper creates log/ only in a folder that holds a Derby database. */
	@Test
	public void createsLogFolderOnlyForAnExistingDatabase() throws IOException {
		assertTrue(DBControllerImp.ensureDerbyLogFolder(copy.toString()));
		assertFalse("second call: already there", DBControllerImp.ensureDerbyLogFolder(copy.toString()));
		Path empty = Files.createDirectories(copy.getParent().resolve("not-a-database"));
		assertFalse(DBControllerImp.ensureDerbyLogFolder(empty.toString()));
		assertFalse(Files.exists(empty.resolve("log")));
	}
}
