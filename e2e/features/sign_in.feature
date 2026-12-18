Feature: Sign in by API key

  Scenario: Connect the Android TV app using server URL and API key
    Given the app starts unauthenticated
    When I choose to sign in by API key
    And I enter the Immich server URL and API key
    Then I land on the home screen

  Scenario: A server address copied from the login page still connects
    Given the app starts unauthenticated
    When I choose to sign in by API key
    And I enter the Immich server URL followed by "/auth/login" and the API key
    Then I land on the home screen

  Scenario: An address that does not lead to Immich is reported on the sign-in screen
    Given the app starts unauthenticated
    When I choose to sign in by API key
    And I enter the Immich server URL followed by "/not-immich" and the API key
    Then the sign-in screen reports "This address answered, but not as an Immich server. Use the server address without a path, for example https://immich.example.org"
