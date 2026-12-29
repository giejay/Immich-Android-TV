Feature: Compose People screen

  Scenario: Browse people, sort A-Z, open person photos, and pick a person for the screensaver
    Given the Immich server has a person "Zoe" with 2 photos
    And the Immich server has a person "Alice" with 1 photos
    And the app is signed in to the Immich server
    When I open the People section from the navigation rail
    Then "people_screen" is visible
    When I sort people by name A-Z
    And I open the person "Alice"
    Then "person_assets_screen" is visible
    When I toggle Use in screensaver on the person
    Then "person_screensaver_chip" shows "In screensaver"
    When I press the "back" key
    Then "people_screen" is visible
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key 3 times
    Then "settings_category_SCREENSAVER" has focus
    When I press the "right" key
    And I press the "down" key 6 times
    Then "pref_row_screensaver_people" has focus
    When I press the "center" key
    Then "people_screen" is visible
    When I select the person "Zoe" in the picker
    And I press the "back" key
    Then "settings_hub_screen" is visible
    And "pref_row_screensaver_people" shows "2 selected"

  Scenario: A person's page shows where the photos were taken
    Given the Immich server has a person "Alice" with 2 photos
    And the photos of "Alice" were taken in Gdynia
    And the app is signed in to the Immich server
    When I open the People section from the navigation rail
    And I open the person "Alice"
    Then the day header shows the seeded city
