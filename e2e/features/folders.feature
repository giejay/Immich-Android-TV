Feature: Folders section

  Scenario: Opening Folders on a server with nested folders shows the folder tree without crashing
    Given the Immich server has an album "Folder Album" with 1 photos
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    Then the folders grid is shown
    And the first folder row says how many photos and videos it holds
    When I open the first folder
    Then the folder breadcrumbs are shown

  Scenario: Switching directly from one section to Folders keeps the new section's content
    Given the Immich server has 4 albums with 1 photo each
    And the app is signed in to the Immich server
    When I open the Albums section from the navigation rail
    And I open the Folders section from the navigation rail
    Then the folders grid is shown

  Scenario: A scanned demo library shows meaningful folder names and counts
    Given the Immich server has a demo library with nested folders
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    Then the folders grid is shown
    And the first folder row says how many photos and videos it holds
    When I open the first folder
    Then the folder breadcrumbs are shown

  Scenario: Returning to the Folders section after opening a photo does not crash
    Given the Immich server has an album "Folder Album" with 1 photos
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    And I drill down through the folders until a photo opens
    And I press the "back" key
    Then the Folders section is shown again
