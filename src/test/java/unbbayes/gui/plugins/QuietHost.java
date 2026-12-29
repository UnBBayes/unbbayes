package unbbayes.gui.plugins;

import java.io.File;

import unbbayes.gui.plugins.PluginWords.Question;

/** Stands for the window around the panel, and notes what it was asked to do. */
class QuietHost implements PluginManagerPanel.Host {

	Question asked;
	boolean answer = true;
	boolean canStart = true;
	int closed;
	int restarted;
	File opened;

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
	public void restart() {
		restarted++;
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
