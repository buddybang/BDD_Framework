package com.automation.framework.core;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;
import io.appium.java_client.ios.IOSDriver;
import io.appium.java_client.ios.options.XCUITestOptions;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.MutableCapabilities;
import org.openqa.selenium.SessionNotCreatedException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.chromium.ChromiumOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.remote.RemoteWebDriver;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.time.Duration;
import java.util.Map;

/**
 * Starts browsers (Selenium) and mobile apps (Appium) from settings.yaml.
 * Selenium downloads the right chromedriver / msedgedriver / geckodriver by itself.
 */
public final class Drivers {

    private Drivers() {
    }

    public static WebDriver startBrowser(Settings settings) {
        String browser = settings.browser();
        boolean headless = settings.headless();
        String size = settings.windowSize();
        MutableCapabilities options;
        switch (browser) {
            case "chrome" -> options = chromium(new ChromeOptions(), headless, size);
            case "edge" -> options = chromium(new EdgeOptions(), headless, size);
            case "firefox" -> {
                FirefoxOptions firefox = new FirefoxOptions();
                if (headless) {
                    firefox.addArguments("-headless");
                }
                options = firefox;
            }
            default -> throw Problem.setup("browser must be chrome, edge or firefox, but it is '" + browser + "'.");
        }
        WebDriver driver;
        try {
            String grid = settings.gridUrl();
            if (!grid.isEmpty()) {
                driver = new RemoteWebDriver(url(grid, "gridUrl"), options);
            } else if (options instanceof ChromeOptions chrome) {
                driver = new ChromeDriver(chrome);
            } else if (options instanceof EdgeOptions edge) {
                driver = new EdgeDriver(edge);
            } else {
                driver = new FirefoxDriver((FirefoxOptions) options);
            }
        } catch (WebDriverException e) {
            throw Problem.setup("the " + browser + " browser could not be started. Is " + browser
                    + " installed? Details: " + firstLine(e.getMessage()), e);
        }
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(90));
        if (!headless && size.equalsIgnoreCase("maximized")) {
            driver.manage().window().maximize();
        } else if (!headless || options instanceof FirefoxOptions) {
            int[] wh = widthHeight(size);
            driver.manage().window().setSize(new Dimension(wh[0], wh[1]));
        }
        return driver;
    }

    private static MutableCapabilities chromium(ChromiumOptions<?> options, boolean headless, String size) {
        if (headless) {
            int[] wh = widthHeight(size);
            options.addArguments("--headless=new", "--window-size=" + wh[0] + "," + wh[1]);
        }
        options.addArguments("--disable-notifications", "--disable-search-engine-choice-screen");
        return options;
    }

    /** "1920x1080" -> {1920, 1080}; "maximized" (used when headless) -> 1920x1080. */
    private static int[] widthHeight(String size) {
        if (size.equalsIgnoreCase("maximized")) {
            return new int[]{1920, 1080};
        }
        String[] parts = size.toLowerCase().split("x");
        try {
            return new int[]{Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
        } catch (RuntimeException e) {
            throw Problem.setup("windowSize must be 'maximized' or like 1920x1080, but it is '" + size + "'.");
        }
    }

    public static AppiumDriver startApp(Settings settings) {
        String os = settings.mobilePlatform();
        String server = settings.appiumServer();
        MutableCapabilities options = os.equals("ios") ? new XCUITestOptions() : new UiAutomator2Options();
        for (Map.Entry<String, Object> cap : settings.mobileCapabilities().entrySet()) {
            options.setCapability(cap.getKey(), cap.getValue());
        }
        try {
            AppiumDriver driver = os.equals("ios")
                    ? new IOSDriver(url(server, "mobile.appiumServer"), options)
                    : new AndroidDriver(url(server, "mobile.appiumServer"), options);
            driver.manage().timeouts().implicitlyWait(Duration.ZERO);
            return driver;
        } catch (SessionNotCreatedException e) {
            throw Problem.setup("Appium at " + server + " could not start the " + os + " app. Check the device and the "
                    + "capabilities under 'mobile: " + os + ":' in settings.yaml. Details: " + firstLine(e.getMessage()), e);
        } catch (WebDriverException e) {
            throw Problem.setup("cannot reach Appium at " + server + ". Is the Appium server running "
                    + "(command: appium) and the device / emulator connected? Details: " + firstLine(e.getMessage()), e);
        }
    }

    private static URL url(String value, String setting) {
        try {
            return URI.create(value).toURL();
        } catch (IllegalArgumentException | MalformedURLException e) {
            throw Problem.setup(setting + " '" + value + "' is not a valid URL.", e);
        }
    }

    static String firstLine(String message) {
        if (message == null) {
            return "(no details)";
        }
        int nl = message.indexOf('\n');
        return nl < 0 ? message : message.substring(0, nl);
    }
}
