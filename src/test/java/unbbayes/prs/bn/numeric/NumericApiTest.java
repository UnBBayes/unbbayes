package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.Test;

import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Numeric nodes are public API since 4.53.0 (#2803): what a program can call only gets additions before 5.0. The list is in
 * public-api.txt, among the test resources.
 */
public class NumericApiTest {

	private static final File SOURCES = new File("src/main/java/unbbayes/prs/bn/numeric");
	private static final File LIST = new File("src/test/resources/unbbayes/prs/bn/numeric/public-api.txt");
	/** Public only because another package of UnBBayes calls them; their comments say that they aren't public API yet. */
	private static final List<Class<?>> INTERNAL = Arrays.<Class<?>>asList(NumericPartText.class, OptionWeights.class, DistributionLine.class,
			DistributionText.class);
	/** The same for single members of public classes. */
	private static final List<String> INTERNAL_MEMBERS = Arrays.asList(
			"NumericEvidence: float[] tableForCopy(float[], unbbayes.prs.Node, java.util.List<? extends unbbayes.prs.Node>)");

	/** The public classes of the package, without the internal ones; nested classes too. */
	private static List<Class<?>> classes() throws ClassNotFoundException {
		List<Class<?>> result = new ArrayList<Class<?>>();
		for (String file : SOURCES.list()) {
			if (file.endsWith(".java") && !file.equals("package-info.java")) {
				Class<?> type = Class.forName("unbbayes.prs.bn.numeric." + file.substring(0, file.length() - ".java".length()));
				if (Modifier.isPublic(type.getModifiers()) && !INTERNAL.contains(type)) {
					result.add(type);
					Arrays.stream(type.getDeclaredClasses()).filter(nested -> Modifier.isPublic(nested.getModifiers())).forEach(result::add);
				}
			}
		}
		return result;
	}

	private static String line(Class<?> owner, int modifiers, String result, String member) {
		// "abstract" counts: a new abstract method breaks a program that implements the interface
		int shown = modifiers & (Modifier.STATIC | Modifier.ABSTRACT);
		return owner.getSimpleName() + ": " + (shown == 0 ? "" : Modifier.toString(shown) + " ") + result + member;
	}

	private static String parameters(Executable member) {
		return Arrays.stream(member.getGenericParameterTypes()).map(type -> type.getTypeName())
				.collect(Collectors.joining(", ", "(", ")"));
	}

	private static String line(Method method) {
		return line(method.getDeclaringClass(), method.getModifiers(), method.getGenericReturnType().getTypeName() + " ",
				method.getName() + parameters(method));
	}

	/** Everything public that the classes declare themselves, with what each one extends and implements. */
	private static Set<String> present() throws Exception {
		Set<String> lines = new TreeSet<String>();
		for (Class<?> type : classes()) {
			// a program that catches IllegalArgumentException counts on the parent class of NumericModelException
			if (type.getSuperclass() != null && type.getSuperclass() != Object.class) {
				lines.add(line(type, 0, "extends ", type.getGenericSuperclass().getTypeName()));
			}
			for (Type parent : type.getGenericInterfaces()) {
				lines.add(line(type, 0, type.isInterface() ? "extends " : "implements ", parent.getTypeName()));
			}
			for (Field field : type.getDeclaredFields()) {
				// a coverage tool adds a public field to an interface: synthetic, so no program was written against it
				if (Modifier.isPublic(field.getModifiers()) && !field.isSynthetic()) {
					lines.add(line(type, field.getModifiers(), field.getGenericType().getTypeName() + " ", field.getName()));
				}
			}
			for (Constructor<?> constructor : type.getConstructors()) {
				lines.add(line(type, constructor.getModifiers(), "", "new" + parameters(constructor)));
			}
			for (Method method : type.getDeclaredMethods()) {
				if (Modifier.isPublic(method.getModifiers()) && !method.isSynthetic()) {
					lines.add(line(method));
				}
			}
		}
		lines.add(line(OptionWeights.class.getMethod("impossible", Network.class)));
		lines.add(line(ProbabilisticNode.class.getMethod("getNumericPart")));
		lines.add(line(ProbabilisticNode.class.getMethod("setNumericPart", NumericPart.class)));
		assertTrue("an internal member is gone, or not as listed here", lines.removeAll(INTERNAL_MEMBERS));
		return lines;
	}

	private static Set<String> listed() throws IOException {
		return Files.readAllLines(LIST.toPath(), StandardCharsets.UTF_8).stream()
				.filter(line -> !line.isEmpty() && !line.startsWith("#")).collect(Collectors.toCollection(TreeSet::new));
	}

	@Test
	public void nothingPublicGoesAwayOrChanges() throws Exception {
		Set<String> gone = listed();
		gone.removeAll(present());
		assertEquals("Programs may use these since 4.53.0, so they must stay as they are until 5.0", "", String.join("\n", gone));
	}

	@Test
	public void whatIsNewIsInTheListToo() throws Exception {
		Set<String> added = present();
		added.removeAll(listed());
		for (String line : added) {
			assertTrue("A program implements this interface, so a new method there needs a default: " + line,
					!line.matches("Parent(Types|Values): abstract .*"));
		}
		assertEquals("New public API can't be taken back. If a program needs these, add the lines to " + LIST
				+ "; if not, make them less visible", "", String.join("\n", added));
	}

	/** A program must not be given an object of a class that can still change. */
	@Test
	public void noPublicMethodNeedsAnInternalClass() throws Exception {
		Set<String> allowed = classes().stream().map(Class::getName).collect(Collectors.toCollection(TreeSet::new));
		String numeric = NumericApiTest.class.getPackage().getName() + ".";
		for (String line : present()) {
			for (String word : line.split("[^\\w.$]+")) {
				assertTrue(line, !word.startsWith(numeric) || allowed.contains(word));
			}
		}
	}

	/** The comments and this test must agree on what isn't public API yet. */
	@Test
	public void onlyTheInternalClassesSayThatTheyAreNotPublic() throws Exception {
		Set<String> marked = new TreeSet<String>();
		Set<String> withMembers = new TreeSet<String>();
		for (File file : SOURCES.listFiles()) {
			String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
			int body = text.indexOf("{\n"); // what stands before it is about the whole class
			if (text.substring(0, Math.max(0, body)).contains("Not yet public API")) {
				marked.add(file.getName());
			} else if (text.contains("Not yet public API")) {
				withMembers.add(file.getName());
			}
		}
		assertEquals(INTERNAL_MEMBERS.stream().map(member -> member.substring(0, member.indexOf(':')) + ".java")
				.collect(Collectors.toCollection(TreeSet::new)), withMembers);
		assertEquals(INTERNAL.stream().map(type -> type.getSimpleName() + ".java").collect(Collectors.toCollection(TreeSet::new)), marked);
	}
}
