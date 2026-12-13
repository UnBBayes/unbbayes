package unbbayes.build;

import static org.junit.Assert.assertFalse;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * The early Spring Boot REST server ({@code modules/unbbayes.server.springframework.boot}) is retired (#1561,
 * #1564): deprecated in Core 4.49.0, removed in 4.50.0. Its replacement is REST API v1 of the web server (#1329).
 * These checks keep it gone: its folder, its entry in {@code modules/pom.xml}, and any build or CI file that names it.
 * The release notes under {@code tools/release/announce} and the design docs may still mention it (history).
 */
public class RetiredServerModuleTest {

	private static final String NAME = "unbbayes.server.springframework.boot";

	private static String read(String path) throws IOException {
		return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
	}

	/** The folder is gone. */
	@Test
	public void theModuleFolderIsGone() {
		assertFalse("modules/" + NAME + " must not exist", new File("modules/" + NAME).exists());
	}

	/** The modules reactor does not build it. */
	@Test
	public void theModulesReactorDoesNotListIt() throws IOException {
		assertFalse("modules/pom.xml still lists " + NAME, read("modules/pom.xml").contains(NAME));
	}

	/** No workflow, CI script or release script (outside the release announcement notes) refers to it. */
	@Test
	public void noWorkflowOrBuildScriptNamesIt() throws IOException {
		for (String dir : new String[] { ".github", "tools" }) {
			scan(new File(dir));
		}
	}

	private static void scan(File file) throws IOException {
		if (file.isDirectory()) {
			if (file.getName().equals("announce") || file.getName().equals("__pycache__")) {
				return; // the step-3 deprecation note names the module on purpose
			}
			File[] children = file.listFiles();
			if (children != null) {
				for (File child : children) {
					scan(child);
				}
			}
		} else if (file.length() < 1_000_000 && file.getName().matches(".*\\.(yml|yaml|sh|py|xml|txt|md|properties)$")) {
			assertFalse(file + " names the retired module " + NAME, read(file.getPath()).contains(NAME));
		}
	}
}
