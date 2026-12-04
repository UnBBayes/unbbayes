package unbbayes.testutil;

import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * Snapshot of the JVM-wide state that UnBBayes tests are known to change (issue #123): the debug
 * flag, the table factory settings, default locales and time zone, system properties, the look
 * and feel, standard streams, open windows, files in the working directory and a few static
 * flags of UnBBayes classes. {@link #diff(GlobalState)} lists what changed, {@link #restore()}
 * puts the state back.
 *
 * @see RestoreGlobalState
 * @see GlobalStateLeakListener
 */
public final class GlobalState {

	/**
	 * Private static fields of UnBBayes classes that tests change (directly, or through the
	 * code they run), as "class#field".
	 */
	static final List<String> STATIC_FIELDS = Collections.unmodifiableList(Arrays.asList(
			"unbbayes.prs.bn.ProbabilisticTable#isToUseSingletonInstanceAsTemporaryClone",
			"unbbayes.prs.bn.PotentialTable#isToUseSingletonArrayOfRemovedCellInDataPT",
			"unbbayes.prs.bn.JunctionTree#isToUseSingletonListsInAbsorb",
			"unbbayes.prs.bn.ProbabilisticNode#descriptionColor",
			"unbbayes.prs.bn.ProbabilisticNode#explanationColor",
			"unbbayes.prs.hybridbn.ContinuousNode#staticColor",
			"unbbayes.prs.id.DecisionNode#color",
			"unbbayes.prs.id.UtilityNode#color",
			"unbbayes.prs.Edge#color",
			"unbbayes.gui.GraphPane#backgroundColor",
			"unbbayes.gui.GraphPane#filterNodeFunctionality",
			"unbbayes.gui.GraphPane#searchPopup",
			"unbbayes.gui.UnBBayesFrame#singleton"));

	/**
	 * System properties that the JDK, AWT or the test runner set lazily or change on their own;
	 * they are not reported and not restored.
	 */
	static final Set<String> IGNORED_PROPERTIES = Collections.unmodifiableSet(new TreeSet<String>(Arrays.asList(
			"java.awt.graphicsenv", "sun.awt.exception.handler", "awt.toolkit",
			"basedir", "surefire.real.class.path", "surefire.test.class.path")));

	private final boolean debug;
	private final boolean useProxy;
	private final boolean allZeroConstant;
	private final boolean uniformMode;
	private final Locale locale;
	private final Locale displayLocale;
	private final Locale formatLocale;
	private final TimeZone timeZone;
	private final Locale resourceControllerLocale;
	private final String lookAndFeel;
	private final PrintStream out;
	private final PrintStream err;
	private final InputStream in;
	private final Thread.UncaughtExceptionHandler uncaughtExceptionHandler;
	private final Map<String, String> properties;
	private final Map<String, Object> staticFields;
	private final Set<Window> windows;
	private final Set<String> workingDirectoryFiles;

	private GlobalState() {
		debug = Debug.isDebugMode();
		ProbabilisticTableFactory factory = (ProbabilisticTableFactory) ProbabilisticTableFactory.getInstance();
		useProxy = factory.isUseProxy();
		allZeroConstant = factory.isAllZeroConstant();
		uniformMode = factory.isUniformMode();
		locale = Locale.getDefault();
		displayLocale = Locale.getDefault(Locale.Category.DISPLAY);
		formatLocale = Locale.getDefault(Locale.Category.FORMAT);
		timeZone = TimeZone.getDefault();
		resourceControllerLocale = ResourceController.newInstance().getDefaultLocale();
		LookAndFeel laf = UIManager.getLookAndFeel();
		lookAndFeel = laf == null ? null : laf.getClass().getName();
		out = System.out;
		err = System.err;
		in = System.in;
		uncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
		properties = properties();
		staticFields = new LinkedHashMap<String, Object>();
		for (String name : STATIC_FIELDS) {
			staticFields.put(name, readStatic(name));
		}
		windows = Collections.newSetFromMap(new IdentityHashMap<Window, Boolean>());
		windows.addAll(displayableWindows());
		workingDirectoryFiles = workingDirectoryFiles();
	}

	/** @return the current state */
	public static GlobalState capture() {
		return new GlobalState();
	}

	/**
	 * @param later : state captured after this one
	 * @return one line for each difference between this state and {@code later}; empty if none
	 */
	public List<String> diff(GlobalState later) {
		List<String> diffs = new ArrayList<String>();
		compare(diffs, "Debug.isDebugMode()", debug, later.debug);
		compare(diffs, "ProbabilisticTableFactory.isUseProxy()", useProxy, later.useProxy);
		compare(diffs, "ProbabilisticTableFactory.isAllZeroConstant()", allZeroConstant, later.allZeroConstant);
		compare(diffs, "ProbabilisticTableFactory.isUniformMode()", uniformMode, later.uniformMode);
		compare(diffs, "Locale.getDefault()", locale, later.locale);
		compare(diffs, "Locale.getDefault(DISPLAY)", displayLocale, later.displayLocale);
		compare(diffs, "Locale.getDefault(FORMAT)", formatLocale, later.formatLocale);
		compare(diffs, "TimeZone.getDefault()", timeZone.getID(), later.timeZone.getID());
		compare(diffs, "ResourceController.getDefaultLocale()", resourceControllerLocale, later.resourceControllerLocale);
		compare(diffs, "UIManager.getLookAndFeel()", lookAndFeel, later.lookAndFeel);
		compareSame(diffs, "System.out", out, later.out);
		compareSame(diffs, "System.err", err, later.err);
		compareSame(diffs, "System.in", in, later.in);
		compareSame(diffs, "Thread.getDefaultUncaughtExceptionHandler()", uncaughtExceptionHandler,
				later.uncaughtExceptionHandler);
		Set<String> keys = new TreeSet<String>(properties.keySet());
		keys.addAll(later.properties.keySet());
		for (String key : keys) {
			compare(diffs, "System property " + key, properties.get(key), later.properties.get(key));
		}
		for (String name : STATIC_FIELDS) {
			compare(diffs, name, staticFields.get(name), later.staticFields.get(name));
		}
		for (Window window : later.windows) {
			if (!windows.contains(window)) {
				diffs.add("Window left open: " + window.getClass().getName() + " \"" + title(window) + "\"");
			}
		}
		for (String file : later.workingDirectoryFiles) {
			if (!workingDirectoryFiles.contains(file)) {
				diffs.add("File left in the working directory: " + file);
			}
		}
		return diffs;
	}

	/**
	 * Puts the global state back as it was when this snapshot was taken, and disposes the
	 * windows opened since. Files left in the working directory are only reported by
	 * {@link #diff(GlobalState)}, never deleted.
	 */
	public void restore() {
		Debug.setDebug(debug);
		ProbabilisticTableFactory factory = (ProbabilisticTableFactory) ProbabilisticTableFactory.getInstance();
		factory.setUseProxy(useProxy);
		factory.setAllZeroConstant(allZeroConstant);
		factory.setUniformMode(uniformMode);
		Locale.setDefault(locale);
		Locale.setDefault(Locale.Category.DISPLAY, displayLocale);
		Locale.setDefault(Locale.Category.FORMAT, formatLocale);
		TimeZone.setDefault(timeZone);
		ResourceController.newInstance().setDefaultLocale(resourceControllerLocale);
		System.setOut(out);
		System.setErr(err);
		System.setIn(in);
		Thread.setDefaultUncaughtExceptionHandler(uncaughtExceptionHandler);
		Map<String, String> now = properties();
		for (String key : now.keySet()) {
			if (!properties.containsKey(key)) {
				System.clearProperty(key);
			}
		}
		for (Map.Entry<String, String> entry : properties.entrySet()) {
			if (!entry.getValue().equals(now.get(entry.getKey()))) {
				System.setProperty(entry.getKey(), entry.getValue());
			}
		}
		for (String name : STATIC_FIELDS) {
			if (!Objects.equals(readStatic(name), staticFields.get(name))) {
				writeStatic(name, staticFields.get(name));
			}
		}
		onEdt(new Runnable() {
			public void run() {
				for (Window window : displayableWindows()) {
					if (!windows.contains(window)) {
						window.dispose();
					}
				}
				String current = UIManager.getLookAndFeel() == null ? null
						: UIManager.getLookAndFeel().getClass().getName();
				if (lookAndFeel != null && !lookAndFeel.equals(current)) {
					try {
						UIManager.setLookAndFeel(lookAndFeel);
					} catch (Exception e) {
						throw new IllegalStateException("Cannot restore look and feel " + lookAndFeel, e);
					}
				}
			}
		});
	}

	private static void compare(List<String> diffs, String what, Object before, Object after) {
		if (!Objects.equals(before, after)) {
			diffs.add(what + ": " + before + " -> " + after);
		}
	}

	private static void compareSame(List<String> diffs, String what, Object before, Object after) {
		if (before != after) {
			diffs.add(what + ": " + before + " -> " + after);
		}
	}

	private static Map<String, String> properties() {
		Map<String, String> map = new TreeMap<String, String>();
		Properties props = System.getProperties();
		for (String key : props.stringPropertyNames()) {
			if (!IGNORED_PROPERTIES.contains(key)) {
				map.put(key, props.getProperty(key));
			}
		}
		return map;
	}

	private static Field field(String name) {
		int hash = name.indexOf('#');
		try {
			Field field = Class.forName(name.substring(0, hash)).getDeclaredField(name.substring(hash + 1));
			if (!Modifier.isStatic(field.getModifiers())) {
				throw new IllegalStateException(name + " is not static");
			}
			field.setAccessible(true);
			return field;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Static field " + name + " not found; update GlobalState.STATIC_FIELDS", e);
		}
	}

	private static Object readStatic(String name) {
		try {
			return field(name).get(null);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(name, e);
		}
	}

	private static void writeStatic(String name, Object value) {
		try {
			field(name).set(null, value);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(name, e);
		}
	}

	private static List<Window> displayableWindows() {
		List<Window> list = new ArrayList<Window>();
		if (GraphicsEnvironment.isHeadless()) {
			return list;
		}
		for (Window window : Window.getWindows()) {
			if (window.isDisplayable()) {
				list.add(window);
			}
		}
		return list;
	}

	private static String title(Window window) {
		if (window instanceof java.awt.Frame) {
			return ((java.awt.Frame) window).getTitle();
		}
		if (window instanceof java.awt.Dialog) {
			return ((java.awt.Dialog) window).getTitle();
		}
		return "";
	}

	private static Set<String> workingDirectoryFiles() {
		Set<String> names = new TreeSet<String>();
		String[] list = new File(System.getProperty("user.dir")).list();
		if (list != null) {
			names.addAll(Arrays.asList(list));
		}
		return names;
	}

	private static void onEdt(Runnable runnable) {
		if (GraphicsEnvironment.isHeadless() || EventQueue.isDispatchThread()) {
			runnable.run();
			return;
		}
		try {
			EventQueue.invokeAndWait(runnable);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}
