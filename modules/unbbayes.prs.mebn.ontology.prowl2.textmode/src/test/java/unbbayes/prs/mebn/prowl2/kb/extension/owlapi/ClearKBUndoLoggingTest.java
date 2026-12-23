package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.apache.log4j.Logger;
import org.junit.Test;

/**
 * Undoing the knowledge base's clear commands, which the option panel does, is not an error (#2179): both
 * commands reset caches that refill on demand, so "There is no undo for ..." is logged at DEBUG, not ERROR.
 */
public class ClearKBUndoLoggingTest {

	/** Records the messages logged at ERROR and at DEBUG. */
	private static final class RecordingLogger extends Logger {
		final List<Object> errors = new ArrayList<Object>();
		final List<Object> debugs = new ArrayList<Object>();

		RecordingLogger() {
			super("ClearKBUndoLoggingTest");
		}

		@Override
		public void error(Object message) {
			errors.add(message);
		}

		@Override
		public void error(Object message, Throwable t) {
			errors.add(message);
		}

		@Override
		public void debug(Object message) {
			debugs.add(message);
		}
	}

	/** undoClearKnowledgeBase() logs nothing at ERROR, and says at DEBUG that there is nothing to undo. */
	@SuppressWarnings("deprecation")
	@Test
	public void undoOfTheClearCommandsIsNotAnError() {
		OWL2KnowledgeBase kb = new OWL2KnowledgeBase() {
		};
		RecordingLogger logger = new RecordingLogger();
		kb.setLogger(logger);
		kb.undoClearKnowledgeBase();
		assertEquals(String.valueOf(logger.errors), 0, logger.errors.size());
		assertTrue(String.valueOf(logger.debugs), logger.debugs.contains("There is no undo for resetCache();"));
	}
}
