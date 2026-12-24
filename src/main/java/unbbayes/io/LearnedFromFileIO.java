package unbbayes.io;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.text.MessageFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.prs.Graph;
import unbbayes.prs.LearnedFromFile;
import unbbayes.util.Debug;

/**
 * Where a file keeps the note <i>learned from a file</i> of a network ({@link LearnedFromFile}, issue #3408).
 * <ul>
 * <li>{@code .net}: an attribute of the network ({@link NetIO}).</li>
 * <li>XMLBIF: a comment in front of the header. Versions up to 4.52.0 refuse a file with an attribute or an element they don't know,
 * and skip a comment.</li>
 * <li>Every other format: the file beside the network, {@code <file>.provenance.json}, which can also say where the tables come from
 * ({@code save_network}). Only the key {@code learnedFromFile} is touched here.</li>
 * </ul>
 */
public final class LearnedFromFileIO {

	/** The {@code format} of the file beside the network. */
	public static final String SIDE_FILE_FORMAT = "unbbayes-provenance";
	/** The {@code version} of the file beside the network. */
	public static final int SIDE_FILE_VERSION = 1;

	private static final String KEY = "learnedFromFile";
	private static final long MAX_SIDE_FILE_BYTES = 8L * 1024 * 1024;
	private static final Pattern COMMENT = Pattern.compile("\\s*" + Pattern.quote(LearnedFromFile.PROPERTY) + " ?(.*?) ?", Pattern.DOTALL);
	private static final Pattern ESCAPE = Pattern.compile("&#(\\d{1,5});");

	private LearnedFromFileIO() {
	}

	/** @return the file beside a network's file: {@code <file>.provenance.json} */
	public static File sideFile(File networkFile) {
		return new File(networkFile.getPath() + ".provenance.json");
	}

	/**
	 * Call it after {@code io} saved the network: writes the note beside the file if the format doesn't keep it inside. If the
	 * network has no note, one from an earlier save is taken away.
	 * @param chosen the file as it was given to {@link BaseIO#save(File, Graph)}
	 * @throws IOException if the note could not be written; the network itself is saved
	 */
	public static void saveBeside(File chosen, BaseIO io, Graph network) throws IOException {
		if (io.keepsLearnedFromFile(chosen)) {
			return;
		}
		List<File> written = io.getFilesWritten(chosen, network);
		File side = sideFile(written.isEmpty() ? chosen : written.get(0));
		String note = LearnedFromFile.textOf(network);
		boolean exists = Files.exists(side.toPath(), LinkOption.NOFOLLOW_LINKS);
		if (note == null && !exists) {
			return;
		}
		JSONObject content = exists ? readSideFile(side) : new JSONObject().put("format", SIDE_FILE_FORMAT)
				.put("version", SIDE_FILE_VERSION);
		if (note == null && (content == null || !content.has(KEY))) {
			return;
		}
		if (content == null) {
			throw new IOException(MessageFormat.format(unbbayes.util.ResourceController.newInstance()
					.getBundle(unbbayes.io.resources.IoResources.class.getName()).getString("learnedFromFileNotSaved"), chosen.getName(),
					side.getName()));
		}
		content.put(KEY, note); // null takes the key away
		Files.write(side.toPath(), (content.toString(2) + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
				StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
	}

	/**
	 * Call it after {@code io} opened the file: reads the note from beside the file if the format doesn't keep it inside. A file
	 * beside the network that can't be read may have held a note, so the network gets one that can't be read.
	 */
	public static void loadBeside(File file, BaseIO io, Graph network) {
		File side = sideFile(file);
		if (network == null || io.keepsLearnedFromFile(file) || !Files.exists(side.toPath(), LinkOption.NOFOLLOW_LINKS)) {
			return;
		}
		JSONObject content = readSideFile(side);
		if (content == null) {
			LearnedFromFile.setText(network, "");
		} else if (content.has(KEY)) {
			LearnedFromFile.setText(network, content.get(KEY).toString());
		}
	}

	/** @return null if it isn't a regular file that this version of UnBBayes can read */
	private static JSONObject readSideFile(File side) {
		try {
			// never through a link, which could lead out of the folder
			if (!Files.isRegularFile(side.toPath(), LinkOption.NOFOLLOW_LINKS) || Files.size(side.toPath()) > MAX_SIDE_FILE_BYTES) {
				return null;
			}
			JSONObject content = new JSONObject(new String(Files.readAllBytes(side.toPath()), StandardCharsets.UTF_8));
			return SIDE_FILE_FORMAT.equals(content.optString("format")) && content.optInt("version", -1) == SIDE_FILE_VERSION ? content : null;
		} catch (IOException | JSONException e) {
			Debug.println(LearnedFromFileIO.class, "Could not read " + side, e);
			return null;
		}
	}

	/** @return the XML with the network's note as a comment before its header; the same XML if the network has none */
	public static String withComment(String xml, Graph network) {
		String note = LearnedFromFile.textOf(network);
		if (note == null) {
			return xml;
		}
		StringBuilder comment = new StringBuilder("\n  <!-- " + LearnedFromFile.PROPERTY + " ");
		for (int i = 0; i < note.length(); i++) {
			char c = note.charAt(i);
			// a comment can't have two hyphens in a row, and & starts these escapes
			boolean secondHyphen = c == '-' && i > 0 && note.charAt(i - 1) == '-';
			comment.append(c < ' ' || c > '~' || c == '&' || secondHyphen ? "&#" + (int) c + ";" : String.valueOf(c));
		}
		int root = xml.indexOf('>', xml.indexOf("<", xml.indexOf("?>"))) + 1;
		return xml.substring(0, root) + comment + " -->" + xml.substring(root);
	}

	/** Reads the note that {@link #withComment(String, Graph)} put into the file, if there is one. */
	static void loadComment(File xml, Graph network) throws IOException {
		XMLInputFactory factory = XMLInputFactory.newInstance();
		// only the start of the file is read: no DTD, no external entities
		factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
		factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
		try (InputStream stream = new BufferedInputStream(new FileInputStream(xml))) {
			XMLStreamReader reader = factory.createXMLStreamReader(stream);
			try {
				int started = 0;
				while (reader.hasNext() && started < 2) { // the root, then its first element
					int event = reader.next();
					if (event == XMLStreamConstants.START_ELEMENT) {
						started++;
					} else if (event == XMLStreamConstants.COMMENT) {
						Matcher note = COMMENT.matcher(reader.getText());
						if (note.matches()) {
							LearnedFromFile.setText(network, unescape(note.group(1)));
						}
					}
				}
			} finally {
				reader.close();
			}
		} catch (XMLStreamException e) {
			Debug.println(LearnedFromFileIO.class, "Could not look for a note in " + xml, e);
		}
	}

	private static String unescape(String text) {
		StringBuffer ret = new StringBuffer();
		Matcher escape = ESCAPE.matcher(text);
		while (escape.find()) {
			escape.appendReplacement(ret, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(escape.group(1)))));
		}
		return escape.appendTail(ret).toString();
	}
}
