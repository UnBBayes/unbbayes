package utils;

/**
 * Child program for {@link ProcessRunnerTest}: prints its arguments, then many lines to standard
 * output and standard error (far more than a pipe buffer), then exits with code 0, or with the code
 * given by "-exit N".
 */
public class BigOutputChild {
	public static void main(String[] args) {
		int lines = 100000;
		int exit = 0;
		for (int i = 0; i < args.length; i++) {
			System.out.println("arg[" + i + "]=" + args[i]);
			if (args[i].equals("-n") && i + 1 < args.length) {
				lines = Integer.parseInt(args[i + 1]);
			} else if (args[i].equals("-exit") && i + 1 < args.length) {
				exit = Integer.parseInt(args[i + 1]);
			}
		}
		for (int i = 0; i < lines; i++) {
			System.out.println("out line " + i + " ..............................");
			System.err.println("err line " + i + " ..............................");
		}
		System.out.flush();
		System.err.flush();
		System.exit(exit);
	}
}
