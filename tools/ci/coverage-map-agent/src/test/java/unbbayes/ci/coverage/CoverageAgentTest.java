package unbbayes.ci.coverage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Settings, the fork check, the output file and the call added to Surefire's listener. */
public class CoverageAgentTest {

	@Rule
	public final TemporaryFolder tmp = new TemporaryFolder();

	/** Has the same method as Surefire's listener. */
	static class Listener {
		void testSetCompleted(Object report) {
			report.hashCode();
		}
	}

	@Test
	public void actsOnlyInASurefireFork() {
		assertTrue(CoverageAgent.isSurefireFork("/x/target/surefire/surefirebooter-2025_12-3.jar /x/target/surefire 1"));
		assertTrue(CoverageAgent.isSurefireFork("org.apache.maven.surefire.booter.ForkedBooter a b"));
		assertFalse(CoverageAgent.isSurefireFork("org.codehaus.plexus.classworlds.launcher.Launcher -B test"));
		assertFalse(CoverageAgent.isSurefireFork(null));
	}

	@Test
	public void readsItsOptions() {
		assertEquals("/j.jar", CoverageAgent.option("jacoco=/j.jar,asm=/a.jar", "jacoco"));
		assertEquals("/a.jar", CoverageAgent.option("jacoco=/j.jar,asm=/a.jar", "asm"));
		assertNull(CoverageAgent.option("jacoco=/j.jar", "dir"));
		assertNull(CoverageAgent.option(null, "dir"));
	}

	@Test
	public void writesOneFilePerTestClassAndKeepsBothPartsOfAClassReportedTwice() throws Exception {
		File dir = new File(tmp.getRoot(), "target/coverage-map");
		CoverageAgent.write(dir, "a.b.CTest", new TreeSet<String>(Arrays.asList("x.B", "x.A$1")));
		CoverageAgent.write(dir, "a.b.CTest", new TreeSet<String>(Collections.singleton("x.C")));
		assertEquals("x.A$1\nx.B\nx.C\n",
				new String(Files.readAllBytes(new File(dir, "a.b.CTest.txt").toPath()), StandardCharsets.UTF_8));
	}

	@Test
	public void theCallIsAddedToTheListenersDoneMethod() throws Exception {
		final boolean[] called = new boolean[1];
		new ClassReader(SurefireHook.addCall(bytesOf(Listener.class))).accept(new ClassVisitor(Opcodes.ASM9) {
			@Override
			public MethodVisitor visitMethod(int access, final String method, String d, String s, String[] e) {
				return new MethodVisitor(Opcodes.ASM9) {
					@Override
					public void visitMethodInsn(int op, String owner, String name, String descriptor, boolean itf) {
						called[0] |= method.equals("testSetCompleted") && name.equals("testClassDone")
								&& owner.equals("unbbayes/ci/coverage/CoverageAgent");
					}
				};
			}
		}, 0);
		assertTrue(called[0]);
	}

	@Test
	public void startingAProcessIsMarked() throws Exception {
		final int[] marked = new int[1];
		InputStream in = ClassLoader.getSystemResourceAsStream(SurefireHook.PROCESS_BUILDER + ".class");
		new ClassReader(SurefireHook.markStart(all(in))).accept(new ClassVisitor(Opcodes.ASM9) {
			@Override
			public MethodVisitor visitMethod(int access, final String method, String d, String s, String[] e) {
				return new MethodVisitor(Opcodes.ASM9) {
					@Override
					public void visitLdcInsn(Object value) {
						marked[0] += method.equals("start") && SurefireHook.PROCESS_PROPERTY.equals(value) ? 1 : 0;
					}
				};
			}
		}, 0);
		assertTrue("the JDK's ProcessBuilder has a start method", marked[0] > 0);
	}

	@Test
	public void withoutTheProcessMarkTheAgentDoesNotStart() throws Exception {
		System.clearProperty(SurefireHook.PROCESS_HOOKED);
		SurefireHook hook = new SurefireHook();
		assertNull("not a class file", hook.transform(null, SurefireHook.PROCESS_BUILDER, null, null, new byte[0]));
		try {
			CoverageAgent.requireProcessHook();
			fail("a JVM that cannot see started programs must leave no lists");
		} catch (IllegalStateException expected) {
			// the agent logs it and the tests go on
		}
		byte[] jdk = all(ClassLoader.getSystemResourceAsStream(SurefireHook.PROCESS_BUILDER + ".class"));
		assertTrue(hook.transform(null, SurefireHook.PROCESS_BUILDER, null, null, jdk).length > jdk.length);
		CoverageAgent.requireProcessHook();
	}

	@Test
	public void aListenerWithoutThatMethodIsRefused() throws Exception {
		try {
			SurefireHook.addCall(bytesOf(CoverageAgentTest.class));
		} catch (IllegalStateException e) {
			assertEquals("no method testSetCompleted", e.getMessage());
			return;
		}
		fail("a Surefire without the method must be noticed");
	}

	private static byte[] bytesOf(Class<?> c) throws Exception {
		return all(c.getResourceAsStream(c.getName().substring(c.getName().lastIndexOf('.') + 1) + ".class"));
	}

	private static byte[] all(InputStream in) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		for (int n = in.read(buffer); n > 0; n = in.read(buffer)) {
			out.write(buffer, 0, n);
		}
		in.close();
		return out.toByteArray();
	}
}
