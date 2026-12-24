package unbbayes.prs.mebn.ssbn.exception;

import java.util.concurrent.CancellationException;

/**
 * A query stopped because its caller asked for it, not because something failed (#2960). It is unchecked, so that it can
 * leave the middle of any step; code on the way that catches every exception must let it through.
 */
public class QueryCancelledException extends CancellationException {

	private static final long serialVersionUID = 1L;

	public QueryCancelledException() {
		super("The query was cancelled");
	}
}
