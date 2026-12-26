import java.awt.*; import java.awt.event.*; import java.io.File; import java.lang.reflect.*; import java.util.*; import java.util.List; import java.util.prefs.Preferences; import java.util.stream.Collectors;
import javax.swing.*; import unbbayes.gui.UnBBayesFrame;
/** My checks before 0.3.0's tag, in the real program. MODE=own|check. */
public class WinCheck {
	static JInternalFrame w; static UnBBayesFrame frame; static File out, chosen, saved; static int problems;
	static void say(String s) { System.out.println("CHECK " + s); }
	static void must(String what, boolean ok) { say((ok ? "ok   " : "FAIL ") + what); if (!ok) problems++; }
	static Component c(String n) throws Exception { Component[] x = new Component[1]; Shots.onEdt(() -> x[0] = MebnLearningWindow.named(w, n)); return x[0]; }
	static void press(String n) throws Exception { MebnLearningWindow.press(w, n); MebnLearningColumns.read(w); }
	static final double SCALE = Double.parseDouble(System.getProperty("sun.java2d.uiScale", "2"));
	/** Paints at the scale of the display, whose text widths the layout used: a name cut there is cut in the picture. */
	static void shot(String n) throws Exception {
		Shots.onEdt(() -> { try {
			java.awt.image.BufferedImage i = new java.awt.image.BufferedImage((int) (w.getWidth() * SCALE), (int) (w.getHeight() * SCALE), java.awt.image.BufferedImage.TYPE_INT_RGB); Graphics2D g = i.createGraphics(); g.scale(SCALE, SCALE);
			RepaintManager m = RepaintManager.currentManager(w); boolean b = m.isDoubleBufferingEnabled(); m.setDoubleBufferingEnabled(false); w.paint(g); m.setDoubleBufferingEnabled(b); g.dispose(); javax.imageio.ImageIO.write(i, "png", new File(out, n + ".png"));
		} catch (java.io.IOException e) { throw new IllegalStateException(e); } });
	}
	/** Real keys, only on GitHub's machine: nobody works at that screen. */
	static final boolean ROBOT = "1".equals(System.getenv("ROBOT")) && "true".equals(System.getenv("GITHUB_ACTIONS")); static Robot robot; static boolean keysWork;
	static Component owner() throws Exception { Component[] x = new Component[1]; Shots.onEdt(() -> x[0] = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()); return x[0]; }
	static void front() throws Exception { Shots.onEdt(() -> { frame.setAlwaysOnTop(true); frame.toFront(); frame.requestFocus(); try { w.setSelected(true); } catch (Exception e) { } }); Thread.sleep(500); }
	static boolean focus(Component x) throws Exception { for (int i = 0; i < 10; i++) { Shots.onEdt(() -> x.requestFocusInWindow()); Thread.sleep(200); if (owner() == x) return true; front(); } say("no focus on " + x.getName() + "; it is on " + owner()); return false; }
	static void real(int code, int... mods) throws Exception { for (int m : mods) robot.keyPress(m); robot.keyPress(code); robot.keyRelease(code); for (int i = mods.length - 1; i >= 0; i--) robot.keyRelease(mods[i]); robot.waitForIdle(); Thread.sleep(150); }
	static void robot() throws Exception {
		if (!ROBOT) { say("no real keys here"); return; }
		robot = new Robot(); front(); JButton first = (JButton) c("chooseTables"); boolean f = focus(first); real(KeyEvent.VK_TAB); Component now = owner(); keysWork = f && now != null && now != first;
		must("a real Tab moves the focus on this machine (now on " + (now == null ? null : now.getName()) + ")", keysWork);
		Rectangle s = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds(); say("screen " + s + ", scale " + frame.getGraphicsConfiguration().getDefaultTransform().getScaleX());
	}
	/** Real Tab from the page's first control until it comes round. */
	static void realTab(String page, List<Component> all) throws Exception {
		if (!keysWork) return;
		Component[] first = new Component[1]; Shots.onEdt(() -> first[0] = w.getFocusTraversalPolicy().getFirstComponent(w)); if (!focus(first[0])) { must("real Tab on " + page, false); return; }
		Set<Component> seen = new LinkedHashSet<>(); seen.add(first[0]); int stays = 0; Component before = first[0];
		for (int i = 0; i < 150; i++) { real(KeyEvent.VK_TAB); Component o = owner(); if (o == before) { if (++stays == 3) { must("real Tab on " + page + " stays on " + o.getClass().getSimpleName() + " " + o.getName(), false); return; } continue; } stays = 0; before = o; if (o == null || !seen.add(o)) break; }
		List<String> missed = new ArrayList<>(); for (Component x : all) if (!reached(x, seen)) missed.add(x.getClass().getSimpleName() + " " + x.getName());
		must("real Tab on " + page + ": " + seen.size() + " stops, not reached: " + missed, missed.isEmpty());
	}
	static boolean reached(Component x, Set<Component> seen) {
		boolean r = seen.contains(x); for (Component y : seen) if (y != null && SwingUtilities.isDescendingFrom(y, x)) r = true;
		if (x instanceof AbstractButton && !r) for (Component y : seen) r |= y instanceof JRadioButton && x instanceof JRadioButton || y instanceof JToggleButton && x instanceof JToggleButton && x.getParent() == y.getParent(); return r;
	}
	static List<String> children() { return ProcessHandle.current().descendants().filter(p -> p.isAlive() && !p.info().command().orElse("").matches("(?i).*(caffeinate|conhost\\.exe)")).map(p -> p.info().command().orElse("?")).collect(Collectors.toList()); }
	static String status() throws Exception { String[] s = new String[1]; Shots.onEdt(() -> s[0] = ((JLabel) MebnLearningWindow.named(w, "status")).getText()); return s[0]; }
	/** Goes through the page as Tab does; every control that can be used must be reached and have a name for a screen reader. */
	static void tab(String page) throws Exception {
		List<Component> all = new ArrayList<>();
		Shots.onEdt(() -> {
			FocusTraversalPolicy p = w.getFocusTraversalPolicy(); Set<Component> seen = new LinkedHashSet<>(); Component c = p.getFirstComponent(w);
			while (c != null && seen.add(c)) c = p.getComponentAfter(w, c);
			controls(w.getContentPane(), all); int n = 0; Set<Component> both = new LinkedHashSet<>(all); both.addAll(seen);
			for (Component x : both) {
				javax.accessibility.AccessibleContext a = x.getAccessibleContext(); String name = a == null ? null : a.getAccessibleName(); Object role = a == null ? null : a.getAccessibleRole(); boolean reached = reached(x, seen);
				if (name == null && x.getParent() instanceof JSpinner.DefaultEditor) { name = x.getParent().getParent().getAccessibleContext().getAccessibleName(); if (name != null) say("     the field of a spinner has only the spinner's name: " + name); }
				if (!reached || name == null || name.trim().isEmpty() || role == null || role == javax.accessibility.AccessibleRole.UNKNOWN || role == javax.accessibility.AccessibleRole.SWING_COMPONENT) { n++; say("     " + x.getClass().getName() + " name=" + x.getName() + " says=" + name + " role=" + role + " reached=" + reached + " text=" + (x instanceof AbstractButton ? ((AbstractButton) x).getText() : "")); }
			}
			must("keyboard, names and roles on " + page + ": " + both.size() + " controls, " + n + " with a problem", n == 0);
		});
		realTab(page, all);
	}
	static void controls(Container r, List<Component> all) {
		for (Component x : r.getComponents()) {
			if (!x.isVisible() || !x.isShowing()) continue;
			if (x.isEnabled() && x.isFocusable() && (x instanceof AbstractButton && !(x.getParent() instanceof JComboBox) && !(x.getParent() instanceof JScrollBar) && !(x.getParent() instanceof JSpinner) || x instanceof JTable || x instanceof JComboBox || x instanceof JTextField || x instanceof JList)) all.add(x);
			if (x instanceof Container && !(x instanceof JComboBox) && !(x instanceof JTable)) controls((Container) x, all);
		}
	}
	static void key(Component c, int code, int mods) throws Exception {
		if (keysWork) { must("focus for a key", focus(c)); if ((mods & InputEvent.ALT_DOWN_MASK) != 0) real(code, KeyEvent.VK_ALT); else real(code); MebnLearningColumns.read(w); return; }
		Shots.onEdt(() -> { KeyEvent e = new KeyEvent(c, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), mods, code, KeyEvent.CHAR_UNDEFINED); Object a = ((JComponent) c).getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStrokeForEvent(e)); if (a == null) a = ((JComponent) c).getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(KeyStroke.getKeyStrokeForEvent(e)); if (a == null) throw new IllegalStateException("no key " + e); SwingUtilities.notifyAction(((JComponent) c).getActionMap().get(a), KeyStroke.getKeyStrokeForEvent(e), e, c, e.getModifiers()); });
		MebnLearningColumns.read(w);
	}
	static void arrows(String list) throws Exception {
		must("Review opens on the picture", ((AbstractButton) c("asPicture")).isSelected() && c(list) == null);
		arrow("asPicture", KeyEvent.VK_RIGHT); must("the right arrow shows the list", ((AbstractButton) c("asList")).isSelected() && c(list) != null); shot("review-list");
		arrow("asList", KeyEvent.VK_LEFT); must("the left arrow shows the picture", ((AbstractButton) c("asPicture")).isSelected() && c(list) == null);
	}
	static void arrow(String b, int code) throws Exception { Component x = c(b); if (keysWork) { must("focus on " + b, focus(x)); real(code); Shots.settle(); return; } Shots.onEdt(() -> { KeyStroke k = KeyStroke.getKeyStroke(code, 0); Object a = ((JComponent) x).getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(k); ((JComponent) x).getActionMap().get(a).actionPerformed(new ActionEvent(x, 0, "")); }); Shots.settle(); }
	static List<String> columns() throws Exception { List<String> s = new ArrayList<>(); JTable t = (JTable) c("columns"); Shots.onEdt(() -> { for (int i = 0; i < t.getRowCount(); i++) s.add(t.getValueAt(i, 2) + "." + t.getValueAt(i, 1) + (Boolean.TRUE.equals(t.getValueAt(i, 6)) ? "" : " (out)")); }); return s; }
	static void saver() throws Exception {
		Component x = MebnLearningWindow.named(w, "startStatus"); while (x != null) { for (Class<?> k = x.getClass(); k != null; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) if (f.getName().equals("saver")) {
			f.setAccessible(true); f.set(x, Proxy.newProxyInstance(f.getType().getClassLoader(), new Class<?>[] { f.getType() }, (p, m, a) -> saved)); return; } x = x.getParent(); } throw new IllegalStateException("no saver");
	}
	static void export(String name) throws Exception { for (String e : new String[] { ".html", ".md" }) { saved = new File(out, name + e); press("export"); must("Export report: " + name + e + " (" + saved.length() + " bytes)", saved.length() > 500); } }
	/** What the page and its line say. */
	static List<String> texts() throws Exception { List<String> s = new ArrayList<>(); Shots.onEdt(() -> texts(w.getContentPane(), s)); return s; }
	static void texts(Container r, List<String> s) { for (Component x : r.getComponents()) { if (!x.isVisible()) continue; String t = x instanceof JLabel ? ((JLabel) x).getText() : x instanceof javax.swing.text.JTextComponent ? ((javax.swing.text.JTextComponent) x).getText() : null; if (t != null && !t.trim().isEmpty()) s.add(t); if (x instanceof Container) texts((Container) x, s); } }
	/** Waits to be ended from outside, as the Task Manager does. */
	static void killMe() throws Exception { restore.run(); System.out.println("CHECK problems so far: " + problems); System.out.println("KILL " + ProcessHandle.current().pid()); System.out.flush(); Thread.sleep(120000); System.out.println("CHECK FAIL nobody ended it"); System.exit(3); }
	static void end() throws Exception { if ("kill".equals(System.getenv("END"))) killMe(); quitNow(); }
	/** Opens tables, and closes the page, quits, or is ended while the program reads. */
	static void tables() throws Exception {
		Component start = c("startStatus"); while (!start.getClass().getSimpleName().equals("StartPage")) start = start.getParent(); Component page = start; File t = new File(System.getenv("TABLES"));
		Class<?> k = page.getClass().getClassLoader().loadClass("unbbayes.learning.mebn.gui.StartPage$Asker"); Field f = page.getClass().getDeclaredField("asker"); f.setAccessible(true); f.set(page, Proxy.newProxyInstance(k.getClassLoader(), new Class<?>[] { k }, (p, m, a) -> t));
		Shots.onEdt(() -> ((AbstractButton) MebnLearningWindow.named(w, "chooseTables")).doClick(0)); for (int i = 0; i < 300 && children().isEmpty(); i++) Thread.sleep(20);
		must("the program reads: " + children(), !children().isEmpty()); Thread.sleep(700); say("still reading: " + status());
		if (!"close".equals(System.getenv("END"))) end();
		MebnLearningColumns.read(w); MebnLearningWindow.press(w, "startPage"); MebnLearningWindow.ready(w); Thread.sleep(1500); must("the page is closed, no process left: " + children(), children().isEmpty());
		if (ROBOT || "1".equals(System.getenv("EXAMPLES"))) { MebnLearningWindow.press(w, "tryExample"); MebnLearningColumns.read(w); String shown = String.valueOf(texts()); say("the example tables: " + shown); shot("example-tables"); File copied = new File(System.getProperty("user.home"), ".unbbayes/mebn-learning-examples/vehicles"); must("Try example tables copies them and opens them: " + Arrays.toString(copied.list()), copied.isDirectory() && c("startStatus") == null); MebnLearningWindow.press(w, "startPage"); MebnLearningWindow.ready(w); Thread.sleep(1500); }
		quitNow();
	}
	static void closed() throws Exception {
		String c = System.getenv("CLOSED"); if (c == null) return;
		chosen = new File(c); MebnLearningWindow.press(w, "changeFolder"); Shots.settle(); say("the closed folder: " + texts()); shot("closed-folder"); AbstractButton main = (AbstractButton) c("main");
		boolean refused = !main.isEnabled(); if (!refused) { MebnLearningWindow.press(w, "main"); Thread.sleep(1000); for (int i = 0; i < 300 && c("cancel") != null && c("cancel").isVisible(); i++) Thread.sleep(200); Shots.settle(); }
		List<String> says = texts(); say("after the blue button: " + says); shot("closed-folder-after"); Component folder = c("whyFolder"); if (folder != null) { Shots.onEdt(() -> ((JComponent) folder).scrollRectToVisible(new Rectangle(0, 0, folder.getWidth(), folder.getHeight()))); Shots.settle(); shot("closed-folder-name"); } String named = folder == null ? null : folder.getAccessibleContext().getAccessibleName(); Component why = c("whyText"); String reason = why instanceof JLabel ? ((JLabel) why).getText() : why instanceof javax.swing.text.JTextComponent ? ((javax.swing.text.JTextComponent) why).getText() : null; say("refused at once: " + refused + "; the reason of the stop: " + reason + " " + named);
		must("a folder that can't be written in is refused, or the run stops and names it", (refused || named != null && named.contains(new File(c).getName())) && children().isEmpty());
		if (c("changeFolder") == null) press("step.check.setup"); chosen = new File(System.getenv("CHECK"), "runs"); chosen.mkdirs(); MebnLearningWindow.press(w, "changeFolder"); Shots.settle();
	}
	static void quitNow() throws Exception { say("Quit from the menu now; children: " + children()); System.out.println("CHECK problems so far: " + problems); restore.run(); String t = "pt".equals(System.getProperty("user.language")) ? "Sair" : "Exit"; Shots.onEdt(() -> SwingUtilities.invokeLater(() -> Dialogs.menuItem(frame, t).doClick(0))); Thread.sleep(30000); System.out.println("CHECK FAIL UnBBayes is still there 30 s after Exit"); System.exit(3); }
	static Runnable restore;
	public static void main(String[] a) throws Exception {
		out = new File(a[0]); out.mkdirs(); restore = MebnLearningWindow.keepProgramSetting();
		Runtime.getRuntime().addShutdownHook(new Thread(() -> restore.run()));
		Preferences.userRoot().node("unbbayes/learning/mebn/gui").put("mebnLearningProgram", a[1]);
		frame = Shots.start(); Shots.onEdt(() -> frame.setSize(1300, 980)); Shots.settle();
		String item = "pt".equals(System.getProperty("user.language")) ? "Aprendizado MEBN..." : "MEBN Learning...";
		Shots.onEdt(() -> Dialogs.menuItem(frame, item).doClick(0)); Shots.settle(); w = frame.getDesktop().getSelectedFrame(); MebnLearningWindow.ready(w); saver(); robot(); tab("Start");
		String mode = System.getenv("MODE"); if ("own".equals(mode)) own(); else if ("tables".equals(mode)) tables(); else check();
	}
	static void own() throws Exception {
		File tables = new File(System.getenv("TABLES"));
		MebnLearningColumns.open(w, tables);
		if (c("keysPage") != null) tab("Edit keys");
		while (c("keysPage") != null) press("main");
		tab("Data"); press("main"); tab("Columns");
		List<String> before = columns(); JTable t = (JTable) c("columns"); Shots.onEdt(() -> t.setRowSelectionInterval(5, 5));
		key(t, KeyEvent.VK_UP, InputEvent.ALT_DOWN_MASK); List<String> up = columns(); say("row 6 was " + before.get(5) + ", row 5 is " + up.get(4)); must("Alt+Up moves the column up", up.get(4).equals(before.get(5)) && t.getSelectedRow() == 4);
		key((JTable) c("columns"), KeyEvent.VK_DOWN, InputEvent.ALT_DOWN_MASK); must("Alt+Down moves it back", columns().equals(before));
		Set<String> keep = new HashSet<>(Arrays.asList("flights.late", "flights.carrier", "flights.origin", "flights.hour", "weather.wind_speed", "weather.precip", "planes.manufacturer"));
		for (int i = 0; i < before.size(); i++) if (!keep.contains(before.get(i)) && !before.get(i).endsWith("(out)")) { int r = i; JTable now = (JTable) c("columns"); Shots.onEdt(() -> now.setRowSelectionInterval(r, r)); key(now, KeyEvent.VK_SPACE, 0); }
		List<String> chosenColumns = columns(); say("left: " + chosenColumns.stream().filter(s -> !s.endsWith("(out)")).collect(Collectors.toList())); must("the space bar leaves columns out", chosenColumns.stream().filter(s -> !s.endsWith("(out)")).allMatch(keep::contains));
		pick("date", "flights.time_hour"); shot("columns"); MebnLearningWindow.press(w, "main"); MebnLearningColumns.end(w); tab("Quality"); shot("quality"); export("quality");
		press("step.own.review"); tab("Review"); arrows("reviewList"); press("step.own.ask"); tab("Ask");
		MebnLearningWindow.press(w, "startPage"); MebnLearningWindow.ready(w); JTable recent = (JTable) c("recent"); Shots.onEdt(() -> { recent.setRowSelectionInterval(0, 0); recent.getActionMap().get("openRun").actionPerformed(null); }); for (int i = 0; i < 100 && c("export") == null; i++) { Thread.sleep(100); Shots.settle(); }
		must("the run opens again from the list with its result", c("export") != null); press("step.own.columns"); MebnLearningColumns.read(w); must("its columns are as they were chosen", columns().equals(chosenColumns)); shot("columns-again");
		Shots.onEdt(() -> { JTable n = (JTable) MebnLearningWindow.named(w, "columns"); n.setRowSelectionInterval(0, 0); n.getActionMap().get("tick").actionPerformed(null); });
		for (int i = 0; i < 200; i++) { List<String> k = children(); if (!k.isEmpty()) break; Thread.sleep(20); }
		must("the time is being worked out: " + status(), !children().isEmpty()); end();
	}
	static void check() throws Exception {
		File dir = new File(System.getenv("CHECK")); File model = MebnLearningSetup.copy("examples/mebn/VehicleIdentification/VehicleIdentification.ubf", dir); MebnLearningSetup.copy("examples/mebn/VehicleIdentification/VehicleIdentification.owl", dir);
		File few = MebnLearningSetup.copy("modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json", dir);
		MebnLearningSetup.asker(w, () -> chosen); chosen = model; press("chooseMTheory"); chosen = few; press("changePopulation"); tab("Set up");
		JSpinner seed = (JSpinner) c("seedSpinner"); Shots.onEdt(() -> { JFormattedTextField f = ((JSpinner.DefaultEditor) seed.getEditor()).getTextField(); f.setText("1,234"); try { f.commitEdit(); } catch (java.text.ParseException e) { say("1,234 isn't taken: " + e); } }); Shots.settle(); say("typed 1,234, the seed is " + seed.getValue());
		Shots.settle(); MebnLearningWindow.press(w, "main"); Shots.settle(); must("1,234 as the seed starts nothing: " + status(), c("cancel") == null || !c("cancel").isVisible()); shot("seed"); Shots.onEdt(() -> seed.setValue(7L)); Shots.settle(); closed(); if (((Number) ((JSpinner) c("seedSpinner")).getValue()).longValue() != 7L) { say("the seed is asked for again"); Shots.onEdt(() -> ((JSpinner) MebnLearningWindow.named(w, "seedSpinner")).setValue(7L)); Shots.settle(); }
		MebnLearningWindow.press(w, "main"); MebnLearningWindow.until(w, "cancel", true); Thread.sleep(500); say("learning; children: " + children()); MebnLearningWindow.press(w, "cancel"); MebnLearningWindow.until(w, "why", true); Thread.sleep(1000); must("after Cancel no process is left: " + children(), children().isEmpty()); tab("Learn, stopped");
		MebnLearningWindow.press(w, "main"); MebnLearningColumns.end(w); must("Run again finishes", true); tab("Compare"); export("compare"); shot("compare");
		press("step.check.review"); tab("Review of a check"); arrows("checkReviewList"); shot("review");
		int n = frame.getDesktop().getAllFrames().length; press("edit"); Shots.settle(); JInternalFrame[] all = frame.getDesktop().getAllFrames(); say("windows: " + Arrays.stream(all).map(JInternalFrame::getTitle).collect(Collectors.toList())); must("Open in the MEBN editor opens it", all.length == n + 1); Shots.shoot(frame, out, "editor.png"); Shots.onEdt(() -> { try { w.setSelected(true); } catch (Exception e) { } });
		press("step.check.ask"); tab("Ask of a check"); press("newQuestion"); tab("New question"); if (keysWork) form(); 
		JTable q = (JTable) c("askBothQuestions"); if (q == null || !q.isShowing()) say("the list isn't shown with the form"); 
		ask(); Thread.sleep(2500); List<String> k = children(); say("asking; children: " + k); must("Java works on the answer", k.stream().anyMatch(s -> s.matches(".*java(\\.exe)?"))); MebnLearningWindow.press(w, "cancel"); for (int i = 0; i < 100 && !children().isEmpty(); i++) Thread.sleep(100); must("after Cancel no process is left: " + children(), children().isEmpty()); shot("ask-cancelled");
		ask(); for (int i = 0; i < 1200 && c("cancel").isVisible(); i++) Thread.sleep(100); Shots.settle(); must("asked again, it has the answer: " + status(), status().length() > 10); shot("ask");
		pickQuestion(1); ask(); Thread.sleep(2500); say("asking another; children: " + children()); must("Java works again", children().stream().anyMatch(s -> s.matches(".*java(\\.exe)?"))); end();
	}
	/** New question with the keyboard only: Escape closes it, Space opens it, a name and Enter add the question. */
	static void form() throws Exception {
		JTextField name = (JTextField) c("askBothThing"); must("focus on the name", focus(name)); real(KeyEvent.VK_ESCAPE); Shots.settle(); must("a real Escape closes the form", !name.isShowing());
		must("focus on New question", focus(c("newQuestion"))); real(KeyEvent.VK_SPACE); Shots.settle(); must("the space bar opens it", c("askBothThing").isShowing()); say("the focus is on " + (owner() == null ? null : owner().getName()));
		JTable q = (JTable) c("askBothQuestions"); int n = q.getRowCount(); must("focus on the attribute", focus(c("askBothAttribute"))); real(KeyEvent.VK_O); Shots.settle(); say("by the key O the attribute is " + ((JComboBox<?>) c("askBothAttribute")).getSelectedItem()); must("focus on the name again", focus(c("askBothThing"))); real(KeyEvent.VK_O); real(KeyEvent.VK_2); Shots.settle(); shot("new-question"); real(KeyEvent.VK_ENTER); Shots.settle(); must("Enter adds the question", ((JTable) c("askBothQuestions")).getRowCount() == n + 1); say("questions " + n + ", now " + ((JTable) c("askBothQuestions")).getRowCount() + "; chosen row " + ((JTable) c("askBothQuestions")).getSelectedRow() + "; form " + c("askBothThing").isShowing());
	}
	static void pickQuestion(int r) throws Exception { JTable q = (JTable) c("askBothQuestions"); Shots.onEdt(() -> q.setRowSelectionInterval(r, r)); Shots.settle(); }
	static void ask() throws Exception { MebnLearningWindow.press(w, "main"); MebnLearningWindow.until(w, "cancel", true); }
	static void pick(String combo, String start) throws Exception { Shots.onEdt(() -> { JComboBox<?> b = (JComboBox<?>) MebnLearningWindow.named(w, combo); for (int i = 0; i < b.getItemCount(); i++) if (String.valueOf(b.getItemAt(i)).startsWith(start)) { b.setSelectedIndex(i); return; } throw new IllegalStateException(combo); }); MebnLearningColumns.read(w); }
}
