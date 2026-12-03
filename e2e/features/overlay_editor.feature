Feature: Photo overlay editor

  Scenario: Open the Compose overlay editor and add a field to a zone
    Given the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I select the "Top left" overlay zone
    And I add the "+ Camera Model" field
    Then the active zone shows "Camera Model"
