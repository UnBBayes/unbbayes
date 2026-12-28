package unbbayes.gui.mebn.plugin.ontology;

/**
 * An ontology that was read, but can't be an import of the model.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public class ImportRefusedException extends Exception {

	private static final long serialVersionUID = 1L;

	/** Why it is refused. */
	public enum Reason {
		/** A model names its imports by their address, and this ontology has none. */
		NO_ADDRESS,
		/** Its file isn't where the model's imports are looked for, so that the saved model couldn't be opened again. */
		OTHER_FOLDER
	}

	private final Reason reason;
	private final String folder;

	/** @param folder the model's, for {@link Reason#OTHER_FOLDER}; null if the model isn't in a file yet */
	public ImportRefusedException(Reason reason, String folder) {
		super(reason + (folder == null ? "" : ": " + folder));
		this.reason = reason;
		this.folder = folder;
	}

	/** @return why, in the user's language, with what was to be imported */
	String getWords(Object imported) {
		if (reason == Reason.NO_ADDRESS) {
			return Texts.get("importWithoutAddress", imported);
		}
		return folder == null ? Texts.get("importNotSavedYet", imported) : Texts.get("importElsewhere", imported, folder);
	}
}
