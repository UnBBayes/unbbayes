package unbbayes.gui.mebn.editor;

/** A question before something is lost that <i>Undo</i> can bring back (#4151). The button that keeps things is the main one. */
final class Ask {

	/** A line for each paragraph; the first one is the title. */
	final String text;
	/** The word on the button that goes on, and on the one that keeps everything. */
	final String goOn, keep;

	Ask(String text, String goOn, String keep) {
		this.text = text;
		this.goOn = goOn;
		this.keep = keep;
	}
}
