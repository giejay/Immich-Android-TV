Feature: Clock overlay continuity during media transitions (#342)

  Scenario: Clock overlay stays visible while advancing between photos in a slideshow
    Given the Immich server has an album "Clock Album" with 3 photos
    And the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I select the "Top left" overlay zone
    And I add the "Clock" field
    Then the active zone shows "Clock"
    When I press the "back" key
    And I open the slideshow from album "Clock Album"
    Then the clock overlay remains visible when advancing slides
