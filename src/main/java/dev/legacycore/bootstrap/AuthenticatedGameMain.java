package dev.legacycore.bootstrap;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

/** Authenticated launch arguments are received only through the inherited stdin pipe. */
public final class AuthenticatedGameMain {
    public static void main(String[] args) throws Exception {
        var reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.US_ASCII));
        String name = reader.readLine(), uuid = reader.readLine(), token = reader.readLine();
        if (name == null || !name.matches("[A-Za-z0-9_]{3,16}") || uuid == null ||
                !uuid.matches("[0-9a-fA-F]{32}") || token == null ||
                !token.matches("[!-~]{1,16000}")) {
            throw new IllegalStateException("Missing or invalid authenticated session.");
        }
        // Fail closed on unexpected logging configuration: never enable a game file appender.
        var context = Class.forName("org.apache.logging.log4j.LogManager")
                .getMethod("getContext", boolean.class).invoke(null, false);
        var config = context.getClass().getMethod("getConfiguration").invoke(context);
        var appenders = (Map<?, ?>) config.getClass().getMethod("getAppenders").invoke(config);
        if (appenders.size() != 1 || !appenders.values().iterator().next().getClass().getName()
                .equals("org.apache.logging.log4j.core.appender.ConsoleAppender")) {
            throw new IllegalStateException("Authenticated logging configuration is not console-only.");
        }
        var arguments = new ArrayList<>(Arrays.asList(args));
        arguments.addAll(Arrays.asList("--username", name, "--uuid", uuid, "--accessToken", token, "--userType", "mojang"));
        Class.forName("net.minecraft.client.main.Main").getMethod("main", String[].class)
                .invoke(null, (Object) arguments.toArray(String[]::new));
    }
}
