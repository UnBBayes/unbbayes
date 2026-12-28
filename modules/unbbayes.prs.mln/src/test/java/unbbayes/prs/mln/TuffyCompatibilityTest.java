package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import tuffy.db.SQLMan;
import tuffy.util.Config;

/**
 * Issue #652: Tuffy's {@code random} aggregate used {@code array_append(anyarray, anyelement)}, which PostgreSQL 14
 * and later don't have, so Tuffy couldn't set up its schema. The plug-in rewrites it before inference. The rewritten
 * SQL is checked on a real server by {@link SmokeInferenceTest}.
 */
public class TuffyCompatibilityTest {

	/** Loading the plug-in's inference class rewrites Tuffy's aggregate: no more array_append as state function. */
	@Test
	public void inferenceUsesTheCompatibleAggregate() throws Exception {
		Class.forName(NewPartInfer.class.getName()); // loads NewInfer, as the window and the API do
		String sql = SQLMan.sqlRandomAgg;
		assertFalse(sql, sql.contains("SFUNC=array_append"));
		assertTrue(sql, sql.contains("SFUNC=" + TuffyCompatibility.STATE_FUNCTION));
		// the state function is created before the aggregate that uses it
		assertTrue(sql, sql.indexOf("FUNCTION " + TuffyCompatibility.STATE_FUNCTION)
				< sql.indexOf("CREATE AGGREGATE random"));
	}

	/** Rewriting twice gives the same SQL as rewriting once. */
	@Test
	public void rewritingAgainChangesNothing() {
		TuffyCompatibility.install();
		String once = SQLMan.sqlRandomAgg;
		TuffyCompatibility.install();
		assertEquals(once, SQLMan.sqlRandomAgg);
	}

	/** Each run starts with Tuffy throwing its errors, not ending the process, also after a run that left it silent (#654). */
	@Test
	public void eachRunReportsItsErrors() {
		Config.throw_exception_when_dying = false;
		Config.exiting_mode = true; // as after a run
		TuffyCompatibility.startRun();
		assertTrue(Config.throw_exception_when_dying);
		assertFalse(Config.exiting_mode);
	}

	/** The rewrite changes only the state function, and leaves other SQL alone. */
	@Test
	public void rewritesOnlyTheStateFunction() {
		String tuffy = "CREATE AGGREGATE random(anyelement) (\r\n  SFUNC=array_append,\r\n  STYPE=anyarray\r\n);";
		assertEquals(TuffyCompatibility.STATE_FUNCTION_SQL
				+ "CREATE AGGREGATE random(anyelement) (\r\n  SFUNC=_random_append,\r\n  STYPE=anyarray\r\n);",
				TuffyCompatibility.compatibleRandomAggregate(tuffy));
		assertEquals("SELECT 1;", TuffyCompatibility.compatibleRandomAggregate("SELECT 1;"));
	}
}
