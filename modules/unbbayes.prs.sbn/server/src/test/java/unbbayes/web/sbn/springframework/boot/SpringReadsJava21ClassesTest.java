package unbbayes.web.sbn.springframework.boot;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;

/**
 * Checks that the Spring version we use can read classes compiled for Java 21 (#3120).
 * <p>
 * At startup Spring reads the server's class files itself, to find the controllers. Spring Boot 2.7.6
 * stopped there with "Unsupported class file major version 65" when they were compiled for Java 21. This
 * test finds that out whatever Java level this module is compiled for.
 */
class SpringReadsJava21ClassesTest {

	/** The class file version of Java 21. */
	private static final int JAVA_21_MAJOR_VERSION = 65;

	/**
	 * Marks {@link Main}'s class file as a Java 21 one, and lets Spring read it as it does at startup.
	 * 
	 * @throws IOException if Spring can't read the class file
	 */
	@Test
	void readsAClassFileOfJava21() throws IOException {
		byte[] classFile;
		try (InputStream in = Main.class.getResourceAsStream("Main.class")) {
			classFile = in.readAllBytes();
		}
		// a class file starts with 4 bytes of magic number, 2 of minor version and 2 of major version
		classFile[6] = 0;
		classFile[7] = JAVA_21_MAJOR_VERSION;

		MetadataReader reader = new SimpleMetadataReaderFactory()
				.getMetadataReader(new ByteArrayResource(classFile));

		assertEquals(Main.class.getName(), reader.getClassMetadata().getClassName());
	}
}
