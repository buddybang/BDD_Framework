package com.automation.framework.steps;

import com.automation.framework.core.Ui;
import io.cucumber.java.en.When;

/** Steps that only make sense on a phone. All other steps work on mobile too. */
public class MobileSteps {

    private final Ui ui;

    public MobileSteps(Ui ui) {
        this.ui = ui;
    }

    @When("I swipe up")
    public void swipeUp() {
        ui.swipe("up");
    }

    @When("I swipe down")
    public void swipeDown() {
        ui.swipe("down");
    }

    @When("I swipe left")
    public void swipeLeft() {
        ui.swipe("left");
    }

    @When("I swipe right")
    public void swipeRight() {
        ui.swipe("right");
    }

    @When("I hide the keyboard")
    public void hideKeyboard() {
        ui.hideKeyboard();
    }
}
