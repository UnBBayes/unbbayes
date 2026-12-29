package unbbayes.util.extension.install;

import java.io.IOException;

/**
 * Why a plug-in, or the list of plug-ins, couldn't be had. The message is for the log, in English. Whoever shows it to the user chooses
 * the words by {@link #getKind()}.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginInstallException extends IOException {

	private static final long serialVersionUID = 1L;

	/** What went wrong, as far as it makes a difference for the user. */
	public enum Kind {
		/** There is no way to the internet. */
		OFFLINE,
		/** The list isn't there, or it isn't a list. <b>That says nothing about any plug-in:</b> it isn't an empty list. */
		LIST_UNREADABLE,
		/** The list has a format that came after this UnBBayes. */
		LIST_TOO_NEW,
		/** The list names a file that isn't in UnBBayes's own releases on GitHub. Nothing was asked for there. */
		ADDRESS_REFUSED,
		/** The download didn't start, or stopped before the end. */
		DOWNLOAD_STOPPED,
		/** The user canceled. */
		CANCELED,
		/** The file isn't the published one. It is deleted, and was never unpacked. */
		WRONG_FILE,
		/** The file is the published one, but it holds something that is never unpacked, such as a name that points outside. */
		UNSAFE_FILE,
		/**
		 * The last start couldn't finish its changes, because a file was in use. Restart UnBBayes first: the next start puts everything in
		 * order, and a new download would get in its way. Nothing was asked for.
		 */
		RESTART_FIRST,
		/** The disk is full, or the folder can't be written. */
		NOT_SAVED,
		/** What was downloaded isn't there any more, or was changed. */
		NOT_READY
	}

	private final Kind kind;

	PluginInstallException(Kind kind, String message) {
		super(message);
		this.kind = kind;
	}

	PluginInstallException(Kind kind, String message, Throwable cause) {
		super(message, cause);
		this.kind = kind;
	}

	public Kind getKind() {
		return kind;
	}
}
