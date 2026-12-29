package unbbayes.learning.mebn.gui;

/** Writes the rows of a run as a knowledge base for the MEBN editor (#4121). {@link AskCommand} is the real one. */
interface DataProgram {

	/** Asks how many rows the file would have, and what there is to know about their names: {@code save-data --facts}. @return what cancels it */
	Runnable facts(AskProgram.Asker asker);

	/**
	 * Makes the file, which the reply has.
	 *
	 * @param name what the file will be called
	 * @param model what the model's file will be called: the first lines of the file name it
	 * @return what cancels it
	 */
	Runnable write(String name, String model, AskProgram.Asker asker);
}
