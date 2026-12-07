package com.automation.framework.core;

import io.appium.java_client.AppiumBy;
import org.openqa.selenium.By;

/**
 * Turns a locator written in a locators file into a Selenium / Appium "By".
 *
 *   id=username          name=user           css=#login .btn       xpath=//button[@id='go']
 *   text=Log in          (exact visible text)                       contains=Welcome  (part of the text)
 *   link=Forgot password (web link text)     class=android.widget.Button
 *   accessibility=login  (mobile accessibility id / content-desc)
 *   uiautomator=new UiSelector().text("OK")  predicate=label == 'OK'   classchain=**&#47;XCUIElementTypeButton
 * A locator that starts with / or ( is taken as xpath.
 */
public final class LocatorParser {

    private LocatorParser() {
    }

    public static By toBy(String locator, Platform platform, String mobileOs, Locators.Entry entry) {
        String trimmed = locator.trim();
        if (trimmed.startsWith("/") || trimmed.startsWith("(")) {
            return By.xpath(trimmed);
        }
        int eq = trimmed.indexOf('=');
        if (eq <= 0) {
            throw unknown(locator, entry);
        }
        String type = trimmed.substring(0, eq).trim().toLowerCase().replace(" ", "").replace("_", "");
        String value = trimmed.substring(eq + 1).trim();
        boolean mobile = platform == Platform.MOBILE;
        boolean ios = mobile && mobileOs.equals("ios");
        switch (type) {
            case "id":
                return mobile ? AppiumBy.id(value) : By.id(value);
            case "name":
                return mobile ? AppiumBy.name(value) : By.name(value);
            case "css":
                return By.cssSelector(value);
            case "xpath":
                return By.xpath(value);
            case "class":
            case "classname":
                return mobile ? AppiumBy.className(value) : By.className(value);
            case "link":
            case "linktext":
                return By.linkText(value);
            case "text":
                return By.xpath(textXpath(value, true, mobile, ios));
            case "contains":
            case "partialtext":
                return By.xpath(textXpath(value, false, mobile, ios));
            case "accessibility":
            case "accessibilityid":
            case "aid":
                return AppiumBy.accessibilityId(value);
            case "uiautomator":
                return AppiumBy.androidUIAutomator(value);
            case "predicate":
                return AppiumBy.iOSNsPredicateString(value);
            case "classchain":
                return AppiumBy.iOSClassChain(value);
            default:
                throw unknown(locator, entry);
        }
    }

    /** An xpath for "the element showing this text"; the innermost one, so a span inside a button is not counted twice. */
    static String textXpath(String text, boolean exact, boolean mobile, boolean ios) {
        String t = literal(text);
        if (mobile) {
            String[] attributes = ios ? new String[]{"@label", "@name", "@value"} : new String[]{"@text", "@content-desc"};
            StringBuilder condition = new StringBuilder();
            for (String attribute : attributes) {
                if (condition.length() > 0) {
                    condition.append(" or ");
                }
                condition.append(exact ? attribute + "=" + t : "contains(" + attribute + "," + t + ")");
            }
            return "//*[" + condition + "]";
        }
        String own = exact ? "normalize-space(.)=" + t : "contains(normalize-space(.)," + t + ")";
        String button = exact ? "@value=" + t : "contains(@value," + t + ")";
        return "//*[" + own + "][not(.//*[" + own + "])] | //input[@type='submit' or @type='button'][" + button + "]";
    }

    /** Writes any text as an xpath string, even when it contains both ' and ". */
    static String literal(String text) {
        if (!text.contains("'")) {
            return "'" + text + "'";
        }
        if (!text.contains("\"")) {
            return "\"" + text + "\"";
        }
        return "concat('" + text.replace("'", "',\"'\",'") + "')";
    }

    private static Problem unknown(String locator, Locators.Entry entry) {
        String where = entry == null ? "" : " ('" + entry.element() + "' in " + entry.file() + ")";
        return Problem.setup("'" + locator + "'" + where + " is not a locator I understand. Start it with one of: "
                + "id= name= css= xpath= text= contains= link= class= accessibility= uiautomator= predicate= classchain=");
    }
}
