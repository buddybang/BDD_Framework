# An EXAMPLE of a mobile test. It is tagged @wip so it is skipped until a real app is set up:
#   1. put the app details under "mobile:" in src/test/resources/config/settings.yaml
#   2. put the app's real locators in src/test/resources/locators/mobile/Login.yaml
#   3. start Appium (command: appium) with a device or emulator connected
#   4. remove @wip below and run:  mvn clean test -Dcucumber.filter.tags="@mobile"

@mobile @wip
Feature: Mobile app - sign in

  Scenario: A customer signs in on the mobile app
    Given I open the "Demo Bank App" application
    And I am on the "Login" screen
    When I type "${customer.username}" into "Username"
    And I type "${customer.password}" into "Password"
    And I hide the keyboard
    And I tap "Sign in button"
    Then I should see "Welcome message"
