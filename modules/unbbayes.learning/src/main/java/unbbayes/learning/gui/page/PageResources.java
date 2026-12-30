package unbbayes.learning.gui.page;

import java.util.ListResourceBundle;

/** The words of the Learning page. */
public class PageResources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
				{ "title", "Learning" },
				{ "titleFile", "Learning: {0}" },
				{ "startQuestion", "What do you want to learn?" },
				{ "learnNetworkTitle", "Learn a network" },
				{ "learnNetworkText", "From a table with one case per row. UnBBayes finds which columns depend on which, and their probabilities." },
				{ "chooseData", "Choose a data file\u2026" },
				{ "startPage", "Start page" },
				{ "resume", "Back to the task" },
				{ "back", "Back" },
				{ "continueTo", "Continue to {0}" },
				{ "help", "Help" },
				{ "ready", "Ready." },
				{ "saveOff", "Open the network first, then save it." },
				{ "helpAddress", "https://unbbayes.org/unbbayes/tutorials/learning/" },
		};
	}
}
