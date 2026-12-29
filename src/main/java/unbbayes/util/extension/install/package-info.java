/**
 * Gets a published plug-in: reads the list of plug-ins, says what else an update would change, downloads the file, checks it and
 * unpacks it (#4066), exchanges the files at the next start (#4067), and keeps what the user saved in a plug-in's folder (#4068).
 * {@link unbbayes.util.extension.install.PluginShelf} puts all of it together for the window of the plug-in manager of UnBBayes 5 (#1788,
 * #4069), which is in <code>unbbayes.gui.plugins</code>. Nothing here needs a window.
 * <p>
 * <b>Not yet public API:</b> only the plug-in manager uses this package, and it changes with the next parts.
 * <p>
 * The way of a file:
 * <ol>
 * <li>{@link unbbayes.util.extension.install.PluginDownload#readList} reads the {@link unbbayes.util.extension.install.PluginList}
 * at its fixed address.</li>
 * <li>{@link unbbayes.util.extension.install.UpdatePlan#of} says which other plug-ins change with it, and which would stop.</li>
 * <li>{@link unbbayes.util.extension.install.PluginInstaller#prepare} downloads the ZIP, compares its SHA-256 with the list, and only
 * then unpacks it. What is ready is complete, and isn't taken for a plug-in until it is moved to its place.</li>
 * <li>{@link unbbayes.util.extension.install.WaitingChanges} holds what is installed, updated and removed at the restart. It is always
 * a set that works together, and each change can be taken back.</li>
 * <li>At the next start, before any plug-in is loaded, {@link unbbayes.util.extension.install.PluginFolderLock} says whether another
 * UnBBayes is open. If not, {@link unbbayes.util.extension.install.PluginExchange#run} moves the folders. When it is stopped in the
 * middle, the start after that puts everything in order.</li>
 * <li>Right after that, {@link unbbayes.util.extension.install.KeptFiles#keep} moves the user's own files out of the old folders, to
 * <code>~/.unbbayes/kept</code>, and deletes the rest.</li>
 * </ol>
 * {@link unbbayes.util.extension.install.PluginStart} does the last two at the start of UnBBayes (#4072), and
 * {@link unbbayes.util.extension.install.StartMemory} remembers what the message at the start has said.
 * In the folder for plug-ins, everything of this package has a name that starts with a dot, and none is taken for a plug-in:
 *
 * <pre>
 * ~/.unbbayes/5/plugins/
 *     unbbayes.learning-2.0.0/          a plug-in in its place
 *     .installed/unbbayes.learning.json its version, its folders and the SHA-256 of each file
 *     .arriving/lock                    see PluginFolderLock
 *     .arriving/changes.json            what waits for the restart
 *     .arriving/ready/                  the downloads for it
 *     .arriving/exchange.json           only while folders are moved
 *     .replaced/                        the folders that were taken out, until the user's files in them are kept
 * </pre>
 */
package unbbayes.util.extension.install;
