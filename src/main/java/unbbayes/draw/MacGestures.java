package unbbayes.draw;

import java.io.PrintStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.DoubleConsumer;

import javax.swing.JComponent;

import unbbayes.gui.util.Shortcuts;
import unbbayes.util.Debug;

/**
 * Trackpad pinch on macOS (issue #59).
 * <p>
 * Java has no public API for trackpad gestures. On macOS the JDK delivers them through
 * {@code com.apple.eawt.event.GestureUtilities}, in a package of the {@code java.desktop}
 * module that is not exported. It is used by reflection, only on macOS, and only if the
 * package is open to this code: the jar's manifest exports it ({@code Add-Exports}, which
 * applies when UnBBayes is started with {@code java -jar}), or the JVM was started with
 * {@code --add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED}. Otherwise pinch does
 * nothing, ⌘ + scroll still zooms, and one line on standard error says which option is
 * missing (issue #80), so a run from an IDE or a custom launcher does not fail silently.
 */
public final class MacGestures {

	private static final String PACKAGE = "com.apple.eawt.event.";

	/** The package pinch needs, in the module {@code java.desktop}. */
	static final String EXPORTED_PACKAGE = "com.apple.eawt.event";

	/** The JVM option that opens {@link #EXPORTED_PACKAGE} to UnBBayes. */
	public static final String ADD_EXPORTS_OPTION = "--add-exports java.desktop/" + EXPORTED_PACKAGE
			+ "=ALL-UNNAMED";

	/** Set once the missing export has been reported, so it is reported only once. */
	private static final AtomicBoolean warned = new AtomicBoolean();

	private MacGestures() {
		// static helpers only
	}

	/**
	 * Calls {@code onMagnify} with the magnification of each pinch step over
	 * {@code component} (positive: fingers spreading, zoom in), where supported.
	 *
	 * @param component the component to watch
	 * @param onMagnify receives e.g. 0.05 for "5% larger"
	 * @return true if the listener was installed
	 */
	public static boolean installMagnification(JComponent component, DoubleConsumer onMagnify) {
		if (!Shortcuts.isMac()) {
			return false;
		}
		if (!isUsable(isExportedToUs(), System.err)) {
			return false;
		}
		try {
			Class<?> utilities = Class.forName(PACKAGE + "GestureUtilities");
			Class<?> gestureListener = Class.forName(PACKAGE + "GestureListener");
			Class<?> magnificationListener = Class.forName(PACKAGE + "MagnificationListener");
			Class<?> magnificationEvent = Class.forName(PACKAGE + "MagnificationEvent");
			final Method getMagnification = magnificationEvent.getMethod("getMagnification");
			InvocationHandler handler = new InvocationHandler() {
				public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
					if ("magnify".equals(method.getName()) && args != null && args.length == 1) {
						onMagnify.accept(((Number) getMagnification.invoke(args[0])).doubleValue());
						return null;
					}
					if ("hashCode".equals(method.getName())) {
						return System.identityHashCode(proxy);
					}
					if ("equals".equals(method.getName())) {
						return proxy == args[0];
					}
					if ("toString".equals(method.getName())) {
						return "UnBBayes pinch-to-zoom listener";
					}
					return null;
				}
			};
			Object listener = Proxy.newProxyInstance(MacGestures.class.getClassLoader(),
					new Class<?>[] { magnificationListener }, handler);
			utilities.getMethod("addGestureListenerTo", JComponent.class, gestureListener).invoke(null, component,
					listener);
			return true;
		} catch (Throwable t) {
			// not exported to us, or a JDK without this API: ⌘ + scroll still zooms
			Debug.println(MacGestures.class, "Trackpad pinch is not available: " + t);
			return false;
		}
	}

	/**
	 * Whether {@code java.desktop} exports {@link #EXPORTED_PACKAGE} to this code.
	 *
	 * @return true or false on Java 9 and later; {@code null} on Java 8, which has no
	 *         modules (every package is reachable)
	 */
	static Boolean isExportedToUs() {
		try {
			// by reflection: the sources still compile for Java 8, which has no java.lang.Module
			Method getModule = Class.class.getMethod("getModule");
			Class<?> moduleClass = getModule.getReturnType();
			Object desktop = getModule.invoke(java.awt.Component.class);
			Object us = getModule.invoke(MacGestures.class);
			return (Boolean) moduleClass.getMethod("isExported", String.class, moduleClass).invoke(desktop,
					EXPORTED_PACKAGE, us);
		} catch (NoSuchMethodException e) {
			return null;
		} catch (Throwable t) {
			Debug.println(MacGestures.class, "Could not tell whether pinch is exported: " + t);
			return null;
		}
	}

	/**
	 * Decides whether to try installing the pinch listener, and reports a missing export on
	 * {@code log}, in one line, the first time only.
	 *
	 * @param exported the result of {@link #isExportedToUs()}
	 * @param log      where to report a missing export
	 * @return false if the export is known to be missing
	 */
	static boolean isUsable(Boolean exported, PrintStream log) {
		if (!Boolean.FALSE.equals(exported)) {
			return true;
		}
		if (warned.compareAndSet(false, true) && log != null) {
			log.println(missingExportMessage());
		}
		return false;
	}

	/** The line reported when the export is missing. */
	static String missingExportMessage() {
		return "UnBBayes: trackpad pinch zoom is off because the JVM was started without "
				+ ADD_EXPORTS_OPTION + " (java -jar adds it from the jar manifest); "
				+ "Cmd + scroll still zooms.";
	}

	/** Forgets that the missing export was reported; for tests. */
	static void resetWarning() {
		warned.set(false);
	}
}
