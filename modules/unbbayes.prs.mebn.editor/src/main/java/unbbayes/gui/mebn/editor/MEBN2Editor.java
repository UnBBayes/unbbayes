package unbbayes.gui.mebn.editor;

import unbbayes.gui.mebn.plugin.NewEditor;
import unbbayes.util.extension.UnBBayesModule;

/** How MEBN opens models in this editor when the user chooses it (#2967). */
public class MEBN2Editor implements NewEditor {

	@Override
	public UnBBayesModule newWindow() {
		return new MEBNEditorWindow();
	}

	/** The page <i>New MTheory</i> (#4747), or an empty model in a Core that doesn't have the parts of the page. */
	@Override
	public UnBBayesModule newModel() {
		try {
			return new NewModelPage();
		} catch (LinkageError olderCore) {
			return newWindow();
		}
	}
}
