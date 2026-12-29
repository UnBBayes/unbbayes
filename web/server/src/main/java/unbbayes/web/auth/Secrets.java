package unbbayes.web.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Random values that open something for whoever has them (a guest cookie, a share link), and the hash of one, which is
 * all the server keeps. With 256 random bits nobody can guess a value from its hash, so a plain SHA-256 is enough.
 */
public final class Secrets {

	/** 32 bytes in base64url without padding; anything else was not made here. */
	private static final Pattern FORM = Pattern.compile("[A-Za-z0-9_-]{43}");

	private static final SecureRandom RANDOM = new SecureRandom();

	private Secrets() {
	}

	/** A new value: 256 random bits in base64url, safe in a cookie and in a URL. */
	public static String random() {
		byte[] bits = new byte[32];
		RANDOM.nextBytes(bits);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bits);
	}

	/** Whether a value has the form of one made by {@link #random()}. */
	public static boolean isWellFormed(String value) {
		return value != null && FORM.matcher(value).matches();
	}

	/** The SHA-256 of a value, in hex. */
	public static String hash(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
