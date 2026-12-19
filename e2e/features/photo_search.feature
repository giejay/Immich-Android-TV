Feature: Search photos from the TV

  Scenario: Find a photo by file name and return to the same result
    Given the Immich server has an album "Search Album" with 1 photos
    And the app is signed in to the Immich server
    When I open Search from the navigation rail
    And I search for the file name "photo-1.png"
    Then the seeded photo appears in the search results
    When I open the seeded photo from the search results
    And I press the "back" key
    Then the seeded photo appears in the search results
    And the seeded search result has focus

  Scenario: Typing a file name automatically searches without pressing Search
    Given the Immich server has an album "Search Album" with 1 photos
    And the app is signed in to the Immich server
    When I open Search from the navigation rail
    And I type the file name "this-file-does-not-exist.png" without submitting
    Then the search reports that no photos or videos matched

  Scenario: Filter search results by a person picked from the People sheet
    Given the Immich server has a person "Lena" with 2 photos
    And the app is signed in to the Immich server
    When I open Search from the navigation rail
    And I pick "Lena" in the People filter sheet
    Then the People filter shows "Lena"
    And the photos of "Lena" appear in the search results

  Scenario: Filter search results by a city card picked from the Places sheet
    Given the Immich server has a photo taken in Gdynia
    And the app is signed in to the Immich server
    When I open Search from the navigation rail
    And I pick the seeded city in the Places filter sheet
    Then the Places filter shows the seeded city
    And the seeded photo appears in the search results
