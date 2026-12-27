Feature: D-pad navigation in the settings hub

  Scenario: Moving right from Settings lands on the selected category, not the nearest one
    Given the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I press the "right" key
    Then "settings_category_APPEARANCE" has focus

  Scenario: Slideshow settings open flat with a live preview and Back returns to the link
    Given the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key
    Then "settings_category_VIEW" has focus
    When I press the "right" key
    Then "pref_row_view_general" has focus
    When I press the "down" key 2 times
    And I press the "center" key
    Then "slideshow_transition" is visible
    And "slideshow_live_preview" is visible
    When I press the "back" key
    Then "pref_row_view_slideshow" has focus
    When I press the "back" key
    Then "settings_category_VIEW" has focus
    When I press the "back" key
    Then "nav_item_SETTINGS" has focus
    When I press the "back" key
    Then "nav_item_HOME" has focus

  Scenario: A screensaver choice is changed in place without a dialog
    Given the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key 3 times
    Then "settings_category_SCREENSAVER" has focus
    When I press the "right" key
    And I press the "down" key 4 times
    Then "pref_row_screensaver_type" has focus
    When I press the "center" key
    Then "pref_option_screensaver_type=RECENT" has focus
    When I press the "up" key 2 times
    And I press the "center" key
    Then "pref_row_screensaver_type" has focus
    And "pref_row_screensaver_type" shows "Albums"

  Scenario: Returning from the screensaver album picker goes back to the settings hub without a Leanback dialog
    Given the Immich server has an album "Screensaver Pick" with 1 photos
    And the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key 3 times
    Then "settings_category_SCREENSAVER" has focus
    When I press the "right" key
    And I press the "down" key 5 times
    Then "pref_row_screensaver_albums" has focus
    When I press the "center" key
    And I wait for "Screensaver Pick" to be visible
    And I press the "back" key
    Then "settings_hub_screen" is visible

  Scenario: The image cache size is changed in place from the General settings
    Given the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I press the "right" key
    And I press the "down" key
    Then "settings_category_VIEW" has focus
    When I press the "right" key
    Then "pref_row_view_general" has focus
    When I press the "center" key
    And I press the "down" key 2 times
    Then "pref_row_image_cache_size_mb" has focus
    And "pref_row_image_cache_size_mb" shows "250 MB"
    When I press the "center" key
    Then "pref_option_image_cache_size_mb=250" has focus
    When I press the "up" key
    And I press the "center" key
    Then "pref_row_image_cache_size_mb" has focus
    And "pref_row_image_cache_size_mb" shows "100 MB"

  Scenario: Disabling the Home screen removes it from the navigation rail and Back returns to Timeline
    Given the app is signed in to the Immich server
    When I open Settings from the navigation rail
    And I toggle "appearance_section_HOME"
    Then "nav_item_HOME" is not visible
    When I press the "back" key
    Then "settings_category_APPEARANCE" has focus
    When I press the "back" key
    Then "nav_item_SETTINGS" has focus
    When I press the "back" key
    Then "nav_item_TIMELINE" has focus
