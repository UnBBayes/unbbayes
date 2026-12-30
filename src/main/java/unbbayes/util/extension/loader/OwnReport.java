package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.java.plugin.registry.Identity;
import org.java.plugin.registry.IntegrityCheckReport;

/** The problems the registry found: what it left out, and why. */
final class OwnReport implements IntegrityCheckReport {

	private final List<ReportItem> items = new ArrayList<ReportItem>();

	synchronized void add(Error code, Identity source, String message) {
		items.add(new ReportItem() {
			@Override
			public Severity getSeverity() {
				return Severity.ERROR;
			}

			@Override
			public Identity getSource() {
				return source;
			}

			@Override
			public Error getCode() {
				return code;
			}

			@Override
			public String getMessage() {
				return message;
			}

			@Override
			public String getMessage(Locale locale) {
				return message;
			}

			@Override
			public String toString() {
				return message;
			}
		});
	}

	@Override
	public synchronized int countErrors() {
		return items.size();
	}

	@Override
	public int countWarnings() {
		return 0;
	}

	@Override
	public synchronized Collection<ReportItem> getItems() {
		return Collections.unmodifiableList(new ArrayList<ReportItem>(items));
	}
}
