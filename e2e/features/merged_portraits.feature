Feature: Merged portrait photos in the slideshow

  Scenario: Two portrait photos shown side by side each show their own details
    Given the Immich server has an album "Portrait Pair" with portrait photos described "Sunrise over the bay" and "Lanterns at night"
    And the app is signed in to the Immich server
    When I open the slideshow from album "Portrait Pair"
    Then the photo overlay shows "Sunrise over the bay" and "Lanterns at night"
