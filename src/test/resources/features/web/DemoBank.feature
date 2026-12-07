@web @demo
Feature: Demo Bank - sign in and transfer money
  An example of how tests read. It runs against a small demo page that ships with the
  framework (src/test/resources/demo-site), so it works on any machine without a real application.

  Background:
    Given I open the "Demo Bank" application

  @smoke
  Scenario: A customer signs in and sees a welcome message
    Given I am on the "Login" page
    When I type "${customer.username}" into "Username"
    And I type "${customer.password}" into "Password"
    And I click "Sign in button"
    Then I should see "Welcome message"
    And "Welcome message" should be "Welcome, ${customer.name}"

  Scenario: A customer transfers money and gets a reference number
    Given I am on the "Login" page
    And I fill in the form:
      | Username | ${customer.username} |
      | Password | ${customer.password} |
    And I click "Sign in button"
    And I am on the "Home" page
    Then "Transfer button" should be disabled
    When I fill in the form:
      | From account          | ${transfer.from account} |
      | Amount                | ${transfer.amount}       |
      | I confirm the details | yes                      |
    Then "Transfer button" should be enabled
    When I click "Transfer button"
    Then the pop-up should say "Send ${transfer.amount} from ${transfer.from account}?"
    When I accept the pop-up
    Then I should see the text "Transfer successful"
    And "Reference number" should contain "TRX"
    When I remember the text of "Reference number" as "reference"
    Then "Transfer result" should contain "${reference}"
    When I click "Sign out"
    Then I should see "Username"

  Scenario Outline: Wrong sign-in details are refused (<case>)
    Given I am on the "Login" page
    When I type "<username>" into "Username"
    And I type "<password>" into "Password"
    And I click "Sign in button"
    Then I should see "Error message"
    And "Error message" should be "Wrong username or password"
    And I should not see the text "Welcome"

    Examples:
      | case           | username | password |
      | wrong password | aisha    | nope     |
      | unknown user   | zed      | demo123  |
