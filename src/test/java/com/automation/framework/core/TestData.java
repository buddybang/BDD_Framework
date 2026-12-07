package com.automation.framework.core;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills in the ${...} placeholders that feature files may use in any quoted value:
 *
 *   ${customer.username}   a value from src/test/resources/testdata/&lt;environment&gt;.yaml
 *   ${reference}           a value remembered earlier in the same scenario ("I remember the text of ... as ...")
 *   ${env:BANK_PASSWORD}   an environment variable (or -DBANK_PASSWORD=...) - keep passwords out of files
 *   ${random:8}            8 random digits          ${randomText:5}  5 random letters
 *   ${today}               today as dd/MM/yyyy      ${today+3:yyyy-MM-dd}  3 days from now in another format
 *
 * One TestData per scenario: remembered values never leak into another scenario.
 */
public final class TestData {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");
    private static final Pattern TODAY = Pattern.compile("(?i)today([+-]\\d+)?(?::(.+))?");
    private static final Pattern SECRET = Pattern.compile("(?i).*(password|passwd|pwd|pin|secret|token|otp|apikey|accesskey).*");
    private static final Map<String, Map<String, Object>> FILES = new ConcurrentHashMap<>();

    private final String environment;
    private final Map<String, Object> file;
    private final Map<String, String> remembered = new LinkedHashMap<>();

    public TestData(String environment) {
        this.environment = environment;
        this.file = FILES.computeIfAbsent(environment, env -> {
            Map<String, Object> loaded = Yaml.read("testdata/" + env + ".yaml");
            return loaded == null ? Map.of() : loaded;
        });
    }

    /** Replaces every ${...} in the text. Text without placeholders comes back unchanged. */
    public String resolve(String text) {
        return replace(text, this::lookup, 0);
    }

    public void remember(String name, String value) {
        remembered.put(name.trim().toLowerCase(), value);
    }

    public Map<String, String> remembered() {
        return Map.copyOf(remembered);
    }

    /** True when the text uses a placeholder that looks like a password / PIN / token: the report then shows *****. */
    public static boolean isSecret(String text) {
        Matcher m = PLACEHOLDER.matcher(text == null ? "" : text);
        while (m.find()) {
            String key = m.group(1).trim();
            if (SECRET.matcher(key).matches() || key.toLowerCase().startsWith("env:")) {
                return true;
            }
        }
        return false;
    }

    /** Only the placeholders that do not need a scenario: env, random, today. Used for settings files. */
    public static String resolveFixed(String text) {
        return replace(text, key -> {
            String value = fixed(key);
            if (value == null) {
                throw Problem.setup("'${" + key + "}' cannot be used in settings files; only ${env:NAME}, "
                        + "${random...} and ${today...} work there.");
            }
            return value;
        }, 0);
    }

    private String lookup(String key) {
        String fixed = fixed(key);
        if (fixed != null) {
            return fixed;
        }
        String rememberedValue = remembered.get(key.trim().toLowerCase());
        if (rememberedValue != null) {
            return rememberedValue;
        }
        Object fromFile = Yaml.at(file, key.trim());
        if (fromFile != null && !(fromFile instanceof Map)) {
            return String.valueOf(fromFile);
        }
        throw Problem.setup("no test data called '" + key + "'. It is not in src/test/resources/testdata/"
                + environment + ".yaml and was not remembered earlier in this scenario"
                + (remembered.isEmpty() ? "." : " (remembered so far: " + remembered.keySet() + ")."));
    }

    private static String fixed(String rawKey) {
        String key = rawKey.trim();
        String lower = key.toLowerCase();
        if (lower.startsWith("env:")) {
            String name = key.substring(4).trim();
            String value = System.getProperty(name, System.getenv(name));
            if (value == null) {
                throw Problem.setup("the environment variable '" + name + "' is not set. Set it on this machine "
                        + "(or pass -D" + name + "=...) before running.");
            }
            return value;
        }
        if (lower.equals("random") || lower.startsWith("random:")) {
            return randomChars("0123456789", count(key, 6));
        }
        if (lower.startsWith("randomtext")) {
            return randomChars("ABCDEFGHIJKLMNOPQRSTUVWXYZ", count(key, 6));
        }
        Matcher today = TODAY.matcher(key);
        if (today.matches()) {
            LocalDate date = LocalDate.now().plusDays(today.group(1) == null ? 0 : Long.parseLong(today.group(1)));
            String pattern = today.group(2) == null ? "dd/MM/yyyy" : today.group(2).trim();
            try {
                return date.format(DateTimeFormatter.ofPattern(pattern));
            } catch (IllegalArgumentException e) {
                throw Problem.setup("'" + pattern + "' is not a date format. Examples: dd/MM/yyyy, yyyy-MM-dd, dd-MMM-yyyy.");
            }
        }
        return null;
    }

    private static int count(String key, int defaultCount) {
        int colon = key.indexOf(':');
        if (colon < 0) {
            return defaultCount;
        }
        try {
            return Integer.parseInt(key.substring(colon + 1).trim());
        } catch (NumberFormatException e) {
            throw Problem.setup("'${" + key + "}' needs a number after the colon, e.g. ${random:8}.");
        }
    }

    private static String randomChars(String alphabet, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append(alphabet.charAt(ThreadLocalRandom.current().nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    private interface Lookup {
        String value(String key);
    }

    private static String replace(String text, Lookup lookup, int depth) {
        if (text == null || !text.contains("${")) {
            return text;
        }
        if (depth > 10) {
            throw Problem.setup("'" + text + "' refers to itself through ${...} placeholders.");
        }
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = replace(lookup.value(m.group(1)), lookup, depth + 1);
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }
}
