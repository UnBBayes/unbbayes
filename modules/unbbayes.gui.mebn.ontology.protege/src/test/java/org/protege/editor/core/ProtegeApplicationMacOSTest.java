package org.protege.editor.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Protege, started inside UnBBayes, does not install its macOS application handlers (#2179).
 * ProtegeAppleApplication used com.apple.eawt, which Java 9 removed, so on the JDKs UnBBayes runs on it only
 * logged "Could not initialize OS X specific settings" at ERROR. Starting the OSGi application needs Protege's
 * bundles, so this test reads the compiled class instead: it must not refer to ProtegeAppleApplication.
 */
public class ProtegeApplicationMacOSTest {

	@Test
	public void protegeApplicationDoesNotUseTheAppleWrapper() throws Exception {
		InputStream in = ProtegeApplication.class.getResourceAsStream("ProtegeApplication.class");
		assertNotNull("ProtegeApplication.class", in);
		try {
			String constants = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
			assertFalse(constants.contains("platform/apple/ProtegeAppleApplication"));
		} finally {
			in.close();
		}
	}
}
