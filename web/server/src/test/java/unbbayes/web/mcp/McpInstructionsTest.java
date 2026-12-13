package unbbayes.web.mcp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The web server's MCP instructions (#1254, #1495): the same rule as the desktop server (use UnBBayes for
 * probability, never invent numbers) but without files, which the web server does not have.
 */
class McpInstructionsTest {

	@Test
	void sayToUseUnBBayesAndMentionNoFiles() {
		String text = McpBackend.INSTRUCTIONS;
		assertTrue(text.startsWith("Use UnBBayes whenever a question needs a probability"));
		assertTrue(text.contains("create_network"));
		assertTrue(text.contains("never invent them"));
		assertFalse(text.contains("open_network"), "the web server has no open_network");
		assertFalse(text.contains("save_network"), "the web server has no save_network");
		assertFalse(text.contains(".net"), "no files here");
	}
}
