Feature: Album picker focus stability (#344)

  Scenario: Selecting an album lower in the picker keeps focus in place for continued D-pad navigation
    Given the Immich server has 12 albums sharing one photo
    And the app is signed in to the Immich server
    When I open the screensaver album picker from Settings
    Then "albums_screen" is visible
    When I select a lower album in the picker and continue navigating down
    And I press the "back" key 2 times
    Then "settings_hub_screen" is visible
    And "pref_row_screensaver_albums" shows "2 selected"
