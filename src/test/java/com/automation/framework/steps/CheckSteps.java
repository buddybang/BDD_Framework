package com.automation.framework.steps;

import com.automation.framework.core.Problem;
import com.automation.framework.core.TestContext;
import com.automation.framework.core.Ui;
import io.cucumber.java.en.Then;

/**
 * Steps that CHECK something ("Then ..."). Each check waits (up to waitSeconds) for the expected
 * state before failing, so slow screens do not cause false failures.
 * A failed check is shown as FAILED in the report; a step that could not run at all is BROKEN.
 */
public class CheckSteps {

    private final TestContext ctx;
    private final Ui ui;

    public CheckSteps(TestContext ctx, Ui ui) {
        this.ctx = ctx;
        this.ui = ui;
    }

    @Then("I should see {string}")
    public void shouldSee(String element) {
        ui.shouldSee(value(element));
    }

    @Then("I should not see {string}")
    public void shouldNotSee(String element) {
        ui.shouldNotSee(value(element));
    }

    @Then("I should see the text {string}")
    public void shouldSeeText(String text) {
        ui.shouldSeeText(value(text));
    }

    @Then("I should not see the text {string}")
    public void shouldNotSeeText(String text) {
        ui.shouldNotSeeText(value(text));
    }

    @Then("{string} should be {string}")
    public void textShouldBe(String element, String expected) {
        ui.textShouldBe(value(element), value(expected), true);
    }

    @Then("{string} should contain {string}")
    public void textShouldContain(String element, String expected) {
        ui.textShouldBe(value(element), value(expected), false);
    }

    @Then("{string} should be enabled")
    public void shouldBeEnabled(String element) {
        ui.enabledShouldBe(value(element), true);
    }

    @Then("{string} should be disabled")
    public void shouldBeDisabled(String element) {
        ui.enabledShouldBe(value(element), false);
    }

    @Then("{string} should be ticked/checked")
    public void shouldBeTicked(String element) {
        ui.tickedShouldBe(value(element), true);
    }

    @Then("{string} should be unticked/unchecked")
    public void shouldBeUnticked(String element) {
        ui.tickedShouldBe(value(element), false);
    }

    @Then("the page title should be {string}")
    public void titleShouldBe(String title) {
        ui.titleShould(value(title), true);
    }

    @Then("the page title should contain {string}")
    public void titleShouldContain(String title) {
        ui.titleShould(value(title), false);
    }

    @Then("the address/URL should contain {string}")
    public void urlShouldContain(String part) {
        ui.urlShouldContain(value(part));
    }

    @Then("the pop-up/popup/alert should say {string}")
    public void popupShouldSay(String expected) {
        String actual = ui.popupText();
        String wanted = value(expected);
        if (!actual.contains(wanted)) {
            throw new Problem.CheckFailed("the pop-up should say '" + wanted + "' but it says '" + actual + "'.");
        }
    }

    @Then("the remembered {string} should be {string}")
    public void rememberedShouldBe(String name, String expected) {
        String actual = value("${" + name + "}");
        String wanted = value(expected);
        if (!actual.equals(wanted)) {
            throw new Problem.CheckFailed("the remembered " + name + " should be '" + wanted + "' but it is '" + actual + "'.");
        }
    }

    private String value(String text) {
        return ctx.data().resolve(text);
    }
}
