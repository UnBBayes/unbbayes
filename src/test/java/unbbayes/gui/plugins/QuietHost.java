package unbbayes.gui.plugins;

import java.io.File;
import java.net.URI;

import unbbayes.gui.plugins.PluginWords.Question;

/** Stands for the window around the panel, and notes what it was asked to do. */
class QuietHost implements PluginManagerPanel.Host {

	Question asked;
	boolean answer = true;
	boolean canStart = true;
	int closed;
	int restarted;
	/** what has to be done before the restart; null if nothing has */
	PluginManagerPanel.Step before;
	File opened;
	URI browsed;

	@Override
	public boolean ask(Question question) {
		asked = question;
		return answer;
	}

	@Override
	public void close() {
		closed++;
	}

	@Override
	public void restart(PluginManagerPanel.Step step) {
		restarted++;
		before = step;
	}

	@Override
	public void browse(URI page) {
		browsed = page;
	}

	@Override
	public boolean canStartAgain() {
		return canStart;
	}

	@Override
	public void openFolder(File folder) {
		opened = folder;
	}
}
