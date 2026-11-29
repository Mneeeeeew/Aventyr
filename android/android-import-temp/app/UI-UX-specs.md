# Task: Analyze and redesign the navigation application's UI/UX

## 1. Product Overview

We are developing an offline Android navigation application using Kotlin and MapsForge for OpenStreetMap rendering.

Its intended users are field services for civil infrastructure—gas, electricity, water utilities, and heating networks; emergency medical services; services that rely on accurate and reliable navigation data in high-stakes environments.

The application currently has:

- Offline map rendering.
- A road graph and Dijkstra-based route calculation.
- Device location tracking through Android GNSS APIs.
- Galileo satellite monitoring.
- Gyroscope and accelerometer monitoring.

The core functionality is already implemented. This task concerns UI/UX improvements, not rewriting the underlying navigation logic.

## 2. Design references

Use Google Maps, Magic Earth, and Waze as UX/UI references.

Focus on:

- Clear visual hierarchy.
- Map-first interface.
- Intuitive navigation controls.
- Readable route information.
- Consistent visual language.
- Good usability on mobile screens.

Do not copy these applications literally.

## 3. Design system

1. Main colors:
    - Light theme: Text — #000000 (black), Background — #F0F0E5 (Soft linen) Accent color — #22594E (Pine Teal)
    - Dark theme: Text — #FFFFFF (white), Background — #0F2823 (Evergreen), Accent color — #008B6F (Jungle Teal)
2. Main font: Montserrat (bold, medium)
3. Choose sizes to serve the readability, clear visual hierarchy and user experience.

## 4. Navigation

### 4.1. Main Navigation Structure

The application should use a map-first navigation structure. The map is the primary workspace and should remain easily accessible from all major sections.

The main navigation should consist of the following sections:

1. **Map**
    - Main application screen.
    - Displays the offline map and current device location.
    - Provides access to search, route planning, and navigation controls.
    - Displays relevant navigation information and device status.
2. **Search**
    - Allows users to search for destinations and points of interest.
    - Supports searching by name, category, or geographic location.
    - Displays search results on the map and in a dedicated results panel.
3. **Routes**
    - Provides route planning functionality.
    - Allows users to select starting points and destinations.
    - Displays calculated routes and their relevant information.
    - Provides access to route options and navigation initiation.
4. **Settings**
    - Contains application preferences and configuration.
    - Provides access to map settings, navigation preferences, and device monitoring options.
    - Includes information about offline map data and available geographic coverage.

The main navigation should be accessible through a bottom navigation bar or another unobtrusive navigation component.

The map screen should receive the greatest amount of available screen space.

### 4.2. Navigation Hierarchy

The following hierarchy defines the intended navigation structure:

- Map
    - Search overlay
    - Destination selection
    - Route preview
    - Active navigation
    - Map layers and display options
- Search
    - Search input
    - Search results
    - POI details
    - Destination selection
- Routes
    - Route planning
    - Start/end point selection
    - Route alternatives
    - Route details
    - Active navigation
- Settings
    - General settings
    - Map settings
    - Navigation settings
    - GNSS and sensor monitoring
    - Offline data management
    - About

The same functionality should not be unnecessarily duplicated across different screens. For example, destination selection should be accessible from both the map and search interfaces while using the same underlying logic.

### 4.3. Navigation Principles

- Keep the main map accessible with minimal interaction.
- Avoid unnecessary screen transitions when performing common navigation tasks.
- Preserve the current map position and zoom level when navigating between sections, unless the user explicitly requests otherwise.
- Use overlays, bottom sheets, and floating controls where appropriate.
- Ensure that navigation controls do not obscure important map information.
- Provide clear visual feedback for the currently selected section.
- Support Android system back navigation consistently.
- Preserve relevant user input when moving between related screens.

## 5. Screen specifications

### 5.1. Main Map Screen

**Purpose:** Provide the primary map interface and access to the application's navigation functionality.

**Required elements:**

1. **Map View**
    - Display the offline map using MapsForge.
    - Support map panning and zooming.
    - Display roads, buildings, and other available map features.
    - Display the current device location when location data is available.
    - Display selected destinations and calculated routes.
2. **Search Bar**
    - Positioned near the top of the screen.
    - Provides access to destination and POI search.
    - Supports navigation to the dedicated search interface.
    - Should remain visually accessible without occupying excessive screen space.
3. **Current Location Button**
    - Returns the map viewport to the current device location.
    - Should distinguish between following the current location and simply centering the map on it.
    - Should provide visual feedback when location tracking is unavailable.
