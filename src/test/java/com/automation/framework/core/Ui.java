package com.automation.framework.core;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.HasOnScreenKeyboard;
import io.appium.java_client.HidesKeyboard;
import io.appium.java_client.InteractsWithApps;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.nativekey.AndroidKey;
import io.appium.java_client.android.nativekey.KeyEvent;
import org.openqa.selenium.Alert;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.InvalidElementStateException;
import org.openqa.selenium.InvalidSelectorException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NotFoundException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.interactions.MoveTargetOutOfBoundsException;
import org.openqa.selenium.interactions.Pause;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.support.ui.Select;

import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Everything a step can do on a page or screen, for web and mobile alike.
 *
 * Every action waits by itself (up to waitSeconds in settings.yaml) for the element to be visible
 * and usable, and retries while the page is still changing. There are no fixed sleeps anywhere,
 * and every failure says what was expected, what was found and which file to fix.
 */
public class Ui {

    private static final Duration POLL = Duration.ofMillis(250);
    private static final int MAX_SWIPES = 10;

    private final TestContext ctx;
    private final Set<String> fallbackNoted = new HashSet<>();

    public Ui(TestContext ctx) {
        this.ctx = ctx;
    }

    // ------------------------------------------------------------------ opening

    public void openApplication(String application) {
        if (ctx.onMobile()) {
            String appId = ctx.settings().mobileAppId(application);
            ((InteractsWithApps) ctx.app()).activateApp(appId);
            ctx.log("Opened app " + appId);
        } else {
            goTo(ctx.settings().webUrl(application));
        }
    }

    public void goTo(String address) {
        requireWeb("opening a web address");
        String url = toUrl(address);
        ctx.browser().get(url);
        waitForPageLoad();
        ctx.log("Opened " + url);
    }

    public void refresh() {
        requireWeb("refreshing the page");
        ctx.browser().navigate().refresh();
        waitForPageLoad();
    }

    /** Full URLs are used as they are; anything else is a file under src/test/resources (e.g. the demo site). */
    private static String toUrl(String address) {
        if (address.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
            return address;
        }
        URL resource = Thread.currentThread().getContextClassLoader().getResource(address);
        if (resource == null) {
            throw Problem.setup("'" + address + "' is neither a full URL (https://...) nor a file under src/test/resources.");
        }
        try {
            return Paths.get(resource.toURI()).toUri().toString();
        } catch (URISyntaxException e) {
            throw Problem.setup("cannot open '" + address + "': " + e.getMessage(), e);
        }
    }

    private void waitForPageLoad() {
        Boolean loaded = tryFor(Duration.ofSeconds(90), () ->
                "complete".equals(((JavascriptExecutor) ctx.browser()).executeScript("return document.readyState"))
                        ? Boolean.TRUE : null).result;
        if (loaded == null) {
            throw new Problem("ELEMENT NOT FOUND: the page " + ctx.browser().getCurrentUrl() + " did not finish loading in 90 s.");
        }
    }

    // ------------------------------------------------------------------ actions

    public void click(String name) {
        act(target(name), "clicked", el -> {
            requireEnabled(el);
            el.click();
        });
    }

