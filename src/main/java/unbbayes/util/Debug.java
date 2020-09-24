package unbbayes.util;

public class Debug {
	
	private static boolean debug;
	
	public static void setDebug(boolean debug) {
		Debug.debug = debug;
		
	}
	
	public static boolean isDebugMode(){
		return debug; 
	}
	
	public static void print(char message) {
		if (debug)
			System.out.print(message);
	}
	
	public static void print(String message) {
		if (debug)
			System.out.print(message);
	}
	
	public static void println(String message) {
		if (debug)
			System.out.println(message);
	}
	
	public static void print(String format, String message) {
		if (debug)
			System.out.printf(format, message);
	}
	
	public static void print(String format, Object ... message) {
		if (debug)
			System.out.printf(format, message);
	}

	public static void println(Class<?> classOrigin, String message) {
		if (debug)
			System.out.println("[DEBUG] " + classOrigin + ": " + message);
	}
	
	public static void println(Class<?> classOrigin, String message, Throwable t) {
		if (debug) {
			System.out.println("[DEBUG] " + classOrigin + ": " + message);
			if (t != null) {
				System.out.println("[DEBUG] \t " + t.getClass().getName());
				System.out.println("[DEBUG] \t " + t.getMessage() + ": ");
				if (t.getStackTrace() != null) {
					for (StackTraceElement element : t.getStackTrace()) {
						System.out.println("[DEBUG] \t \t" + element + "; ");
					}
				}
			}
		}
	}
}
