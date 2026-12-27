/**
 * Gets a published plug-in: reads the list of plug-ins, says what else an update would change, downloads the file, checks it and
 * unpacks it (#4066, part 2 of the plug-in manager of UnBBayes 5, #1788). There is no window here, and nothing is exchanged: that
 * comes with the next parts.
 * <p>
 * <b>Not yet public API:</b> nothing in UnBBayes uses this package yet, and it changes with the next parts.
 * <p>
 * The way of a file:
 * <ol>
 * <li>{@link unbbayes.util.extension.install.PluginDownload#readList} reads the {@link unbbayes.util.extension.install.PluginList}
 * at its fixed address.</li>
 * <li>{@link unbbayes.util.extension.install.UpdatePlan#of} says which other plug-ins change with it, and which would stop.</li>
 * <li>{@link unbbayes.util.extension.install.PluginInstaller#prepare} downloads the ZIP, compares its SHA-256 with the list, and only
 * then unpacks it. What is ready is complete, and isn't taken for a plug-in until it is moved to its place.</li>
 * </ol>
 */
package unbbayes.util.extension.install;
