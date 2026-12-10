Feature: Compose Timeline screen

  Scenario: Browse the timeline mosaic, open a photo into the slideshow, and return
    Given the Immich server has 6 loose photos
    And the Immich server has an on-this-day memory with 2 photos
    And the app is signed in to the Immich server
    When I open the Timeline section from the navigation rail
    Then "timeline_screen" is visible
    And "timeline_memories_row" is visible
    And "timeline_mosaic_list" is visible
    And "timeline_scrubber" is visible
    When I open the first timeline mosaic photo
    Then "timeline_screen" is not visible
    When I press the "back" key
    Then "timeline_screen" is visible

  Scenario: Jump to the scrubber rail and return to the mosaic with the remote
    Given the Immich server has 6 loose photos
    And the app is signed in to the Immich server
    When I open the Timeline section from the navigation rail
    Then "timeline_mosaic_list" is visible
    When I move right into the timeline scrubber
    Then "timeline_scrubber" has focus
    When I press the "left" key
    Then "timeline_scrubber" is visible
