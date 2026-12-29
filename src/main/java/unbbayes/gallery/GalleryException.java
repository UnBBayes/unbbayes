package unbbayes.gallery;

import java.io.IOException;

/** Why a gallery model could not be opened (issue #1801); {@link #getKind()} says which message to show. */
public class GalleryException extends IOException {

	private static final long serialVersionUID = 1L;

	/** The reasons, one message each in the dialog. */
	public enum Kind {
		/** There is no network connection. */
		OFFLINE,
		/** The source answered with an error, or did not answer. */
		SOURCE_DOWN,
		/** Our own copy of a model is no longer there: we took the model out (#4141). */
		GONE,
		/** The bytes are not the ones the catalogue pins: nothing was opened. */
		CHECKSUM_MISMATCH,
		/** The file is larger than the limit, or unpacks to more than the limit. */
		TOO_LARGE,
		/** The address is not allowed (not https). */
		BAD_ADDRESS,
		/** The download was cancelled. */
		CANCELLED,
		/** The bytes could not be read as a network. */
		UNREADABLE
	}

	private final Kind kind;

	public GalleryException(Kind kind, String message) {
		super(message);
		this.kind = kind;
	}

	public GalleryException(Kind kind, String message, Throwable cause) {
		super(message, cause);
		this.kind = kind;
	}

	/** @return the reason. */
	public Kind getKind() {
		return kind;
	}
}
