package unbbayes.gui.mebn.editor;

import java.net.URL;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import javax.swing.Icon;

import org.java.plugin.PluginManager;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.PluginDescriptor;

import unbbayes.gui.SvgIcons;
import unbbayes.gui.mebn.plugin.EditorContextAware;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.gui.mebn.plugin.EditorTool;
import unbbayes.gui.mebn.plugin.InspectorPanel;
import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.gui.mebn.plugin.ModelNotes;
import unbbayes.prs.Node;
import unbbayes.prs.builder.INodeBuilder;
import unbbayes.util.extension.PluginTexts;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * What the installed plug-ins add to one editor, read from their descriptors: each object here is the editor's own. A
 * plug-in that fails to load is named on the error output and left out; the others still load.
 */
class EditorPlugins {

	/** The plug-in that has the extension points. */
	private static final String MEBN = "unbbayes.prs.mebn";

	/** Something a plug-in adds. */
	static class Added<T> {
		/** The plug-in's id and the extension's, which no other has: a stable name for tests and pictures. */
		final String id;
		/** In the user's language, if the plug-in has a translation; null for what has no name. */
		final String name;
		/** The tool tip; null for none. */
		final String description;
		/** Null for none. */
		final Icon icon;
		final T code;
		/** For an inspector panel: the type of node it is for. Null for the others. */
		final Class<?> nodeClass;

		Added(String id, String name, String description, Icon icon, T code, Class<?> nodeClass) {
			this.id = id;
			this.name = name;
			this.description = description;
			this.icon = icon;
			this.code = code;
			this.nodeClass = nodeClass;
		}
	}

	/** An algorithm or a knowledge base that a plug-in adds. The classic editor reads the same extensions. */
	static class Engine<B, P> {
		/** The plug-in's id and the extension's. */
		final String id;
		/** In the user's language, if the plug-in has a translation; null for the name that the builder gives. */
		final String name;
		/** The name in the descriptor; the builder gets it, and may give another one. */
		final String nameInDescriptor;
		/** One line that says what it does; null for none. */
		final String line;
		final B builder;
		/** Makes the panel with its settings; null for none. */
		final P settings;

		Engine(String id, String name, String nameInDescriptor, String line, B builder, P settings) {
			this.id = id;
			this.name = name;
			this.nameInDescriptor = nameInDescriptor;
			this.line = line;
			this.builder = builder;
			this.settings = settings;
		}
	}

	/** What the user can know a plug-in by that works only in the classic editor. */
	static class ClassicOnly {

		private final String id;
		private final String caption;
		/** The names of its tabs and types of nodes, each once. */
		final Set<String> adds = new LinkedHashSet<String>();

		ClassicOnly(String id, String caption) {
			this.id = id;
			this.caption = caption;
		}

		/** @return its caption, or its id if nothing has a name; null if only what it adds has names */
		String getName() {
			return caption != null || !adds.isEmpty() ? caption : id;
		}
	}

	final List<Added<EditorPanel>> tabs;
	final List<Added<EditorPanel>> sideBarTabs;
	final List<Added<EditorTool>> tools;
	final List<Added<InspectorPanel>> inspectorPanels;
	final List<Added<ModelNotes>> modelNotes;
	final List<Added<KnowledgeBaseSection>> knowledgeBaseSections;
	/** Plug-ins that add to the classic editor and not to this one, by their id. */
	final Map<String, ClassicOnly> classicOnly;

	private final PluginManager manager;
	private final Locale locale;
	/** The plug-ins that extend one of this editor's points. */
	private final Set<String> ported = new LinkedHashSet<String>();

	/** @param holder has the plug-ins; tests have their own. Without the MEBN plug-in there are none */
	static EditorPlugins load(UnBBayesPluginContextHolder holder, Locale locale) {
		try {
			if (!holder.isInitialized()) {
				holder.publishPlugins();
			}
		} catch (Exception e) {
			e.printStackTrace(); // the editor works without them
		}
		return new EditorPlugins(holder.getPluginManager(), locale);
	}

