package unbbayes.io;

import java.io.IOException;

/**
 * A writer refused to save, because the format would lose something of the model. Nothing was written. The message says
 * what would be lost. UnBBayes then offers <i>Save as…</i>, with the format of {@link #getFormatThatKeeps()} chosen
 * (#2223).
 */
public class SaveRefusedException extends IOException {

	private static final long serialVersionUID = 1L;

	private final Class<? extends BaseIO> formatThatKeeps;

	/**
	 * @param message what the format can't keep, for the user
	 * @param formatThatKeeps the format that keeps it, or null if none is known
	 */
	public SaveRefusedException(String message, Class<? extends BaseIO> formatThatKeeps) {
		super(message);
		this.formatThatKeeps = formatThatKeeps;
	}

	/** @return the class of the format that would keep what was refused, or null */
	public Class<? extends BaseIO> getFormatThatKeeps() {
		return formatThatKeeps;
	}
}
