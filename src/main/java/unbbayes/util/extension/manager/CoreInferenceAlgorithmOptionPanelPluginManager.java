package unbbayes.util.extension.manager;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.EventObject;
import java.util.HashSet;
import java.util.Iterator;

import org.java.plugin.registry.Extension;
import org.java.plugin.registry.Extension.Parameter;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.PluginDescriptor;

import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.Debug;
import unbbayes.util.extension.PluginCore;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;
import unbbayes.util.extension.dto.IInferenceAlgorithmOptionPanelDataTransferObject;

/**
 * This plugin manager manipulates the panels for Bayes net inference
 * algorithms.
 * 
 * @author cardialfly
 */
public class CoreInferenceAlgorithmOptionPanelPluginManager {

	/**
	 * Default algorithm to be considered as always present, regardless of the content of the plugins folder.
	 * @see #loadDefaultAlgorithms()
	 * @see JunctionTreeOptionPanel
	 */
	public static final IInferenceAlgorithmOptionPanelDataTransferObject DEFAULT_ALGORITHM_DTO = new IInferenceAlgorithmOptionPanelDataTransferObject() {
		public void setObject(String key, Object object) {}
		public Object getObject(String key) { return JunctionTreeOptionPanel.class; }
		public Class<? extends InferenceAlgorithmOptionPanel> getOptionPanelClass() { return JunctionTreeOptionPanel.class; }
		public String toString() { return "Default Junction Tree Algorithm Panel Plug-in:" + super.toString() + "[" + getOptionPanelClass() + "]"; }
	};

	private UnBBayesPluginContextHolder unbbayesPluginContextHolder = UnBBayesPluginContextHolder.newInstance();

	private String mainExtensionPointID = "InferenceAlgorithm";

	private Collection<IInferenceAlgorithmOptionPanelDataTransferObject> pluginOptionPanelClasses = Collections.emptyList();

	/**
	 * SingletonHolder is loaded on the first execution of
	 * Singleton.getInstance() or the first access to SingletonHolder.INSTANCE,
	 * not before. This is used for creating singleton instances of compiler
	 */
	private static class SingletonHolder {
		private static final CoreInferenceAlgorithmOptionPanelPluginManager INSTANCE = new CoreInferenceAlgorithmOptionPanelPluginManager();
	}

	/**
	 * Default constructor is protected, so that it is easier to extend. Use
	 * {@link #newInstance()} in order to create a new instance.
	 */
	protected CoreInferenceAlgorithmOptionPanelPluginManager() {
		super();
		try {
			// sets the ID of this plugin
			this.setMainExtensionPointID(
					ApplicationPropertyHolder.getProperty().getProperty(
							"unbbayes.util.extension.manager.CoreInferenceAlgorithmOptionPanelPluginManager.InferenceAlgorithm"));
			if (this.getMainExtensionPointID() == null) {
				Debug.println(
						"Could not read InferenceAlgorithmOptionPanel extension point from application.properties. Using default.");
				this.setMainExtensionPointID("InferenceAlgorithm");
			}
			// adds a listener to be called when a "reload plugin" event is
			// dispatched
			this.getUnbbayesPluginContextHolder().addListener(
					new UnBBayesPluginContextHolder.OnReloadActionListener() {
						public void onReload(EventObject eventObject) {
							try {
								reloadPlugin();
							} catch (Exception e) {
								Debug.println(getClass(),
										"Exception when reloading plugins", e);
							}
						}
					});
		} catch (Throwable t) {
			Debug.println(getClass(), "General exception in constructor", t);
		}
	}

	/**
	 * Obtains a singleton instance of
	 * {@link CoreInferenceAlgorithmOptionPanelPluginManager}
	 * 
	 * @return
	 */
	public static CoreInferenceAlgorithmOptionPanelPluginManager newInstance() {
		return SingletonHolder.INSTANCE;
	}

	/**
	 * @return the unbbayesPluginContextHolder
	 */
	public UnBBayesPluginContextHolder getUnbbayesPluginContextHolder() {
		return unbbayesPluginContextHolder;
	}

	/**
	 * @param unbbayesPluginContextHolder
	 *            the unbbayesPluginContextHolder to set
	 */
	public void setUnbbayesPluginContextHolder(
			UnBBayesPluginContextHolder unbbayesPluginContextHolder) {
		this.unbbayesPluginContextHolder = unbbayesPluginContextHolder;
	}

	/**
	 * @return a collection of data transfer objects containing the class
	 *         objects of the {@link InferenceAlgorithmOptionPanel} obtained
	 *         from plug-in descriptors
	 */
	public Collection<IInferenceAlgorithmOptionPanelDataTransferObject> getAllLoadedPluginOptionPanelClasses() {
		return pluginOptionPanelClasses;
	}

