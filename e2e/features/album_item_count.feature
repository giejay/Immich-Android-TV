Feature: Album item counts (#350)

  # The app loads 50 items at a time, so 60 photos need a second page.
  Scenario: An album larger than one page shows its full size right after opening it
    Given the Immich server has an album "Lyon" with 60 photos
    And the app is signed in to the Immich server
    When I open the album "Lyon"
    # The "•" sets the header apart from the album card, which shows "60 items" too.
    Then the album header shows "60 items •"
    When I open the first photo in the album
    Then the slideshow shows position "1/60"
