package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.Before;
import org.junit.Test;

/**
 * Runs the extension's launcher, {@code extension/server/unbbayes-mcp} (issue #679), as Claude
 * Desktop does. A fake {@code java} script, which prints a chosen version and echoes its
 * arguments, makes the Java-finding rules testable on any machine; one test starts the real
 * server. Runs in {@code mvn verify} (failsafe), after the jar is built. Skipped on Windows, which
 * uses {@code unbbayes-mcp.cmd}.
 */
public class ExtensionLauncherIT {

	private File dir;
	private File launcher;

	/** Copies the launcher next to a stand-in jar, as in the packed extension. */
	@Before
	public void stage() throws Exception {
		assumeFalse(System.getProperty("os.name").toLowerCase().startsWith("windows"));
		dir = Files.createTempDirectory("unbbayes-mcpb").toFile();
		dir.deleteOnExit();
		launcher = new File(dir, "unbbayes-mcp");
		Files.copy(new File(System.getProperty("basedir", "."), "extension/server/unbbayes-mcp").toPath(),
				launcher.toPath(), StandardCopyOption.REPLACE_EXISTING);
		assertTrue(launcher.setExecutable(true));
		Files.write(new File(dir, "unbbayes-mcp.jar").toPath(), new byte[0]);
	}

	/** A shell script standing in for java: {@code -version} prints {@code version}; otherwise it echoes its arguments. */
	private File fakeJava(String version) throws Exception {
		File java = new File(dir, "java-" + version);
		String script = "#!/bin/sh\n"
				+ "if [ \"$1\" = -version ]; then echo 'openjdk version \"" + version + "\" 2024-01-01' >&2; exit 0; fi\n"
				+ "echo \"ARGS $*\"\n";
		Files.write(java.toPath(), script.getBytes(StandardCharsets.UTF_8));
		assertTrue(java.setExecutable(true));
		return java;
	}

	/** Exit code, stdout and stderr of one run. */
	private static final class Run {
		int exit;
		String out;
		String err;
	}

	private Run run(Map<String, String> extraEnv, String... args) throws Exception {
		String[] command = new String[args.length + 2];
		command[0] = "/bin/sh";
		command[1] = launcher.getPath();
		System.arraycopy(args, 0, command, 2, args.length);
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.environment().remove("JAVA_TOOL_OPTIONS"); // its "Picked up" line goes to stderr; keep the output plain
		builder.environment().putAll(extraEnv);
		Path out = Files.createTempFile(dir.toPath(), "out", ".txt");
		Path err = Files.createTempFile(dir.toPath(), "err", ".txt");
		builder.redirectOutput(out.toFile()).redirectError(err.toFile());
		Process process = builder.start();
		assertTrue("launcher did not finish", process.waitFor(60, TimeUnit.SECONDS));
		Run run = new Run();
		run.exit = process.exitValue();
		run.out = new String(Files.readAllBytes(out), StandardCharsets.UTF_8);
		run.err = new String(Files.readAllBytes(err), StandardCharsets.UTF_8);
		return run;
	}

	/** With UNBBAYES_JAVA set to Java 17+, the launcher runs the jar headless with the given arguments. */
	@Test
	public void runsTheJarWithTheGivenJava() throws Exception {
		File java = fakeJava("21.0.5");
		Run run = run(Map.of("UNBBAYES_JAVA", java.getPath()), "--root", "/tmp/nets");
		assertEquals(run.err, 0, run.exit);
		// user.home follows $HOME, so the default networks folder is under the home the host gave us
		assertEquals("ARGS -Djava.awt.headless=true -Dapple.awt.UIElement=true -Duser.home=" + System.getenv("HOME") + " -jar "
				+ new File(dir, "unbbayes-mcp.jar").getCanonicalFile().getPath() + " --root /tmp/nets",
				run.out.trim().replace(dir.getPath(), dir.getCanonicalPath()));
		assertEquals("", run.err);
	}