4. **Map Controls**
    - Zoom in and zoom out.
    - Map orientation control.
    - Optional compass indicator.
    - Access to map layers and display preferences.
5. **Bottom Navigation**
    - Provides access to Map, Search, Routes, and Settings.
    - Should not interfere with map interaction.
6. **Device Status Indicator**
    - Provides a compact indication of GNSS status.
    - May display additional information about location accuracy.
    - Should provide access to the detailed GNSS monitoring interface.

**Visual requirements:**

- The map must occupy the majority of the available screen area.
- Floating controls should have consistent dimensions and visual styling.
- UI elements should maintain sufficient contrast against the map background.
- Avoid excessive information displayed simultaneously.
- Use expandable panels for secondary information.

### 5.2. Search Screen

**Purpose:** Allow users to find destinations and points of interest.

**Required elements:**

- Search input field.
- Search results list.
- POI category filters.
- Clear search button.
- Map preview or map selection functionality.
- Destination selection action.

**Search functionality:**

- Search by POI name.
- Search by available POI categories.
- Display relevant information for each result.
- Allow users to select a result and display its location on the map.
- Provide an option to use a selected result as the route destination.

Search results should be displayed in a readable list with the POI name and available supplementary information.

If no results are found, display an appropriate empty state.

### 5.3. Route Planning Screen

**Purpose:** Allow users to calculate and inspect routes between two geographic locations.

**Required elements:**

1. Starting point selection.
2. Destination selection.
3. Option to reverse starting point and destination.
4. Route calculation action.
5. Route visualization on the map.
6. Route information panel.

**Route information:**

- Total route distance.
- Estimated travel time, if available.
- Route characteristics, if supported by the routing implementation.
- Starting point and destination information.

**Route visualization:**

- Highlight the selected route using a clearly distinguishable line.
- Maintain sufficient contrast between the route and the underlying map.
- Clearly identify the starting point and destination.
- Ensure that the selected route remains visible at different zoom levels.

**Route alternatives:**

If multiple routes are supported, display them as selectable alternatives.

Each alternative should provide basic information, such as distance and estimated travel time.

The currently selected route must be visually distinguishable from other alternatives.

### 5.4. Active Navigation Screen

**Purpose:** Provide navigation guidance after the user starts following a calculated route.

**Required elements:**

- Current device location.
- Selected route.
- Destination marker.
- Route overview or remaining distance.
- Current location accuracy indicator.
- Navigation termination control.

If turn-by-turn navigation is implemented, the screen should additionally display:

- Next maneuver.
- Distance to the next maneuver.
- Directional guidance.
- Remaining route distance.
- Estimated arrival time, if supported.

The interface should prioritize navigation information over secondary application controls.

The application must not display unsupported navigation instructions or imply that turn-by-turn guidance is available if only route visualization has been implemented.

### 5.5. POI Details Screen

**Purpose:** Display information about a selected point of interest.

**Required elements:**

- POI name.
- POI category.
- Geographic location.
- Available supplementary information.
- Action to set the POI as a destination.
- Action to display the POI on the map.

The interface should support missing or incomplete POI metadata without displaying broken or misleading information.

### 5.6. GNSS and Sensor Monitoring Screen

**Purpose:** Provide detailed information about the device's positioning system and motion sensors.

This screen should expose the monitoring functionality already implemented in the application.

**GNSS information:**

- Current latitude and longitude.
- Location timestamp.
- Horizontal accuracy.
- GNSS state.
- Number of visible satellites.
- Number of satellites used in the position fix.
- Satellite constellation information.
- Galileo satellite information.

**Galileo information:**

For each detected Galileo satellite, display available information:

- Satellite identifier (SVID).
- Signal strength (C/N0).
- Whether the satellite is used in the current position fix.
- Other available signal information.

**Motion sensor information:**

- Accelerometer readings (X, Y, Z).
- Gyroscope readings (X, Y, Z).
- Measurement timestamps, where available.

**Visual requirements:**

- Separate GNSS information from motion sensor information.
- Use clear labels and measurement units.
- Distinguish between visible satellites and satellites used in the position fix.
- Avoid excessive precision in displayed values.
- Update measurements dynamically without unnecessarily refreshing the entire screen.

### 5.7. Settings Screen

**Purpose:** Provide access to application configuration.

Suggested categories:

**General**

- Application preferences.
- Theme selection, if supported.
- Measurement units.

**Map**

- Map display preferences.
- Map orientation preferences.
- Map layer visibility.
- Available offline map information.

**Navigation**

- Default route preferences.
- Routing profile, if supported.
- Navigation display preferences.

**Device Monitoring**

