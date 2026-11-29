# UI/UX Redesign Implementation Plan

Redesign the offline Android navigation application according to `UI-UX-specs.md`, implementing a map-first navigation structure with bottom navigation (Map, Search, Routes, Settings), custom design system colors & typography, and dedicated screens for Search, Route Planning, Settings, and GNSS/Sensor Monitoring.

## User Review Required

> [!IMPORTANT]
> - **Color Scheme**: Implementing Light theme (Soft linen background `#F0F0E5`, Pine Teal accent `#22594E`, Black text `#000000`) and Dark theme (Evergreen background `#0F2823`, Jungle Teal accent `#008B6F`, White text `#FFFFFF`).
> - **Navigation Structure**: 4-tab bottom navigation (Map, Search, Routes, Settings) keeping the map fully accessible and persistent where appropriate.

## Open Questions

- None. Requirements are fully specified in `UI-UX-specs.md`.

## Proposed Component Hierarchy & Changes

### 1. Design System & Theme (`ui/theme/`)
- **[MODIFY] [Color.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/theme/Color.kt)**: Define color tokens for Light (Soft linen `#F0F0E5`, Pine Teal `#22594E`, Black) and Dark (Evergreen `#0F2823`, Jungle Teal `#008B6F`, White) themes.
- **[MODIFY] [Theme.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/theme/Theme.kt)**: Configure Material 3 light and dark color schemes matching the design spec.
- **[MODIFY] [Type.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/theme/Type.kt)**: Configure typography (Montserrat font family / styling).

### 2. Navigation & Main Scaffolding (`ui/`)
- **[NEW] [MainNavigation.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/navigation/MainNavigation.kt)**: Implements Bottom Navigation bar with 4 tabs (Map, Search, Routes, Settings) and NavHost.
- **[MODIFY] [MainActivity.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/MainActivity.kt)**: Host `MainNavigation` inside `MapsForgeTesterTheme`.

### 3. Feature Screens (`ui/`)
- **[MODIFY] [MapScreen.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/map/MapScreen.kt)**: Refine map screen layout (Map view, search bar trigger, current location button, map controls, GNSS status indicator widget).
- **[NEW] [SearchScreen.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/search/SearchScreen.kt)**: Search input, POI category filters, search results list, POI details view, destination selection.
- **[NEW] [RoutesScreen.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/routes/RoutesScreen.kt)**: Route planning, start/end point selection, route calculation, route distance/time summary, alternative routes, start navigation action.
- **[NEW] [SettingsScreen.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/settings/SettingsScreen.kt)**: General settings, map settings, navigation settings, detailed GNSS & Sensor Monitoring (satellites, Galileo, accelerometer, gyroscope), offline data management, about.

### 4. ViewModels (`ui/`)
- **[MODIFY] [MapViewModel.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/map/MapViewModel.kt)**: Expand or coordinate state for search, routing, and device monitoring across tabs.
- **[NEW] [SearchViewModel.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/search/SearchViewModel.kt)**: Handles POI search, categories, and selected destination.
- **[NEW] [RoutesViewModel.kt](file:///C:/Users/Daria/AndroidStudioProjects/MapsForgeTester/app/src/main/java/com/example/mapsforgetester/ui/routes/RoutesViewModel.kt)**: Handles route planning, start/end points, Dijkstra routing, and active navigation state.

## Verification Plan

### Automated Tests
- Run existing unit tests: `./gradlew test`
- Run UI tests or instrumented tests if applicable.

### Manual Verification
- Deploy app to emulator/device and test bottom navigation (Map, Search, Routes, Settings).
- Verify light and dark themes with Soft linen / Evergreen backgrounds and Pine Teal / Jungle Teal accents.
- Test map interaction, search functionality, route planning (Dijkstra), and GNSS/Sensor monitoring.
