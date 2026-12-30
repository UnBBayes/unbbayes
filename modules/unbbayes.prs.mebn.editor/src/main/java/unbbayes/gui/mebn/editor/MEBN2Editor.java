package unbbayes.gui.mebn.editor;

import unbbayes.gui.mebn.plugin.NewEditor;
import unbbayes.util.extension.UnBBayesModule;

/** How MEBN opens models in this editor when the user chooses it (#2967). */
public class MEBN2Editor implements NewEditor {

	@Override
	public UnBBayesModule newWindow() {
		return new MEBNEditorWindow();
	}
}
