Feature: 1-day seasonal screensaver displays today's photos (#340)

  Scenario: Starting the seasonal screensaver with a 1-day period displays photos taken today
    Given the Immich server has 3 loose photos
    And the app is signed in to the Immich server
    When I set the seasonal period to 1 day in Content settings
    And I select the Seasonal screensaver type and start the screensaver
    Then the seasonal screensaver slideshow stays visible
