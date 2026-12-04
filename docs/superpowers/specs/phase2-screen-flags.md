# Phase 2 — feature screens needing HUD rework

Phase 1 delivered the design system, the dark-first theme, the bottom-nav shell, the
Tools screen, and a rethemed home dashboard. The theme change makes every screen dark,
but feature screens still carry **hardcoded light colors and saturated per-tool hex**
inline in their layouts, so they look transitional (and some low-contrast) until reworked.

Ranked worst-first by count of inline hardcoded / light colors (`#RRGGBB`,
`light_contrast`, `light_lite_contrast`, `dash_surface`, `toolbar_color`, `white`) in each
layout. Rework = migrate these to HUD tokens and apply the HUD components (HudFrame,
tiles, section headers, grid background).

| Rank | Screen (layout) | Inline colors | Notes |
|------|-----------------|--------------:|-------|
| 1 | `settings_main.xml` (Settings) | 43 | High-traffic; now a top-level nav destination, so do first. |
| 2 | `dialog_wpair_device_actions.xml` | 27 | WhisperPair action sheet. |
| 3 | `fragment_vnc.xml` (VNC desktop) | 25 | |
| 4 | `fragment_about.xml` (About) | 25 | Has a custom FeatureCardStack view to retheme. |
| 5 | `nmap_fragment.xml` (Nmap) | 22 | Common tool. |
| 6 | `settings_vm.xml` (VM settings) | 21 | |
| 7 | `fragment_macchanger.xml` (MAC changer) | 21 | |
| 8 | `local_device_view.xml` / `local_fragment.xml` (LAN) | 19 / 17 | LAN scanner. |
| 9 | `activity_hid_ide.xml` (HID editor) | 19 | Has custom LinedEditText. |
| 10 | `fragment_wpair_terminal.xml`, `fragment_wpair_main.xml` | 18 / 14 | |
| 11 | `fragment_nuclei_install.xml`, `fragment_nuclei_main.xml` | 18 / 13 | |
| 12 | `dialog_hydra.xml`, `fragment_hydra_install.xml` | 18 / 17 | |
| 13 | `fragment_metasploit_install.xml`, `fragment_metasploit.xml` | 16 / 14 | |
| 14 | `coremanager_fragment.xml` (Core manager) | 15 | |
| 15 | `wifi_fragment.xml` (Wi-Fi) | 12 | Primary tool; small count but high use — prioritize despite rank. |

**Suggested Phase 2 order** (use × traffic, not raw count): Settings → Wi-Fi → Nmap →
LAN → the install screens (Nuclei/Metasploit/Hydra) → the rest.

**Also pending from Phase 1** (deliberately deferred, see the design doc / ledger rulings):
- Dashboard quick-access tiles still use per-tool accent hex and some grey text; migrate to
  monochrome tiles.
- A light mono theme / toggle (Phase 1 is dark-only, pinned).
- Visual acceptance screenshots for the shell, Tools, and home were deferred because the
  test device was asleep/locked during the reinstall — capture them on a live device.
