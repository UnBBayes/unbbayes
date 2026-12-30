package unbbayes.util.extension.loader;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * Makes small plug-ins with real classes in a temporary folder, and chooses the loader for tests of other packages.
 */
public final class TinyPlugins {

	private TinyPlugins() {
	}

	/** Takes this loader ({@code jpf} or {@code own}) until {@link #reset()}. */
	public static void use(String loader) {
		PluginLoaders.use(PluginLoaders.read(loader));
	}

	/** Reads the property again the next time. */
	public static void reset() {
		PluginLoaders.use(null);
	}

	/** A class with a static {@code where()} that returns {@code answer}, ready to {@link #compile}. */
	public static String answering(String name, String answer) {
		int dot = name.lastIndexOf('.');
		return "package " + name.substring(0, dot) + "; public class " + name.substring(dot + 1)
				+ " { public static String where() { return \"" + answer + "\"; } }";
	}

	/** Compiles the sources (class name to source) into {@code folder}. */
	public static void compile(File folder, Map<String, String> sources) throws IOException {
		Files.createDirectories(folder.toPath());
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		List<JavaFileObject> units = new ArrayList<JavaFileObject>();
		for (Map.Entry<String, String> each : sources.entrySet()) {
			units.add(new SimpleJavaFileObject(URI.create("string:///" + each.getKey().replace('.', '/') + ".java"),
					JavaFileObject.Kind.SOURCE) {
				@Override
				public CharSequence getCharContent(boolean ignoreEncodingErrors) {
					return each.getValue();
				}
			});
		}
		boolean done = compiler.getTask(null, null, null, Arrays.asList("-d", folder.getPath(), "-classpath",
				System.getProperty("java.class.path"), "-proc:none"), null, units).call();
		if (!done) {
			throw new IOException("Can't compile " + sources.keySet());
		}
	}

	/** Compiles one {@link #answering} class into {@code folder}. */
	public static void compile(File folder, String name, String answer) throws IOException {
		Map<String, String> sources = new LinkedHashMap<String, String>();
		sources.put(name, answering(name, answer));
		compile(folder, sources);
	}

	/** Writes a text file, making its folders. */
	public static void write(File file, String text) throws IOException {
		Files.createDirectories(file.getParentFile().toPath());
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	/** Writes {@code plugin.xml} in the folder, with JPF's document type. */
	public static void manifest(File folder, String id, String version, String body) throws IOException {
		write(new File(folder, "plugin.xml"), Manifests.DOCTYPE + "<plugin id=\"" + id + "\" version=\"" + version + "\">"
				+ body + "</plugin>\n");
	}

	/** Packs everything in {@code folder} into a ZIP or jar at {@code target}. */
	public static void pack(File folder, File target) throws IOException {
		Path root = folder.toPath();
		List<Path> files;
		try (Stream<Path> walk = Files.walk(root)) {
			files = walk.filter(path -> !path.equals(root)).sorted().collect(Collectors.toList());
		}
		Files.createDirectories(target.getParentFile().toPath());
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(target.toPath()))) {
			for (Path file : files) {
				String name = root.relativize(file).toString().replace(File.separatorChar, '/');
				out.putNextEntry(new JarEntry(Files.isDirectory(file) ? name + "/" : name));
				if (!Files.isDirectory(file)) {
					Files.copy(file, out);
				}
				out.closeEntry();
			}
		}
	}
}
