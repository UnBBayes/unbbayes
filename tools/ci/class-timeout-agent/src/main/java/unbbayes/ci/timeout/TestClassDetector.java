package unbbayes.ci.timeout;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Names the test class a thread is running, from one sample of its stack.
 * <p>
 * The stack is read from the outside in. Below the test framework's runner frames
 * ({@code org.junit.*}, {@code junit.*}), the first frame whose class is a <em>test class</em> is the
 * class the runner invoked: the target of the runner frame. Frames further in (helpers, code under
 * test, or another test class used as a helper) do not change the answer. A test class is one with a
 * method annotated JUnit 4 {@code @Test}, a JUnit 5 test annotation ({@code @Test},
 * {@code @ParameterizedTest}, {@code @RepeatedTest}, {@code @TestFactory}, {@code @TestTemplate}),
 * a JUnit 3 {@code TestCase} subclass, or a class annotated {@code @RunWith}.
 * <p>
 * Limit: a frame names the class that <em>declares</em> the method. A test method inherited from a
 * base test class is reported as the base class, which then shares one budget with its subclasses.
 * <p>
 * The answer for each class name is cached; class loading is lazy and does not initialise classes.
 */
public final class TestClassDetector {

	/** What {@link #detect} returns when the thread runs tests but no test class can be named. */
	public static final String UNKNOWN = "<unknown>";

	private static final String[] TEST_ANNOTATIONS = { "org.junit.Test", "org.junit.jupiter.api.Test",
			"org.junit.jupiter.params.ParameterizedTest", "org.junit.jupiter.api.RepeatedTest",
			"org.junit.jupiter.api.TestFactory", "org.junit.jupiter.api.TestTemplate" };

	private final Map<String, Boolean> cache = new ConcurrentHashMap<String, Boolean>();

	/**
	 * Names the test class running in the sampled stack.
	 *
	 * @param stack the thread's stack, innermost frame first (as {@link Thread#getStackTrace()})
	 * @param loader the loader the test classes come from (the thread's context loader), or null
	 * @return the test class name; {@link #UNKNOWN} when test framework frames are present but no
	 *         test class is; null when the thread is not running tests at all
	 */
	public String detect(StackTraceElement[] stack, ClassLoader loader) {
		boolean inFramework = false;
		for (int i = stack.length - 1; i >= 0; i--) {
			String cls = stack[i].getClassName();
			if (isFramework(cls)) {
				inFramework = true;
				continue;
			}
			if (inFramework && !isPlatform(cls) && isTestClass(cls, loader)) {
				return cls;
			}
		}
		return inFramework ? UNKNOWN : null;
	}

	/** Frames of a test framework's runner. */
	static boolean isFramework(String cls) {
		return cls.startsWith("org.junit.") || cls.startsWith("junit.");
	}

	/** Frames that can never be a test class, skipped without loading them. */
	static boolean isPlatform(String cls) {
		return cls.startsWith("java.") || cls.startsWith("javax.") || cls.startsWith("jdk.")
				|| cls.startsWith("sun.") || cls.startsWith("com.sun.") || cls.startsWith("org.apache.maven.")
				|| cls.startsWith("org.hamcrest.") || cls.startsWith("org.opentest4j.");
	}

	/**
	 * Returns whether the named class is a test class, loading it (without initialising it) from
	 * the loader. A class that cannot be loaded is not a test class.
	 */
	boolean isTestClass(String cls, ClassLoader loader) {
		Boolean known = cache.get(cls);
		if (known != null) {
			return known;
		}
		boolean answer;
		try {
			answer = isTestClass(Class.forName(cls, false, loader));
		} catch (Throwable t) { // ClassNotFoundException, LinkageError, SecurityException
			answer = false;
		}
		cache.put(cls, answer);
		return answer;
	}

	/** Returns whether the class is a test class (see the class comment). */
	static boolean isTestClass(Class<?> c) {
		for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
			if ("junit.framework.TestCase".equals(k.getName())) {
				return true;
			}
		}
		if (hasAnnotation(c.getAnnotations(), "org.junit.runner.RunWith")) {
			return true;
		}
		for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
			for (Method m : k.getDeclaredMethods()) {
				for (String a : TEST_ANNOTATIONS) {
					if (hasAnnotation(m.getAnnotations(), a)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static boolean hasAnnotation(Annotation[] annotations, String typeName) {
		for (Annotation a : annotations) {
			if (a.annotationType().getName().equals(typeName)) {
				return true;
			}
		}
		return false;
	}
}
