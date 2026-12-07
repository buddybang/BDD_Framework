# TCoE Automation Framework

Write tests in plain English. The framework runs them in a web browser (Selenium) or on a phone
(Appium), and shows the results in an Allure report with screenshots.

```gherkin
Scenario: A customer signs in and sees a welcome message
  Given I open the "Demo Bank" application
  And I am on the "Login" page
  When I type "${customer.username}" into "Username"
  And I type "${customer.password}" into "Password"
  And I click "Sign in button"
  Then "Welcome message" should be "Welcome, ${customer.name}"
```

**You never write Java to add a test.** A test is made of three kinds of plain files:

| What | Where | Example |
|---|---|---|
| The test (what to do, what to check) | `src/test/resources/features/` | `web/DemoBank.feature` |
| How to find each element on a page | `src/test/resources/locators/web/` or `.../mobile/` | `Login.yaml`: `Username: id=username` |
| Test data, per environment | `src/test/resources/testdata/` | `demo.yaml`: `customer: username: aisha` |

---

## 1. One-time setup

1. Install **JDK 17 or newer** and **Maven 3.9+**. Check them with `java -version` and `mvn -v`.
2. Install Chrome, Edge or Firefox. The browser driver is downloaded automatically.
3. For mobile tests only, also install Appium 2 (`npm i -g appium`), its drivers
   (`appium driver install uiautomator2` / `xcuitest`), and an emulator or device.

## 2. Run the tests

Double-click **`run-tests.cmd`**. It runs everything and then opens the report.

From a command prompt:

```powershell
mvn clean test
```
```powershell
mvn allure:serve
```

The first command runs the tests. The second opens the report.

Useful options. Add any of them to `mvn clean test`, or after `run-tests.cmd`:

| Option | Meaning |
|---|---|
| `-Dcucumber.filter.tags="@smoke"` | only scenarios tagged `@smoke` (also `"@web and not @slow"`) |
| `-Denvironment=uat` | use `config/environments/uat.yaml` and `testdata/uat.yaml` |
| `-Dbrowser=edge` | `chrome`, `edge` or `firefox` |
| `-Dheadless=true` | don't show the browser (build servers) |
| `-Dthreads=4` | run 4 scenarios at the same time |
| `-DwaitSeconds=30` | wait longer for slow screens |
| `-Dmobile.platform=ios` | run `@mobile` scenarios on iOS |

Run only the scenarios that failed last time:

```powershell
mvn test "-Dcucumber.features=@target/failed-scenarios.txt"
```

Scenarios tagged `@wip` (work in progress) are skipped unless you choose tags yourself.

## 3. Write a new test, step by step

1. **Locators**: open the page in Chrome, right-click the element and choose *Inspect*.
   Add a line to the page's file in `locators/web/`. Create `<PageName>.yaml` if it doesn't exist yet.
   ```yaml
   Customer number: id=custNo
   Search button:   text=Search
   Results table:   css=table.results
   ```
2. **Test data**: add values to `testdata/<environment>.yaml`:
   ```yaml
   customer:
     number: "100234"
   ```
3. **Test**: create a `.feature` file under `features/web/` (or `features/mobile/`) using the
   steps in the catalogue below:
   ```gherkin
   @web @customer
   Feature: Customer search
     Scenario: Find a customer by number
       Given I open the "Back Office" application
       And I am on the "Customer Search" page
       When I type "${customer.number}" into "Customer number"
       And I click "Search button"
       Then I should see "Results table"
   ```
4. Run it on its own: `mvn clean test -Dcucumber.filter.tags="@customer"`.

### Locators: ways to find an element

