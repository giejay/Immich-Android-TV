Feature: Slideshow controls that hide by themselves (#352)

  Scenario: The controls of a paused photo hide without a key press and leave the overlay on screen
    Given the Immich server has an album "Idle Album" with 3 photos
    And the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I toggle "settings_category_VIEW"
    And I toggle "pref_row_view_slideshow"
    And I toggle "pref_row_view_slideshow_display"
    And I toggle "pref_row_slider_auto_hide_controls"
    Then "pref_option_slider_auto_hide_controls=0" has focus
    When I press the "down" key
    Then "pref_option_slider_auto_hide_controls=3" has focus
    When I press the "center" key
    Then "pref_row_slider_auto_hide_controls" has focus
    When I press the "back" key 3 times
    And I open the slideshow from album "Idle Album"
    And I open the slideshow controls bar
    Then the slideshow controls bar is hidden
    And the photo overlay shows "1/3"
