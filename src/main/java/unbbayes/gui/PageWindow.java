package unbbayes.gui;

/**
 * A window that is a page, not a model, such as a plug-in's page for starting a new one (#4747). Mark a
 * {@link unbbayes.util.extension.UnBBayesModule} with it and:
 * <ul>
 * <li><i>Save</i> and <i>Save as</i> are off while it is in front;</li>
 * <li>only one window of its class is open: adding another goes to the one that is there.</li>
 * </ul>
 * The module keeps the default {@link unbbayes.util.extension.UnBBayesModule#hasUnsavedChanges()}, so closing it asks
 * nothing.
 */
public interface PageWindow {
}
