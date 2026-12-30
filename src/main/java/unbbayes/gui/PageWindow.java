package unbbayes.gui;

/**
 * A window that is a page, not a model, such as a plug-in's page for starting a new one (#4747). Mark a
 * {@link unbbayes.util.extension.UnBBayesModule} with it and:
 * <ul>
 * <li><i>Save</i> and <i>Save as</i> are off while it is in front, with {@link #getSaveOffReason()} as <i>Save</i>'s
 * tooltip;</li>
 * <li>only one window of its class is open: adding another goes to the one that is there.</li>
 * </ul>
 * The module keeps the default {@link unbbayes.util.extension.UnBBayesModule#hasUnsavedChanges()}, so closing it asks
 * nothing.
 */
public interface PageWindow {

	/** @return what <i>Save</i>'s tooltip says about why this page isn't saved, or null for no tooltip */
	default String getSaveOffReason() {
		return null;
	}
}
