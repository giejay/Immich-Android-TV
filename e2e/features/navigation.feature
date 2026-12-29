Feature: D-pad navigation across sections and grids

  Scenario: Navigating across an album grid row and returning to the selected rail item
    Given the Immich server has 4 albums with 1 photo each
    And the app is signed in to the Immich server
    When I open the Albums section from the navigation rail
    And I move right to the 4th album in the first row
    And I press left on the remote
    Then the 3rd album in the first row is focused
    When I press left 3 times to return to the navigation rail
    Then the Albums navigation item is focused

  Scenario: Opening an album, returning to albums, pressing back to rail, and pressing back to home
    Given the Immich server has 4 albums with 1 photo each
    And the app is signed in to the Immich server
    When I open the Albums section from the navigation rail
    And I press right to focus the first album
    And I press enter on the remote
    Then the album details header is visible
    When I press back on the remote
    Then the Albums screen is visible
    When I press back on the remote
    Then the Albums navigation item is focused
    When I press back on the remote
    Then the Home navigation item is focused

  Scenario: A photo still opens after the screen was rotated
    Given the Immich server has 3 loose photos
    And the app is signed in to the Immich server
    When I open the Timeline section from the navigation rail
    And the screen rotates to portrait and back
    Then "timeline_screen" is visible
    When I open the first timeline mosaic photo
    Then "timeline_screen" is not visible
    When I press the "back" key
    Then "timeline_screen" is visible
