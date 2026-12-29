package unbbayes.util.extension.install;

import java.util.Locale;
import java.util.regex.Pattern;

import org.json.JSONObject;

/**
 * One screenshot of a plug-in's page: its line, and which file it is (#4071). In the published list, the file is named by what it is: its
 * SHA-256, its bytes, its width and its height. In the texts inside UnBBayes it is a path.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginScreenshot {

	/** The limits of <code>plugin-pages/README.md</code>. What is beyond them is left out. */
	static final int LARGEST = 1024 * 1024;
	static final int WIDEST = 2400;
	private static final int LONGEST = 60;

	private static final Pattern PATH = Pattern.compile("screenshots/[a-z0-9][a-z0-9-]*\\.png");

	private final String caption;
	private final String path;
	private final String sha256;
	private final int size;
	private final int width;
	private final int height;

	private PluginScreenshot(String caption, String path, String sha256, int size, int width, int height) {
		this.caption = caption;
		this.path = path;
		this.sha256 = sha256;
		this.size = size;
		this.width = width;
		this.height = height;
	}

	/**
	 * @param folder where the texts are inside UnBBayes; null if they come from the list, which has no paths
	 * @return null if anything in it is missing, of another kind or out of range
	 */
	static PluginScreenshot read(Object from, String folder, Locale language) {
		JSONObject text = from instanceof JSONObject ? (JSONObject) from : new JSONObject();
		JSONObject captions = text.optJSONObject("caption");
		JSONObject files = text.optJSONObject("file");
		if (captions == null || files == null) {
			return null;
		}
		String own = language.getLanguage();
		Object caption = captions.has(own) ? captions.get(own) : captions.opt("en");
		if (!(caption instanceof String) || ((String) caption).trim().isEmpty() || ((String) caption).length() > LONGEST) {
			return null;
		}
		Object file = files.has(own) ? files.get(own) : files.opt("en");
		if (file instanceof String) {
			return folder == null || !PATH.matcher((String) file).matches() ? null
					: new PluginScreenshot((String) caption, folder + file, null, 0, 0, 0);
		}
		if (!(file instanceof JSONObject)) {
			return null;
		}
		JSONObject about = (JSONObject) file;
		String sha256 = about.optString("sha256");
		int size = number(about, "size", LARGEST);
		int width = number(about, "width", WIDEST);
		int height = number(about, "height", WIDEST);
		return size == 0 || width == 0 || height == 0 || !PluginList.SHA256.matcher(sha256).matches() ? null
				: new PluginScreenshot((String) caption, null, sha256, size, width, height);
	}

	/** @return 0 if it isn't a whole number from 1 to the most */
	private static int number(JSONObject from, String field, int most) {
		Object value = from.opt(field);
		boolean isWhole = value instanceof Integer || value instanceof Long;
		return isWhole && ((Number) value).longValue() >= 1 && ((Number) value).longValue() <= most ? ((Number) value).intValue() : 0;
	}

	/** @return the line below it; a screen reader reads it for the picture */
	public String getCaption() {
		return caption;
	}

	/** @return where it is inside UnBBayes, if it is there; null if the list names it */
	String getPath() {
		return path;
	}

	/** @return null if there is a {@link #getPath()} */
	String getSha256() {
		return sha256;
	}

	int getSize() {
		return size;
	}

	int getWidth() {
		return width;
	}

	int getHeight() {
		return height;
	}

	@Override
	public String toString() {
		return path == null ? sha256 : path;
	}
}
