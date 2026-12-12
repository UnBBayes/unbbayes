/**
 * The undo backend: undoable edits that change only the network model (issue #528).
 * <p>
 * {@link unbbayes.prs.undo.NodeEdit} undoes edits to one node (name, description, states,
 * table); {@link unbbayes.prs.undo.NodeGroupEdit} undoes adding or removing a group of nodes
 * and arcs. Neither holds a widget: each runs an optional {@code Runnable} after undo and
 * redo, which a frontend uses to redraw. They are {@code javax.swing.undo} edits only for the
 * standard {@code UndoManager} and {@code CompoundEdit}, which work headless.
 * <p>
 * Users: the action layer ({@code unbbayes.actions}), and through it the MCP server and the
 * assistant; and the editor canvas ({@code unbbayes.gui.GraphPane}), whose Swing-only edits
 * (moving and resizing shapes) stay in {@code unbbayes.gui.undo}.
 */
package unbbayes.prs.undo;
