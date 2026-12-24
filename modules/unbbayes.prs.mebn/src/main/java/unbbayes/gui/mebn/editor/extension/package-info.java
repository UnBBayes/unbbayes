/**
 * What a plug-in uses to add to the MEBN 2.0 editor (#2206, #2877). Every part gets an
 * {@link unbbayes.gui.mebn.editor.extension.EditorContext} and never the editor's window. The extension points are in the
 * MEBN plug-in's <code>plugin.xml</code>, next to the classic editor's, which stay as they are.
 * <p>
 * These types are in the MEBN module, and not in the editor's, so that one plug-in can serve both editors, and so that
 * MEBN's own <i>Identity</i> node can be used in the new one. <b>Not yet public API:</b> they may change until MEBN 2.0 ships.
 */
package unbbayes.gui.mebn.editor.extension;
