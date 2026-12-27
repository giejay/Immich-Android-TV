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

  Scenario: Opening a folder puts focus on its first subfolder
    Given the Immich server has a demo library with nested folders
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    And I open the folder "/demo-library"
    Then "folder_row_/demo-library/2024" has focus
    When I press the "center" key
    Then "folder_row_/demo-library/2024/Alps Trip" has focus
    When I press the "center" key
    Then "folder_up" has focus
    When I press the "back" key
    Then "folder_row_/demo-library/2024/Alps Trip" has focus
    When I press the "up" key
    Then "folder_up" has focus

  Scenario: Returning to the Folders section after opening a photo does not crash
    Given the Immich server has an album "Folder Album" with 1 photos
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    And I drill down through the folders until a photo opens
    And I press the "back" key
    Then the Folders section is shown again

  Scenario: Leaving the preview goes back to the previewed folder
    Given the Immich server has a demo library with nested folders
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    And I open the folder "/demo-library"
    And I open the folder "/demo-library/2025"
    And I preview the folder "/demo-library/2025/Longs Peak"
    And I press the "right" key
    Then a preview photo has focus
    When I press the "left" key
    Then "folder_row_/demo-library/2025/Longs Peak" has focus
    When I press the "left" key
    Then "nav_item_FOLDERS" has focus
    When I press the "right" key
    Then "folder_row_/demo-library/2025/Longs Peak" has focus

  Scenario: Closing a photo from the preview returns to the photo shown last
    Given the Immich server has a demo library with nested folders
    And the app is signed in to the Immich server
    When I open the Folders section from the navigation rail
    And I open the folder "/demo-library"
    And I open the folder "/demo-library/2025"
    And I preview the folder "/demo-library/2025/Longs Peak"
    # The slideshow shows these square photos in pairs, so one page further starts at the third photo.
    And I press the "right" key 3 times
    Then a preview photo has focus
    When I remember the focused element
    And I press the "left" key 2 times
    And I press the "center" key
    Then "folders_screen" is not visible
    When I press the "right" key
    And I press the "back" key
    Then the Folders section is shown again
    And the remembered element has focus again
