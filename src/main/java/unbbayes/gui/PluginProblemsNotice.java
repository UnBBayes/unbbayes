package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.net.URI;
import java.text.MessageFormat;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import unbbayes.util.Debug;
import unbbayes.util.DocsLinks;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.manager.RefusedPlugin;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * A one-time notice that names the plug-ins that could not be loaded, mostly because a plug-in they need is not
 * installed (#2377, follow-up to #2367). It is the only window about them (#2866).
 * <p>
 * {@link UnBBayesPluginContextHolder#publishPlugins()} prints these problems as {@code [WARNING]} lines on the
 * console, but a user who starts UnBBayes from the launcher or the Dock never sees the console: the plug-in just does
 * not appear. This notice shows the same sentences in the GUI after the plug-ins are loaded at startup or reloaded.
 * <p>
 * It shows each problem once per session: it takes the problems with
 * {@link UnBBayesPluginContextHolder#takeUnshownPluginProblems()}, which never returns a problem twice, so a reload
 * that finds the same problems shows nothing, and one that finds a new problem shows only that one.
 * <p>
 * The text is built by {@link #text(List, ResourceBundle, URI)} so tests can check it without a display.
 */
public final class PluginProblemsNotice {

	private PluginProblemsNotice() {
		// static helpers only
	}

	/**
	 * The notice's text: a header, one bullet per problem, what to do, and the address of the install docs.
	 *
	 * @param problems the sentences from {@link UnBBayesPluginContextHolder#findPluginProblems()}; not empty
	 * @param resource the GUI bundle ({@code unbbayes.gui.resources.GuiResources}) in the UI's language
	 * @param docs the install page ({@link DocsLinks#installPlugins(Locale)})
	 * @return the text, with lines separated by {@code \n}
	 */
	public static String text(List<String> problems, ResourceBundle resource, URI docs) {
		return text(Collections.<RefusedPlugin>emptyList(), problems, resource, docs);
	}

	/**
	 * The notice's text, with the plug-ins made for another major version of UnBBayes first, all in one message (#2395).
	 *
	 * @param refused the plug-ins from {@link UnBBayesPluginContextHolder#takeUnshownRefusals()}
	 */
	static String text(List<RefusedPlugin> refused, List<String> problems, ResourceBundle resource, URI docs) {
		StringBuilder text = new StringBuilder();
		if (!refused.isEmpty()) {
			text.append(resource.getString("pluginRefusedHeader")).append("\n\n");
			if (!refused.stream().allMatch(RefusedPlugin::isForNewer)) { // those say in their own line that UnBBayes has to be updated
				text.append(resource.getString("pluginRefusedAdvice")).append("\n\n"); // first: the list may be longer than the window
			}
			for (RefusedPlugin each : refused) {
				text.append("- ").append(each.getId()).append(' ').append(each.getVersion()).append(": ")
						.append(each.getNeeds() == null
								? MessageFormat.format(resource.getString(each.isForNewer() ? "pluginRefusedNewer" : "pluginRefusedMadeFor"), String.valueOf(each.getMadeFor()))
								: MessageFormat.format(resource.getString("pluginRefusedNeeds"), each.getNeeds()));
				if (each.getUsedVersion() != null) {
					text.append(' ').append(MessageFormat.format(resource.getString("pluginRefusedUsed"), each.getUsedVersion()));
				}
				text.append('\n');
			}
			text.append('\n');
		}
		if (!problems.isEmpty()) {
			text.append(resource.getString("pluginProblemsHeader")).append("\n\n");
			for (String problem : problems) {
				text.append("- ").append(problem).append("\n\n");
			}
			text.append(resource.getString("pluginProblemsAdvice")).append("\n\n");
		}
		text.append(resource.getString("pluginProblemsDocs")).append(docs);
		return text.toString();
	}

	/**
	 * Shows the notice if the holder found problems that were not shown yet in this session.
	 * The problems are taken (and so never shown again) even when no dialog can be shown, for example in a headless
	 * JVM: the console warnings that {@link UnBBayesPluginContextHolder#publishPlugins()} printed are then the report.
	 * The dialog is not modal and is shown later on the event thread, so it never blocks the startup.
	 *
	 * @param parent the window to center the notice on (may be {@code null})
	 * @param holder the plug-in holder that published the plug-ins
	 * @return the text that was (or, headless, would have been) shown, or {@code null} if there was nothing new
	 */
	public static String showIfNew(final Component parent, UnBBayesPluginContextHolder holder) {
		final String text = takeNotice(holder);
		if (text != null) {
			open(parent, text);
		}
		return text;
	}

	private static void open(final Component parent, final String text) {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		final String title = ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName()).getString("pluginProblemsTitle");
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				try {
					JOptionPane pane = new JOptionPane(scrollable(text), JOptionPane.WARNING_MESSAGE);
					javax.swing.JDialog dialog = pane.createDialog(parent, title);
					dialog.setModal(false);
					dialog.setVisible(true);
				} catch (RuntimeException e) {
					// the notice is only a help: never let it break the main window
					Debug.println(PluginProblemsNotice.class, "Could not show the plug-in notice", e);
				}
			}
		});
	}

	/**
	 * Shows the notice with these problems, if there are any: for the plug-ins that the message at the start of UnBBayes 5 doesn't name (#4072).
	 * @param parent the window to center the notice on (may be {@code null})
	 */
	public static void show(Component parent, List<RefusedPlugin> refused, List<String> problems) {
		if (!refused.isEmpty() || !problems.isEmpty()) {
			open(parent, textOf(refused, problems));
		}
	}

	private static String textOf(List<RefusedPlugin> refused, List<String> problems) {
		ResourceBundle resource = ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName());
		Locale locale = ResourceController.newInstance().getDefaultLocale();
		return text(refused, problems, resource, DocsLinks.installPlugins(locale));
	}

	/**
	 * Takes the problems not shown yet and builds the notice's text in the UI's language, without showing anything.
	 * This is the part of {@link #showIfNew(Component, UnBBayesPluginContextHolder)} that tests can run headless.
	 *
	 * @param holder the plug-in holder that published the plug-ins
	 * @return the text, or {@code null} if there was nothing new; a second call returns {@code null} until a
	 *         reload finds a problem not reported before
	 */
	static String takeNotice(UnBBayesPluginContextHolder holder) {
		List<String> problems = holder.takeUnshownPluginProblems();
		List<RefusedPlugin> refused = holder.takeUnshownRefusals();
		if (problems.isEmpty() && refused.isEmpty()) {
			return null;
		}
		return textOf(refused, problems);
	}

	/**
	 * A read-only, wrapped text area in a scroll pane, so a long list of problems stays inside the screen and the
	 * user can select and copy the plug-in names and the docs address.
	 *
	 * @param text the notice's text
	 * @return the component for the dialog
	 */
	static JScrollPane scrollable(String text) {
		JTextArea area = new JTextArea(text);
		area.setEditable(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setOpaque(false);
		area.setColumns(60);
		JScrollPane scroll = new JScrollPane(area);
		scroll.setBorder(null);
		// give the area its width first, so its preferred height counts the wrapped lines; a longer list scrolls
		area.setSize(540, Short.MAX_VALUE);
		int height = area.getPreferredSize().height;
		scroll.setPreferredSize(new Dimension(560, Math.min(420, Math.max(120, height + 12))));
		return scroll;
	}
}
