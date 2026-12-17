Feature: Fast screensaver startup with many selected albums (#343)

  Scenario: Starting the albums screensaver with 100 selected albums displays quickly
    Given the Immich server has 100 albums sharing one photo
    And the app is signed in with all seeded albums selected for the screensaver
    When I open the Screensaver settings category
    Then "pref_row_screensaver_albums" shows "100 selected"
    When I start the screensaver from Settings
    Then the screensaver slider appears quickly
