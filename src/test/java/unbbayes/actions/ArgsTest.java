package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;

import org.json.JSONObject;
import org.junit.Test;

/**
 * Tests of {@link Args}: lists and objects that a language model sends as JSON text are
 * parsed (issue #651), and everything else is read as before.
 */
public class ArgsTest {

	private static Args args(String json) {
		return new Args("test", new JSONObject(json));
	}

	/** The live run's case: llama3.2 sent {@code "x": "['A', 'S']"}. */
	@Test
	public void listSentAsTextWithSingleQuotes() throws ActionException {
		assertEquals(Arrays.asList("A", "S"), args("{\"x\": \"['A', 'S']\"}").strings("x"));
	}

	@Test
	public void listSentAsJsonText() throws ActionException {
		assertEquals(Arrays.asList("A", "S"), args("{\"x\": \"[\\\"A\\\", \\\"S\\\"]\"}").strings("x"));
		assertEquals(Arrays.asList("A"), args("{\"x\": \" ['A'] \"}").strings("x"));
	}

	/** {@code "z": "[]"} means an empty list, not a node named "[]". */
	@Test
	public void emptyListSentAsText() throws ActionException {
		assertEquals(Collections.emptyList(), args("{\"z\": \"[]\"}").optStrings("z"));
		assertEquals(0, args("{\"z\": \"[]\"}").optArray("z").length());
	}

	/** A plain string is still a list of one; a real array still works. */
	@Test
	public void plainStringsAndArraysUnchanged() throws ActionException {
		assertEquals(Arrays.asList("A"), args("{\"x\": \"A\"}").strings("x"));
		assertEquals(Arrays.asList("A", "S"), args("{\"x\": [\"A\", \"S\"]}").strings("x"));
		assertNull(args("{}").optStrings("x"));
	}

	@Test
	public void objectSentAsText() throws ActionException {
		JSONObject evidence = args("{\"evidence\": \"{'X': 'yes'}\"}").optObject("evidence");
		assertEquals("yes", evidence.getString("X"));
	}

	@Test
	public void arraySentAsText() throws ActionException {
		assertEquals(2, args("{\"rows\": \"[[0.1, 0.9], [0.5, 0.5]]\"}").optArray("rows").length());
	}

	/** Text that starts like a list but does not parse is an invalid-arguments error. */
	@Test
	public void malformedTextIsAClearError() {
		try {
			args("{\"x\": \"['A', \"}").strings("x");
			fail("malformed list accepted");
		} catch (ActionException e) {
			assertEquals(ActionException.INVALID_ARGUMENTS, e.getCode());
			assertTrue(e.getMessage(), e.getMessage().contains("x"));
		}
	}

	/** A string that is not list-like stays a string where an object is expected: still an error. */
	@Test
	public void plainStringIsNotAnObject() {
		try {
			args("{\"evidence\": \"X=yes\"}").optObject("evidence");
			fail("string accepted as an object");
		} catch (ActionException e) {
			assertEquals(ActionException.INVALID_ARGUMENTS, e.getCode());
		}
	}
}
