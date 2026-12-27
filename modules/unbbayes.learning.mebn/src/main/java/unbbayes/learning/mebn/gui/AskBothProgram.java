package unbbayes.learning.mebn.gui;

/** Asks the original and the learned model of a check the same question (#3024). {@link AskCommand} is the real one. */
interface AskBothProgram {

	/**
	 * Asks with {@code mebn-learning ask-both}, and returns at once.
	 *
	 * @param node an attribute, by its name in the original
	 * @param thing what it belongs to, by its name in the population
	 * @return what cancels the question
	 */
	Runnable askBoth(String node, String thing, AskProgram.Asker asker);
}
