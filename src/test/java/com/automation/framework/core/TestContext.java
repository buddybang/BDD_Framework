package com.automation.framework.core;

import io.appium.java_client.AppiumDriver;
import io.cucumber.java.Scenario;
import org.openqa.selenium.WebDriver;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything one scenario owns: its browser, its mobile app session, its test data and remembered values.
 * Cucumber creates a new one for every scenario and gives the same one to all step classes of that
 * scenario, so scenarios running in parallel never share anything. Nothing here is static.
 *
 * A scenario can use both platforms (e.g. maker on the mobile app, checker on the web):
 * "Given I use the mobile app" / "Given I use the web browser" switch between them.
 */
public class TestContext {

    private final Settings settings = Settings.get();
    private final TestData data = new TestData(settings.environment());
    private Scenario scenario;
    private Platform platform = Platform.WEB;
    private String currentPage;
    private WebDriver browser;
    private AppiumDriver app;

    public void begin(Scenario scenario) {
        this.scenario = scenario;
        boolean mobile = scenario.getSourceTagNames().stream().anyMatch(t -> t.equalsIgnoreCase("@mobile"));
        this.platform = mobile ? Platform.MOBILE : Platform.WEB;
    }

    public Settings settings() {
        return settings;
    }

    public TestData data() {
        return data;
    }

    public Platform platform() {
        return platform;
    }

    public boolean onMobile() {
        return platform == Platform.MOBILE;
    }

    public void use(Platform newPlatform) {
        if (newPlatform != platform) {
            platform = newPlatform;
            currentPage = null;
        }
    }

    public String currentPage() {
        return currentPage;
    }

    public void setCurrentPage(String page) {
        this.currentPage = page;
    }

    /** The browser or app of the current platform; started the first time it is needed. */
    public WebDriver driver() {
        return onMobile() ? app() : browser();
    }

    public WebDriver browser() {
        if (browser == null) {
            browser = Drivers.startBrowser(settings);
            log("Started " + settings.browser() + (settings.headless() ? " (headless)" : ""));
        }
        return browser;
    }

    public AppiumDriver app() {
        if (app == null) {
            app = Drivers.startApp(settings);
            log("Started the " + settings.mobilePlatform() + " app via Appium at " + settings.appiumServer());
        }
        return app;
    }

    /** The driver of the current platform if it was started, otherwise null (nothing to screenshot). */
    public WebDriver startedDriver() {
        return onMobile() ? app : browser;
    }

    /** Writes a line into this scenario's section of the report. */
    public void log(String message) {
        if (scenario != null) {
            scenario.log(message);
        }
    }

    public void attach(byte[] data, String mediaType, String name) {
        if (scenario != null) {
            scenario.attach(data, mediaType, name);
        }
    }

    /** Closes the browser and the app. Returns the problems, so the caller can report them. */
    public List<String> closeAll() {
        List<String> problems = new ArrayList<>();
        if (browser != null) {
            try {
                browser.quit();
            } catch (RuntimeException e) {
                problems.add("closing the browser: " + Drivers.firstLine(e.getMessage()));
            }
            browser = null;
        }
        if (app != null) {
            try {
                app.quit();
            } catch (RuntimeException e) {
                problems.add("closing the mobile app session: " + Drivers.firstLine(e.getMessage()));
            }
            app = null;
        }
        return problems;
    }
}
