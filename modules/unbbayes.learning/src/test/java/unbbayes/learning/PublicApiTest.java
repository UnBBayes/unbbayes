package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;

import org.junit.Test;

/**
 * Pins the public API of the Learning module (issue #1720): the classes marked {@link PublicApi}, which other
 * modules such as {@code unbbayes.learning.mebn} build on. The test writes down each marked class's
 * signature (its superclass and interfaces, and every public or protected field, constructor and method with
 * its types) and compares it with {@code public-api.txt}. A removed or changed signature fails it; an added
 * member fails it too, so the list is updated on purpose, in the same change (it is a review decision, see
 * {@link PublicApi}).
 * <p>
 * To rewrite the list after an intended change, run the test with {@code -Dpublicapi.update=true}: it writes
 * {@code src/test/resources/unbbayes/learning/public-api.txt} and fails once, so that the new file is seen.
 */
public class PublicApiTest {

	/** The marked classes, as the Uber TL's scope on #1720 lists them. */
	static final String[] MARKED = {
			"unbbayes.learning.score.BDeuScore",
			"unbbayes.learning.score.BayesianDirichletScore",
			"unbbayes.learning.score.CachedDecomposableScore",
			"unbbayes.learning.score.DecomposableScore",
			"unbbayes.learning.score.DiscreteData",
			"unbbayes.learning.score.LocalScore",
			"unbbayes.learning.StructureConstraints",
			"unbbayes.learning.io.LearningDataSetIO",
	};

	private static final String LIST = "/unbbayes/learning/public-api.txt";

	/** @return the signature lines of one class, sorted, each starting with the class name. */
	static List<String> signatureOf(Class<?> type) {
		List<String> lines = new ArrayList<String>();
		String name = type.getName();
		lines.add(name + " : " + Modifier.toString(type.getModifiers() & ~Modifier.SYNCHRONIZED)
				+ (type.isInterface() ? "" : " extends " + type.getSuperclass().getName())
				+ " implements " + sortedNames(type.getInterfaces()));
		for (Field f : type.getDeclaredFields()) {
			if (visible(f.getModifiers()) && !f.isSynthetic()) { // JaCoCo adds one in the nightly (#2819)
				lines.add(name + " : field " + Modifier.toString(f.getModifiers()) + " "
						+ f.getGenericType().getTypeName() + " " + f.getName());
			}
		}
		for (Constructor<?> c : type.getDeclaredConstructors()) {
			if (visible(c.getModifiers())) {
				lines.add(name + " : constructor " + Modifier.toString(c.getModifiers()) + " ("
						+ genericNames(c.getGenericParameterTypes()) + ")" + throwsOf(c.getExceptionTypes()));
			}
		}
		for (Method m : type.getDeclaredMethods()) {
			if (visible(m.getModifiers()) && !m.isSynthetic() && !m.isBridge()) {
				lines.add(name + " : method " + Modifier.toString(m.getModifiers()) + " "
						+ m.getGenericReturnType().getTypeName() + " " + m.getName() + "(" + genericNames(m.getGenericParameterTypes()) + ")"
						+ throwsOf(m.getExceptionTypes()));
			}
		}
		Collections.sort(lines);
		return lines;
	}