- GNSS monitoring preferences.
- Sensor monitoring preferences.
- Location update settings, where configurable.

**Offline Data**

- Available map regions.
- Map data status.
- Routing graph availability.
- POI data availability.

Settings must reflect actual application capabilities. Do not introduce non-functional configuration options.

## 6. Interaction logic

### 6.1. Map Interaction

The map should support standard mobile map interactions:

- Single-finger dragging to pan.
- Pinch gestures to zoom.
- Double-tap to zoom in, if supported by the existing map implementation.
- Rotation gestures, if supported.
- Selection of map objects and geographic locations.

Map interactions should remain responsive and should not trigger unintended UI actions.

### 6.2. Current Location Interaction

When the user presses the current location button:

1. Check whether location permission is granted.
2. Check whether location services are available.
3. If a valid location is available, center the map on the current location.
4. If no recent location is available, display an appropriate status message.
5. If location permission is missing, provide an option to grant it.

The application should distinguish between:

- Centering the map once on the current location.
- Continuously following the user's location.

The follow-location mode should be explicitly indicated in the interface.

When the user manually pans the map, automatic following should be suspended or disabled according to the selected interaction policy.

### 6.3. Search Interaction

Expected interaction sequence:

1. User opens Search.
2. User enters a query or selects a POI category.
3. Application displays matching results.
4. User selects a result.
5. Application displays the selected POI on the map or opens its details.
6. User may select the POI as a route destination.

Search input should support editing and clearing without unnecessary screen transitions.

### 6.4. Route Planning Interaction

Expected interaction sequence:

1. User opens route planning.
2. User selects a starting point.
3. User selects a destination.
4. User requests route calculation.
5. Application validates the selected points.
6. Routing engine calculates the route.
7. Application displays the resulting route on the map.
8. User reviews the route information.
9. User may start navigation or modify the selected points.

The application should prevent route calculation when required input is missing.

If route calculation fails, display a meaningful explanation rather than silently failing.

### 6.5. Destination Selection

Users should be able to select destinations through:

- Search results.
- POI selection.
- Direct map interaction.

The selected destination should be represented consistently regardless of the selection method.

The application should preserve the selected destination when switching between related screens.

### 6.6. Active Navigation Interaction

During active navigation:

- The current location should be updated using incoming location measurements.
- The displayed route should remain associated with the selected route.
- The user should be able to return to the route overview.
- The user should be able to terminate navigation.
- The map should support manual interaction without unintentionally terminating navigation.

If automatic route recalculation is not implemented, the application must not imply that it automatically recalculates routes after deviations.

### 6.7. General Interaction Requirements

- All interactive elements must provide visual feedback.
- Buttons must have clearly distinguishable enabled and disabled states.
- Destructive or irreversible actions should require confirmation where appropriate.
- Loading operations should provide feedback.
- Avoid unnecessary confirmation dialogs for routine actions.
- Use Android-standard interaction patterns where possible.
- Ensure that interactive elements have sufficiently large touch targets.

## 7. Application States

The application must provide appropriate visual representations for different operational states.

### 7.1. General UI States

Every screen should account for relevant states:

**Default**

- Normal application operation.
- Required information is available.

**Loading**

- Data or calculations are being processed.
- Display an appropriate loading indicator.
- Prevent duplicate submissions where necessary.

**Empty**

- No relevant data is available.
- Display a meaningful explanation and available actions.

**Error**

- An operation has failed.
- Display a clear error message.
- Provide a recovery action when possible.

**Offline**

- The device has no network connection.
- Offline functionality should remain available where local data is sufficient.
- Clearly identify functionality that requires unavailable external resources.

### 7.2. GNSS States

The GNSS monitoring subsystem should support the following states:

**VALID**

- A sufficiently recent and usable location fix is available.
- Display the current location and available accuracy information.

**DEGRADED**

- Location data is available but its quality is below the desired threshold.
- Display the location while indicating reduced positioning reliability.

**LOST**

- No sufficiently recent location fix is available.
- Preserve the last known location for reference.
- Clearly indicate that the displayed position is not being updated.

The state should be derived from actual location measurements, their age, and the selected quality criteria.

The absence of Galileo satellites alone must not automatically imply that GNSS positioning is unavailable.

### 7.3. Location Permission States

The application should distinguish between:

- Permission not requested.
- Permission denied.
- Permission granted with approximate location.
- Permission granted with precise location.
- Location services disabled.

When permission is unavailable, explain which functionality is affected and provide an appropriate action.

### 7.4. Routing States

The routing subsystem should support:

**IDLE**

- No route calculation is currently in progress.

**CALCULATING**

- A route calculation is being performed.

