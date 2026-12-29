Feature: Signed in with a restricted account that only has shared access

  # Regression coverage for https://github.com/giejay/Immich-Android-TV/issues/306: a dedicated TV
  # account owns no photos and has no partner sharing, so shared albums are its only way in. The
  # partner scenario covers https://github.com/giejay/Immich-Android-TV/issues/404.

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

  Scenario: A viewer sees a partner's photos of a person, also when the partner is not in the timeline
    Given the Immich server has a person "Dana" with 2 photos
    And the viewer account has a partner who is not shown in the timeline
    And the person "Dana" is shared with the viewer account
    And the app is signed in as the viewer account
    When I open the People section from the navigation rail
    And I open the person "Dana"
    Then the screen shows the photos of the person "Dana"

  Scenario: Favorites on a person's page leave out what the owner of a shared album marked
    Given the Immich server has a person "Dana" with 2 photos
    And the owner marked the photos of the person "Dana" as favorite
    And the photos of the person "Dana" are in the album "Family trip" shared with the viewer account
    And the person "Dana" is shared with the viewer account
    And the app is signed in as the viewer account
    When I open the People section from the navigation rail
    And I open the person "Dana"
    Then the screen shows the photos of the person "Dana"
    When I toggle Favorites on the person
    Then the person page has no photos for this filter
