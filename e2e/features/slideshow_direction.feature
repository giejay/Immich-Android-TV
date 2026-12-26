Feature: Start the slideshow forward or backward from the current photo or video (#378)

  Scenario: Start the slideshow from a video and move on to the next item when it ends
    Given the Immich server has an album "Forward From Video" with a video between two photos
    And the app is signed in to the Immich server
    When I open the slideshow from album "Forward From Video"
    And I go to the next item, "2/3"
    And I open the slideshow controls bar
    And I press the slideshow button "forward"
    Then the slideshow reaches "3/3"

  Scenario: Turn a running slideshow around on a video
    Given the Immich server has an album "Turn On Video" with a video between two photos
    And the app is signed in to the Immich server
    When I open the slideshow from album "Turn On Video"
    And I go to the next item, "2/3"
    And I open the slideshow controls bar
    And I press the slideshow button "forward"
    And I press the slideshow button "backward"
    Then the slideshow reaches "1/3"

  # The seeded photos are shown two at a time: 1/5, 3/5 and 5/5. Going back from the first slide
  # continues at the last one.
  Scenario: Play the slideshow backward from a photo
    Given the Immich server has an album "Backward Photos" with 5 photos
    And the app is signed in to the Immich server
    When I open the slideshow from album "Backward Photos"
    And I open the slideshow controls bar
    And I press the slideshow button "backward"
    Then the slideshow reaches "5/5"
