Feature: Choose how an album is shown in its View panel (#388)

  Scenario: Turning off the grouping shows a plain grid in the same order
    Given the Immich server has an album "Plain Grid" with 3 photos
    And the app is signed in to the Immich server
    When I open the album "Plain Grid"
    Then "asset_day_header" is visible
    When I press "album_view_button" on the album details screen
    Then "album_sort_OLDEST_NEWEST" has focus
    When I press "album_group_by_day" on the album details screen
    Then "album_group_by_day" has focus
    When I press back on the remote
    Then "album_view_button" has focus
    And "asset_day_header" is not visible

  Scenario: The panel stays open while a new order loads
    Given the Immich server has an album "Plain Grid" with 3 photos
    And the app is signed in to the Immich server
    When I open the album "Plain Grid"
    And I press "album_view_button" on the album details screen
    And I press "album_sort_NEWEST_OLDEST" on the album details screen
    Then "album_sort_NEWEST_OLDEST" has focus
    When I press back on the remote
    Then "album_view_button" has focus

  Scenario: The default under Ordering applies to an album without its own choice
    Given the Immich server has an album "Plain Grid" with 3 photos
    And the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key
    And I press the "right" key
    And I press the "down" key
    And I press the "center" key
    And I press the "down" key 2 times
    Then "pref_row_albums_group_by_day" has focus
    When I press the "center" key
    And I press the "back" key 4 times
    Then "nav_item_HOME" has focus
    When I open the album "Plain Grid"
    Then "album_play_slideshow" is visible
    And "asset_day_header" is not visible
