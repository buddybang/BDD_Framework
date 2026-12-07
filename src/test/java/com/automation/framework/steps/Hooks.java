package com.automation.framework.steps;

import com.automation.framework.core.Settings;
import com.automation.framework.core.TestContext;
import com.automation.framework.core.Ui;
import io.cucumber.java.After;
import io.cucumber.java.AfterStep;
import io.cucumber.java.Before;
import io.cucumber.java.BeforeAll;
import io.cucumber.java.Scenario;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * What happens around every scenario:
 *  - before: decide web or mobile (tag @mobile), nothing is started until a step needs it
 *  - after each step: screenshot when the step failed (or after every step, if settings.yaml says so)
 *  - after: close the browser / app, even when the scenario failed
 */
public class Hooks {

    private final TestContext ctx;
    private final Ui ui;
    private boolean failureCaptured;

    public Hooks(TestContext ctx, Ui ui) {
        this.ctx = ctx;
        this.ui = ui;
    }

    /** Once per run: the "Environment" and "Categories" boxes of the Allure report. */
    @BeforeAll
    public static void describeRunForAllure() {
        Path results = Paths.get(System.getProperty("allure.results.directory", "target/allure-results"));
        Settings s = Settings.get();
        String environment = "Environment=" + s.environment() + "\n"
                + "Browser=" + s.browser() + (s.headless() ? " (headless)" : "") + "\n"
                + "Mobile.platform=" + s.mobilePlatform() + "\n"
                + "Appium.server=" + s.appiumServer() + "\n"
                + "Java=" + System.getProperty("java.version") + "\n"
                + "OS=" + System.getProperty("os.name") + "\n";
        try {
            Files.createDirectories(results);
            Files.writeString(results.resolve("environment.properties"), environment, StandardCharsets.UTF_8);
            try (InputStream categories = Hooks.class.getResourceAsStream("/allure/categories.json")) {
                if (categories != null) {
                    Files.copy(categories, results.resolve("categories.json"), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write the Allure run description into " + results, e);
        }
    }

    @Before(order = 0)
    public void start(Scenario scenario) {
        ctx.begin(scenario);
    }

    @AfterStep
    public void screenshotAfterStep(Scenario scenario) {
        boolean failedNow = scenario.isFailed() && !failureCaptured;
        if (!failedNow && !ctx.settings().screenshotEveryStep()) {
            return;
        }
        failureCaptured |= failedNow;
        try {
            byte[] png = ui.screenshot();
            if (png != null) {
                ctx.attach(png, "image/png", failedNow ? "Screen when the step failed" : "Screen after the step");
            }
        } catch (RuntimeException e) {
            ctx.log("A screenshot could not be taken: " + e.getMessage());
        }
    }

    @After(order = 0)
    public void finish(Scenario scenario) {
        if (!ctx.data().remembered().isEmpty()) {
            ctx.log("Values remembered in this scenario: " + ctx.data().remembered());
        }
        List<String> problems = ctx.closeAll();
        if (!problems.isEmpty()) {
            ctx.log("Problems while closing: " + problems);
        }
    }
}
