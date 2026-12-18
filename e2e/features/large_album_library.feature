Feature: Screensaver album picker with a large library (#25)

  # Takes ~15 minutes, so it only runs when E2E_RUN_SLOW=1 is set (see e2e/README.md).
  @slow
  Scenario: Every album of a 3000-album library can be reached and picked for the screensaver
    Given the Immich server has 3000 albums sharing one photo
    And the app is signed in to the Immich server
    When I open the screensaver album picker from Settings
    Then "albums_screen" is visible
    When I scroll down to the last album in the picker
    Then the album picker still responds
    When I press the "back" key
    Then "albums_search_field" is visible
    When I search the album picker for "Bulk 0001"
    And I pick the album "Bulk 0001" in the picker
    And I press the "back" key
    Then "settings_hub_screen" is visible
    And "pref_row_screensaver_albums" shows "1 selected"
