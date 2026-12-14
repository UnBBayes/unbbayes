package unbbayes.spike;

import java.io.File;
import java.util.Collection;

import org.java.plugin.PluginManager;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.PluginDescriptor;

import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Spike #1734, baseline: how long JPF takes to publish a plug-ins folder and to resolve and load every extension's
 * class, as UnBBayes does. Not production code; lives on the spike branch only.
 * Usage: JpfBaseline &lt;plugins folder&gt;
 */
public final class JpfBaseline {
	public static void main(String[] args) throws Exception {
		long t0 = System.nanoTime();
		UnBBayesPluginContextHolder holder = UnBBayesPluginContextHolder.newInstance();
		holder.setPluginsDirectoryName(new File(args[0]).getAbsolutePath());
		holder.publishPlugins();
		long t1 = System.nanoTime();
		PluginManager manager = holder.getPluginManager();
		int plugins = 0, extensions = 0, loaded = 0, failed = 0;
		for (PluginDescriptor d : manager.getRegistry().getPluginDescriptors()) {
			plugins++;
			for (ExtensionPoint point : d.getExtensionPoints()) {
				for (Extension e : point.getConnectedExtensions()) {
					extensions++;
					if (e.getParameter("class") == null) continue;
					try {
						manager.activatePlugin(e.getDeclaringPluginDescriptor().getId());
						manager.getPluginClassLoader(e.getDeclaringPluginDescriptor())
								.loadClass(e.getParameter("class").valueAsString());
						loaded++;
					} catch (Throwable t) {
						failed++;
						System.out.println("  fail " + e.getId() + ": " + t);
					}
				}
			}
		}
		long t2 = System.nanoTime();
		System.out.printf("plugins=%d extensions=%d classes loaded=%d failed=%d publish=%d ms, resolve+load=%d ms%n",
				plugins, extensions, loaded, failed, (t1 - t0) / 1000000, (t2 - t1) / 1000000);
	}
}
