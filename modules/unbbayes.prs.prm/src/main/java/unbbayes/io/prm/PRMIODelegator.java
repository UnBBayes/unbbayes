package unbbayes.io.prm;

import java.util.ArrayList;
import java.util.Collection;

import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.PluginRegistry;

import unbbayes.io.BaseIO;
import unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator;
import unbbayes.util.Debug;

/**
 * PRM's file IO: the PRMIO plug-ins installed, or {@link DefaultSQLPRMIO}, which reads and writes PRM's
 * .sql files, when there are none (#2178).
 * <p>
 * The core's {@link PluginAwareFileExtensionIODelegator} warns on the console, at every load, that "no
 * PRMIO (network file format) plug-in was loaded" and that UnBBayes "will not be able to open or save
 * networks". That warning is right for the core's network formats (#34), but wrong for PRM: no PRMIO
 * plug-in exists, and PRM opens and saves through its own {@link DefaultSQLPRMIO}. This class asks the
 * plug-in registry first and, when no plug-in extends the extension point, returns the default IO
 * without calling the core's loader, so nothing is logged.
 * <p>
 * It also keeps the default IO after the core reloads the plug-ins (Plugins > Reload Plugins): the
 * core's {@link #reloadPlugins()} replaces the delegators with what {@link #loadIOAsPlugins()} returns,
 * which used to drop the default IO that {@code PRMController} had added once.
 */
public class PRMIODelegator extends PluginAwareFileExtensionIODelegator {

	/**
	 * Use {@link #newInstance(String, String)}. The constructor is public for the plug-in framework,
	 * as the superclass's is.
	 *
	 * @deprecated use {@link #newInstance(String, String)}
	 */
	@Deprecated
	public PRMIODelegator() {
		super();
	}

	/**
	 * A delegator for an extension point declared by a plug-in, loaded at once.
	 *
	 * @param pluginID the plug-in that declares the extension point, e.g. {@code unbbayes.prs.prm}
	 * @param extensionPointID the extension point, e.g. {@code PRMIO}
	 * @return the delegator, with the installed plug-ins' IO, or {@link DefaultSQLPRMIO} alone if none
	 */
	@SuppressWarnings("deprecation")
	public static PRMIODelegator newInstance(String pluginID, String extensionPointID) {
		PRMIODelegator ret = new PRMIODelegator();
		ret.setCorePluginID(pluginID);
		ret.setExtensionPointID(extensionPointID);
		ret.reloadPlugins();
		return ret;
	}

	/**
	 * The installed plug-ins' IO, or {@link DefaultSQLPRMIO} alone when no plug-in extends the extension
	 * point (or the registry cannot say). Only when some plug-in does is the core's loader called, which
	 * still logs a plug-in that fails to load.
	 *
	 * @return the IO classes; never empty
	 */
	@Override
	protected Collection<BaseIO> loadIOAsPlugins() {
		Collection<BaseIO> ret = new ArrayList<BaseIO>();
		if (this.countConnectedExtensions() > 0) {
			ret.addAll(super.loadIOAsPlugins());
		}
		if (ret.isEmpty()) {
			ret.add(DefaultSQLPRMIO.getInstance());
		}
		return ret;
	}

	/**
	 * How many plug-ins extend {@link #getExtensionPointID()} of {@link #getCorePluginID()}.
	 *
	 * @return the number of connected extensions; 0 if the plug-in, the extension point or the registry
	 *         is not available
	 */
	protected int countConnectedExtensions() {
		try {
			PluginRegistry registry = this.getUnbbayesPluginContextHolder().getPluginManager().getRegistry();
			if (!registry.isPluginDescriptorAvailable(this.getCorePluginID())) {
				return 0;
			}
			ExtensionPoint point = registry.getExtensionPoint(this.getCorePluginID(), this.getExtensionPointID());
			return point == null ? 0 : point.getConnectedExtensions().size();
		} catch (Throwable t) {
			Debug.println(getClass(), "Could not read the " + this.getExtensionPointID() + " extension point: " + t.getMessage());
			return 0;
		}
	}
}
