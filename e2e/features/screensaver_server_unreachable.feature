Feature: The screensaver tells why there are no photos (#248)

  Scenario: The screensaver shows an error while the server is unreachable and starts once it is back
    Given the Immich server has 2 loose photos
    And the app is signed in to the Immich server
    When I restart the app while the Immich server is unreachable
    And I open the Screensaver settings category
    And I start the screensaver from Settings
    Then the screensaver tells that the photos could not be loaded
    When the Immich server is reachable again
    Then the screensaver replaces the error with photos
