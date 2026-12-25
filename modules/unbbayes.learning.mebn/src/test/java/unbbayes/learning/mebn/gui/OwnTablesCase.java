package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.json.JSONObject;
import org.json.JSONTokener;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.mebn.gui.resources.Resources;

/**
 * What the tests of the pages about the user's own tables share (#3019), headless. {@link FakeMebnLearning} plays back what the real {@code check-data}
 * said about small tables; choices that the page shouldn't make have no answer, and fail.
 */
public abstract class OwnTablesCase {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	final ResourceBundle words = ResourceBundle.getBundle(Resources.class.getName(), Locale.ENGLISH);
	Preferences prefs;
	LearningWindow w;
	/** What the window asked UnBBayes to do. */
	final List<String> askedHost = new ArrayList<String>();

	@Before
	public void setUp() throws Exception {
		TimeCheck.pauseMillis = 0; // about 70 pauses of the tests of Columns took more than half of their time (#3628)
		prefs = Preferences.userRoot().node("unbbayes-learning-mebn-test-" + UUID.randomUUID());
		File bin = tmp.newFolder("bin");
		File program = new File(bin, System.getProperty("os.name").startsWith("Windows") ? "mebn-learning.exe" : "mebn-learning");
		assertTrue(program.createNewFile() && program.setExecutable(true));
		w = window(bin);
	}

	LearningWindow window(final File bin) throws Exception {
		return on(new Callable<LearningWindow>() {
			public LearningWindow call() {
				WindowHost host = (WindowHost) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { WindowHost.class },
						(proxy, method, args) -> {
							askedHost.add(method.getName() + " " + (args == null ? "" : args[0]));
							return null;
						});
				LearningWindow made = new LearningWindow(words, host, new ProgramLocator(prefs, bin.getPath(), System.getProperty("os.name").startsWith("Windows")), new RunFolders(new File(tmp.getRoot(), "runs.jsonl")));
				made.places = new File(tmp.getRoot(), "places");
				return made;
			}
		});
	}

	@After
	public void tearDown() throws Exception {
		on(() -> {
			w.close();
			return null;
		});
		until(() -> now() == null); // the program has ended, and the folder can be removed
		until(() -> !words.getString("readingRuns").equals(((JLabel) Ui.named(((Container) startPage()), "startStatus")).getText()));
		prefs.removeNode();
		TimeCheck.pauseMillis = TimeCheck.USUAL_PAUSE_MILLIS;
	}

	Component startPage() throws Exception {
		java.lang.reflect.Field f = LearningWindow.class.getDeclaredField("start");
		f.setAccessible(true);
		return (Component) f.get(w);
	}

	static <T> T on(Callable<T> what) throws Exception {
		FutureTask<T> task = new FutureTask<T>(what);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	static void until(Callable<Boolean> what) throws Exception {
		long deadline = System.currentTimeMillis() + 45000;
		while (!on(what)) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			Thread.sleep(10);
		}
	}

	/** Opens tables that the fake program has answers about. */
	void open(String name, String mode) throws Exception {
		File source = new File(tmp.getRoot(), name);
		if (source.mkdir()) {
			InputStream recorded = OwnTablesCase.class.getResourceAsStream("check-data.json");
			for (Object file : new JSONObject(new JSONTokener(recorded)).getJSONObject(name).getJSONArray("files")) {
				assertTrue(new File(source, (String) file).createNewFile());
			}
			recorded.close();
		}
		on(() -> {
			w.fake = LearnMTheoryTest.fake(mode);
			StartPage start = (StartPage) startPage();
			start.asker = (over, title, proposed, filter, extensions) -> source;
			start.chooseTables(w, false);
			return null;
		});
	}

	void open(String name) throws Exception {
		open(name, "tables");
		read();
	}

	/** Waits until the program has answered, also a question of <i>Edit keys…</i>. */
	void read() throws Exception {
		until(() -> {
			String status = ((JLabel) Ui.named(w, "status")).getText();
			return !status.endsWith("\u2026"); // Reading Sale, 2 of 3… and Counting…
		});
	}

	void click(String name) throws Exception {
		on(() -> {
			AbstractButton b = (AbstractButton) Ui.named(w, name);
			assertNotNull(name, b);
			assertTrue(name, b.isEnabled());
			b.doClick(0);
			return null;
		});
		read();
	}

	boolean canClick(String name) throws Exception {
		return on(() -> Ui.named(w, name) != null && Ui.named(w, name).isEnabled());
	}

	boolean picked(String name) throws Exception {
		return on(() -> ((AbstractButton) Ui.named(w, name)).isSelected());
	}

	void pick(String combo, String value) throws Exception {
		on(() -> {
			((JComboBox<?>) Ui.named(w, combo)).setSelectedItem(value);
			return null;
		});
		read();
	}

	String text(String name) throws Exception {
		return on(() -> {
			Component c = Ui.named(w, name);
			return c == null ? null : plain(((JLabel) c).getText());
		});
	}

	static String plain(String html) {
		return html.replace("<br><br>", "\n").replaceAll("<[^>]*>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
	}

	/** @return every text of the page, one in a line */
	String page() throws Exception {
		return on(() -> texts(w, new StringBuilder()).toString());
	}

	static StringBuilder texts(Container c, StringBuilder s) {
		for (Component child : c.getComponents()) {
			String text = child instanceof JLabel ? ((JLabel) child).getText() : child instanceof AbstractButton ? ((AbstractButton) child).getText() : null;
			if (text != null) {
				s.append(plain(text)).append('\n');
			}
			if (child instanceof Container) {
				texts((Container) child, s);
			}
		}
		return s;
	}

	void assertHas(String... texts) throws Exception {
		String page = page();
		for (String t : texts) {
			assertTrue("\"" + t + "\" in:\n" + page, page.contains(t));
		}
	}

	List<String> rows(String table) throws Exception {
		return on(() -> {
			JTable t = (JTable) Ui.named(w, table);
			List<String> rows = new ArrayList<String>();
			for (int i = 0; i < t.getRowCount(); i++) {
				StringBuilder row = new StringBuilder();
				for (int c = 0; c < t.getColumnCount(); c++) {
					row.append(c == 0 ? "" : " | ").append(t.getValueAt(i, c));
				}
				rows.add(row.toString());
			}
			return rows;
		});
	}

	/** @return the folder where the program writes now, or null when no check has one */
	File now() {
		File[] all = place().listFiles((dir, name) -> name.startsWith("now-"));
		return all == null || all.length == 0 ? null : all[0];
	}

	/** @return the folder where the choices for the open tables are kept */
	File place() {
		File[] all = new File(tmp.getRoot(), "places").listFiles();
		return all == null || all.length == 0 ? new File(tmp.getRoot(), "no place") : all[0];
	}

	JSONObject saved() throws Exception {
		return new JSONObject(new String(Files.readAllBytes(new File(place(), "my-choices.json").toPath()), StandardCharsets.UTF_8));
	}

	String step() throws Exception {
		return on(() -> w.getStep().getId());
	}
}
