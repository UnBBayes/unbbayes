package org.java.plugin.standard;

import static org.junit.Assert.assertEquals;

import java.net.URL;

import org.junit.Test;

/**
 * Checks that {@link StandardPluginClassLoader#filterKey(URL)} gives one key for every URL form
 * under which the class loader meets the same library, so a dependent plug-in can see the classes
 * and resources a library exports (#601).
 */
public class StandardPluginClassLoaderFilterKeyTest {

    /**
     * A folder library: the path resolver and a class's code source both give a {@code file:} URL.
     * Before #601 the filter was stored without the {@code file:} scheme, so the lookup missed and
     * PR-OWL 2 RL could not load Protégé's {@code Workspace} class.
     */
    @Test
    public void folderLibraryHasOneKey() throws Exception {
        URL resolved = new URL("file:/opt/unbbayes/plugins/protege/lib/org.protege.editor.core.application/");
        URL codeSource = new URL("file:/opt/unbbayes/plugins/protege/lib/org.protege.editor.core.application/");
        assertEquals(StandardPluginClassLoader.filterKey(resolved), StandardPluginClassLoader.filterKey(codeSource));
        assertEquals("file:/opt/unbbayes/plugins/protege/lib/org.protege.editor.core.application/",
                StandardPluginClassLoader.filterKey(resolved));
    }

    /** A jar library: resolved as {@code jar:file:...!/}, a class's code source is the plain file. */
    @Test
    public void jarLibraryHasOneKey() throws Exception {
        URL resolved = new URL("jar:file:/opt/unbbayes/plugins/protege/lib/owlapi.jar!/");
        URL codeSource = new URL("file:/opt/unbbayes/plugins/protege/lib/owlapi.jar");
        URL resourceBase = new URL("jar", "", "file:/opt/unbbayes/plugins/protege/lib/owlapi.jar!/");
        String expected = "file:/opt/unbbayes/plugins/protege/lib/owlapi.jar";
        assertEquals(expected, StandardPluginClassLoader.filterKey(resolved));
        assertEquals(expected, StandardPluginClassLoader.filterKey(codeSource));
        assertEquals(expected, StandardPluginClassLoader.filterKey(resourceBase));
    }
}
