Feature: The play buttons start the slideshow (#376)

  # The seeded photos are shown two at a time, so three photos make two slides. An album counts its
  # photos ("1/3"), also when shuffled; people count the slides ("1/2").

  Scenario: Play slideshow and shuffle start by themselves, an opened photo does not
    Given the Immich server has an album "Autoplay Album" with 3 photos
    And the app is signed in to the Immich server
    When I open the album "Autoplay Album"
    And I start the slideshow with "album_play_slideshow"
    Then the slideshow moves on from "1/3"
    When I leave the slideshow
    And I start the slideshow with "album_shuffle"
    Then the slideshow moves on from "1/3"
    When I leave the slideshow
    And I open the first photo in the album grid
    Then the slideshow stays at "1/3"

  Scenario: The play button of a person starts the slideshow
    Given the Immich server has a person "Nora" with 3 photos
    And the app is signed in to the Immich server
    When I open the People section from the navigation rail
    And I open the person "Nora"
    And I start the slideshow with "person_play_slideshow"
    Then the slideshow moves on from "1/2"

  Scenario: The play button of the Photos feed starts the slideshow
    Given the Immich server has 3 loose photos
    And the app is signed in to the Immich server
    When I open the "PHOTOS" feed from the navigation rail
    Then the TV may start its screensaver
    When I start the slideshow with "asset_feed_play"
    Then the TV keeps the screen on

  Scenario: The play button of a folder starts the slideshow, opening a photo from it does not
    Given the Immich server has an album "Folder Play" with 3 photos
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    And I drill down through the folders until a photo opens
    Then the TV may start its screensaver
    When I press the "back" key
    Then the Folders section is shown again
    When I start the slideshow with "folders_play"
    Then the TV keeps the screen on
