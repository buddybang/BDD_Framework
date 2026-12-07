package com.automation.framework.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The element names used in feature files, and how to find them.
 *
 * One file per page / screen:  src/test/resources/locators/web/Login.yaml
 *                              src/test/resources/locators/mobile/Login.yaml
 * plus Common.yaml in each folder for things on every page (menu, logout, ...).
 *
 * Web file:                         Mobile file:
 *   Username: id=username             Username:
 *   Login:    xpath=//button[...]       android: id=com.bank:id/user
 *   Search:                             ios:     accessibility=username
 *     - id=search                     Login: text=Login        (one locator for both)
 *     - css=input[name=q]             (a list = alternatives, tried in order)
 *
 * An element is looked up on the current page ("I am on the ... page"), then in Common.yaml,
 * then on every page (if exactly one page has it).
 */
public final class Locators {

    private static final String ROOT = "locators/";
    private static final Map<Platform, Map<String, Page>> PAGES = new ConcurrentHashMap<>();

    private Locators() {
    }

    /** A found element: its name, the page it came from, the file to fix, and its locators in order. */
    public record Entry(String element, String page, String file, List<String> locators) {
    }

    private record Page(String name, String file, Map<String, Object> elements, List<String> names) {
    }

    public static Entry find(Platform platform, String mobileOs, String currentPage, String element) {
        Map<String, Page> pages = pages(platform);
        String folder = "src/test/resources/" + ROOT + platform.folder() + "/";

        Page current = null;
        if (currentPage != null) {
            current = pages.get(pageKey(currentPage));
            if (current == null) {
                throw Problem.setup("there is no " + platform.folder() + " page called '" + currentPage + "'. Create "
                        + folder + currentPage + ".yaml, or use one of: " + pageNames(pages));
            }
            Entry entry = entry(current, element, platform, mobileOs);
            if (entry != null) {
                return entry;
            }
        }
        Page common = pages.get("common");
        Entry fromCommon = common == null ? null : entry(common, element, platform, mobileOs);
        if (fromCommon != null) {
            return fromCommon;
        }
        List<Entry> everywhere = new ArrayList<>();
        for (Page page : pages.values()) {
            Entry e = entry(page, element, platform, mobileOs);
            if (e != null) {
                everywhere.add(e);
            }
        }
        if (everywhere.size() == 1) {
            return everywhere.get(0);
        }
        if (everywhere.size() > 1) {
            throw Problem.setup("'" + element + "' is on several pages: "
                    + everywhere.stream().map(Entry::page).toList()
                    + ". Say which one first, e.g.  Given I am on the \"" + everywhere.get(0).page() + "\" page");
        }
        if (current == null) {
            throw Problem.setup("there is no element called '" + element + "' on any " + platform.folder()
                    + " page (" + pageNames(pages) + ").\nAdd it to the page's file in " + folder
                    + " like:   " + element + ": id=...");
        }
        throw Problem.setup("there is no element called '" + element + "' on page '" + current.name()
                + "' or in Common.yaml.\nKnown on '" + current.name() + "': " + current.names()
                + "\nAdd it to " + current.file() + " like:   " + element + ": id=...");
    }

    private static Entry entry(Page page, String element, Platform platform, String mobileOs) {
        Object value = page.elements().get(elementKey(element));
        if (value == null) {
            return null;
        }
        Object forThisPlatform = value;
        if (value instanceof Map<?, ?> perOs) {
            if (platform == Platform.WEB) {
                throw Problem.setup("'" + element + "' in " + page.file() + " has android/ios parts, but web pages "
                        + "need a single locator like:  " + element + ": id=...");
            }
            forThisPlatform = Yaml.getIgnoreCase(perOs, mobileOs);
            if (forThisPlatform == null) {
                throw Problem.setup("'" + element + "' in " + page.file() + " has no '" + mobileOs + ":' locator.");
            }
        }
        List<String> locators = new ArrayList<>();
        if (forThisPlatform instanceof List<?> list) {
            list.forEach(item -> locators.add(String.valueOf(item).trim()));
        } else {
            locators.add(String.valueOf(forThisPlatform).trim());
        }
        locators.removeIf(String::isEmpty);
        if (locators.isEmpty()) {
            throw Problem.setup("'" + element + "' in " + page.file() + " has no locator.");
        }
        return new Entry(element, page.name(), page.file(), locators);
    }

    /** All pages of a platform, keyed by simplified page name. Read once, then shared (read-only). */
    private static Map<String, Page> pages(Platform platform) {
        return PAGES.computeIfAbsent(platform, p -> {
            String folder = ROOT + p.folder();
            Map<String, Page> pages = new LinkedHashMap<>();
            for (String fileName : Yaml.fileNames(folder)) {
                String pageName = fileName.replaceFirst("\\.ya?ml$", "");
                String file = "src/test/resources/" + folder + "/" + fileName;
                Map<String, Object> elements = new LinkedHashMap<>();
                List<String> names = new ArrayList<>();
                Yaml.read(folder + "/" + fileName).forEach((name, locator) -> {
                    if (elements.put(elementKey(String.valueOf(name)), locator) != null) {
                        throw Problem.setup("'" + name + "' appears twice in " + file + " (names are not case sensitive).");
                    }
                    names.add(String.valueOf(name));
                });
                if (pages.put(pageKey(pageName), new Page(pageName, file, elements, names)) != null) {
                    throw Problem.setup("two files in src/test/resources/" + folder + " are both called '" + pageName + "'.");
                }
            }
            return pages;
        });
    }

    private static List<String> pageNames(Map<String, Page> pages) {
        return pages.values().stream().map(Page::name).toList();
    }

    /** "Login Page", "login", "LOGIN screen" all mean the file Login.yaml. */
    static String pageKey(String page) {
        return elementKey(page).replaceFirst("\\s+(page|screen)$", "");
    }

    static String elementKey(String name) {
        return name.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}
