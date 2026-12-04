package unbbayes.architecture;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal class-file reader that lists the classes a compiled class refers to,
 * the same way {@code jdeps -verbose:class} does (issue #65).
 * <br/><br/>
 * It reads the constant pool only. A class counts as referenced when it is
 * <ul>
 * <li>the name of a {@code CONSTANT_Class} entry (superclass, interfaces, instantiations,
 * casts, static calls, field and method owners, ...), or</li>
 * <li>mentioned as {@code Lpkg/Name;} in any other UTF-8 entry that is not a string literal
 * (field and method descriptors, generic signatures, annotations, lambda types, ...).</li>
 * </ul>
 * String literals are ignored, so a resource path such as {@code "unbbayes/gui/resources"}
 * is not a dependency.
 * <br/><br/>
 * It needs no library and no JDK tool (jdeps is not available on every JRE), and works with
 * any class-file version (it only knows the sizes of the constant pool entries).
 */
final class ClassFileDependencies {

	/** Class names in descriptors and signatures: L followed by the internal name, ending in ; or &lt; */
	private static final Pattern DESCRIPTOR_CLASS = Pattern.compile("L([\\w/$]+)[;<]");

	private ClassFileDependencies() {
	}

	/**
	 * Lists the classes referred to by the given class file.
	 * @param classFile : bytes of a .class file
	 * @return fully qualified names of the referenced classes, in binary form
	 * (e.g. {@code java.awt.geom.Point2D$Double}), not including the class itself.
	 * Primitive types and arrays are reduced to their element class.
	 */
	static Set<String> referencedClasses(byte[] classFile) throws IOException {
		DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(classFile));
		if (in.readInt() != 0xCAFEBABE) {
			throw new IOException("Not a class file");
		}
		in.readUnsignedShort(); // minor
		in.readUnsignedShort(); // major
		int count = in.readUnsignedShort();
		String[] utf8 = new String[count];
		List<Integer> classNameIndexes = new ArrayList<Integer>();
		// for CONSTANT_Class entries: index of the UTF-8 entry holding the class name
		int[] classNameIndexAt = new int[count];
		Set<Integer> stringLiteralIndexes = new HashSet<Integer>();
		for (int i = 1; i < count; i++) {
			int tag = in.readUnsignedByte();
			switch (tag) {
			case 1: // Utf8
				utf8[i] = in.readUTF();
				break;
			case 3: // Integer
			case 4: // Float
				in.skipBytes(4);
				break;
			case 5: // Long
			case 6: // Double
				in.skipBytes(8);
				i++; // takes two slots
				break;
			case 7: // Class
				classNameIndexAt[i] = in.readUnsignedShort();
				classNameIndexes.add(classNameIndexAt[i]);
				break;
			case 8: // String
				stringLiteralIndexes.add(in.readUnsignedShort());
				break;
			case 16: // MethodType
			case 19: // Module
			case 20: // Package
				in.skipBytes(2);
				break;
			case 9: // Fieldref
			case 10: // Methodref
			case 11: // InterfaceMethodref
			case 12: // NameAndType
			case 17: // Dynamic
			case 18: // InvokeDynamic
				in.skipBytes(4);
				break;
			case 15: // MethodHandle
				in.skipBytes(3);
				break;
			default:
				throw new IOException("Unknown constant pool tag " + tag + " at index " + i);
			}
		}
		in.readUnsignedShort(); // access flags
		String self = utf8[classNameIndexAt[in.readUnsignedShort()]];

		Set<String> result = new TreeSet<String>();
		Set<Integer> classNameIndexSet = new HashSet<Integer>(classNameIndexes);
		for (Integer index : classNameIndexes) {
			String name = utf8[index];
			if (name.startsWith("[")) {
				addDescriptorClasses(name, result);
			} else {
				result.add(name);
			}
		}
		for (int i = 1; i < count; i++) {
			if (utf8[i] != null && !classNameIndexSet.contains(i) && !stringLiteralIndexes.contains(i)) {
				addDescriptorClasses(utf8[i], result);
			}
		}
		Set<String> binaryNames = new TreeSet<String>();
		for (String internalName : result) {
			if (!internalName.equals(self)) {
				binaryNames.add(internalName.replace('/', '.'));
			}
		}
		return binaryNames;
	}

	private static void addDescriptorClasses(String descriptor, Set<String> result) {
		Matcher matcher = DESCRIPTOR_CLASS.matcher(descriptor);
		while (matcher.find()) {
			result.add(matcher.group(1));
		}
	}

	/**
	 * Lists the .class files under the given classpath root (a directory or a jar) whose
	 * path starts with one of the given prefixes.
	 * @param root : directory or jar containing the compiled classes
	 * @param pathPrefixes : prefixes such as {@code "unbbayes/prs/"}
	 * @return class file path (e.g. {@code unbbayes/prs/Node.class}) and bytes, sorted by path
	 */
	static List<Object[]> readClassFiles(File root, String... pathPrefixes) throws IOException {
		List<Object[]> result = new ArrayList<Object[]>();
		if (root.isDirectory()) {
			List<File> files = new ArrayList<File>();
			listClassFiles(root, files);
			String rootPath = root.getAbsolutePath();
			for (File file : files) {
				String path = file.getAbsolutePath().substring(rootPath.length() + 1).replace(File.separatorChar, '/');
				if (startsWithAny(path, pathPrefixes)) {
					result.add(new Object[] {path, readAll(new FileInputStream(file))});
				}
			}
		} else {
			JarFile jar = new JarFile(root);
			try {
				Enumeration<JarEntry> entries = jar.entries();
				while (entries.hasMoreElements()) {
					JarEntry entry = entries.nextElement();
					if (entry.getName().endsWith(".class") && startsWithAny(entry.getName(), pathPrefixes)) {
						result.add(new Object[] {entry.getName(), readAll(jar.getInputStream(entry))});
					}
				}
			} finally {
				jar.close();
			}
		}
		Collections.sort(result, (a, b) -> ((String) a[0]).compareTo((String) b[0]));
		return result;
	}

	/**
	 * @return the directory or jar from which the given class was loaded.
	 */
	static File classpathRootOf(Class<?> type) throws Exception {
		URL location = type.getProtectionDomain().getCodeSource().getLocation();
		return new File(location.toURI());
	}

	private static boolean startsWithAny(String path, String[] prefixes) {
		for (String prefix : prefixes) {
			if (path.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	private static void listClassFiles(File directory, List<File> result) {
		File[] children = directory.listFiles();
		if (children == null) {
			return;
		}
		for (File child : children) {
			if (child.isDirectory()) {
				listClassFiles(child, result);
			} else if (child.getName().endsWith(".class")) {
				result.add(child);
			}
		}
	}

	static byte[] readAll(InputStream in) throws IOException {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) >= 0) {
				out.write(buffer, 0, read);
			}
			return out.toByteArray();
		} finally {
			in.close();
		}
	}
}
