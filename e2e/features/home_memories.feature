Feature: Memories on the home screen (#395)

  Scenario: The memories tile shows and plays the memories of all years
    Given the Immich server has an on-this-day memory from 1 year ago with 1 photo
    And the Immich server has an on-this-day memory from 8 years ago with 2 photos
    And the app is signed in to the Immich server
    When I open the home overview from the navigation rail
    Then the home screen shows memories from 8 to 1 years ago
    When I start the slideshow with "bento_hero_tile"
    Then the slideshow moves on from "1/3"

  Scenario: The memories tile shows the year of the photos for a birthday, not the year of birth
    Given the Immich server has a person "Dana" with 2 photos
    And the Immich server has a birthday memory of "Dana", born in 1985
    And the app is signed in to the Immich server
    When I open the home overview from the navigation rail
    Then the home screen shows memories from this year
