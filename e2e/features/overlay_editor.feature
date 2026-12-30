Feature: Photo overlay editor

  Scenario: Open the Compose overlay editor and add a field to a zone
    Given the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I select the "Top left" overlay zone
    And I add the "Camera Model" field
    Then the active zone shows "Camera Model"

  Scenario: Remember the layout brightness and each field's weight after reopening the editor
    Given the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I set the overlay text brightness to 80%
    And I toggle "overlay_field_CITY"
    And I toggle "overlay_field_bold"
    And I press the "back" key
    And I toggle "settings_category_OVERLAY"
    Then the overlay text brightness is 80%
    When I toggle "overlay_field_CITY"
    Then the field uses regular text
    When I toggle "overlay_field_COUNTRY"
    Then the field uses bold text

  Scenario: Remember the color of a field and the height of each spacer after reopening the editor
    Given the app is signed in to the Immich server
    When I open the Photo Overlay editor from Settings
    And I toggle "overlay_field_CITY"
    And I toggle "overlay_field_color_PALE_YELLOW"
    And I toggle "overlay_add_field_row"
    And I toggle "overlay_add_SPACER"
    And I toggle "overlay_field_SPACER_1"
    And I toggle "overlay_field_size_LARGE"
    And I toggle "overlay_add_SPACER"
    And I press the "back" key
    And I toggle "settings_category_OVERLAY"
    And I toggle "overlay_field_CITY"
    Then the overlay field option "color_PALE_YELLOW" is chosen
    When I toggle "overlay_field_SPACER_1"
    Then the overlay field option "size_LARGE" is chosen
    When I toggle "overlay_field_SPACER_2"
    Then the overlay field option "size_MEDIUM" is chosen
