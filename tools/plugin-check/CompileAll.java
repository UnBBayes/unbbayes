import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Compiles the programs of the API tutorials in one JVM (issue #2688), instead of starting a javac for each:
 * 31 javac starts took 43 s of the plug-ins job.
 * <p>
 * Usage: {@code java tools/plugin-check/CompileAll.java <manifest>}. Each line of the manifest is
 * {@code <folder>} (the program's folder: its {@code src/}, {@code classes/} and {@code cp.txt} are there);
 * the main class is the only file in {@code src/}. The compiler's messages go to {@code <folder>/javac.err}; a program
 * that does not compile has no class file in {@code classes/}, which {@code run-api-tutorials.sh} reports.
 * Same options as the javac command it replaces: {@code -nowarn -encoding UTF-8 -d classes -cp <cp.txt>}.
 */
public class CompileAll {
	public static void main(String[] args) throws Exception {
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		if (compiler == null) {
			System.err.println("no system Java compiler: run with a JDK");
			System.exit(2);
		}
		for (String line : Files.readAllLines(new File(args[0]).toPath(), StandardCharsets.UTF_8)) {
			if (line.trim().isEmpty()) {
				continue;
			}
			File dir = new File(line.trim());
			File[] sources = new File(dir, "src").listFiles((d, n) -> n.endsWith(".java"));
			String cp = new String(Files.readAllBytes(new File(dir, "cp.txt").toPath()), StandardCharsets.UTF_8).trim();
			try (PrintWriter err = new PrintWriter(new FileWriter(new File(dir, "javac.err")));
					StandardJavaFileManager files = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
				Iterable<? extends JavaFileObject> units = files.getJavaFileObjectsFromFiles(Arrays.asList(sources));
				List<String> options = Arrays.asList("-nowarn", "-encoding", "UTF-8", "-d", new File(dir, "classes").getPath(),
						"-cp", cp);
				compiler.getTask(err, files, null, options, null, units).call();
			}
		}
	}
}
