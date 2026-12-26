import java.io.File;
import java.lang.reflect.Method;
import java.util.prefs.Preferences;

import javax.swing.JInternalFrame;
import javax.swing.JLabel;

import unbbayes.gui.UnBBayesFrame;

/** Install and Update of the start page, with the real uv and the release's files. STAGE=install, or update with an older PROGRAM as the second argument. */
public class WinInstall {
	public static void main(String[] a) throws Exception {
		File out = new File(a[0]); out.mkdirs();
		Preferences prefs = Preferences.userRoot().node("unbbayes/learning/mebn/gui");
		String older = System.getenv("OLDER"), program = prefs.get("mebnLearningProgram", null), wentOn = prefs.get("mebnLearningWentOn", null);
		try {
		boolean update = "update".equals(System.getenv("STAGE"));
		prefs.remove("mebnLearningWentOn");
		if (update) prefs.put("mebnLearningProgram", a[1]); else prefs.remove("mebnLearningProgram");
		UnBBayesFrame frame = Shots.start(); Shots.onEdt(() -> frame.setSize(1300, 980)); Shots.settle();
		Shots.onEdt(() -> Dialogs.menuItem(frame, "MEBN Learning...").doClick(0)); Shots.settle();
		JInternalFrame w = frame.getDesktop().getSelectedFrame(); MebnLearningWindow.ready(w);
		File wheel = new File(System.getenv("WHEEL")), jar = new File(System.getenv("JAR")), uv = new File(System.getenv("UV_DIR"));
		Method sha = method("sha256", File.class);
		if (update) {
			System.out.println("CHECK before: " + WinInstall.status(w));
			method("from", JInternalFrame.class, String.class, String.class, String.class, File.class).invoke(null, w, wheel.toURI().toString(), sha.invoke(null, wheel), sha.invoke(null, jar), uv);
			MebnLearningWindow.shoot(w, out, "update-card");
			method("click", JInternalFrame.class).invoke(null, w);
			MebnLearningWindow.shoot(w, out, "updated");
		} else {
			method("install", JInternalFrame.class, File.class, File.class, File.class, File.class).invoke(null, w, out, wheel, jar, uv);
		}
		String says = status(w); System.out.println("CHECK the start page says: " + says);
		boolean ok = (older == null || !says.contains(older)) && says.contains("installed") && MebnLearningWindow.named(w, "installLine") == null && MebnLearningWindow.named(w, "install") == null;
		System.out.println("CHECK " + (ok ? "ok   " : "FAIL ") + (update ? "update" : "install"));
		} finally { // on a Mac these are the user's own, also with another home folder
			back(prefs, "mebnLearningProgram", program); back(prefs, "mebnLearningWentOn", wentOn); prefs.flush();
		}
		Shots.quit();
	}

	private static void back(Preferences prefs, String key, String value) { if (value == null) prefs.remove(key); else prefs.put(key, value); }

	static String status(JInternalFrame w) { return ((JLabel) MebnLearningWindow.named(w, "startStatus")).getText(); }

	private static Method method(String name, Class<?>... of) throws Exception { Method m = MebnLearningWindow.class.getDeclaredMethod(name, of); m.setAccessible(true); return m; }
}
