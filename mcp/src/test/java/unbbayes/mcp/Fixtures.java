package unbbayes.mcp;

import java.io.File;
import java.nio.file.Path;

/** The networks under src/test/resources/networks (copies of release-examples and core test fixtures). */
final class Fixtures {

	private Fixtures() {}

	/** The folder of the fixtures, used as the --root of the tests. */
	static Path root() {
		try {
			return new File(Fixtures.class.getResource("/networks/asia.net").toURI()).getParentFile().toPath().toRealPath();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** The tools of a server with these options. */
	static McpTools tools(ServerConfig config) {
		try {
			return new McpTools(config);
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}

	static String path(String name) {
		return root().resolve(name).toString();
	}
}
