# VoltDM Design Rules & Token Governance

## 1. Visual Identity & Surface Discipline
- **Color Seed & Identity:** Deep Navy + Electric Blue (`#0B1020` / `#6EA8FE` Dark; `#F5F7FB` / `#245FC7` Light) paired with Teal secondary (`#42D6C5` / `#087F78`) per `VoltDM_UI_Design_Package-g1222y.pdf`.
- **Tonal Surface Hierarchy (No Heavy Border Slop):** Hierarchy comes from Material 3 luminance steps (`surfaceContainerLowest` -> `surfaceContainerLow` -> `surfaceContainer` -> `surfaceContainerHigh` -> `surfaceContainerHighest`). Avoid stacking `1.dp` borders around every card; use `outlineVariant` hairlines only where subtle separation aids scanning (e.g. spec tables, text fields, selected chips).
- **90% Neutral / Focused Accent Rule:** Reserve `MaterialTheme.colorScheme.primary` (`#6EA8FE` / `#245FC7`) strictly for primary CTAs, active progress fill, active navigation tabs, and active toggles.
- **Zero Hardcoded Literals in Screens:** Every screen and component under `ui/screens/` and `ui/components/` MUST read colors from `MaterialTheme.colorScheme.*` or `LocalVoltSemanticColors.current`, spacing from `MaterialTheme.voltSpacing.*`, shapes from `MaterialTheme.shapes.*`, typography from `MaterialTheme.typography.*` / `VoltNumericStyles.*`, and animations from `MotionTokens`. Zero `Color(0xFF...)` or `Brush.linearGradient(...)` inside `ui/screens/` or `ui/components/`.

## 2. Typography & Tabular Numerals
- Primary family: System `FontFamily.SansSerif` (Roboto Flex / system default on Android 14+ with full scaling).
- Distinct sizes capped cleanly across M3 scale + tabular numerals (`fontFeatureSettings = "tnum"`) for all changing transfer numbers (speed, bytes transferred, total bytes, ETA, percentages, thread indices).
- Minimum body/secondary readable contrast: `>= 4.5:1` for text, `>= 3.0:1` for UI icons and outlines across both Light and Dark themes.

## 3. Spacing, Touch Targets & Responsive Grid
- Base scale (`ui/theme/Spacing.kt`): `4, 8, 12, 16, 20, 24, 32, 40, 48` dp (`xxs` through `huge`).
- Screen horizontal outer margin: `20.dp` on phones (`<600dp`), `24.dp` on medium/expanded screens (`>=600dp`).
- Card internal padding: `16.dp`; section gap: `24.dp`; tight metadata gap: `4.dp`–`8.dp`.
- Touch targets: `>= 48.dp` on every interactive button, icon button, chip, or clickable row.
- Icons: Consistent `androidx.compose.material.icons.rounded.*` / `outlined.*` pairing (`Filled/Rounded` for active nav item, `Outlined` for inactive nav items).

## 4. Restrained Motion
- Durations from `MotionTokens` (`150ms` quick state, `250ms` layout transition, `300ms` sheets).
- No decorative infinite pulsing shimmers (`rememberInfiniteTransition` banned).
- Real progress bars animate smoothly only when actual transfer progress advances.
