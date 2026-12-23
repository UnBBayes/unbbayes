package unbbayes.ci.coverage;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.Arrays;
import java.util.List;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Adds a call to {@link CoverageAgent#testClassDone(Object)} at the start of {@code ForkingRunListener.testSetCompleted}, the
 * method through which a Surefire fork reports that a test class has finished.
 * It also makes {@code ProcessBuilder.start}, through which every other program is started ({@code Runtime.exec} included),
 * set the system property {@value #PROCESS_PROPERTY}. That call uses the JDK alone, because a JDK class cannot see this agent.
 * <p>
 * Loaded by {@link CoverageAgent} in a class loader of its own, together with ASM (the bytecode library).
 */
public final class SurefireHook implements ClassFileTransformer {

	/** Surefire's class, by version: 2.x, then 3.x. */
	static final List<String> LISTENERS = Arrays.asList("org/apache/maven/surefire/booter/ForkingRunListener",
			"org/apache/maven/surefire/api/booter/ForkingRunListener");
	private static final String METHOD = "testSetCompleted";
	/** Set once ProcessBuilder has its mark: the JVM ignores a transformer's failure, so {@link CoverageAgent} checks this. */
	static final String PROCESS_HOOKED = "unbbayes.ci.coverage.process-hooked";
	static final String PROCESS_BUILDER = "java/lang/ProcessBuilder";
	/** Set when the running test class starts another program; {@link CoverageAgent} reads and clears it. A constant, so it is copied into that class. */
	static final String PROCESS_PROPERTY = "unbbayes.ci.coverage.started-process";

	@Override
	public byte[] transform(ClassLoader loader, String className, Class<?> redefined, ProtectionDomain domain,
			byte[] bytes) {
		final boolean process = PROCESS_BUILDER.equals(className);
		if (!process && !LISTENERS.contains(className)) {
			return null; // unchanged
		}
		try {
			if (!process) {
				return addCall(bytes);
			}
			byte[] marked = markStart(bytes);
			System.setProperty(PROCESS_HOOKED, "true");
			return marked;
		} catch (Throwable t) {
			System.err.println(CoverageAgent.PREFIX + "warning: " + className + " is not as expected, the map from this JVM is incomplete: " + t);
			return null;
		}
	}

	/** Returns the class with the call added; fails when it has no such method. */
	static byte[] addCall(byte[] bytes) {
		return atStartOf(METHOD, "(L", bytes, new Code() {
			@Override
			public void add(MethodVisitor m) {
				m.visitVarInsn(Opcodes.ALOAD, 1); // the report entry
				m.visitMethodInsn(Opcodes.INVOKESTATIC, "unbbayes/ci/coverage/CoverageAgent", "testClassDone",
						"(Ljava/lang/Object;)V", false);
			}
		});
	}

	/** Returns ProcessBuilder with the property set at the start of every {@code start} method. */
	static byte[] markStart(byte[] bytes) {
		return atStartOf("start", "(", bytes, new Code() {
			@Override
			public void add(MethodVisitor m) {
				m.visitLdcInsn(PROCESS_PROPERTY);
				m.visitLdcInsn("true");
				m.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "setProperty",
						"(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", false);
				m.visitInsn(Opcodes.POP);
			}
		});
	}

	/** Instructions to add. */
	private interface Code {
		void add(MethodVisitor m);
	}

	private static byte[] atStartOf(final String methodName, final String descriptorStart, byte[] bytes, final Code code) {
		final boolean[] found = new boolean[1];
		ClassReader reader = new ClassReader(bytes);
		ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
		reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
			@Override
			public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
					String[] exceptions) {
				MethodVisitor method = super.visitMethod(access, name, descriptor, signature, exceptions);
				if (!methodName.equals(name) || !descriptor.startsWith(descriptorStart)) {
					return method;
				}
				found[0] = true;
				return new MethodVisitor(Opcodes.ASM9, method) {
					@Override
					public void visitCode() {
						super.visitCode();
						code.add(this);
					}
				};
			}
		}, 0);
		if (!found[0]) {
			throw new IllegalStateException("no method " + methodName);
		}
		return writer.toByteArray();
	}
}
