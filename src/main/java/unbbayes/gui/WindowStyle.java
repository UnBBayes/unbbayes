package unbbayes.gui;

/**
 * The start-up setting that chooses Core's window: today's ({@link #CLASSIC}) or the one of Core 5.0
 * ({@link #NEW}, docs/design/core-5.md, D10 and issue #2980). It is read from the {@code unbbayes.window}
 * system property, e.g. {@code -Dunbbayes.window=classic}; without it, or with any other value, the window is
 * {@link #NEW} (Rommel's decision on #1438, 31 December 2026).
 * <p>
 * The setting only decides what the program's own window looks like. The palette's colours and the shared
 * parts work with either value, because plug-ins use them too.
 * <p>
 * <b>Not yet public API:</b> it goes away once the classic window does.
 */
public enum WindowStyle {
	/** The window of UnBBayes 4.x. */
	CLASSIC,
	/** The window of Core 5.0, which opens unless the classic one is asked for. */
	NEW;

	/** System property that chooses the window: {@code new}, the default, or {@code classic}. */
	public static final String PROPERTY = "unbbayes.window";

	/** The window to use, from the {@link #PROPERTY} system property. */
	public static WindowStyle current() {
		return resolve(System.getProperty(PROPERTY));
	}

	/**
	 * Picks the window from the raw setting, ignoring case and spaces around it. No value, or an unknown one, means
	 * {@link #NEW}, so a typo never stops the application starting.
	 *
	 * @param value value of the {@link #PROPERTY} system property, may be null
	 * @return the window to use, never null
	 */
	static WindowStyle resolve(String value) {
		return value != null && CLASSIC.name().equalsIgnoreCase(value.trim()) ? CLASSIC : NEW;
	}
}
