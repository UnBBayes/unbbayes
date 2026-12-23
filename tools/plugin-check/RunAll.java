import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.LogManager;

/**
 * Runs the programs of the API tutorials in ONE JVM (issue #2688), each in its own class loader, instead of a JVM per
 * program: 31 JVM starts took about a third of the plug-ins job's time.
 * <p>
 * Needs a JDK 11+ (it is started in source-file mode: {@code java tools/plugin-check/RunAll.java <manifest>}).
 * Each line of the manifest is {@code <folder> TAB <main class> TAB <arguments, separated by spaces>}; the folder holds
 * {@code classes/} (the compiled program) and {@code cp.txt} (its class path, as {@code run-api-tutorials.sh} builds it).
 * For each program it writes {@code <folder>/actual.txt} (standard output), {@code <folder>/java.err} (standard error and the
 * stack trace of a failure) and {@code <folder>/shared.rc} (0, or 1 for a failure or a timeout), and the script then
 * compares {@code actual.txt} with the page, as it does for a program run in its own JVM.
 * <p>
 * Isolation: the class loader's parent is the platform loader, so every program loads its own copy of UnBBayes and of its
 * plug-ins (no static state is shared), and the programs run one after another. Programs that call {@code System.exit},
 * need a display or Java options, or run in the download's folder are not in the manifest: they keep their own JVM.
 * Between programs the system properties, the default locale and time zone and the java.util.logging handlers are put back, so
 * what one program changes (derby.stream.error.file, user.dir, a locale) does not decide the next one's output. A program that
 * does not finish in {@code API_TUTORIAL_TIMEOUT} seconds (default 600) is a failure, and the harness stops there: its thread
 * could write into the next program's output, so the programs after it get no {@code shared.rc} and the script runs them in
 * their own JVM. The JVM ends after the last program (a program's threads may keep running).
 */
public class RunAll {
	/** The result code of a program that did not finish in time (any other failure is 1). */
	static final int TIMED_OUT = 124;

	public static void main(String[] args) throws Exception {
		long timeoutMs = Long.parseLong(System.getenv().getOrDefault("API_TUTORIAL_TIMEOUT", "600")) * 1000L;
		PrintStream realOut = System.out, realErr = System.err;
		for (String line : Files.readAllLines(new File(args[0]).toPath(), StandardCharsets.UTF_8)) {
			if (line.trim().isEmpty()) {
				continue;
			}
			String[] fields = line.split("\t", -1);
			File dir = new File(fields[0]);
			String main = fields[1];
			String[] programArgs = fields.length > 2 && !fields[2].trim().isEmpty() ? fields[2].trim().split("\\s+") : new String[0];
			int rc = 1;
			// what a program may change in the JVM, put back after it (#2688): system properties (derby.stream.error.file,
			// user.dir, ...), the default locale and time zone, and the java.util.logging handlers
			Properties properties = (Properties) System.getProperties().clone();
			Locale locale = Locale.getDefault();
			TimeZone zone = TimeZone.getDefault();
			try (PrintStream out = new PrintStream(new FileOutputStream(new File(dir, "actual.txt")), false, "UTF-8");
					PrintStream err = new PrintStream(new FileOutputStream(new File(dir, "java.err")), false, "UTF-8")) {
				System.setOut(out);
				System.setErr(err);
				rc = run(dir, main, programArgs, timeoutMs, err);
				out.flush();
			} finally {
				System.setOut(realOut);
				System.setErr(realErr);
				System.setProperties(properties);
				Locale.setDefault(locale);
				TimeZone.setDefault(zone);
				LogManager.getLogManager().reset();
			}
			Files.write(new File(dir, "shared.rc").toPath(), Integer.toString(rc).getBytes(StandardCharsets.UTF_8));
			if (rc == TIMED_OUT) {
				// the program's thread is still running and could write into the next program's output: stop here;
				// the programs after it have no shared.rc, and run-api-tutorials.sh runs each in its own JVM
				System.exit(0);
			}
		}
		System.exit(0);
	}

	private static int run(File dir, String main, String[] programArgs, long timeoutMs, PrintStream err) {
		final Throwable[] failure = new Throwable[1];
		try (URLClassLoader loader = new URLClassLoader(urls(dir), ClassLoader.getPlatformClassLoader())) {
			Thread thread = new Thread(() -> {
				try {
					Method method = Class.forName(main, true, loader).getMethod("main", String[].class);
					method.invoke(null, (Object) programArgs);
				} catch (InvocationTargetException e) {
					failure[0] = e.getCause();
				} catch (Throwable t) {
					failure[0] = t;
				}
			}, "api-tutorial-" + main);
			thread.setContextClassLoader(loader);
			thread.start();
			thread.join(timeoutMs);
			if (thread.isAlive()) {
				err.println("timed out after " + timeoutMs / 1000 + " s: " + main);
				thread.interrupt();
				return TIMED_OUT;
			}
		} catch (Throwable t) {
			failure[0] = t;
		}
		if (failure[0] != null) {
			failure[0].printStackTrace(err);
			return 1;
		}
		return 0;
	}

	/** classes/ first, then the program's class path (cp.txt), with a {@code dir/*} entry meaning every jar in it. */
	private static URL[] urls(File dir) throws IOException {
		List<URL> urls = new ArrayList<>();
		urls.add(new File(dir, "classes").toURI().toURL());
		String cp = new String(Files.readAllBytes(new File(dir, "cp.txt").toPath()), StandardCharsets.UTF_8).trim();
		for (String entry : cp.split(File.pathSeparator)) {
			if (entry.isEmpty()) {
				continue;
			}
			if (entry.endsWith("/*")) {
				File[] jars = new File(entry.substring(0, entry.length() - 2)).listFiles((d, n) -> n.endsWith(".jar") || n.endsWith(".JAR"));
				if (jars != null) {
					Arrays.sort(jars);
					for (File jar : jars) {
						urls.add(jar.toURI().toURL());
					}
				}
			} else {
				File f = new File(entry);
				urls.add((f.isDirectory() ? new File(f.getPath() + "/") : f).toURI().toURL());
			}
		}
		return urls.toArray(new URL[0]);
	}
}
