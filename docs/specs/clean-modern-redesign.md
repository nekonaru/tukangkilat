# Clean modern redesign (v8.25.0)

## Goal

Make every screen visually consistent and easy to scan without changing
business behavior. Scope is limited to `app/.../ui/theme/` and
`app/.../ui/` screens and components. ViewModels, repositories, API
contracts, DTOs and business logic must not change. UI copy stays
Indonesian; copy changes are clarity-only.

## Done criteria (machine checkable)

- `./gradlew.bat :shared:test :backend:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` passes.
- `ContrastTest` (WCAG AA, light and dark) passes.
- No em dash or en dash in changed files.
- Screens use the shared tokens: radius field/button 12dp, card 16dp,
  sheet 24dp, chip pill; screen margin 16dp; card surface flat with a
  1dp `outlineVariant` border (elevation only for sheet, dialog and
  navigation bar).
- One header pattern: root screens use a large title, detail screens
  use back button plus title.
- One status pattern: every order status uses `StatusChip`.
- Settings and account screens use grouped list rows (icon, title,
  subtitle, chevron) with destructive actions separated.
- Tabs use segmented control for in-screen filters and underline
  `TabRow` for top-level sections; no clickable text as tabs.
- Forms use label above field, 56dp field height, helper/error below.

## Stages

1. Tokens and theme (Type, Shape, Spacing, elevation).
2. Shared components (`DesignSystem.kt`, `TKComponents.kt`) plus preview catalog.
3. Auth and onboarding screens.
4. Consumer screens.
5. Technician screens.
6. Admin screens.
7. Dark mode pass, contrast and accessibility checks, font scaling,
   screenshots, release v8.25.0.
