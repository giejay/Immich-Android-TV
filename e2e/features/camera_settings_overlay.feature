Feature: Camera settings in the photo overlay

  Scenario: The slideshow shows the lens and the exposure settings of a photo
    Given the Immich server has an album "Camera Album" with a photo taken at 35 mm, f/2.8, 1/250 s and ISO 400 with the lens "E2E 24-70mm F2.8"
    And the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I select the "Top left" overlay zone
    And I add the "Lens" field
    And I select the "Top right" overlay zone
    And I add the "Aperture" field
    And I select the "Bottom left" overlay zone
    And I add the "Shutter speed" field
    And I select the "Bottom center" overlay zone
    And I add the "ISO" field
    And I select the "Bottom right" overlay zone
    And I add the "Focal length" field
    And I press the "back" key
    And I open the slideshow from album "Camera Album"
    Then the photo overlay shows "E2E 24-70mm F2.8"
    And the photo overlay shows "35 mm"
    And the photo overlay shows "ƒ/2.8"
    And the photo overlay shows "1/250 s"
    And the photo overlay shows "ISO 400"

  Scenario: The slideshow shows the camera settings combined on one line
    Given the Immich server has an album "Camera Album" with a photo taken at 35 mm, f/2.8, 1/250 s and ISO 400 with the lens "E2E 24-70mm F2.8"
    And the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I select the "Top left" overlay zone
    And I add the "Camera settings" field
    And I press the "back" key
    And I open the slideshow from album "Camera Album"
    Then the photo overlay shows "ƒ/2.8 1/250s ISO400 35mm"