    public void type(String text, String name) {
        act(target(name), "typed into", el -> {
            el.clear();
            if (!ctx.onMobile() && !currentValue(el).isEmpty()) {
                el.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.DELETE);
            }
            el.sendKeys(text);
        });
    }

    public void clear(String name) {
        act(target(name), "cleared", WebElement::clear);
    }

    /** Native web drop-downs are selected directly; any other list is opened and the option clicked by its text. */
    public void select(String option, String name) {
        Target t = target(name);
        if (!ctx.onMobile() && "select".equalsIgnoreCase(visible(t).getTagName())) {
            Attempt<Boolean> a = tryFor(waitTime(), () -> {
                WebElement el = firstVisible(t);
                if (el == null) {
                    return null;
                }
                new Select(el).selectByVisibleText(option);
                return Boolean.TRUE;
            });
            if (a.result == null) {
                throw new Problem("CANNOT USE: '" + option + "' is not an option of '" + name + "'. Its options are: "
                        + optionsOf(t));
            }
            return;
        }
        click(name);
        clickText(option);
    }

    /** True for a native web drop-down (&lt;select&gt;). */
    public boolean isDropDown(String name) {
        return !ctx.onMobile() && "select".equalsIgnoreCase(visible(target(name)).getTagName());
    }

    public void clickText(String text) {
        act(textTarget(text, true), "clicked", el -> {
            requireEnabled(el);
            el.click();
        });
    }

    public void tick(String name, boolean wanted) {
        Target t = target(name);
        act(t, wanted ? "ticked" : "unticked", el -> {
            if (isTicked(el) != wanted) {
                requireEnabled(el);
                el.click();
            }
        });
        if (tryFor(waitTime(), () -> isTicked(visible(t)) == wanted ? Boolean.TRUE : null).result == null) {
            throw new Problem("CANNOT USE: '" + name + "' was clicked but did not become " + (wanted ? "ticked" : "unticked")
                    + ". Check that its locator in " + t.entry.file() + " points at the checkbox itself.");
        }
    }

    public void hover(String name) {
        requireWeb("hovering");
        act(target(name), "hovered over", el -> new Actions(ctx.browser()).moveToElement(el).perform());
    }

    public void pressKey(String key) {
        String constant = key.trim().toUpperCase().replace(' ', '_');
        if (ctx.onMobile()) {
            if (!(ctx.app() instanceof AndroidDriver android)) {
                throw Problem.notSupported("pressing keys works on Android only; on iOS tap the key on the keyboard instead.");
            }
            try {
                android.pressKey(new KeyEvent(AndroidKey.valueOf(constant)));
            } catch (IllegalArgumentException e) {
                throw Problem.setup("'" + key + "' is not an Android key. Examples: Enter, Back, Home, Tab, Del.");
            }
            return;
        }
        Keys k;
        try {
            k = Keys.valueOf(constant);
        } catch (IllegalArgumentException e) {
            throw Problem.setup("'" + key + "' is not a key name. Examples: Enter, Tab, Escape, Page Down, Arrow Down, F5.");
        }
        ctx.browser().switchTo().activeElement().sendKeys(k);
    }

    public void scrollTo(String name) {
        Target t = target(name);
        if (ctx.onMobile()) {
            for (int i = 0; i <= MAX_SWIPES; i++) {
                if (firstVisible(t) != null) {
                    return;
                }
                swipe("up");
            }
            throw notFound(t, "after " + MAX_SWIPES + " swipes");
        }
        Attempt<WebElement> a = tryFor(waitTime(), () -> firstPresent(t));
        if (a.result == null) {
            throw notFound(t, "within " + waitTime().toSeconds() + " s");
        }
        ((JavascriptExecutor) ctx.browser()).executeScript("arguments[0].scrollIntoView({block: 'center'});", a.result);
    }

    public void waitUntilVisible(String name) {
        visible(target(name));
    }

    public void waitUntilGone(String name) {
        Target t = target(name);
        if (tryFor(waitTime(), () -> firstVisible(t) == null ? Boolean.TRUE : null).result == null) {
            throw new Problem.CheckFailed("'" + name + "' was still shown after " + waitTime().toSeconds() + " s.");
        }
    }

    /** The text the element shows (for input boxes: what is typed in them). */
    public String textOf(String name) {
        Target t = target(name);
        Attempt<String> a = tryFor(waitTime(), () -> {
            WebElement el = firstVisible(t);
            return el == null ? null : shownText(el);
        });
        if (a.result == null) {
            throw notFound(t, "within " + waitTime().toSeconds() + " s");
        }
        return a.result;
    }

    // ------------------------------------------------------------------ frames, tabs, pop-ups

    public void switchToFrame(String name) {
        requireWeb("frames");
        Target t = target(name);
        act(t, "switched into", el -> ctx.browser().switchTo().frame(el));
    }

    public void switchToMainPage() {
        requireWeb("frames");
        ctx.browser().switchTo().defaultContent();
    }

    public void switchToNewTab() {
        requireWeb("tabs");
        WebDriver d = ctx.browser();
        String current = d.getWindowHandle();
        String other = tryFor(waitTime(), () -> d.getWindowHandles().stream()
                .filter(h -> !h.equals(current)).reduce((a, b) -> b).orElse(null)).result;
        if (other == null) {
            throw new Problem("ELEMENT NOT FOUND: no new tab or window opened within " + waitTime().toSeconds() + " s.");
        }
        d.switchTo().window(other);
        waitForPageLoad();
    }

    public void closeTab() {
        requireWeb("tabs");
        WebDriver d = ctx.browser();
        d.close();
        List<String> left = new ArrayList<>(d.getWindowHandles());
        if (left.isEmpty()) {
            throw new Problem("CANNOT USE: that was the last tab; nothing is open any more.");
        }
        d.switchTo().window(left.get(left.size() - 1));
    }

    public String popupText() {
        return popup().getText();
    }

    public void answerPopup(boolean accept) {
        Alert alert = popup();
        if (accept) {
            alert.accept();
        } else {
            alert.dismiss();
        }
    }

    private Alert popup() {
        Alert alert = tryFor(waitTime(), () -> ctx.driver().switchTo().alert()).result;
        if (alert == null) {
            throw new Problem("ELEMENT NOT FOUND: no pop-up message appeared within " + waitTime().toSeconds() + " s.");
        }
        return alert;
    }

    // ------------------------------------------------------------------ mobile only

    public void swipe(String direction) {
        requireMobile("swiping");
        AppiumDriver d = ctx.app();
        Dimension size = d.manage().window().getSize();
        int midX = size.width / 2;
        int midY = size.height / 2;
        int[] from;
        int[] to;
        switch (direction.trim().toLowerCase()) {
            case "up" -> { from = new int[]{midX, size.height * 3 / 4}; to = new int[]{midX, size.height / 4}; }
            case "down" -> { from = new int[]{midX, size.height / 4}; to = new int[]{midX, size.height * 3 / 4}; }
            case "left" -> { from = new int[]{size.width * 4 / 5, midY}; to = new int[]{size.width / 5, midY}; }
            case "right" -> { from = new int[]{size.width / 5, midY}; to = new int[]{size.width * 4 / 5, midY}; }
            default -> throw Problem.setup("swipe direction must be up, down, left or right, not '" + direction + "'.");
        }
        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
        Sequence swipe = new Sequence(finger, 0)
                .addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), from[0], from[1]))
                .addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()))
                .addAction(new Pause(finger, Duration.ofMillis(200)))
                .addAction(finger.createPointerMove(Duration.ofMillis(600), PointerInput.Origin.viewport(), to[0], to[1]))
                .addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
        d.perform(List.of(swipe));
    }

    public void hideKeyboard() {
        requireMobile("hiding the keyboard");
        AppiumDriver d = ctx.app();
        if (d instanceof HasOnScreenKeyboard k && !k.isKeyboardShown()) {
            return;
        }
        if (d instanceof HidesKeyboard h) {
            h.hideKeyboard();
        }
    }

    public void goBack() {
        ctx.driver().navigate().back();
    }

    // ------------------------------------------------------------------ checks (Then ...)

    public void shouldSee(String name) {
        Target t = target(name);
        if (tryFor(waitTime(), () -> firstVisible(t)).result == null) {
            throw new Problem.CheckFailed("'" + name + "' is not shown (waited " + waitTime().toSeconds() + " s). "
                    + "Tried " + t.entry.locators() + " from " + t.entry.file() + where());
        }
    }

    public void shouldNotSee(String name) {
        Target t = target(name);
        if (tryFor(waitTime(), () -> firstVisible(t) == null ? Boolean.TRUE : null).result == null) {
            throw new Problem.CheckFailed("'" + name + "' is shown, but it should not be (waited "
                    + waitTime().toSeconds() + " s for it to go).");
        }
    }

    public void shouldSeeText(String text) {
        if (tryFor(waitTime(), () -> firstVisible(textTarget(text, false))).result == null) {
            throw new Problem.CheckFailed("the text '" + text + "' is not shown anywhere (waited "
                    + waitTime().toSeconds() + " s)" + where());
        }
    }

    public void shouldNotSeeText(String text) {
        Target t = textTarget(text, false);
        if (tryFor(waitTime(), () -> firstVisible(t) == null ? Boolean.TRUE : null).result == null) {
            throw new Problem.CheckFailed("the text '" + text + "' is shown, but it should not be.");
        }
    }

    public void textShouldBe(String name, String expected, boolean exact) {
        Target t = target(name);
        String[] last = {null};
        Boolean ok = tryFor(waitTime(), () -> {
            WebElement el = firstVisible(t);
            if (el == null) {
                return null;
            }
            last[0] = shownText(el);
            boolean matches = exact ? last[0].equals(expected.trim()) : last[0].contains(expected.trim());
            return matches ? Boolean.TRUE : null;
        }).result;
        if (ok == null) {
            if (last[0] == null) {
                throw notFound(t, "within " + waitTime().toSeconds() + " s");
            }
            throw new Problem.CheckFailed("'" + name + "' should " + (exact ? "be" : "contain") + " '" + expected
                    + "' but it shows '" + last[0] + "'.");
        }
    }

    public void enabledShouldBe(String name, boolean wanted) {
        Target t = target(name);
        Boolean ok = tryFor(waitTime(), () -> {
            WebElement el = firstVisible(t);
            return el != null && el.isEnabled() == wanted ? Boolean.TRUE : null;
        }).result;
        if (ok == null) {
            visible(t);
            throw new Problem.CheckFailed("'" + name + "' should be " + (wanted ? "enabled" : "disabled") + " but it is "
                    + (wanted ? "disabled" : "enabled") + ".");
        }
    }

    public void tickedShouldBe(String name, boolean wanted) {
        Target t = target(name);
        Boolean ok = tryFor(waitTime(), () -> {
            WebElement el = firstVisible(t);
            return el != null && isTicked(el) == wanted ? Boolean.TRUE : null;
        }).result;
        if (ok == null) {
            visible(t);
            throw new Problem.CheckFailed("'" + name + "' should be " + (wanted ? "ticked" : "unticked") + " but it is not.");
        }
    }

    public void titleShould(String expected, boolean exact) {
        requireWeb("page titles");
        String[] last = {""};
        Boolean ok = tryFor(waitTime(), () -> {
            last[0] = ctx.browser().getTitle();
            return (exact ? last[0].equals(expected) : last[0].contains(expected)) ? Boolean.TRUE : null;
        }).result;
        if (ok == null) {
            throw new Problem.CheckFailed("the page title should " + (exact ? "be" : "contain") + " '" + expected
                    + "' but it is '" + last[0] + "'.");
        }
    }

    public void urlShouldContain(String expected) {
        requireWeb("web addresses");
        String[] last = {""};
        Boolean ok = tryFor(waitTime(), () -> {
            last[0] = ctx.browser().getCurrentUrl();
            return last[0].contains(expected) ? Boolean.TRUE : null;
        }).result;
        if (ok == null) {
            throw new Problem.CheckFailed("the web address should contain '" + expected + "' but it is '" + last[0] + "'.");
        }
    }

    // ------------------------------------------------------------------ screenshots

    /** A PNG of the current browser / app, or null when nothing was started yet. */
    public byte[] screenshot() {
        WebDriver d = ctx.startedDriver();
        return d == null ? null : ((TakesScreenshot) d).getScreenshotAs(OutputType.BYTES);
    }

    // ------------------------------------------------------------------ finding elements

    private record Target(Locators.Entry entry, List<By> bys) {
    }

    private static final class Attempt<T> {
        T result;
        RuntimeException last;
    }

    private Target target(String name) {
        String os = ctx.settings().mobilePlatform();
        Locators.Entry entry = Locators.find(ctx.platform(), os, ctx.currentPage(), name);
        List<By> bys = entry.locators().stream().map(l -> LocatorParser.toBy(l, ctx.platform(), os, entry)).toList();
        return new Target(entry, bys);
    }

    private Target textTarget(String text, boolean exact) {
        String os = ctx.settings().mobilePlatform();
        String locator = (exact ? "text=" : "contains=") + text;
        Locators.Entry entry = new Locators.Entry("text '" + text + "'", "-", "(text on the screen)", List.of(locator));
        return new Target(entry, List.of(LocatorParser.toBy(locator, ctx.platform(), os, entry)));
    }

    private Duration waitTime() {
        return ctx.settings().waitTime();
    }

    /** Runs the attempt until it returns something (not null) or the time is up. Page-is-changing errors are retried. */
    private <T> Attempt<T> tryFor(Duration timeout, Supplier<T> attempt) {
        Attempt<T> a = new Attempt<>();
        long end = System.nanoTime() + timeout.toNanos();
        while (true) {
            try {
                a.result = attempt.get();
                a.last = null;
                if (a.result != null) {
                    return a;
                }
            } catch (StaleElementReferenceException | InvalidElementStateException | NotFoundException
                     | MoveTargetOutOfBoundsException e) {
                a.last = e;
            }
            if (System.nanoTime() > end) {
                return a;
            }
            try {
                Thread.sleep(POLL.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new Problem("The run was stopped.", e);
            }
        }
    }

    private void act(Target t, String doing, Consumer<WebElement> action) {
        Attempt<Boolean> a = tryFor(waitTime(), () -> {
            WebElement el = firstVisible(t);
            if (el == null) {
                return null;
            }
            action.accept(el);
            return Boolean.TRUE;
        });
        if (a.result == null) {
            if (a.last == null) {
                throw notFound(t, "within " + waitTime().toSeconds() + " s");
            }
            throw new Problem("CANNOT USE: '" + t.entry.element() + "' was found but could not be " + doing + " within "
                    + waitTime().toSeconds() + " s. Reason: " + Drivers.firstLine(a.last.getMessage()), a.last);
        }
    }

    private WebElement visible(Target t) {
        WebElement el = tryFor(waitTime(), () -> firstVisible(t)).result;
        if (el == null) {
            throw notFound(t, "within " + waitTime().toSeconds() + " s");
        }
        return el;
    }

    /** The first visible element matching the locators, trying them in the order written. */
    private WebElement firstVisible(Target t) {
        for (int i = 0; i < t.bys.size(); i++) {
            for (WebElement el : findAll(t, i)) {
                if (el.isDisplayed()) {
                    noteFallback(t, i);
                    return el;
                }
            }
        }
        return null;
    }

    private WebElement firstPresent(Target t) {
        for (int i = 0; i < t.bys.size(); i++) {
            List<WebElement> found = findAll(t, i);
            if (!found.isEmpty()) {
                noteFallback(t, i);
                return found.get(0);
            }
        }
        return null;
    }

    private List<WebElement> findAll(Target t, int index) {
        try {
            return ctx.driver().findElements(t.bys.get(index));
        } catch (InvalidSelectorException e) {
            throw Problem.setup("the locator '" + t.entry.locators().get(index) + "' of '" + t.entry.element() + "' in "
                    + t.entry.file() + " is not valid: " + Drivers.firstLine(e.getMessage()), e);
        }
    }

    /** When the first locator no longer works but a later one does, say so once, so the file can be fixed. */
    private void noteFallback(Target t, int index) {
        if (index > 0 && fallbackNoted.add(t.entry.file() + "|" + t.entry.element())) {
            ctx.log("Note: '" + t.entry.element() + "' was found by its locator no. " + (index + 1) + " ("
                    + t.entry.locators().get(index) + "); the earlier ones in " + t.entry.file() + " found nothing.");
        }
    }

    private Problem notFound(Target t, String waited) {
        return new Problem("ELEMENT NOT FOUND: '" + t.entry.element() + "' (page " + t.entry.page() + ") did not appear "
                + waited + ".\nTried: " + t.entry.locators() + "\nIf the screen was right, fix the locator in "
                + t.entry.file() + "." + where());
    }

    private String where() {
        if (ctx.onMobile()) {
            return "";
        }
        try {
            return "\nThe browser was at: " + ctx.browser().getCurrentUrl();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private List<String> optionsOf(Target t) {
        WebElement el = firstVisible(t);
        if (el == null) {
            return List.of();
        }
        return new Select(el).getOptions().stream().map(o -> o.getText().trim()).toList();
    }

    private String shownText(WebElement el) {
        String text = el.getText() == null ? "" : el.getText().trim();
        if (text.isEmpty() && !ctx.onMobile()) {
            text = currentValue(el).trim();
        }
        return text;
    }

    private static String currentValue(WebElement el) {
        String value = el.getDomProperty("value");
        return value == null ? "" : value;
    }

    private boolean isTicked(WebElement el) {
        if (!ctx.onMobile()) {
            return el.isSelected();
        }
        if (ctx.settings().mobilePlatform().equals("ios")) {
            String value = el.getAttribute("value");
            return "1".equals(value) || "true".equalsIgnoreCase(value);
        }
        return "true".equalsIgnoreCase(el.getAttribute("checked"));
    }

    private static void requireEnabled(WebElement el) {
        if (!el.isEnabled()) {
            throw new InvalidElementStateException("it is disabled");
        }
    }

    private void requireWeb(String what) {
        if (ctx.onMobile()) {
            throw Problem.notSupported(what + " is for the web browser, but this step runs on the mobile app. "
                    + "Add 'Given I use the web browser' first if the scenario uses both.");
        }
    }

    private void requireMobile(String what) {
        if (!ctx.onMobile()) {
            throw Problem.notSupported(what + " is for the mobile app, but this step runs in the web browser. "
                    + "Tag the scenario @mobile or add 'Given I use the mobile app' first.");
        }
    }
}
