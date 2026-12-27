Feature: Album as a plain grid (#388)

  Scenario: The sort chip shows a dated order without day headers
    Given the Immich server has an album "Plain Grid" with 3 photos
    And the app is signed in to the Immich server
    When I open the album "Plain Grid"
    Then "album_sort_chip" shows "Oldest first"
    And "asset_day_header" is visible
    When I press the album sort chip
    Then "album_sort_chip" shows "Oldest first · Grid"
    And "asset_day_header" is not visible
