package unbbayes.gui.plugins;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.util.List;
import java.util.stream.Collectors;

import unbbayes.util.extension.install.PluginEntry;

/**
 * <i>Tell us</i>: the address of a new issue on GitHub about files that aren't the published ones (#4070). The person reads it in the
 * browser, and sends it or not. It has the plug-ins and their versions, and the version of UnBBayes; nothing about the computer or its user.
 */
final class PluginReport {

	private static final String NEW_ISSUE = "https://github.com/UnBBayes/unbbayes/issues/new";

	private PluginReport() {
	}

	/** @param entries those whose download wasn't the published file. The text is English, for whoever reads the issue */
	static URI getAddress(List<PluginEntry> entries, String unbbayes) {
		String title = "Plug-in download isn't the published file: "
				+ entries.stream().map(each -> each.getId() + " " + each.getNewVersion()).collect(Collectors.joining(", "));
		StringBuilder text = new StringBuilder("The plug-in manager refused these downloads, because they aren't the files that were published:\n\n");
		for (PluginEntry each : entries) {
			text.append("- `").append(each.getId()).append("` ").append(each.getNewVersion())
					.append(each.isInstalled() ? " (installed: " + each.getVersion() + ")" : " (not installed)").append('\n');
		}
		text.append("\nUnBBayes ").append(unbbayes).append('\n');
		return URI.create(NEW_ISSUE + "?title=" + encode(title) + "&body=" + encode(text.toString()));
	}

	private static String encode(String text) {
		try {
			return URLEncoder.encode(text, "UTF-8").replace("+", "%20");
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e); // every Java has it
		}
	}
}
