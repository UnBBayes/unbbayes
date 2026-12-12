package unbbayes.testutil;

import org.junit.rules.ExternalResource;

/**
 * JUnit rule that captures the {@link GlobalState} before a test (or, as a {@code @ClassRule},
 * before a test class) and restores it afterwards, even if the test fails (issue #123).
 *
 * <pre>
 * &#64;ClassRule
 * public static final RestoreGlobalState GLOBAL_STATE = new RestoreGlobalState();
 * </pre>
 */
public class RestoreGlobalState extends ExternalResource {

	private GlobalState saved;

	@Override
	protected void before() {
		saved = GlobalState.capture();
	}

	@Override
	protected void after() {
		saved.restore();
	}
}
