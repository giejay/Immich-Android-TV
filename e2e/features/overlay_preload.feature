Feature: Overlay text of the next photo is loaded ahead of time

  # Timeline photos come without a description, so the app fetches it per photo. Changing it on the
  # server tells apart text that was loaded before and after moving on. Two portraits share a slide.
  Scenario: The text of the next photo is loaded while the current photo is on screen
    Given the Immich server has two portrait photos described "First pair" and two described "Second pair"
    And the app is signed in to the Immich server
    When I open the Timeline section from the navigation rail
    And I open the first timeline mosaic photo
    Then the photo overlay shows "First pair" on both photos
    When all photos get the description "Loaded late" on the server
    And I press the "right" key
    Then the photo overlay shows "Second pair" on both photos
