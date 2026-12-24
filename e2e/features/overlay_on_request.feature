Feature: Photo overlay that stays hidden until requested (#352)

  Scenario: OK shows the overlay and Back closes the controls, the overlay and the photo in turn
    Given the Immich server has an album "Quiet Album" with 3 photos
    And the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I toggle "settings_category_VIEW"
    And I toggle "pref_row_view_slideshow"
    And I toggle "pref_row_view_slideshow_display"
    And I toggle "pref_row_slider_overlay_on_request"
    And I press the "back" key 3 times
    And I open the slideshow from album "Quiet Album"
    Then the photo overlay is hidden
    When I open the slideshow controls bar
    Then the photo overlay shows "1/3"
    When I press the "back" key
    Then the slideshow controls bar is hidden
    And the photo overlay shows "1/3"
    When I press the "back" key
    Then the photo overlay is hidden
    When I press the "back" key
    Then "album_details_screen" is visible
