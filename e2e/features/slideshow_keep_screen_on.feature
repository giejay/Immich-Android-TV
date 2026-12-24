Feature: The TV's screensaver stays away during a slideshow (#370)

  Scenario: A playing slideshow keeps the screen on after moving to the next photo
    Given the Immich server has an album "Long Slideshow" with 3 photos
    And the app is signed in to the Immich server
    When I open the slideshow from album "Long Slideshow"
    Then the TV may start its screensaver
    When I open the slideshow controls bar
    And I start playing the slideshow
    And the slideshow moves on from "1/3"
    Then the TV keeps the screen on
    When I leave the slideshow
    Then the TV may start its screensaver
