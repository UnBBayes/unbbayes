package unbbayes.draw;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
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
 * {@code --add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED}. Otherwise nothing
 * happens and ⌘ + scroll still zooms.
 */
public final class MacGestures {

	private static final String PACKAGE = "com.apple.eawt.event.";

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
}
