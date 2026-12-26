import com.mojang.util.QueueLogAppender;
import org.apache.logging.log4j.*;
import org.apache.logging.log4j.core.impl.Log4jLogEvent;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.apache.logging.log4j.message.SimpleMessage;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.*;

public final class LayoutProbe {
    static void require(boolean value, String message) { if(!value) throw new AssertionError(message); }
    static Log4jLogEvent event(String message, Throwable failure) {
        return new Log4jLogEvent("probe", null, LayoutProbe.class.getName(), Level.INFO, new SimpleMessage(message), failure);
    }
    public static void main(String[] args) throws Exception {
        var defaults = PatternLayout.createLayout(null, null, null, null, null);
        var format = PatternLayout.createLayout("%level|%m", null, null, "UTF-8", "false");
        var message = event("LegacyCore - caf�", null);
        require(defaults.toSerializable(message).equals("LegacyCore - caf�" + System.lineSeparator()), "Default pattern changed");
        require(format.toSerializable(message).equals("INFO|LegacyCore - caf�"), "Explicit pattern changed");
        require(java.util.Arrays.equals(format.toByteArray(message), "INFO|LegacyCore - caf�".getBytes(StandardCharsets.UTF_8)), "Charset changed");
        require(defaults.toSerializable(event("exception", new IllegalStateException("LEGACYCORE_EXCEPTION"))).contains("LEGACYCORE_EXCEPTION"), "Exceptions default missing");
        require(!format.toSerializable(event("exception", new IllegalStateException("LEGACYCORE_EXCEPTION"))).contains("LEGACYCORE_EXCEPTION"), "Exceptions suppression failed");
        var queue = QueueLogAppender.createAppender("LegacyCoreProbe", "true", null, null, "LegacyCoreProbe");
        require(queue != null, "Queue creation failed");
        queue.append(message);
        require(QueueLogAppender.getNextLogEvent("LegacyCoreProbe").equals(defaults.toSerializable(message)), "Queue parity failed");
        System.out.println("LAYOUT DIGEST: " + Base64.getEncoder().encodeToString((defaults.toSerializable(message) + format.toSerializable(message)).getBytes(StandardCharsets.UTF_8)));
        LogManager.getLogger("probe").info("LEGACYCORE_CONFIG_PROBE");
        try (var executor=Executors.newVirtualThreadPerTaskExecutor()) {
            var result=executor.submit(() -> QueueLogAppender.getNextLogEvent("ServerGuiConsole"));
            String line;
            try {line=result.get(5, TimeUnit.SECONDS);} finally {result.cancel(true);}
            require(line != null && line.contains("LEGACYCORE_CONFIG_PROBE"), "Original config queue plugin missing");
        }
        if(args.length>0 && args[0].equals("modern")) {
            String literal="${sys:legacycore.probe.literal}";
            System.setProperty("legacycore.probe.literal", "MUST_NOT_EXPAND");
            require(defaults.toSerializable(event(literal, null)).contains(literal), "Message lookup expanded");
        }
        System.out.println("PASS: layout, exception policy, queue, original config");
    }
}
