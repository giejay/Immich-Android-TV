Feature: Browse album and slideshow

  Scenario: Open a seeded album and start then pause the slideshow
    Given the Immich server has an album "Summer Trip" with 3 photos
    And the app is signed in to the Immich server
    When I open the album "Summer Trip"
    And I open the first photo in the album
    Then I pause the slideshow with the remote