	private EditorPlugins(PluginManager manager, Locale locale) {
		this.manager = manager;
		this.locale = locale;
		tabs = read("EditorTab", EditorPanel.class);
		sideBarTabs = read("EditorSideBarTab", EditorPanel.class);
		tools = read("EditorTool", EditorTool.class);
		inspectorPanels = read("EditorInspectorPanel", InspectorPanel.class);
		knowledgeBaseSections = read("EditorKnowledgeBaseSection", KnowledgeBaseSection.class);
		modelNotes = read("EditorModelNotes", ModelNotes.class);
		classicOnly = Collections.unmodifiableMap(findClassicOnly());
	}

	/** @return the panels for the node's own type and for the types above it, the nearest first */
	List<Added<InspectorPanel>> inspectorPanelsFor(Node node) {
		List<Added<InspectorPanel>> left = new ArrayList<Added<InspectorPanel>>(inspectorPanels);
		left.removeIf(one -> !one.nodeClass.isInstance(node));
		List<Added<InspectorPanel>> found = new ArrayList<Added<InspectorPanel>>();
		while (!left.isEmpty()) {
			Added<InspectorPanel> nearest = left.get(0);
			for (Added<InspectorPanel> one : left) {
				if (nearest.nodeClass.isAssignableFrom(one.nodeClass)) {
					nearest = one;
				}
			}
			left.remove(nearest);
			found.add(nearest);
		}
		return found;
	}

	private <T> List<Added<T>> read(String point, Class<T> type) {
		List<Added<T>> found = new ArrayList<Added<T>>();
		for (Extension extension : extensionsOf(point)) {
			String plugin = extension.getDeclaringPluginDescriptor().getId();
			ported.add(plugin); // also when it fails: it is made for this editor
			try {
				ClassLoader loader = activate(extension);
				T code = type.cast(loader.loadClass(value(extension, "class")).getDeclaredConstructor().newInstance());
				String nodeClass = value(extension, "nodeClass");
				found.add(new Added<T>(plugin + "." + extension.getId(), text(loader, extension, PluginTexts.NAME),
						text(loader, extension, PluginTexts.DESCRIPTION), icon(loader, extension), code,
						nodeClass == null ? null : loader.loadClass(nodeClass)));
			} catch (Exception | LinkageError e) {
				failed(extension, e);
			}
		}
		return Collections.unmodifiableList(found);
	}

	/**
	 * Makes what the plug-ins add to one of the classic points for algorithms and knowledge bases. The name and the line in
	 * the user's language come from the plug-in's texts ({@link PluginTexts}), so a plug-in can have them and still work with
	 * an older MEBN plug-in.
	 *
	 * @param point    the extension point
	 * @param builder  the type of its <code>class</code>
	 * @param settings the type of its <code>optionPanel</code>
	 * @return new objects each time; one that fails to load is left out
	 */
	<B, P> List<Engine<B, P>> engines(String point, Class<B> builder, Class<P> settings) {
		List<Engine<B, P>> found = new ArrayList<Engine<B, P>>();
		for (Extension extension : extensionsOf(point)) {
			try {
				ClassLoader loader = activate(extension);
				String plugin = extension.getDeclaringPluginDescriptor().getId();
				String panel = trimmed(value(extension, "optionPanel"));
				found.add(new Engine<B, P>(plugin + "." + extension.getId(),
						PluginTexts.text(loader, plugin, extension.getId(), PluginTexts.NAME, null, locale),
						value(extension, "name"),
						trimmed(PluginTexts.text(loader, plugin, extension.getId(), PluginTexts.DESCRIPTION, null, locale)),
						builder.cast(loader.loadClass(value(extension, "class")).getDeclaredConstructor().newInstance()),
						panel == null ? null : settings.cast(loader.loadClass(panel).getDeclaredConstructor().newInstance())));
			} catch (Exception | LinkageError e) {
				failed(extension, e);
			}
		}
		return found;
	}

	/** Sorts by name as the user's language does. */
	<T> void sortByName(List<T> list, Function<T, String> name) {
		list.sort(Comparator.comparing(name, Collator.getInstance(locale)));
	}