| Write | Finds | Web | Mobile |
|---|---|:-:|:-:|
| `id=username` | by id (Android: resource-id) | ✓ | ✓ |
| `name=user` | by name attribute | ✓ | ✓ |
| `css=#login .btn` | CSS selector | ✓ | |
| `xpath=//button[@type='submit']` (or just `//button...`) | XPath | ✓ | ✓ |
| `text=Sign in` | the element whose whole text is exactly this | ✓ | ✓ |
| `contains=Welcome` | the element whose text contains this | ✓ | ✓ |
| `link=Forgot password` | link by its text | ✓ | |
| `class=android.widget.Button` | by class name | ✓ | ✓ |
| `accessibility=login` | accessibility id / content-desc | | ✓ |
| `uiautomator=new UiSelector().text("OK")` | Android UiAutomator | | ✓ |
| `predicate=label == 'OK'` / `classchain=**/XCUIElementTypeButton` | iOS | | ✓ |

- **Alternatives**: give a list and the framework tries them in order. When a later one had to
  be used, the report says so, so you know the first one needs updating.
  ```yaml
  Sign in button:
    - id=login-button
    - text=Sign in
  ```
- **Mobile, different per phone type**:
  ```yaml
  Username:
    android: id=com.bank:id/username
    ios: accessibility=username
  ```
- **`Common.yaml`** holds elements found on every page (menu, sign out). They work on any page.
- Names are not case sensitive. If you never say which page you're on, an element name that
  exists on exactly one page still works.
- Put a value in double quotes if it contains `: ` or ` #`.

### Test data placeholders (`${...}`)

You can use these in any quoted value in a feature file:

| Write | Gives |
|---|---|
| `${customer.username}` | a value from `testdata/<environment>.yaml` |
| `${reference}` | a value remembered earlier in the scenario (`I remember the text of ... as "reference"`) |
| `${env:UAT_PASSWORD}` | an environment variable. **Use this for every real password.** |
| `${random:8}` / `${randomText:5}` | 8 random digits / 5 random letters |
| `${today}` / `${today+3:yyyy-MM-dd}` | today's date as dd/MM/yyyy / 3 days from now in another format |

Values that look like passwords, PINs, OTPs or tokens are shown as `*****` in the report.

## 4. Step catalogue

Every step works on web and on mobile unless marked. `"Element"` means a name from a locators
file. Every step **waits by itself** (up to `waitSeconds`) until the element is ready, so you
never need "wait 5 seconds".

**Where am I**

| Step | Notes |
|---|---|
| `Given I open the "Demo Bank" application` | name from `config/environments/<env>.yaml` |
| `Given I go to the URL "https://..."` | web |
| `Given I am on the "Login" page` (or `screen`) | which locators file to use first |
| `Given I use the mobile app` / `Given I use the web browser` | switch, for scenarios that use both |
| `When I refresh the page` (web) / `When I go back` | |

**Doing things**

| Step | Notes |
|---|---|
| `When I type "text" into "Element"` | replaces what was there |
| `When I clear "Element"` | |
| `When I click "Element"` (or `tap`) | |
| `When I click the text "Sign in"` | click whatever shows that text |
| `When I select "Option" from "Element"` | drop-downs, native or custom |
| `When I tick "Element"` / `When I untick "Element"` | check boxes (also `check` / `uncheck`) |
| `When I fill in the form:` + table | each row: element and value. `yes`/`no` ticks boxes, drop-downs are selected |
| `When I hover over "Element"` | web |
| `When I press the "Enter" key` | web; Android too |
| `When I scroll to "Element"` | mobile: swipes until it shows |
| `When I wait until "Element" is visible` / `... is gone` | rarely needed |
| `When I remember the text of "Element" as "name"` | use later as `${name}` |
| `When I remember "value" as "name"` | |
| `When I switch to the frame "Element"` / `When I switch back to the main page` | web |
| `When I switch to the new tab` / `When I close the tab` | web |
| `When I accept the pop-up` / `When I dismiss the pop-up` | browser alert / confirm |
| `When I swipe up` (`down`, `left`, `right`) / `When I hide the keyboard` | mobile |

**Checking things**

| Step |
|---|
| `Then I should see "Element"` / `Then I should not see "Element"` |
| `Then I should see the text "any text"` / `Then I should not see the text "any text"` |
| `Then "Element" should be "exact text"` |
| `Then "Element" should contain "part of the text"` |
| `Then "Element" should be enabled` / `... disabled` |
| `Then "Element" should be ticked` / `... unticked` |
| `Then the page title should be "..."` / `... should contain "..."` (web) |
| `Then the URL should contain "..."` (web) |
| `Then the pop-up should say "..."` |
| `Then the remembered "name" should be "..."` |

