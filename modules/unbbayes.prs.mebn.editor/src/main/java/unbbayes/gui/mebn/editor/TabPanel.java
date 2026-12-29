package unbbayes.gui.mebn.editor;

import javax.swing.JPanel;

/** What the inspector shows about the row that is selected in the <i>Entities</i> or <i>Evidence</i> tab, and not about the canvas. */
abstract class TabPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** @return what it is about */
	abstract Object getElement();

	/** Reads the model again, and keeps what is being typed. */
	abstract void refresh();

	/** Told after the panel has filled itself, because it can have new controls then. */
	private transient Runnable refreshed;

	final void setRefreshed(Runnable refreshed) {
		this.refreshed = refreshed;
	}

	/** For the end of {@link #refresh}. */
	final void tellRefreshed() {
		if (refreshed != null) {
			refreshed.run();
		}
	}
}
