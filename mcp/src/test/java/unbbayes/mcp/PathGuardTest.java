package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Only files inside the --root folders can be opened (#138, rule 6). */
public class PathGuardTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private Path root;
	private Path outside;
	private PathGuard guard;

	@Before
	public void setUp() throws Exception {
		Path base = temp.getRoot().toPath().toRealPath();
		root = Files.createDirectories(base.resolve("root"));
		Files.createDirectories(root.resolve("sub"));
		Files.write(root.resolve("sub/inside.net"), "x".getBytes());
		// a sibling whose name starts with the root's name
		outside = Files.createDirectories(base.resolve("root2"));
		Files.write(outside.resolve("secret.net"), "x".getBytes());
		guard = new PathGuard(Collections.singletonList(root));
	}

	private void assertRefused(String code, String path) {
		try {
			guard.check(path);
			fail("expected " + code + " for " + path);
		} catch (ToolException e) {
			assertEquals(e.getMessage(), code, e.getCode());
		}
	}

	@Test
	public void testInsideIsAllowed() throws Exception {
		assertEquals(root.resolve("sub/inside.net"), guard.check(root.resolve("sub/inside.net").toString()));
		assertEquals(root.resolve("sub/inside.net"), guard.check("sub/inside.net"));
		assertEquals(root.resolve("sub/inside.net"), guard.check(root.resolve("sub/../sub/inside.net").toString()));
	}

	@Test
	public void testOutsideIsRefused() throws Exception {
		assertRefused(ToolException.PATH_NOT_ALLOWED, outside.resolve("secret.net").toString());
		assertRefused(ToolException.PATH_NOT_ALLOWED, "../root2/secret.net");
		assertRefused(ToolException.PATH_NOT_ALLOWED, root.resolve("sub/../../root2/secret.net").toString());
		assertRefused(ToolException.PATH_NOT_ALLOWED, "/etc/passwd");
		// a missing file outside the roots is refused the same way: no hint whether it exists
		assertRefused(ToolException.PATH_NOT_ALLOWED, outside.resolve("missing.net").toString());
	}

	@Test
	public void testSymbolicLinkLeavingTheRootIsRefused() throws Exception {
		Files.createSymbolicLink(root.resolve("link.net"), outside.resolve("secret.net"));
		Files.createSymbolicLink(root.resolve("linkdir"), outside);
		assertRefused(ToolException.PATH_NOT_ALLOWED, "link.net");
		assertRefused(ToolException.PATH_NOT_ALLOWED, "linkdir/secret.net");
	}

	@Test
	public void testMissingFileAndFolder() throws Exception {
		assertRefused(ToolException.FILE_NOT_FOUND, "sub/missing.net");
		assertRefused(ToolException.FILE_NOT_FOUND, "sub");
		assertRefused(ToolException.INVALID_ARGUMENTS, "");
	}

	/** The server's tool refuses it too, before reading anything. */
	@Test
	public void testOpenNetworkRefusesOutsidePath() throws Exception {
		NetworkFacade facade = new NetworkFacade(ServerConfig.of(root));
		try {
			facade.open(outside.resolve("secret.net").toString());
			fail();
		} catch (ToolException e) {
			assertEquals(ToolException.PATH_NOT_ALLOWED, e.getCode());
		}
	}
}
