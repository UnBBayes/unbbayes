package unbbayes.gui.mebn.editor.extension;

/**
 * A plug-in's node ({@link unbbayes.prs.mebn.extension.IMEBNPluginNode}) that also works in the MEBN 2.0 editor. That
 * editor calls {@link #setEditorContext} and never
 * {@link unbbayes.prs.mebn.extension.IMEBNPluginNode#setMediator setMediator}, because it has no mediator to give. A node type without
 * this interface is offered only in the classic editor.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface EditorContextAware {

	/**
	 * Called when the node is opened in the editor, or before it is put in an MFrag.
	 *
	 * @param context the editor the node is in; null when the model leaves that editor
	 */
	void setEditorContext(EditorContext context);
}
