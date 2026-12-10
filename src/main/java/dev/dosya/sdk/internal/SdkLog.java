package dev.dosya.sdk.internal;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Logging through SLF4J when {@code slf4j-api} is on the classpath, and nothing otherwise.
 *
 * <p>{@code slf4j-api} is an optional dependency, so applications that do not ship it must
 * still be able to build a client. Every SLF4J reference lives in {@link Slf4j}, a class the
 * JVM only loads after {@code org.slf4j.LoggerFactory} was found.
 *
 * <p>Internal to the SDK; not part of the public API.
 *
 * @since 0.3.0
 */
public final class SdkLog {

    private static final boolean SLF4J_PRESENT = slf4jPresent();

    /**
     * Query parameters whose values are credentials or grants: the unlock token ({@code ut})
     * and anything that looks like a token, signature or credential.
     */
    private static final Pattern SECRET_QUERY = Pattern.compile(
            "([?&](?:ut|[^=&#]*(?:token|signature|credential|secret|password|key)[^=&#]*)=)[^&#]*",
            Pattern.CASE_INSENSITIVE);

    private final Object delegate;

    private SdkLog(Class<?> owner) {
        this.delegate = SLF4J_PRESENT ? Slf4j.logger(owner) : null;
    }

    public static SdkLog forClass(Class<?> owner) {
        return new SdkLog(owner);
    }

    public void debug(String format, Object... args) {
        if (delegate != null) Slf4j.debug(delegate, format, args);
    }

    public void warn(String format, Object... args) {
        if (delegate != null) Slf4j.warn(delegate, format, args);
    }

    /**
     * A URL as it may appear in a log line: values of credential-like query parameters
     * ({@code ut}, {@code *token*}, {@code *signature*}, ...) are replaced with {@code ***}.
     */
    public static String redact(String url) {
        if (url == null || url.indexOf('?') < 0) return url;
        Matcher m = SECRET_QUERY.matcher(url);
        return m.find() ? m.replaceAll("$1***") : url;
    }

    private static boolean slf4jPresent() {
        try {
            Class.forName("org.slf4j.LoggerFactory", false, SdkLog.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** The only class that touches SLF4J types. */
    private static final class Slf4j {
        static Object logger(Class<?> owner) {
            return org.slf4j.LoggerFactory.getLogger(owner);
        }

        static void debug(Object logger, String format, Object... args) {
            ((org.slf4j.Logger) logger).debug(format, args);
        }

        static void warn(Object logger, String format, Object... args) {
            ((org.slf4j.Logger) logger).warn(format, args);
        }
    }
}
