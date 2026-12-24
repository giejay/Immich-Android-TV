Feature: When a photo was taken in the photo overlay (#237)

  Scenario: The slideshow shows the date and time a photo was taken
    Given the Immich server has an album "Time Album" with 3 photos
    And the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I select the "Top left" overlay zone
    And I add the "Date and time taken" field
    And I select the "Top right" overlay zone
    And I add the "Time taken" field
    Then the active zone shows "Time taken"
    When I press the "back" key
    And I open the slideshow from album "Time Album"
    Then the photo overlay shows the date with the time taken
    And the photo overlay shows the time taken on its own
