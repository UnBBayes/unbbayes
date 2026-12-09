package unbbayes.tools;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import org.junit.Test;

/**
 * Compiles the benchmark programs in {@code tools/bench} (issue #1031) against the core classes
 * and the test class path, without running them.
 *
 * <p>The benchmarks are single-file programs run with the JDK source launcher, so nothing else
 * builds them: when the core API changes (as the inference stack and #865 do) they would break
 * unnoticed until someone ran a sweep. This test is the build-only check. It runs in the normal
 * {@code build} job, so no workflow change is needed.</p>
 */
public class BenchSourcesCompileTest {

	/** Directory of the benchmark sources, relative to the project root (the test working directory). */
	private static final File BENCH_DIR = new File("tools/bench");

	/**
	 * Every {@code .java} file in {@code tools/bench} must compile against the current core API.
	 *
	 * @throws IOException if the scratch output directory cannot be created
	 */
	@Test
	public void everyBenchSourceCompilesAgainstTheCore() throws IOException {
		// The sources use the incubating Vector API and newer language features than the core's
		// Java 8 target, so they need a modern JDK; older JDKs (or a JRE) skip the check.
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		assumeTrue("needs a JDK, not a JRE", compiler != null);
		assumeTrue("needs JDK 17+ for the Vector API sources", Runtime.version().feature() >= 17);

		File[] sources = BENCH_DIR.listFiles((dir, name) -> name.endsWith(".java"));
		assertNotNull("missing directory " + BENCH_DIR.getAbsolutePath(), sources);
		assertTrue("no benchmark sources found in " + BENCH_DIR, sources.length > 0);
		Arrays.sort(sources);

		File out = Files.createTempDirectory("bench-classes").toFile();
		out.deleteOnExit();

		List<String> args = new ArrayList<>();
		args.add("--add-modules");
		args.add("jdk.incubator.vector");
		args.add("-proc:none");
		args.add("-nowarn");
		args.add("-d");
		args.add(out.getAbsolutePath());
		// Surefire's own class path (the core classes and every dependency) is java.class.path.
		args.add("-cp");
		args.add(System.getProperty("java.class.path"));

		StringWriter diagnostics = new StringWriter();
		boolean ok;
		try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, null)) {
			// The sources are compilation units, not command-line options.
			ok = compiler.getTask(diagnostics, files, null, args, null, files.getJavaFileObjects(sources)).call();
		}
		assertTrue("tools/bench no longer compiles against the core:\n" + diagnostics, ok);
	}
}
