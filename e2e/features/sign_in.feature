Feature: Sign in by API key

  Scenario: Connect the Android TV app using server URL and API key
    Given the app starts unauthenticated
    When I choose to sign in by API key
    And I enter the Immich server URL and API key
    Then I land on the home screen