	private static boolean visible(int modifiers) {
		return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers);
	}

	private static String names(Class<?>[] types) {
		StringBuilder out = new StringBuilder();
		for (Class<?> t : types) {
			out.append(out.length() == 0 ? "" : ", ").append(t.getName());
		}
		return out.toString();
	}

	/** Parameter types with their type arguments, so a changed {@code List<String>} to {@code List<Integer>} shows. */
	private static String genericNames(java.lang.reflect.Type[] types) {
		StringBuilder out = new StringBuilder();
		for (java.lang.reflect.Type t : types) {
			out.append(out.length() == 0 ? "" : ", ").append(t.getTypeName());
		}
		return out.toString();
	}

	private static String sortedNames(Class<?>[] types) {
		String[] names = new String[types.length];
		for (int i = 0; i < types.length; i++) {
			names[i] = types[i].getName();
		}
		Arrays.sort(names);
		return Arrays.toString(names);
	}

	private static String throwsOf(Class<?>[] types) {
		return types.length == 0 ? "" : " throws " + sortedNames(types);
	}

	/** @return the whole list as the file holds it: every marked class's signature, classes in the order of {@link #MARKED}. */
	static List<String> currentList() throws ClassNotFoundException {
		List<String> all = new ArrayList<String>();
		String[] sorted = MARKED.clone();
		Arrays.sort(sorted);
		for (String name : sorted) {
			all.addAll(signatureOf(Class.forName(name)));
		}
		return all;
	}

	@Test
	public void everyClassOnTheListCarriesTheMark() throws Exception {
		for (String name : MARKED) {
			assertTrue(name + " is on the public API list and must be marked @PublicApi",
					Class.forName(name).isAnnotationPresent(PublicApi.class));
		}
	}

	@Test
	public void everyClassMarkedPublicApiIsOnTheList() throws Exception {
		// a class marked @PublicApi but missing from MARKED would be pinned by nothing
		java.io.File root = new java.io.File(PublicApi.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		List<String> marked = new ArrayList<String>();
		collectMarked(root, root, marked);
		Collections.sort(marked);
		List<String> listed = new ArrayList<String>(Arrays.asList(MARKED));
		Collections.sort(listed);
		assertEquals("the classes marked @PublicApi and PublicApiTest.MARKED differ", listed, marked);
	}

	private static void collectMarked(java.io.File root, java.io.File dir, List<String> out) throws Exception {
		java.io.File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		for (java.io.File f : children) {
			if (f.isDirectory()) {
				collectMarked(root, f, out);
			} else if (f.getName().endsWith(".class")) {
				String rel = root.toURI().relativize(f.toURI()).getPath();
				String name = rel.substring(0, rel.length() - ".class".length()).replace('/', '.');
				if (Class.forName(name, false, PublicApiTest.class.getClassLoader()).isAnnotationPresent(PublicApi.class)) {
					out.add(name);
				}
			}
		}
	}

	@Test
	public void theSignaturesMatchThePublicApiList() throws Exception {
		List<String> now = currentList();
		if (Boolean.getBoolean("publicapi.update")) {
			Files.write(Paths.get("src/test/resources" + LIST), now, StandardCharsets.UTF_8);
			throw new AssertionError("public-api.txt rewritten from the classes (" + now.size()
					+ " lines); review it: a removed or changed line is a break for modules that use the class");
		}
		List<String> listed = new ArrayList<String>();
		InputStream in = PublicApiTest.class.getResourceAsStream(LIST);
		assertNotNull("missing " + LIST, in);
		try (Scanner s = new Scanner(in, "UTF-8")) {
			while (s.hasNextLine()) {
				String line = s.nextLine();
				if (!line.isEmpty()) {
					listed.add(line);
				}
			}
		}
		List<String> removedOrChanged = new ArrayList<String>(listed);
		removedOrChanged.removeAll(now);
		List<String> added = new ArrayList<String>(now);
		added.removeAll(listed);
		assertTrue("public API signature changed or removed (a break for modules that use it; needs a new major "
				+ "version of Learning and the Uber TL's review): " + removedOrChanged + "; added: " + added,
				removedOrChanged.isEmpty());
		assertTrue("public API gained members that public-api.txt does not list; add them on purpose with "
				+ "-Dpublicapi.update=true: " + added, added.isEmpty());
	}

	/** A class to read signatures from: public and protected members are listed, private and package ones are not. */
	public static class Fixture implements Comparable<Fixture> {
		public static final int LIMIT = 1;
		private int hidden;
		int packagePrivate;
		public Fixture(String name) throws java.io.IOException {
		}
		public double score(int child, int[] parents) {
			return hidden + packagePrivate;
		}
		protected void helper() {
		}
		private void secret() {
		}
		public int compareTo(Fixture other) {
			return 0;
		}
	}

	@Test
	public void aSignatureNamesTypesAndLeavesOutWhatIsNotPublicOrProtected() {
		String n = Fixture.class.getName();
		List<String> sig = signatureOf(Fixture.class);
		assertTrue(sig.toString(), sig.contains(n + " : method public double score(int, int[])"));
		assertTrue(sig.toString(), sig.contains(n + " : method protected void helper()"));
		assertTrue(sig.toString(), sig.contains(n + " : constructor public (java.lang.String) throws [java.io.IOException]"));
		assertTrue(sig.toString(), sig.contains(n + " : field public static final int LIMIT"));
		assertTrue(sig.toString(), sig.contains(n + " : public static extends java.lang.Object implements [java.lang.Comparable]"));
		for (String line : sig) {
			assertTrue(line, !line.contains("secret") && !line.contains("hidden") && !line.contains("packagePrivate"));
		}
	}

	/** A class with type arguments: erasure would hide a change of {@code List<String>} to {@code List<Integer>}. */
	public static class Generic {
		public java.util.List<String> names(java.util.Map<String, Integer> byName) {
			return null;
		}
	}

	@Test
	public void typeArgumentsAreWrittenDown() {
		assertTrue(signatureOf(Generic.class).contains(Generic.class.getName()
				+ " : method public java.util.List<java.lang.String> names(java.util.Map<java.lang.String, java.lang.Integer>)"));
	}

	@Test
	public void aChangedParameterTypeIsADifferentLine() {
		// the list is compared line by line, so one changed type is a removed and an added line
		String n = Fixture.class.getName();
		assertTrue(!signatureOf(Fixture.class).contains(n + " : method public double score(long, int[])"));
	}
}
