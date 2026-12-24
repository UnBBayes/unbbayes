package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;

import javax.swing.JPanel;

import unbbayes.gui.mebn.editor.extension.EditorContext;
import unbbayes.gui.mebn.editor.extension.EditorPanel;

/**
 * The place of a plug-in's tab. The plug-in makes its content the first time the user opens the tab, because reading an
 * ontology can take long. If it fails, the tab says so and the rest of the editor works.
 */
class PluginPage extends JPanel {

	private static final long serialVersionUID = 1L;

	private final transient EditorPlugins.Added<EditorPanel> plugin;
	private final transient EditorContext context;
	private final transient Words words;
	private boolean made;

	PluginPage(EditorPlugins.Added<EditorPanel> plugin, EditorContext context, Words words) {
		super(new BorderLayout());
		this.plugin = plugin;
		this.context = context;
		this.words = words;
		setVisible(false); // the tabs show it when it is chosen
	}

	/** The tab goes away. Its content isn't made any more, also when what held it shows it a last time. */
	void discard() {
		made = true;
	}

	@Override
	public void setVisible(boolean visible) {
		super.setVisible(visible);
		if (visible && !made && plugin != null) { // null while JPanel's constructor runs
			made = true;
			try {
				add(plugin.code.create(context), BorderLayout.CENTER);
			} catch (Exception | LinkageError e) {
				e.printStackTrace();
				add(new Later(words.get("pluginFailed", plugin.name)), BorderLayout.CENTER);
			}
			revalidate();
		}
	}
}
