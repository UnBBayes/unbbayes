/**
 * UnBBayes' own plug-in loader, which replaces JPF's implementation in Core 5.0 (issue #2395).
 * <p>
 * The classes implement JPF's own interfaces, so no caller changes. {@link unbbayes.util.extension.loader.PluginXmlReader}
 * reads a {@code plugin.xml} without ever going to the network, and {@link unbbayes.util.extension.loader.OwnPluginRegistry}
 * holds what was read. The application doesn't use them yet. This isn't plug-in API.
 * <p>
 * A method of a JPF interface that nothing in UnBBayes calls throws {@link java.lang.UnsupportedOperationException}
 * with its name.
 */
package unbbayes.util.extension.loader;
