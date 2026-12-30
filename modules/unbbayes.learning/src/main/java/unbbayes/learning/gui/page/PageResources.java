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
				{ "backTo", "Back to {0}" },
				{ "back", "Back" },
				{ "continueTo", "Continue to {0}" },
				{ "help", "Help" },
				{ "ready", "Ready." },
				{ "saveOff", "Open the network first, then save it." },
				{ "helpAddress", "https://unbbayes.org/unbbayes/tutorials/learning/" },
				// step 1, Data (#3134)
				{ "dataStep", "Data" },
				{ "howRead", "How it was read" },
				{ "separatorLabel", "Values are separated by" },
				{ "comma", "Comma" },
				{ "semicolon", "Semicolon" },
				{ "tab", "Tab" },
				{ "blanks", "Blanks" },
				{ "firstRowHasNames", "The first row has the names" },
				{ "missingLabel", "Also mean missing (besides ? and empty)" },
				{ "countsRows", "One column counts repeated rows" },
				{ "gaps", "Missing values" },
				{ "gapsColumn", "{0}: {1}" },
				{ "gapsNote", "The recommended method still uses every row. How often each arc comes back can't be checked, because that needs complete rows." },
				{ "missingCell", "missing" },
				{ "dataLine", "{0} {0,choice,1#row|1<rows}, {1} {1,choice,1#column|1<columns}" },
				{ "notRead", "Not read" },
				{ "cannotRead", "{0} can''t be read ({1})." },
				{ "error.EMPTY", "The file has no rows." },
				{ "error.WRONG_NUMBER_OF_VALUES", "Line {0} has {1} {1,choice,1#value|1<values}, but there are {2} {2,choice,1#column|1<columns}." },
				{ "error.QUOTE_NOT_CLOSED", "Line {0} opens a quote that isn''t closed." },
				{ "error.COLUMN_WITHOUT_NAME", "Line {0}: column {1} has no name." },
				{ "error.REPEATED_NAME", "Two columns are named {3}." },
				{ "error.NO_SUCH_COUNT_COLUMN", "There is no column named {3}." },
				{ "error.NOT_A_COUNT", "Line {0}: {3} isn''t a count of rows." },
				{ "chooseFilter", "Data files (txt, csv)" },
				{ "stepFailed", "That didnt work, and no reason was given." },
				{ "leaveTask", "Your choices for {0} are not kept. Continue?" },
				{ "leaveTaskTitle", "Learning" },
		};
	}
}
