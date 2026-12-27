Feature: Photos in an album keep their own proportions (#393)

  Scenario: Portrait photos are shown as portraits until the album is set to Square
    Given the Immich server has an album "Portraits" with portrait photos described "One" and "Two"
    And the app is signed in to the Immich server
    When I open the album "Portraits"
    Then the photos in the album are portraits
    When I press "album_view_button" on the album details screen
    And I press "album_layout_SQUARE" on the album details screen
    Then "album_layout_SQUARE" has focus
    When I press back on the remote
    Then "album_view_button" has focus
    And the photos in the album are squares

  Scenario: The default in the settings applies to an album without its own choice
    Given the Immich server has an album "Portraits" with portrait photos described "One" and "Two"
    And the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key
    And I press the "right" key
    And I press the "center" key
    Then "pref_row_photo_layout" has focus
    When I press the "center" key
    Then "pref_option_photo_layout=ORIGINAL" has focus
    When I press the "down" key
    And I press the "center" key
    And I press the "back" key 4 times
    Then "nav_item_HOME" has focus
    When I open the album "Portraits"
    Then the photos in the album are squares

  # The app loads 50 photos at a time, so walking down also loads the second page.
  Scenario: The remote walks down through all photos and back up to the buttons
    Given the Immich server has an album "Lyon" with 60 photos
    And the app is signed in to the Immich server
    When I open the album "Lyon"
    Then "album_play_slideshow" has focus
    When I press the "down" key 14 times
    Then the last photo of the album is on screen
    And a photo in the album has focus
    When I press the "up" key 14 times
    Then "album_play_slideshow" has focus
