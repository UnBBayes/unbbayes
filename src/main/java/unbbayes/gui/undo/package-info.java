/**
 * The undo frontend: edits and wiring that belong to the Swing editor (issue #528).
 * <p>
 * {@link unbbayes.gui.undo.NodeBoundsEdit} undoes moving and resizing shapes on the canvas.
 * The model edits live in the GUI-free {@link unbbayes.prs.undo} package; the
 * {@code NodeEdit} and {@code NodeGroupEdit} classes here are deprecated subclasses that keep
 * the old names compiling for one release.
 */
package unbbayes.gui.undo;
