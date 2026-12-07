package com.automation.framework.core;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings from src/test/resources/config/settings.yaml.
 * Any setting can be changed for one run from the command line with the same name, e.g.
 *   mvn test -Denvironment=uat -Dbrowser=edge -Dheadless=true -Dmobile.platform=ios
 *
 * The URLs / app ids of the chosen environment come from config/environments/&lt;environment&gt;.yaml.
 * Read-only after loading, so it is safe to share between scenarios running in parallel.
 */
public final class Settings {

    private static final String FILE = "config/settings.yaml";
    private static volatile Settings instance;

    private final Map<String, Object> values;
    private final String environment;
    private final Map<String, Object> environmentFile;

    private Settings() {
        Map<String, Object> loaded = Yaml.read(FILE);
        if (loaded == null) {
            throw Problem.setup("src/test/resources/" + FILE + " is missing.");
        }
        values = loaded;
        environment = text("environment", "").trim();
        if (environment.isEmpty()) {
            throw Problem.setup("'environment' is not set in src/test/resources/" + FILE + ".");
        }
        String envFile = "config/environments/" + environment + ".yaml";
        Map<String, Object> env = Yaml.read(envFile);
        if (env == null) {
            throw Problem.setup("environment '" + environment + "' has no file src/test/resources/" + envFile
                    + ". Available environments: " + Yaml.fileNames("config/environments"));
        }
        environmentFile = env;
    }

    /** Loaded on first use; a broken settings file fails every scenario with the same clear message. */
    public static Settings get() {
        if (instance == null) {
            synchronized (Settings.class) {
                if (instance == null) {
                    instance = new Settings();
                }
            }
        }
        return instance;
    }

    /** A setting: the -D value from the command line if given, otherwise settings.yaml, otherwise the default. */
    public String text(String name, String defaultValue) {
        String fromCommandLine = System.getProperty(name);
        if (fromCommandLine != null && !fromCommandLine.isBlank()) {
            return fromCommandLine.trim();
        }
        Object value = Yaml.at(values, name);
        return value == null ? defaultValue : TestData.resolveFixed(String.valueOf(value));
    }

    public boolean flag(String name, boolean defaultValue) {
        String value = text(name, String.valueOf(defaultValue)).toLowerCase();
        return value.equals("true") || value.equals("yes") || value.equals("on");
    }

    public String environment() {
        return environment;
    }

    public String browser() {
        return text("browser", "chrome").toLowerCase();
    }

    public boolean headless() {
        return flag("headless", false);
    }

    public String windowSize() {
        return text("windowSize", "maximized");
    }

    public String gridUrl() {
        return text("gridUrl", "");
    }

    public Duration waitTime() {
        String value = text("waitSeconds", "15");
        try {
            return Duration.ofSeconds(Long.parseLong(value));
        } catch (NumberFormatException e) {
            throw Problem.setup("waitSeconds must be a whole number of seconds, but it is '" + value + "'.");
        }
    }

    public boolean screenshotEveryStep() {
        return text("screenshots", "on-failure").equalsIgnoreCase("every-step");
    }

    /** "android" or "ios". */
    public String mobilePlatform() {
        String os = text("mobile.platform", "android").toLowerCase();
        if (!os.equals("android") && !os.equals("ios")) {
            throw Problem.setup("mobile.platform must be android or ios, but it is '" + os + "'.");
        }
        return os;
    }

    public String appiumServer() {
        return text("mobile.appiumServer", "http://127.0.0.1:4723");
    }

    /** The capabilities under mobile.android / mobile.ios, with ${env:...} values filled in. */
    public Map<String, Object> mobileCapabilities() {
        Object caps = Yaml.at(values, "mobile." + mobilePlatform());
        Map<String, Object> result = new LinkedHashMap<>();
        if (caps instanceof Map) {
            ((Map<?, ?>) caps).forEach((k, v) -> {
                boolean empty = v == null || (v instanceof String s && s.isBlank());
                if (!empty) {
                    result.put(String.valueOf(k), resolveDeep(v));
                }
            });
        }
        return result;
    }

    /** URL of a web application in the current environment (relative paths point into src/test/resources). */
    public String webUrl(String application) {
        return lookup("web", application, "https://your-app-url");
    }

    /** App package (Android) / bundle id (iOS) of a mobile application in the current environment. */
    public String mobileAppId(String application) {
        return lookup("mobile", application, "com.your.app");
    }

    private String lookup(String section, String application, String example) {
        Object apps = Yaml.at(environmentFile, section);
        Object value = apps instanceof Map ? Yaml.getIgnoreCase((Map<?, ?>) apps, application) : null;
        if (value == null) {
            List<String> known = apps instanceof Map
                    ? ((Map<?, ?>) apps).keySet().stream().map(String::valueOf).toList()
                    : List.of();
            throw Problem.setup("there is no " + section + " application called '" + application + "' in "
                    + "src/test/resources/config/environments/" + environment + ".yaml. Known: " + known
                    + "\nAdd it under '" + section + ":' like:   " + application + ": " + example);
        }
        return TestData.resolveFixed(String.valueOf(value));
    }

    private static Object resolveDeep(Object value) {
        if (value instanceof String s) {
            return TestData.resolveFixed(s);
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((k, v) -> copy.put(String.valueOf(k), resolveDeep(v)));
            return copy;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(Settings::resolveDeep).toList();
        }
        return value;
    }
}
