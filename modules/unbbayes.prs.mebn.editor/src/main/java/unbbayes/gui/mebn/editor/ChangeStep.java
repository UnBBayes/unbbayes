package unbbayes.gui.mebn.editor;

import javax.swing.undo.AbstractUndoableEdit;

/**
 * A step of <i>Undo</i> for a change of a name, a description or a colour: one way takes it back, the other makes it again. Both
 * change the same objects that the change did, so that the steps before this one still hold for them.
 */
class ChangeStep extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** Shows what a step changed, and says so. */
	interface Host {
		void restored(ChangeStep step, boolean undone);
	}

	/** The most letters of a step's name that the menu has after <i>Undo</i>. */
	private static final int MENU_LETTERS = 40;

	private final String name;
	private String said;
	private final transient Runnable back, forth;
	private final transient Object shown;
	private final transient Host host;

	/**
	 * @param name  what the change is called
	 * @param said  what the status line says when it was done; null for nothing
	 * @param shown the element that changed, or the list of nodes
	 */
	ChangeStep(String name, String said, Object shown, Runnable back, Runnable forth, Host host) {
		this.name = name;
		this.said = said;
		this.shown = shown;
		this.back = back;
		this.forth = forth;
		this.host = host;
	}

	/** Whether the change came to nothing, such as a text that was typed and removed again. */
	private boolean dropped;

	/** Leaves the step out of the list: neither <i>Undo</i> nor <i>Redo</i> stops at it. */
	void drop() {
		dropped = true;
	}

	@Override
	public boolean isSignificant() {
		return !dropped;
	}

	/** @return the name as a long one is cut for the menu */
	@Override
	public String getPresentationName() {
		return name.length() <= MENU_LETTERS ? name : name.substring(0, MENU_LETTERS - 1) + "\u2026";
	}

	String getWholeName() {
		return name;
	}

	/** A visit to a field that goes on changes what the status line says after <i>Redo</i>. */
	void setSaid(String said) {
		this.said = said;
	}

	String getSaid() {
		return said;
	}

	Object getShown() {
		return shown;
	}

	@Override
	public void undo() {
		super.undo();
		if (!dropped) {
			back.run();
			host.restored(this, true);
		}
	}

	@Override
	public void redo() {
		super.redo();
		if (!dropped) {
			forth.run();
			host.restored(this, false);
		}
	}
}
