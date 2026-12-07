package com.automation.framework.core;

/**
 * Every error the framework raises on purpose is a Problem with a plain-English message
 * that says what went wrong and which file to look at.
 *
 * The first word of the message is the kind of problem; the Allure report groups failures by it
 * (see src/test/resources/allure/categories.json):
 *   SETUP PROBLEM     - a settings / locator / test data file is missing or wrong
 *   ELEMENT NOT FOUND - an element did not appear in time
 *   CANNOT USE        - the element was there but could not be clicked / typed into
 *   NOT SUPPORTED     - the step does not work on this platform (web or mobile)
 *
 * Checks ("Then ... should ...") that do not hold throw {@link CheckFailed} instead.
 */
public class Problem extends RuntimeException {

    public Problem(String message) {
        super(message);
    }

    public Problem(String message, Throwable cause) {
        super(message, cause);
    }

    public static Problem setup(String message) {
        return new Problem("SETUP PROBLEM: " + message);
    }

    public static Problem setup(String message, Throwable cause) {
        return new Problem("SETUP PROBLEM: " + message, cause);
    }

    public static Problem notSupported(String message) {
        return new Problem("NOT SUPPORTED: " + message);
    }

    /** A "Then ..." check that did not hold. Allure shows these as FAILED (the application is wrong). */
    public static class CheckFailed extends AssertionError {
        public CheckFailed(String message) {
            super("CHECK FAILED: " + message);
        }
    }
}