	/**
	 * @param pluginOptionPanelClasses
	 *            : collection of data transfer objects containing the class
	 *            objects of the {@link InferenceAlgorithmOptionPanel} obtained
	 *            from plug-in descriptors
	 */
	protected void setAllLoadedPluginOptionPanelClasses(
			Collection<IInferenceAlgorithmOptionPanelDataTransferObject> pluginOptionPanelClasses) {
		this.pluginOptionPanelClasses = pluginOptionPanelClasses;
	}

	/**
	 * {@link UnBBayesPluginContextHolder} will be used to load the plugins and
	 * fill the plugin informations in
	 * {@link #getAllLoadedPluginOptionPanelClasses()}
	 * 
	 * @throws IOException
	 */
	public void reloadPlugin() throws IOException {
		try {
			// reset the registered DTOs and load default ones
			this.pluginOptionPanelClasses = new HashSet<IInferenceAlgorithmOptionPanelDataTransferObject>(
					this.loadDefaultAlgorithms());
			
			// we assume the plugins are already published at
			// UnBBayesFrame#loadPlugins(), but let's just make sure...
			if (!this.getUnbbayesPluginContextHolder().isInitialized()) {
				// this method may throw IOException
				this.getUnbbayesPluginContextHolder().publishPlugins();
			}
			
			// loads the "core" plugin, which declares general extension points for core
			PluginDescriptor core = this.getUnbbayesPluginContextHolder()
					.getPluginManager().getRegistry().getPluginDescriptor(this
							.getUnbbayesPluginContextHolder().getPluginCoreID());
			
			// load the extension point for nodes' panel builders.
			ExtensionPoint point = this.getUnbbayesPluginContextHolder()
					.getPluginManager().getRegistry().getExtensionPoint(
							core.getId(), this.getMainExtensionPointID());
			
			// iterate over the connected extension points
			for (Iterator<Extension> it = point.getConnectedExtensions().iterator(); it.hasNext();) {
				try {
					Extension ext = it.next();
					PluginDescriptor descr = ext.getDeclaringPluginDescriptor();
					
					this.getUnbbayesPluginContextHolder().getPluginManager()
					.activatePlugin(descr.getId());
					
					// extracting parameters
					Parameter classParam = ext
							.getParameter(PluginCore.PARAMETER_CLASS);
					
					// extracting plugin class or builder clas
					ClassLoader classLoader = this.getUnbbayesPluginContextHolder()
							.getPluginManager().getPluginClassLoader(descr);
					
					// class for the plugin (InferenceAlgorithmOptionPanel)
					@SuppressWarnings("unchecked")
					final Class<InferenceAlgorithmOptionPanel> pluginClass = (Class<InferenceAlgorithmOptionPanel>) classLoader
					.loadClass(classParam.valueAsString());
					
					// add pluginClass to set, as a data transfer object
					this.pluginOptionPanelClasses.add(
							new IInferenceAlgorithmOptionPanelDataTransferObject() {
								public void setObject(String key, Object object) {}
								public Object getObject(String key) { return pluginClass; }
								public Class<? extends InferenceAlgorithmOptionPanel> getOptionPanelClass() { return pluginClass; }
								public String toString() { return super.toString() + "[" + getOptionPanelClass() + "]"; }
							});
				} catch (Throwable e) {
					Debug.println(getClass(), "Error processing extension", e);
					continue;
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Halting algorithm plug-in loader", e);
		}

	}

	/**
	 * @return collection of default plugins (usually, the default plugins are
	 *         core classes). These are instances of
	 *         InferenceAlgorithmOptionPanel.class for those "default" BN
	 *         inference algorithms, such as the
	 *         {@link unbbayes.prs.bn.JunctionTreeAlgorithm}. These algorithms
	 *         are treated like plugins, but they are not actually inside
	 *         plugins directory.
	 */
	public Collection<? extends IInferenceAlgorithmOptionPanelDataTransferObject> loadDefaultAlgorithms() {

		Collection<IInferenceAlgorithmOptionPanelDataTransferObject> ret = new HashSet<IInferenceAlgorithmOptionPanelDataTransferObject>();

		// we assume algorithm equality as class equality (if 2 algorithms uses
		// the same class, we assume they are the same algorithm)

		// create a new DTO which simply returns default object
		ret.add(DEFAULT_ALGORITHM_DTO);

		return ret;

	}

	/**
	 * ID of the plugin where we can find panel declarations
	 * 
	 * @param mainExtensionPointID
	 */
	public void setMainExtensionPointID(String mainExtensionPointID) {
		this.mainExtensionPointID = mainExtensionPointID;
	}

	/**
	 * ID of the plugin where we can find panel declarations
	 * 
	 * @return the mainExtensionPointID
	 */
	public String getMainExtensionPointID() {
		return mainExtensionPointID;
	}

}
