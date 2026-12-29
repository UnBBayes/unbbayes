import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Checks that the code in plug-in ZIPs links against a released core (issue #2335): every class, method and field
 * that a plug-in's own classes name is there, in the JDK, in the core's download, in the plug-in's declared libraries
 * or in a plug-in it imports. Trying a plug-in on main's core can hide a gap: SBN 0.2.0 needed a library that only
 * main's core had (#2334).
 * <p>
 * Usage: {@code java tools/plugin-check/LinkCheck.java <core zip> <plug-in zip>... [--imports <plug-in zip>...]}. Give
 * the ZIPs of the plug-ins that a plug-in imports too; those after {@code --imports} are not checked themselves.
 * Nothing is unpacked and no plug-in code runs. Exits 1 if something is missing, 2 if the check could not run.
 * <p>
 * "Own classes" are those in the plug-in's folder outside {@code lib/}. The libraries in {@code lib/} are not checked:
 * most name optional classes that nobody ships. A jar counts only if {@code plugin.xml} declares it, as at run time.
 */
public class LinkCheck {
	private static final Pattern LIBRARY = Pattern.compile("<library\\s[^>]*>");
	private static final Pattern IMPORT = Pattern.compile("<import\\s[^>]*>");
	private static final Pattern PLUGIN = Pattern.compile("<plugin\\s[^>]*>");

	/** What a class file says: its members, its super types and what it refers to. */
	private static class Code {
		String name;
		final List<String> supers = new ArrayList<>();
		/** name + descriptor of each method and field */
		final Set<String> members = new HashSet<>();
		final Set<String> classes = new TreeSet<>();
		/** {owner, name, descriptor} */
		final List<String[]> refs = new ArrayList<>();
	}

	private static class Plugin {
		String zip, folder, id;
		final List<String> imports = new ArrayList<>();
		/** the classes of every declared library, and of its own code */
		final Map<String, byte[]> classes = new HashMap<>();
		final Set<String> own = new TreeSet<>();
	}

	private final Map<String, byte[]> core = new HashMap<>();
	private final Map<String, Plugin> plugins = new LinkedHashMap<>();
	private final Map<byte[], Code> parsed = new java.util.IdentityHashMap<>();
	private final Map<String, Code> jdk = new HashMap<>();

	public static void main(String[] args) throws IOException {
		if (args.length < 2) {
			System.err.println("usage: java tools/plugin-check/LinkCheck.java <core zip> <plug-in zip>... [--imports <plug-in zip>...]");
			System.exit(2);
		}
		LinkCheck check = new LinkCheck();
		check.readCore(new File(args[0]));
		List<Plugin> given = new ArrayList<>();
		boolean checked = true;
		for (String zip : Arrays.asList(args).subList(1, args.length)) {
			if (zip.equals("--imports")) {
				checked = false;
				continue;
			}
			List<Plugin> found = check.readPlugins(new File(zip));
			if (!checked) {
				continue;
			}
			if (found.isEmpty()) {
				System.out.println("SKIP " + new File(zip).getName() + " (no plugin.xml: not a plug-in)");
			}
			given.addAll(found);
		}
		int failed = 0;
		for (Plugin p : given) {
			Map<String, Set<String>> missing = check.missing(p);
			System.out.println((missing.isEmpty() ? "OK   " : "FAIL ") + p.folder + " (" + p.own.size() + " classes, " + p.zip + ")");
			for (Map.Entry<String, Set<String>> m : missing.entrySet()) {
				List<String> by = new ArrayList<>(m.getValue());
				System.out.println("   " + m.getKey() + (by.isEmpty() ? "" : ", used by " + by.get(0)
						+ (by.size() > 1 ? " and " + (by.size() - 1) + " more" : "")));
			}
			failed += missing.isEmpty() ? 0 : 1;
		}
		System.out.println("LinkCheck: " + (given.size() - failed) + " of " + given.size() + " plug-ins link against "
				+ new File(args[0]).getName());
		System.exit(given.isEmpty() ? 2 : failed == 0 ? 0 : 1);
	}

	/** The core's jar and lib/ are on every plug-in's class path; the plug-ins in its plugins/ can be imported. */
	private void readCore(File zip) throws IOException {
		Map<String, byte[]> files = new TreeMap<>();
		for (Map.Entry<String, byte[]> f : unzip(Files.readAllBytes(zip.toPath())).entrySet()) {
			// the release ZIP may have one folder around everything
			files.put(f.getKey().replaceFirst("^unbbayes-[^/]*/", ""), f.getValue());
		}
		for (Map.Entry<String, byte[]> f : files.entrySet()) {
			if (f.getKey().matches("(unbbayes[^/]*|lib/[^/]+)\\.jar")) {
				addClasses(f.getValue(), core);
			}
		}
		if (!core.containsKey("unbbayes/Main")) {
			System.err.println("LinkCheck: no UnBBayes core in " + zip);
			System.exit(2);
		}
		Map<String, byte[]> inPlugins = new TreeMap<>();
		for (Map.Entry<String, byte[]> f : files.entrySet()) {
			if (f.getKey().startsWith("plugins/")) {
				inPlugins.put(f.getKey().substring("plugins/".length()), f.getValue());
			}
		}
		readPlugins(zip.getName(), inPlugins);
	}

	private List<Plugin> readPlugins(File zip) throws IOException {
		return readPlugins(zip.getName(), unzip(Files.readAllBytes(zip.toPath())));
	}

	private List<Plugin> readPlugins(String zip, Map<String, byte[]> files) throws IOException {
		List<Plugin> found = new ArrayList<>();
		for (String name : files.keySet()) {
			if (!name.matches("[^/]+/plugin\\.xml")) {
				continue;
			}
			String xml = new String(files.get(name), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", "");
			Plugin p = new Plugin();
			p.zip = zip;
			p.folder = name.substring(0, name.indexOf('/'));
			Matcher m = PLUGIN.matcher(xml);
			p.id = m.find() ? attribute(m.group(), "id") : p.folder;
			for (m = IMPORT.matcher(xml); m.find();) {
				p.imports.add(attribute(m.group(), "plugin-id"));
			}
			for (m = LIBRARY.matcher(xml); m.find();) {
				String path = p.folder + "/" + attribute(m.group(), "path");
				if (!"code".equals(attribute(m.group(), "type"))) {
					continue;
				}
				Map<String, byte[]> classes = new HashMap<>();
				if (path.endsWith("/")) {
					for (Map.Entry<String, byte[]> f : files.entrySet()) {
						if (f.getKey().startsWith(path) && f.getKey().endsWith(".class")) {
							classes.put(f.getKey().substring(path.length(), f.getKey().length() - ".class".length()), f.getValue());
						}
					}
				} else if (files.containsKey(path)) {
					addClasses(files.get(path), classes);
				}
				for (Map.Entry<String, byte[]> c : classes.entrySet()) {
					p.classes.putIfAbsent(c.getKey(), c.getValue());
				}
				if (!path.startsWith(p.folder + "/lib/")) {
					p.own.addAll(classes.keySet());
				}
			}
			if (plugins.put(p.id, p) != null) {
				System.err.println("LinkCheck: two of the ZIPs hold the plug-in " + p.id);
				System.exit(2);
			}
			found.add(p);
		}
		return found;
	}

	private static String attribute(String tag, String name) {
		Matcher m = Pattern.compile("\\s" + name + "\\s*=\\s*[\"']([^\"']*)[\"']").matcher(tag);
		return m.find() ? m.group(1) : null;
	}

	/** What the plug-in's own classes name and nothing provides, each with the classes that name it. */
	private Map<String, Set<String>> missing(Plugin p) throws IOException {
		Map<String, Set<String>> missing = new TreeMap<>();
		List<Map<String, byte[]>> path = new ArrayList<>();
		path.add(core);
		addImports(p, new HashSet<>(), path, missing);
		for (String name : p.own) {
			Code code = parse(p.classes.get(name));
			for (String c : code.classes) {
				if (find(c, path) == null) {
					add(missing, "no class " + c.replace('/', '.'), name);
				}
			}
			for (String[] ref : code.refs) {
				// an array has the methods of Object; a class that is missing is reported above
				if (!ref[0].startsWith("[") && Boolean.FALSE.equals(has(ref[0], ref[1], ref[2], path))) {
					add(missing, "no " + (ref[2].startsWith("(") ? "method " : "field ") + ref[0].replace('/', '.') + "."
							+ ref[1] + (ref[2].startsWith("(") ? "" : " ") + ref[2], name);
				}
			}
		}
		return missing;
	}

	private void addImports(Plugin p, Set<String> seen, List<Map<String, byte[]>> path, Map<String, Set<String>> missing) {
		if (!seen.add(p.id)) {
			return;
		}
		path.add(p.classes);
		for (String id : p.imports) {
			if (plugins.containsKey(id)) {
				addImports(plugins.get(id), seen, path, missing);
			} else {
				add(missing, "no plug-in " + id + " among the ZIPs (imported)", p.folder);
			}
		}
	}

	private static void add(Map<String, Set<String>> missing, String what, String by) {
		missing.computeIfAbsent(what, k -> new TreeSet<>()).add(by.replace('/', '.'));
	}

	private Code find(String name, List<Map<String, byte[]>> path) throws IOException {
		if (!jdk.containsKey(name)) {
			try (InputStream in = ClassLoader.getPlatformClassLoader().getResourceAsStream(name + ".class")) {
				jdk.put(name, in == null ? null : read(in.readAllBytes()));
			}
		}
		if (jdk.get(name) != null) {
			return jdk.get(name);
		}
		for (Map<String, byte[]> classes : path) {
			if (classes.containsKey(name)) {
				return parse(classes.get(name));
			}
		}
		return null;
	}

	/** Whether the class or one of its super types has the member; null if one of those types is itself missing. */
	private Boolean has(String owner, String name, String descriptor, List<Map<String, byte[]>> path) throws IOException {
		Code code = find(owner, path);
		if (code == null) {
			return null;
		}
		// the JVM lets a caller of MethodHandle.invoke and the like use any descriptor
		if (code.members.contains(name + descriptor)
				|| owner.equals("java/lang/invoke/MethodHandle") || owner.equals("java/lang/invoke/VarHandle")) {
			return true;
		}
		Boolean result = false;
		for (String type : code.supers) {
			Boolean there = has(type, name, descriptor, path);
			if (Boolean.TRUE.equals(there)) {
				return true;
			}
			result = there == null ? null : result;
		}
		return result;
	}

	private Code parse(byte[] file) throws IOException {
		Code code = parsed.get(file);
		if (code == null) {
			parsed.put(file, code = read(file));
		}
		return code;
	}

	/** Reads a class file (JVM specification, chapter 4), up to its methods. */
	private static Code read(byte[] file) throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(file));
		in.readInt(); // magic number
		in.readInt(); // version
		int count = in.readUnsignedShort();
		int[] tag = new int[count];
		Object[] value = new Object[count];
		for (int i = 1; i < count; i++) {
			tag[i] = in.readUnsignedByte();
			switch (tag[i]) {
			case 1: // Utf8
				value[i] = in.readUTF();
				break;
			case 3: case 4: // Integer, Float
				in.readInt();
				break;
			case 5: case 6: // Long and Double take two places
				in.readLong();
				i++;
				break;
			case 7: case 8: case 16: case 19: case 20: // Class, String, MethodType, Module, Package
				value[i] = new int[] { in.readUnsignedShort() };
				break;
			case 15: // MethodHandle
				in.readUnsignedByte();
				in.readUnsignedShort();
				break;
			case 9: case 10: case 11: case 12: case 17: case 18: // members, NameAndType, dynamic constants
				value[i] = new int[] { in.readUnsignedShort(), in.readUnsignedShort() };
				break;
			default:
				throw new IOException("unknown constant " + tag[i] + " in a class file");
			}
		}
		Code code = new Code();
		for (int i = 1; i < count; i++) {
			if (tag[i] == 7) {
				addTypes(text(value, value[i]), code.classes);
			} else if (tag[i] == 16) {
				addTypes((String) value[((int[]) value[i])[0]], code.classes);
			} else if (tag[i] == 12) {
				addTypes((String) value[((int[]) value[i])[1]], code.classes);
			} else if (tag[i] >= 9 && tag[i] <= 11) {
				int[] member = (int[]) value[i];
				int[] nameAndType = (int[]) value[member[1]];
				code.refs.add(new String[] { text(value, value[member[0]]), (String) value[nameAndType[0]],
						(String) value[nameAndType[1]] });
			}
		}
		in.readUnsignedShort(); // access
		code.name = text(value, value[in.readUnsignedShort()]);
		int superClass = in.readUnsignedShort();
		if (superClass != 0) {
			code.supers.add(text(value, value[superClass]));
		}
		for (int n = in.readUnsignedShort(); n > 0; n--) {
			code.supers.add(text(value, value[in.readUnsignedShort()]));
		}
		for (int kind = 0; kind < 2; kind++) { // the fields, then the methods
			for (int n = in.readUnsignedShort(); n > 0; n--) {
				in.readUnsignedShort();
				String name = (String) value[in.readUnsignedShort()];
				String descriptor = (String) value[in.readUnsignedShort()];
				code.members.add(name + descriptor);
				addTypes(descriptor, code.classes);
				for (int a = in.readUnsignedShort(); a > 0; a--) {
					in.readUnsignedShort();
					in.skipBytes(in.readInt());
				}
			}
		}
		if (code.supers.isEmpty() && !code.name.equals("java/lang/Object")) {
			code.supers.add("java/lang/Object");
		}
		return code;
	}

	private static String text(Object[] value, Object classConstant) {
		return (String) value[((int[]) classConstant)[0]];
	}

	/** Adds the classes that a class name, an array type or a descriptor names. */
	private static void addTypes(String type, Collection<String> classes) {
		if (!type.startsWith("[") && !type.startsWith("(") && !type.endsWith(";") && type.length() > 1) {
			classes.add(type);
			return;
		}
		Matcher m = Pattern.compile("L([^;]+);").matcher(type);
		while (m.find()) {
			classes.add(m.group(1));
		}
	}

	private static void addClasses(byte[] jar, Map<String, byte[]> classes) throws IOException {
		for (Map.Entry<String, byte[]> f : unzip(jar).entrySet()) {
			if (f.getKey().endsWith(".class") && !f.getKey().startsWith("META-INF/") && !f.getKey().endsWith("-info.class")) {
				classes.putIfAbsent(f.getKey().substring(0, f.getKey().length() - ".class".length()), f.getValue());
			}
		}
	}

	private static Map<String, byte[]> unzip(byte[] zip) throws IOException {
		Map<String, byte[]> files = new TreeMap<>();
		try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
			for (ZipEntry e; (e = in.getNextEntry()) != null;) {
				if (!e.isDirectory()) {
					files.put(e.getName(), in.readAllBytes());
				}
			}
		}
		return files;
	}
}
