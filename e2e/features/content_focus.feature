Feature: D-pad focus when moving between the navigation rail and content

  Scenario: Entering the home tiles from the bottom of the rail lands on the hero tile
    Given the app is signed in to the Immich server
    When I open the home overview from the navigation rail
    And I move down the navigation rail to Settings
    And I press the "right" key
    Then "bento_hero_tile" has focus

  Scenario: Returning from the rail to the home tiles restores the last focused tile
    Given the app is signed in to the Immich server
    When I open the home overview from the navigation rail
    And I press the "right" key
    And I press the "down" key
    And I remember the focused element
    And I press the "left" key
    Then "nav_item_HOME" has focus
    When I press the "right" key
    Then the remembered element has focus again

  Scenario: Returning from the rail to an album grid restores the focused album
    Given the Immich server has 8 albums with 1 photo each
    And the app is signed in to the Immich server
    When I open the Albums section from the navigation rail
    And I press the "right" key
    And I press the "down" key
    Then the album "Album 04" has focus
    When I press the "left" key
    Then "nav_item_ALBUMS" has focus
    When I press the "right" key
    Then the album "Album 04" has focus

  Scenario: Going back from an album puts focus on that album again
    Given the Immich server has 8 albums with 1 photo each
    And the app is signed in to the Immich server
    When I open the Albums section from the navigation rail
    And I press the "right" key
    And I press the "down" key
    Then the album "Album 04" has focus
    When I open the focused album and go back
    Then the album "Album 04" has focus

  Scenario: Closing the first photo of an album keeps the focus on that photo
    Given the Immich server has an album "Lyon" with 20 photos
    And the app is signed in to the Immich server
    When I open the album "Lyon"
    Then "album_play_slideshow" has focus
    When I press the "down" key
    Then a photo in the album has focus
    When I remember the focused element
    And I press the "center" key
    Then the slideshow shows position "1/20"
    When I leave the slideshow
    Then the remembered element has focus again
