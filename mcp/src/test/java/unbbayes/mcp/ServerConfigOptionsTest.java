package unbbayes.mcp;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;

import org.junit.Test;

/**
 * Options of {@link ServerConfig} that are not about HTTP (#2043): {@code --version} and {@code -V} need no
 * {@code --root}, and an option the server does not know is named in the error instead of reading as "missing
 * value after" or swallowing the next argument.
 */
public class ServerConfigOptionsTest {

	private static ServerConfig parse(String... args) {
		return ServerConfig.parse(args, Collections.<String, String>emptyMap());
	}

	private static String failure(String... args) {
		try {
			parse(args);
		} catch (IllegalArgumentException e) {
			return e.getMessage();
		}
		fail("expected an IllegalArgumentException for " + java.util.Arrays.toString(args));
		return null;
	}

	@Test
	public void versionNeedsNoRoot() {
		assertTrue(parse("--version").isVersion());
		assertFalse(parse("--version").isHelp());
	}

	@Test
	public void shortVersionNeedsNoRoot() {
		assertTrue(parse("-V").isVersion());
	}

	@Test
	public void noVersionByDefault() {
		assertFalse(parse("--help").isVersion());
	}

	@Test
	public void unknownFlagIsNamed() {
		assertTrue(failure("--bogus").equals("unknown option: --bogus"));
	}

	@Test
	public void unknownFlagFollowedByAValueIsNamedNotSwallowed() {
		assertTrue(failure("--bogus", "x").equals("unknown option: --bogus"));
	}

	@Test
	public void misspeltVersionIsNamed() {
		assertTrue(failure("--versoin").equals("unknown option: --versoin"));
	}

	@Test
	public void aKnownOptionWithoutItsValueStillSaysMissingValue() {
		assertTrue(failure("--max-nodes").equals("missing value after --max-nodes"));
	}

	@Test
	public void helpListsVersion() {
		assertTrue(ServerConfig.USAGE.contains("--version"));
	}
}