## 5. Reading the report

`mvn allure:serve` opens the report. Each scenario shows its steps, what was typed, any values
remembered, and a screenshot of the screen when a step failed. To get a screenshot after every
step, set `screenshots: every-step` in `settings.yaml`.

**Categories** sorts the failures:

| Category | Means | What to do |
|---|---|---|
| CHECK FAILED | the application showed something other than expected | possible bug: look at the screenshot |
| ELEMENT NOT FOUND | the element did not appear in time | the screen changed: update the locator file named in the message |
| CANNOT USE | the element was there but disabled or covered | look at the screenshot |
| SETUP PROBLEM | a name, page, data value or setting is missing or wrong | the message says which file and line to fix |
| NOT SUPPORTED | a web-only step was used on mobile, or the other way round | use another step |

## 6. Settings and environments

- `src/test/resources/config/settings.yaml`: browser, waiting time, screenshots, mobile/Appium
  settings (including a BrowserStack example).
- `src/test/resources/config/environments/<env>.yaml`: application names → URLs (web) and app ids (mobile).
- `src/test/resources/testdata/<env>.yaml`: test data.

To add an environment, copy `uat.yaml` in both folders to `sit.yaml`, change the values, and run
with `-Denvironment=sit`.

**Secrets**: never put a real password or key in any file. Write `${env:NAME}` and set the
variable on the machine (`setx NAME value` on Windows, or a secret variable in the CI pipeline).

## 7. Mobile tests

1. Fill in `mobile:` in `settings.yaml` (device name, `app` path, or `appPackage`/`appActivity`
   or `bundleId`).
2. Add the app id to `mobile:` in the environment file, and the screens' locators under `locators/mobile/`.
   To find locators, use Appium Inspector.
3. Tag the feature or scenario `@mobile`, start `appium`, then run `mvn clean test -Dcucumber.filter.tags="@mobile"`.

`features/mobile/MobileLogin.feature` is a template, tagged `@wip` until a real app is configured.

One business case across both platforms (maker on the app, checker on the web) can be one
scenario: tag it `@mobile` and use `Given I use the web browser` / `Given I use the mobile app`
to switch. Values remembered on one side (`${reference}`) can be used on the other.

## 8. For framework maintainers

All Java code is in `src/test/java/com/tcoe/automation` (about 1,900 lines, half of it comments):

| File | Job |
|---|---|
| `RunTests.java` | the Cucumber + TestNG runner (parallel via `-Dthreads`) |
| `steps/ActionSteps`, `CheckSteps`, `MobileSteps` | the step catalogue. Each step is one line that calls `Ui` |
| `steps/Hooks` | per scenario: web or mobile, screenshots, closing drivers. Per run: Allure environment and categories |
| `core/Ui` | every action and check, with built-in waiting and retries |
| `core/Locators`, `LocatorParser` | read the locator files and turn them into Selenium/Appium `By`s |
| `core/TestData`, `Settings`, `Yaml` | `${...}` placeholders, settings with `-D` overrides, YAML reading |
| `core/Drivers` | start Chrome/Edge/Firefox (local or Grid) and Appium Android/iOS sessions |
| `core/TestContext` | everything one scenario owns. A new one per scenario, so parallel runs never share state |
| `core/Problem` | the plain-English errors and their categories |

Rules that keep it simple:

- **No static state** except read-only caches (settings, locator files, test data files).
- **No fixed sleeps.** Waiting happens in one place (`Ui.tryFor`).
- **No swallowed errors.** Every failure explains itself and names the file to fix.
- **New step?** Add a one-line method to a steps class, put the logic in `Ui`, make it work on web
  and mobile (or raise `Problem.notSupported`), and add it to the catalogue above.

To self-test the framework, run `mvn clean test -Dcucumber.filter.tags="@demo"`. It uses the demo
page in `src/test/resources/demo-site`.
