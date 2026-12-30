package unbbayes.prs.mebn.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.junit.Test;

/** OntoGraf can't draw on today's Java, so neither its tab nor its import view may be offered (#4771). */
public class NoOntoGrafTest {

	/** The folders that dist.xml ships as resources/protege */
	private static final String SHIPPED = "src/test/resources/protege";

	/** No shipped Protégé plug-in declares or places an OntoGraf tab or view. */
	@Test
	public void noShippedJarOffersOrPlacesOntoGraf() throws Exception {
		List<String> found = new ArrayList<String>();
		int descriptors = 0;
		for (String folder : new String[] { "plugins", "bundles" }) {
			for (File file : new File(SHIPPED, folder).listFiles()) {
				try (JarFile jar = new JarFile(file)) {
					for (Enumeration<JarEntry> entries = jar.entries(); entries.hasMoreElements();) {
						JarEntry entry = entries.nextElement();
						// plugin.xml declares tabs and views; viewconfig*.xml places views in the tabs
						if (entry.getName().endsWith(".xml") && (entry.getName().equals("plugin.xml") || entry.getName().startsWith("viewconfig"))) {
							descriptors++;
							try (InputStream in = jar.getInputStream(entry)) {
								if (read(in).contains("org.protege.ontograf")) {
									found.add(file.getName() + "!" + entry.getName());
								}
							}
						}
					}
				}
			}
		}
		assertTrue("The descriptors of the shipped plug-ins were not found", descriptors > 0);
		assertEquals("[]", found.toString());
	}

	private static String read(InputStream in) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		for (int n; (n = in.read(buffer)) >= 0;) {
			out.write(buffer, 0, n);
		}
		return new String(out.toByteArray(), StandardCharsets.UTF_8);
	}
}
