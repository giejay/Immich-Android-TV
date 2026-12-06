Feature: Compose asset feeds

  Scenario: Cycle the Photos sort chip, open the first asset in the slideshow, and return to it
    Given the Immich server has 6 loose photos
    And the app is signed in to the Immich server
    When I open the "PHOTOS" feed from the navigation rail
    Then "asset_feed_PHOTOS" is visible
    When I press the "right" key
    Then "asset_feed_play" has focus
    When I press the "right" key
    Then "asset_feed_shuffle" has focus
    When I press the "right" key
    Then "asset_feed_sort_chip" has focus
    When I press the "center" key
    Then "asset_feed_sort_chip" shows "Oldest - Newest"
    When I press the "center" key
    Then "asset_feed_sort_chip" shows "Newest - Oldest"
    When I focus the first asset in the feed
    And I remember the focused element
    And I open the first asset in the feed
    Then "asset_feed_PHOTOS" is not visible
    When I press the "back" key
    Then "asset_feed_PHOTOS" is visible
    And the remembered element has focus again

  Scenario: Reshuffle the Random feed
    Given the Immich server has 6 loose photos
    And the app is signed in to the Immich server
    When I open the "RANDOM" feed from the navigation rail
    Then "asset_feed_RANDOM" is visible
    When I press the "right" key
    Then "asset_feed_play" has focus
    When I press the "right" key
    Then "asset_feed_reshuffle" has focus
    When I press the "center" key
    Then "asset_feed_RANDOM" is visible

  Scenario: Partners explains partner sharing when nobody shares a library
    Given the app is signed in to the Immich server
    When I open the "PARTNERS" feed from the navigation rail
    Then "partners_screen" is visible
    And the partners empty message is shown
