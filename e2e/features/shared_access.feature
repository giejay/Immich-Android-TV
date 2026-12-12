Feature: Signed in with a restricted account that only has shared access

  # Regression coverage for https://github.com/giejay/Immich-Android-TV/issues/306: a dedicated TV
  # account owns no photos and has no partner sharing, so shared albums are its only way in.

  Scenario: A viewer browses an album that was shared with them
    Given the Immich server has a shared album "Shared trip" with 2 photos
    And the app is signed in as the viewer account
    When I open the album "Shared trip"
    Then the screen shows the photos of the album "Shared trip"

  Scenario: A viewer opens a person whose photos are only in a shared album
    Given the Immich server has a person "Dana" with 2 photos
    And the photos of the person "Dana" are in the album "Family trip" shared with the viewer account
    And the person "Dana" is shared with the viewer account
    And the app is signed in as the viewer account
    When I open the People section from the navigation rail
    And I open the person "Dana"
    Then "person_assets_screen" is visible
    And the screen shows the photos of the person "Dana"
