package com.automation.framework.steps;

import com.automation.framework.core.Platform;
import com.automation.framework.core.TestContext;
import com.automation.framework.core.TestData;
import com.automation.framework.core.Ui;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;

import java.util.List;

/**
 * Steps that DO something. They work on web pages and on mobile screens alike.
 * The full list, with examples, is in README.md ("Step catalogue").
 *
 * "Element" below is a name from a locators file (e.g. "Login button"); any quoted value may use
 * ${...} test data placeholders (see TestData).
 */
public class ActionSteps {

    private final TestContext ctx;
    private final Ui ui;

    public ActionSteps(TestContext ctx, Ui ui) {
        this.ctx = ctx;
        this.ui = ui;
    }

    // ---------- where am I

    @Given("I open the {string} application/app")
    public void openApplication(String application) {
        ui.openApplication(value(application));
    }

    @Given("I go to the address/URL {string}")
    public void goTo(String address) {
        ui.goTo(value(address));
    }

    @Given("I am on the {string} page/screen")
    public void onPage(String page) {
        ctx.setCurrentPage(value(page));
    }

    @Given("I use the web browser")
    public void useWeb() {
        ctx.use(Platform.WEB);
    }

    @Given("I use the mobile app")
    public void useMobile() {
        ctx.use(Platform.MOBILE);
    }

    @When("I refresh the page")
    public void refresh() {
        ui.refresh();
    }

    @When("I go back")
    public void goBack() {
        ui.goBack();
    }

    // ---------- typing and clicking

    @When("I type {string} into/in {string}")
    public void type(String text, String element) {
        String resolved = value(text);
        ui.type(resolved, value(element));
        ctx.log("Typed " + shown(text, resolved) + " into " + element);
    }

    @When("I clear {string}")
    public void clear(String element) {
        ui.clear(value(element));
    }

    @When("I click/tap {string}")
    public void click(String element) {
        ui.click(value(element));
    }

    @When("I click/tap the text {string}")
    public void clickText(String text) {
        ui.clickText(value(text));
    }

    @When("I select {string} from/in {string}")
    public void select(String option, String element) {
        ui.select(value(option), value(element));
    }

    @When("I tick/check {string}")
    public void tick(String element) {
        ui.tick(value(element), true);
    }

    @When("I untick/uncheck {string}")
    public void untick(String element) {
        ui.tick(value(element), false);
    }

    @When("I hover over {string}")
    public void hover(String element) {
        ui.hover(value(element));
    }

    @When("I press the {string} key")
    public void pressKey(String key) {
        ui.pressKey(value(key));
    }

    @When("I scroll to {string}")
    public void scrollTo(String element) {
        ui.scrollTo(value(element));
    }

    /**
     * Fills a whole form from a two-column table:
     *   | Username     | ${customer.username} |
     *   | Country      | United Arab Emirates |   (drop-downs are selected)
     *   | I agree      | yes                  |   (tick boxes: yes / no)
     * Tick boxes are recognised by the words yes/no/tick/untick in the second column.
     */
    @When("I fill in the form:")
    public void fillForm(DataTable table) {
        for (List<String> row : table.asLists()) {
            if (row.size() < 2) {
                continue;
            }
            String element = value(row.get(0));
            String raw = row.get(1) == null ? "" : row.get(1);
            String resolved = value(raw);
            switch (resolved.trim().toLowerCase()) {
                case "yes", "tick", "ticked", "checked" -> ui.tick(element, true);
                case "no", "untick", "unticked", "unchecked" -> ui.tick(element, false);
                default -> {
                    if (ui.isDropDown(element)) {
                        ui.select(resolved, element);
                    } else {
                        ui.type(resolved, element);
                    }
                }
            }
            ctx.log("Filled " + element + " with " + shown(raw, resolved));
        }
    }

    // ---------- waiting (normally not needed: every step already waits)

    @When("I wait until {string} is shown/visible")
    public void waitUntilVisible(String element) {
        ui.waitUntilVisible(value(element));
    }

    @When("I wait until {string} is gone/hidden")
    public void waitUntilGone(String element) {
        ui.waitUntilGone(value(element));
    }

    // ---------- remembering values for later steps

    @When("I remember the text of {string} as {string}")
    public void remember(String element, String name) {
        String text = ui.textOf(value(element));
        ctx.data().remember(name, text);
        ctx.log("Remembered " + name + " = " + text + "   (use it later as ${" + name + "})");
    }

    @When("I remember {string} as {string}")
    public void rememberValue(String text, String name) {
        String resolved = value(text);
        ctx.data().remember(name, resolved);
        ctx.log("Remembered " + name + " = " + shown(text, resolved));
    }

    // ---------- frames, tabs and pop-ups (web)

    @When("I switch to the frame {string}")
    public void switchToFrame(String element) {
        ui.switchToFrame(value(element));
    }

    @When("I switch back to the main page")
    public void switchToMainPage() {
        ui.switchToMainPage();
    }

    @When("I switch to the new tab/window")
    public void switchToNewTab() {
        ui.switchToNewTab();
    }

    @When("I close the tab/window")
    public void closeTab() {
        ui.closeTab();
    }

    @When("I accept the pop-up/popup/alert")
    public void acceptPopup() {
        ui.answerPopup(true);
    }

    @When("I dismiss the pop-up/popup/alert")
    public void dismissPopup() {
        ui.answerPopup(false);
    }

    // ---------- helpers

    private String value(String text) {
        return ctx.data().resolve(text);
    }

    /** What the report shows for a value: the real value, or ***** for passwords / PINs / tokens. */
    private static String shown(String raw, String resolved) {
        return TestData.isSecret(raw) ? "*****" : "'" + resolved + "'";
    }
}
