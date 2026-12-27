package unbbayes.io.mebn.protege;

import org.protege.editor.owl.OWLEditorKit;
import org.protege.editor.owl.model.UIReasonerExceptionHandler;
import org.protege.editor.owl.model.inference.OWLReasonerExceptionHandler;

/**
 * Notices when Prot&eacute;g&eacute;'s reasoner fails while a file is opened (#4220).
 * <p>
 * The reasoner runs on a thread of its own. When it stops with an error, Prot&eacute;g&eacute; only calls this handler: the reasoner's status
 * stays as it was, so a reader that waited for {@code INITIALIZED} waited up to 40 minutes. HermiT stops, for example, at a
 * number or an address that isn't written as one.
 */
public final class ReasonerFailure implements OWLReasonerExceptionHandler {

	private final OWLEditorKit kit;
	private volatile Throwable error;

	private ReasonerFailure(OWLEditorKit kit) {
		this.kit = kit;
	}

	/**
	 * Takes the place of Prot&eacute;g&eacute;'s own handler, which shows the error in a window in English. Call it before the reasoner
	 * starts, and {@link #stopWatching()} afterwards.
	 */
	public static ReasonerFailure watch(OWLEditorKit kit) {
		ReasonerFailure failure = new ReasonerFailure(kit);
		kit.getOWLModelManager().getOWLReasonerManager().setReasonerExceptionHandler(failure);
		return failure;
	}

	/** Called by Prot&eacute;g&eacute; on the reasoner's thread. */
	@Override
	public void handle(Throwable e) {
		e.printStackTrace();
		this.error = e;
	}

	/** @return whether the reasoner has stopped with an error, so that nobody has to wait for it */
	public boolean hasHappened() {
		return error != null;
	}

	/** @return the error in one line, for the user to report; null if there was none */
	public String getMessage() {
		return error == null ? null : error.getClass().getSimpleName() + ": " + error.getMessage();
	}

	/** Gives Prot&eacute;g&eacute; its own handler back: when the user starts a reasoner later, an error of it is shown as before. */
	public void stopWatching() {
		kit.getOWLModelManager().getOWLReasonerManager().setReasonerExceptionHandler(
				new UIReasonerExceptionHandler(kit.getOWLWorkspace()));
	}
}
