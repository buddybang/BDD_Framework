package com.automation.framework.core;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Reads the YAML files under src/test/resources (settings, locators, test data). */
public final class Yaml {

    private Yaml() {
    }

    /** The file as a map, or null when it does not exist. */
    public static Map<String, Object> read(String resource) {
        URL url = classLoader().getResource(resource);
        if (url == null) {
            return null;
        }
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        org.yaml.snakeyaml.Yaml yaml = new org.yaml.snakeyaml.Yaml(new SafeConstructor(options));
        try (InputStream in = url.openStream(); Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            Object loaded = yaml.load(reader);
            if (loaded == null) {
                return new LinkedHashMap<>();
            }
            if (!(loaded instanceof Map)) {
                throw Problem.setup(resource + " must contain 'name: value' lines, but it does not.");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) loaded;
            return map;
        } catch (YAMLException e) {
            throw Problem.setup("src/test/resources/" + resource + " cannot be read: " + e.getMessage()
                    + "\nTip: put a value in double quotes if it contains ': ' or ' #'.", e);
        } catch (IOException e) {
            throw Problem.setup("src/test/resources/" + resource + " cannot be opened: " + e.getMessage(), e);
        }
    }

    /** Names (without .yaml / .yml) of the files in a resources folder, sorted. */
    public static List<String> fileNames(String folder) {
        URL url = classLoader().getResource(folder);
        if (url == null) {
            return Collections.emptyList();
        }
        try (Stream<Path> files = Files.list(Paths.get(url.toURI()))) {
            List<String> names = new ArrayList<>();
            files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".yaml") || n.endsWith(".yml"))
                    .sorted()
                    .forEach(names::add);
            return names;
        } catch (IOException | URISyntaxException e) {
            throw Problem.setup("cannot list the files in src/test/resources/" + folder + ": " + e.getMessage(), e);
        }
    }

    /** Follows a dotted path ("mobile.android") through nested maps; null when any part is missing. */
    public static Object at(Map<String, Object> root, String dottedPath) {
        Object current = root;
        for (String part : dottedPath.split("\\.")) {
            if (!(current instanceof Map)) {
                return null;
            }
            current = getIgnoreCase((Map<?, ?>) current, part);
        }
        return current;
    }

    static Object getIgnoreCase(Map<?, ?> map, String key) {
        if (map.containsKey(key)) {
            return map.get(key);
        }
        for (Map.Entry<?, ?> e : map.entrySet()) {
            if (String.valueOf(e.getKey()).trim().equalsIgnoreCase(key.trim())) {
                return e.getValue();
            }
        }
        return null;
    }

    private static ClassLoader classLoader() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        return cl != null ? cl : Yaml.class.getClassLoader();
    }
}
