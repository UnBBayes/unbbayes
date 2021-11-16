package junit.framework;

/**
 * This is a workaround to avoid direct access to junit by protege.
 *
 * @deprecated Remove all references to junit.framework outside the test scope.
 */
@Deprecated
public class Assert {

	@Deprecated
	protected Assert() {
		// This is empty on purpose.
	}

	public static void assertTrue(String message, boolean condition) {
		// This is empty on purpose.
	}

	public static void assertTrue(boolean condition) {
		// This is empty on purpose.
	}

	public static void assertFalse(String message, boolean condition) {
		// This is empty on purpose.
	}

	public static void assertFalse(boolean condition) {
		// This is empty on purpose.
	}

	public static void fail(String message) {
		// This is empty on purpose.
	}

	public static void fail() {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, String expected, String actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String expected, String actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, double expected, double actual, double delta) {
		// This is empty on purpose.
	}

	public static void assertEquals(double expected, double actual, double delta) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, float expected, float actual, float delta) {
		// This is empty on purpose.
	}

	public static void assertEquals(float expected, float actual, float delta) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, long expected, long actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(long expected, long actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, boolean expected, boolean actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(boolean expected, boolean actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, byte expected, byte actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(byte expected, byte actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, char expected, char actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(char expected, char actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, short expected, short actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(short expected, short actual) {
		// This is empty on purpose.
	}

	public static void assertEquals(String message, int expected, int actual) {
		// This is empty on purpose.
	}

	/**
	 * Asserts that two ints are equal.
	 */
	public static void assertEquals(int expected, int actual) {
		assertEquals(null, expected, actual);
	}

	public static void assertNotNull(Object object) {
		// This is empty on purpose.
	}

	public static void assertNotNull(String message, Object object) {
		// This is empty on purpose.
	}

	public static void assertNull(Object object) {
		// This is empty on purpose.
	}

	public static void assertNull(String message, Object object) {
		// This is empty on purpose.
	}

	public static void assertSame(String message, Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static void assertSame(Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static void assertNotSame(String message, Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static void assertNotSame(Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static void failSame(String message) {
		// This is empty on purpose.
	}

	public static void failNotSame(String message, Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static void failNotEquals(String message, Object expected, Object actual) {
		// This is empty on purpose.
	}

	public static String format(String message, Object expected, Object actual) {
		return message + "; " + expected + "; " + actual;
	}
}