	/** The extensions of one of MEBN's points, in an order that is the same each time. */
	private List<Extension> extensionsOf(String point) {
		List<Extension> found = new ArrayList<Extension>();
		if (manager.getRegistry().isPluginDescriptorAvailable(MEBN)) {
			for (ExtensionPoint one : manager.getRegistry().getPluginDescriptor(MEBN).getExtensionPoints()) {
				if (one.getId().equals(point)) { // an older MEBN plug-in doesn't have them all
					Collection<Extension> connected = one.getConnectedExtensions();
					found.addAll(connected);
				}
			}
		}
		found.removeIf(extension -> manager.isBadPlugin(extension.getDeclaringPluginDescriptor()));
		found.sort(Comparator.comparing(Extension::getUniqueId));
		return found;
	}

	private ClassLoader activate(Extension extension) throws Exception {
		PluginDescriptor plugin = extension.getDeclaringPluginDescriptor();
		manager.activatePlugin(plugin.getId());
		return manager.getPluginClassLoader(plugin);
	}

	private String text(ClassLoader loader, Extension extension, String field) {
		return PluginTexts.text(loader, extension.getDeclaringPluginDescriptor().getId(), extension.getId(), field,
				value(extension, field), locale);
	}

	private static Icon icon(ClassLoader loader, Extension extension) {
		String file = value(extension, "icon");
		URL url = file == null ? null : loader.getResource(file);
		return SvgIcons.fromUrl(url);
	}

	private static String value(Extension extension, String parameter) {
		Extension.Parameter found = extension.getParameter(parameter);
		return found == null ? null : found.valueAsString();
	}

	private static void failed(Extension extension, Throwable e) {
		System.err.println("The MEBN editor can't use " + extension.getUniqueId() + ": " + e);
		e.printStackTrace();
	}

	/**
	 * The plug-ins that have a tab or a type of node that this editor can't show. One that adds anything to this editor is
	 * taken to have moved all its tabs; its types of node say it one by one.
	 */
	private Map<String, ClassicOnly> findClassicOnly() {
		Map<String, ClassicOnly> found = new LinkedHashMap<String, ClassicOnly>();
		for (String point : new String[] {"MEBNEditorPanel", "MEBNToolPanel"}) {
			for (Extension extension : extensionsOf(point)) {
				if (!ported.contains(extension.getDeclaringPluginDescriptor().getId())) {
					addClassicOnly(found, extension);
				}
			}
		}
		for (Extension extension : extensionsOf("MEBNPluginNode")) {
			try {
				if (!isForThisEditor(activate(extension).loadClass(value(extension, "class")))) {
					addClassicOnly(found, extension);
				}
			} catch (Exception | LinkageError e) {
				failed(extension, e);
			}
		}
		return found;
	}

	/** The plug-in's caption is its own name in the descriptor: <code>&lt;doc caption="..."></code>. Most have none. */
	private static void addClassicOnly(Map<String, ClassicOnly> found, Extension extension) {
		PluginDescriptor plugin = extension.getDeclaringPluginDescriptor();
		String caption = plugin.getDocumentation() == null ? null : trimmed(plugin.getDocumentation().getCaption());
		String name = trimmed(value(extension, "name"));
		ClassicOnly one = found.computeIfAbsent(plugin.getId(), id -> new ClassicOnly(id, caption));
		if (name != null) {
			one.adds.add(name);
		}
	}

	/** @return the text without the spaces around it, or null if nothing is left */
	private static String trimmed(String text) {
		return text == null || text.trim().isEmpty() ? null : text.trim();
	}

	/** @param declared what the descriptor names: the node's class, or a builder that makes the nodes */
	private static boolean isForThisEditor(Class<?> declared) throws Exception {
		Class<?> node = INodeBuilder.class.isAssignableFrom(declared)
				? ((INodeBuilder) declared.getDeclaredConstructor().newInstance()).getNodeClass() : declared;
		return EditorContextAware.class.isAssignableFrom(node);
	}
}