**SUCCESS**

- A valid route has been calculated.

**NO_ROUTE**

- No valid route exists between the selected points.

**ERROR**

- Route calculation failed due to an unexpected problem.

**INVALID_INPUT**

- Required starting point or destination information is missing or invalid.

Each state should have an appropriate visual representation.

### 7.5. Offline Map and Data States

The application should distinguish between:

- Map data available.
- Map data unavailable.
- Routing graph available.
- Routing graph unavailable.
- POI data available.
- POI data unavailable.

The absence of routing or POI data must not prevent the application from displaying an otherwise available offline map.

### 7.6. Sensor States

For the accelerometer and gyroscope, distinguish between:

- Sensor available and producing measurements.
- Sensor unavailable on the device.
- Sensor available but not currently producing measurements.
- Sensor data temporarily unavailable.

Unavailable sensors should not cause the entire application to fail.

## 8. Technical constraints

### 8.1. Platform and Technology

- Target platform: Android.
- Primary programming language: Kotlin.
- Mapping library: MapsForge.
- Geographic data source: OpenStreetMap.
- Location services: Android Location APIs.
- Satellite monitoring: Android GNSS APIs.
- Motion sensor monitoring: Android Sensor APIs.

Use the existing project configuration and dependency versions unless a change is necessary and explicitly justified.

### 8.2. Architecture

Preserve the existing application architecture wherever possible.

UI components should be separated from business logic and data access.

Prefer the following separation:

- UI layer: Screens, reusable components, UI state.
- ViewModel layer: UI-related state management and user actions.
- Domain layer: Routing, location processing, and application logic.
- Data layer: MapsForge data, routing graph, POI data, and device measurements.

Use the existing architecture as the source of truth. Do not introduce additional architectural layers solely for the sake of restructuring.

### 8.3. UI Implementation

- Use the UI framework already established in the project.
- If Jetpack Compose is already used, continue using Compose.
- Create reusable composable components.
- Keep screen implementations modular.
- Avoid duplicating UI logic.
- Use centralized design tokens for colors, typography, spacing, and shapes.
- Support different screen sizes and densities.
- Respect Android system insets and edge-to-edge layout requirements.

### 8.4. MapsForge Integration

- Preserve the existing MapsForge implementation.
- Do not replace MapsForge with Google Maps SDK or another mapping provider.
- Keep map rendering independent from route calculation.
- Preserve existing map interaction functionality.
- Ensure that UI overlays do not interfere with map gestures.
- Do not assume that MapsForge map files contain routing graph or POI information.

### 8.5. Location and GNSS Integration

- Use Android location permissions appropriately.
- Use `LocationManager` and the existing location acquisition implementation.
- Use `GnssStatus.Callback` for satellite monitoring.
- Distinguish between visible satellites and satellites used in the position fix.
- Do not assume that `GPS_PROVIDER` means GPS-only positioning.
- Do not claim Galileo-only positioning unless a dedicated positioning implementation actually supports it.
- Handle location updates asynchronously.
- Avoid unnecessary location requests and excessive UI updates.
- Respect Android background location restrictions.

### 8.6. Sensor Integration

- Preserve the existing accelerometer and gyroscope implementation.
- Avoid registering multiple unnecessary sensor listeners.
- Manage sensor listener lifecycles appropriately.
- Use appropriate sampling rates.
- Avoid updating unrelated UI components when sensor measurements change.

### 8.7. Performance

The application should remain responsive during:

- Map rendering.
- Map interaction.
- Route calculation.
- GNSS updates.
- Satellite status updates.
- Sensor data acquisition.

Expensive operations must not block the main UI thread.

Avoid unnecessary object allocation and excessive recomposition.

Use appropriate state management and background execution mechanisms.

### 8.8. Offline-First Requirements

The core map and routing functionality must operate without an internet connection, provided the required local data is available.

Do not introduce mandatory online dependencies for existing offline functionality.

Clearly distinguish between local functionality and features that require external services.

### 8.9. Permissions and Lifecycle

- Request permissions only when required by a user action or feature.
- Handle permission denial gracefully.
- Register and unregister location and sensor listeners according to the relevant lifecycle.
- Avoid unnecessary background resource consumption.
- Handle application pause, resume, and termination correctly.

### 8.10. Code Modification Constraints

- Inspect existing implementations before modifying them.
- Preserve working functionality.
- Avoid unnecessary dependencies.
- Do not rewrite entire subsystems when a localized modification is sufficient.
- Do not introduce placeholder functionality disguised as implemented features.
- Document significant architectural changes.
- Ensure that new components integrate with existing ViewModels and repositories.