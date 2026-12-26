package dev.legacycore.log4j;

import java.nio.charset.Charset;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.apache.logging.log4j.core.pattern.RegexReplacement;
import org.apache.logging.log4j.status.StatusLogger;

/** Implements the old overload's defaults using the modern builder; existing methods remain untouched. */
public final class LayoutBridge {
    public static PatternLayout create(String pattern, Configuration configuration, RegexReplacement replacement, String charsetName, String exceptions) {
        Charset charset = Charset.defaultCharset();
        if (charsetName != null) {
            if (Charset.isSupported(charsetName)) charset = Charset.forName(charsetName);
            else StatusLogger.getLogger().error("Unsupported layout charset {}; using {}", charsetName, charset);
        }
        return PatternLayout.newBuilder().setPattern(pattern == null ? "%m%n" : pattern)
            .setConfiguration(configuration).setRegexReplacement(replacement).setCharset(charset)
            .setAlwaysWriteExceptions(!"false".equalsIgnoreCase(exceptions)).build();
    }
}
