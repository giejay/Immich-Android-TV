Feature: Compose Albums screen

  Scenario: Sort albums using the toolbar sort chip and pick an album for the screensaver
    Given the Immich server has 4 albums with 1 photo each
    And the app is signed in to the Immich server
    When I open the Albums section from the navigation rail
    Then "albums_screen" is visible
    When I cycle the album sort chip
    Then "albums_sort_chip" shows "Least updated"
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key 3 times
    And I press the "right" key
    And I press the "down" key 4 times
    And I press the "center" key
    Then "albums_screen" is visible
    When I select the first album in the picker
    And I press the "back" key
    Then "settings_hub_screen" is visible
    And "pref_row_screensaver_albums" shows "1 selected"