	/**
	 * A Java agent in JAVA_TOOL_OPTIONS that stops the JVM from starting (#1597): the launcher says so by name, with the
	 * JVM's own message, and does not claim there is no Java 17. Without the variable the same Java runs.
	 */
	@Test
	public void aJavaAgentThatBreaksTheJvmIsNamed() throws Exception {
		File java = new File(dir, "java-agent");
		String script = "#!/bin/sh\n"
				+ "if [ \"$1\" = -version ]; then\n"
				+ "  if [ -n \"$JAVA_TOOL_OPTIONS\" ]; then echo 'Error opening zip file or JAR manifest missing : /x/agent.jar' >&2;"
				+ " echo 'Error occurred during initialization of VM' >&2; exit 1; fi\n"
				+ "  echo 'openjdk version \"21.0.5\" 2024-01-01' >&2; exit 0\n"
				+ "fi\n"
				+ "echo \"ARGS $*\"\n";
		Files.write(java.toPath(), script.getBytes(StandardCharsets.UTF_8));
		assertTrue(java.setExecutable(true));

		Run broken = run(Map.of("UNBBAYES_JAVA", java.getPath(), "JAVA_TOOL_OPTIONS", "-javaagent:/x/agent.jar"), "--root", "/tmp");
		assertEquals(broken.err, 1, broken.exit);
		assertEquals("", broken.out);
		assertTrue(broken.err, broken.err.contains("JAVA_TOOL_OPTIONS"));
		assertTrue(broken.err, broken.err.contains("Error opening zip file or JAR manifest missing"));
		assertFalse(broken.err, broken.err.contains("is not Java 17"));
		assertFalse(broken.err, broken.err.contains("no Java 17"));

		Run fine = run(Map.of("UNBBAYES_JAVA", java.getPath()), "--root", "/tmp");
		assertEquals(fine.err, 0, fine.exit);
	}

	/** An explicit Java older than 17 is refused with a message saying what to install, and nothing on stdout. */
	@Test
	public void refusesAnOldJava() throws Exception {
		Run run = run(Map.of("UNBBAYES_JAVA", fakeJava("1.8.0_292").getPath()), "--root", "/tmp");
		assertEquals(1, run.exit);
		assertEquals("", run.out);
		assertTrue(run.err, run.err.contains("is not Java 17 or later"));
		assertTrue(run.err, run.err.contains("https://adoptium.net"));
	}

	/** The extension's Read-only setting arrives as UNBBAYES_MCP_READ_ONLY=true and becomes --read-only. */
	@Test
	public void readOnlySettingAddsTheFlag() throws Exception {
		File java = fakeJava("17");
		Run on = run(Map.of("UNBBAYES_JAVA", java.getPath(), "UNBBAYES_MCP_READ_ONLY", "true"), "--root", "/tmp");
		assertTrue(on.out, on.out.trim().endsWith("--root /tmp --read-only"));
		Run off = run(Map.of("UNBBAYES_JAVA", java.getPath(), "UNBBAYES_MCP_READ_ONLY", "false"), "--root", "/tmp");
		assertTrue(off.out, off.out.trim().endsWith("--root /tmp"));
	}

	/** Without UNBBAYES_JAVA, JAVA_HOME is tried (here it is the only Java 17+ that can be found first). */
	@Test
	public void usesJavaHome() throws Exception {
		File home = new File(dir, "jdk");
		assertTrue(new File(home, "bin").mkdirs());
		Files.move(fakeJava("17.0.2").toPath(), new File(home, "bin/java").toPath());
		Run run = run(Map.of("JAVA_HOME", home.getPath()), "--root", "/tmp");
		assertEquals(run.err, 0, run.exit);
		assertTrue(run.out, run.out.startsWith("ARGS "));
	}

	/** With the real jar and this JVM, the server answers --help with its usage on stderr and an empty stdout. */
	@Test
	public void startsTheRealServer() throws Exception {
		File jar = new File(System.getProperty("unbbayes.mcp.jar", "target/unbbayes-mcp.jar"));
		Files.copy(jar.toPath(), new File(dir, "unbbayes-mcp.jar").toPath(), StandardCopyOption.REPLACE_EXISTING);
		Files.createSymbolicLink(new File(dir, "lib").toPath(), new File(jar.getParentFile(), "lib").getAbsoluteFile().toPath());
		String java = new File(System.getProperty("java.home"), "bin/java").getPath();
		Run run = run(Map.of("UNBBAYES_JAVA", java), "--help");
		assertEquals(run.err, 0, run.exit);
		assertEquals("", run.out);
		assertTrue(run.err, run.err.contains("usage:"));
	}
}
