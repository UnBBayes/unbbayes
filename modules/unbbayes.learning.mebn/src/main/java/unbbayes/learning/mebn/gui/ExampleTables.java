package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

/**
 * The tables behind <i>Try example tables</i> (#3017): 400 objects, the regions they are in and the reports on them, drawn from the Vehicle
 * Identification MTheory. They are the tables of the pictures in docs/design/mebn-learning-0.3.md.
 */
final class ExampleTables {

	static final String[] FILES = { "Region.csv", "Object.csv", "Report.csv", "TimeStep.csv", "Object_TimeStep.csv", "Report_TimeStep.csv", "database.json" };

	private ExampleTables() {
	}

	/** @return where this user's copy goes */
	static File place() {
		return new File(new File(System.getProperty("user.home"), ".unbbayes"), "mebn-learning-examples/vehicles");
	}

	/** Copies the tables that aren't there yet: the user may have changed the others. */
	static File copyTo(File dir) throws IOException {
		Files.createDirectories(dir.toPath());
		for (String name : FILES) {
			File to = new File(dir, name);
			if (!to.exists()) {
				InputStream in = ExampleTables.class.getResourceAsStream("example/" + name);
				try {
					Files.copy(in, to.toPath());
				} finally {
					in.close();
				}
			}
		}
		return dir;
	}
}
