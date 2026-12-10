Feature: Slideshow controls bar and photo details sheet

  Scenario: Open controls bar, cycle interval, open and dismiss Photo Details sheet
    Given the Immich server has an album "Chrome Album" with 3 photos
    And the app is signed in to the Immich server
    When I open the slideshow from album "Chrome Album"
    And I open the slideshow controls bar
    Then the slideshow controls bar is visible
    When I select the slideshow interval pill
    And I open Photo Details from the controls bar
    Then "photo_details_sheet" is visible
    And "details_resume_button" is visible
    When I dismiss Photo Details with Back
    Then "photo_details_sheet" is not visible

  Scenario: Open Overlay editor from the slideshow controls bar and return to slideshow
    Given the Immich server has an album "Overlay Album" with 2 photos
    And the app is signed in to the Immich server
    When I open the slideshow from album "Overlay Album"
    And I open the slideshow controls bar
    Then the slideshow controls bar is visible
    When I open the Overlay editor from the controls bar
    Then "overlay_editor_screen" is visible
    When I press the "back" key
    Then "overlay_editor_screen" is not visible
    When I open the slideshow controls bar
    Then the slideshow controls bar is visible
