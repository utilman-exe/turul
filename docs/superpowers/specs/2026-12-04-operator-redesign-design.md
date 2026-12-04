# Stryker redesign — "Operator" monochrome HUD (Phase 1)

**Date:** 2026-12-04
**Status:** Design — awaiting approval
**Scope of this doc:** Phase 1 only — the design-system foundation, the navigation shell, and the home/dashboard. Later phases (feature screens) are named but not specified here.

---

## Intent and why

Stryker is a capable mobile pentest toolkit, but its UI works against it:

- **Navigation is buried.** Every one of ~15 tools lives behind a hamburger drawer (categories ESSENTIALS / WIRELESS / NETWORK / OFFENSIVE / TOOLS / ROOT). Reaching any tool is tap-hamburger → scroll → tap.
- **No real design system.** 349 hardcoded hex colors sit inline across the layouts, so the (existing) dark theme can't take effect consistently and the palette reads as loud, mismatched Material pastels.
- **The chrome is inconsistent.** The top bar is a hand-built grey `LinearLayout`, not a Material app bar, so it fights the Material 3 surfaces elsewhere. Type and spacing have no shared scale (Lato + monospace, some sizes set in `dp`).

The owner's direction: make it **easier to use and better looking**, with a **black-and-white, _ctOS_-inspired surveillance-HUD** aesthetic (original take — no game logos/branding). Chosen specifics, validated against live mockups:

- **"Operator"** personality — dark, calm, console-like.
- **Monochrome HUD** — near-black base, white/grey UI, hairline grid texture, corner brackets on panels, monospace readouts, numbered tiles, inverted (black-on-white) active states.
- **"Mono + signal"** — the shell is strictly black/white/grey; **red / amber / green appear only for status and severity** (engine up, a critical finding), so risk stays readable at a glance.
- **Bottom navigation** replaces the drawer so top destinations are one reach away.

**Success looks like:** opening the app lands on a coherent monochrome home where engine status is legible instantly and any tool is reachable in ≤2 taps; the look is consistent across the app shell; and the new visual language is defined as reusable tokens/components so later screens inherit it cheaply.

## Goals (Phase 1)

1. A **design-token + component system** for the monochrome HUD: color tokens, type scale, spacing/radius, and reusable styles/components (HUD panel, tool tile, section header, status row, app bar, bottom nav).
2. A **new navigation shell**: bottom `NavigationBarView` with top-level destinations **Home · Tools · Shell · Settings**, a Material app bar, drawer removed as an entry point.
3. A **redesigned home/dashboard** in the new language: status hero (engine/arch/IP/sessions), quick-access tool grid, and a path to the full tool list — preserving the existing engine start/stop controls and behavior.
4. A **Tools screen** that renders the full categorized tool set from the existing registry, reusing the current rootless/VM gating and `changeFragment` path.

## Non-goals (Phase 1)

- Redesigning individual feature screens (Wi-Fi, Nmap, Nuclei, terminal, MAC changer, …) beyond what the shared theme/tokens give them for free. Those are later phases.
- A light theme. The chosen look is dark-first; a light mono variant is a possible later phase, not now.
- Any Jetpack Compose migration. Stays XML + Java.
- Any change to tool behavior, the engine/VM lifecycle, or the `.dev` build variant work already done on `build/dev-variant`.

## Anti-goals (what would make this a failure even if it "works")

- Flipping the base theme to dark and leaving critical screens unreadable because their inline light colors weren't addressed. The **shell** (home, tools, app bar, bottom nav, dialogs) must be fully coherent; feature screens that look rough are **flagged for the next phase**, never left broken on a path the user needs.
- Hiding or regressing any existing functionality in the name of a cleaner look.
- A redesign that only repaints and doesn't fix the "everything's behind a hamburger" problem.

## Constraints

- **Platform:** minSdk 24, targetSdk 37, Material Components 1.14.0, Java + XML. No Compose.
- **Reuse, don't rewrite, the tool plumbing.** `MainActivity` holds `DRAWER_SPECS` (a `LinkedHashMap<rowId, DrawerSpec{title, iconRes, activeTint}>`), `wireDrawerRows`, and `changeFragment(itemId)` with `ROOT_ONLY_IDS` / `VM_INDEPENDENT_IDS` gating and the `Receiver` interface. Phase 1 changes **entry points** and may extend the registry with **category metadata** (see Resolved build decisions #2); it does **not** change tool targets, the gating logic, or `changeFragment`.
- **Dark baseline already exists:** `values-night` already parents `Theme.Material3.Dark.NoActionBar`. Phase 1 makes the app dark-first (see Approaches / open items).
- Must not break the rootless/VM engine gating or the engine lifecycle on `Dashboard`.
- Keep APK buildable with the current toolchain (JDK 17, NDK 25.1.8937393).

## Approaches considered

**1. Design-system-first, then cascade — CHOSEN.**
Build the monochrome HUD as real tokens + component styles, replace the navigation shell, rebuild the home/dashboard as the showcase. Every screen inherits the tokens immediately; high-traffic screens are polished per phase afterward.
*Pro:* fast visible payoff, consistent, low-risk, reversible per screen. *Con:* untouched screens look transitional until their phase.

**2. Full Jetpack Compose rewrite.** Cleanest long-term but an enormous, high-risk rewrite of a working 75k-line app; months before anything ships. **Rejected** as disproportionate.

**3. Reskin only** (palette + dark fix, keep the drawer and all layouts). Quickest, but leaves navigation buried — doesn't deliver "easier to use." **Rejected** as a half-fix.

**Decision:** Approach 1, phased. Phase 1 = design system + navigation + home (this doc).

## The design — decided

### Dark-first
The app ships a single **dark** monochrome theme in Phase 1 (the chosen look is black). The app **pins night mode** so the existing `values-night` dark theme always applies; it does not follow the device's system light/dark setting and ships no light toggle this phase. *(Mechanism and rationale: Resolved build decisions #1.)*

### Color tokens (the single source of truth)
Introduce semantic tokens in `colors.xml`; all shell UI references tokens, never raw hex.

| Token | Value | Use |
|---|---|---|
| `hud_base` | `#050506` | screen background |
| `hud_surface_1` | `#0E0F12` | panels, tiles |
| `hud_surface_2` | `#141518` | raised/pressed |
| `hud_hairline` | `#24262B` (≈ white @ 14%) | borders, dividers |
| `hud_grid` | white @ 3.5% | background grid lines |
| `hud_text` | `#F2F2F2` | primary text |
| `hud_text_dim` | `#B8B8B8` | secondary |
| `hud_text_mute` | `#7A7A7A` | tertiary / labels |
| `hud_text_faint` | `#555555` | tile index numbers |
| `hud_inverse_bg` | `#FFFFFF` | active chip / selected fill |
| `hud_inverse_fg` | `#000000` | text on inverse |
| `hud_accent` | `#FFFFFF` | active states, selection, focus |
| `signal_ok` | `#3DDC84` | safe / engine up |
| `signal_warn` | `#FFB020` | warning / booting |
| `signal_crit` | `#FF5A5A` | critical / offline-error |

Severity/status is the **only** place signal colors appear. The existing `green`/`yellow`/`red` and per-tool accent colors are remapped: status usages → signal tokens; decorative per-tool colors → monochrome (white icon on hairline tile). Migration of the 349 inline colors is shell-first in Phase 1, screen-by-screen later.

### Type scale
A shared scale via text-appearance styles:

- **Brand/wordmark:** sans, 800, uppercase, letter-spacing .14em.
- **Headline** 20 / 700 · **Title** 16 / 600 · **Body** 14 / 400 · **Label** 12 / 500.
- **Mono** (data readouts, status lines, tile labels, section indices): a bundled monospace font, 9–13sp, uppercase + letter-spacing .08–.16em for labels. *(Font choice left to the builder — the project already ships SourceCodePro / UbuntuMono / ZedMono in the terminal module to draw from.)*

Sizes move from `dp` to `sp` for text. Spacing scale: 4/8/12/16/20/24dp (4dp base). Radius: panels/tiles sharp — `r_sm` 4dp, `r_md` 6dp; the status hero uses 0dp with corner brackets.

### Components (reusable)
- **HUD panel** — hairline 1px border + four white corner brackets + optional `hud_surface_1` fill. Delivered as a reusable custom `ViewGroup` (`HudFrame`) that draws border + brackets, or an equivalent layer-drawable. *(Builder picks the cleanest implementation.)*
- **Grid background** — a tiling drawable (~26dp cells, `hud_grid` lines) applied to shell screen roots.
- **App bar** — logo tile (notched/clipped square, inverse), uppercase wordmark, right-aligned monospace sys-readout (node id · arch · root). Replaces the hand-built grey bar.
- **Bottom nav** — `NavigationBarView` styled mono: white active icon + 2dp top indicator, monospace uppercase labels, dim inactive. Destinations: Home · Tools · Shell · Settings.
- **Tool tile** — square, hairline border, white icon, monospace label, index number top-right; border/number take a signal color when the tool is gated/critical.
- **Section header** — mono index (`01`) + uppercase label + hairline rule.
- **Status row** — signal dot + monospace main + inverse stat chip + dashed progress bar.

### Navigation shell
- `activity_main` root changes from `DrawerLayout` to a `CoordinatorLayout` (or `LinearLayout`) with the content container + a `NavigationBarView` at the bottom.
- **Home** → `Dashboard` fragment. **Tools** → new `ToolsFragment` rendering the categorized grid from `DRAWER_SPECS` (reusing gating + `changeFragment`). **Shell** → the terminal entry (existing `NeoTermActivity`/launcher). **Settings** → `SettingsNew`.
- Deep tool screens still open via `changeFragment` and show a back affordance in the app bar; bottom nav stays visible for top destinations.
- Drawer, hamburger, and `drawer_content` are removed as entry points. `DRAWER_SPECS` stays as the tool registry (the one source of truth for Tools + home quick-access).
- Rootless/VM gating (`ROOT_ONLY_IDS`, `VM_INDEPENDENT_IDS`, the toasts) is preserved exactly.

### Home / dashboard
Rebuilt in the new language while **preserving existing engine controls and behavior** (start/stop, status polling):
- **Status hero** (HUD panel w/ brackets): engine state + signal dot, arch chip, `root@stryker:~#` readout line with IP / interface / session count, dashed activity bar.
- **Quick access**: a small grid of favorite/most-used tools (from the registry), monochrome tiles.
- **Recent activity / log peek**: a compact mono list linking into Logs.
- Existing custom views are restyled to mono (e.g. `VmRingView` as a mono ring) or replaced by the grid background where they were decorative (`AuroraView`).

## Resolved build decisions (from builder review)

1. **Dark-first = pin night mode.** Phase 1 calls `AppCompatDelegate.setDefaultNightMode(MODE_NIGHT_YES)` at startup so the existing `values-night` dark theme always applies, regardless of the device's system setting. This is the small, low-risk option and avoids the anti-goal of rewriting the light theme and its 349 inline light hexes. The app does **not** follow the system light/dark setting in Phase 1 and ships **no light toggle** (a light mono variant / toggle is a possible later phase). Views that branch on `uiMode` themselves (`IntroBackgroundView.java`, `ThanksBackgroundView.java`, dashboard `AuroraView`) must be verified to read "night" consistently under the pin.

2. **Tools categories = extend the registry.** Add a `category` field to `DrawerSpec` (or a parallel rowId→category map) so the categorized Tools grid still has its data after `drawer_content.xml` is removed. This intentionally relaxes the original "not this registry" constraint: Phase 1 **may extend the registry with category metadata**, but still must not change tool targets or the gating logic.

3. **"Shell" is an action, not a latched destination.** Tapping the Shell item launches the existing terminal activity (`NeoTermActivity`) and the bottom nav keeps the previously selected destination (Home/Tools) highlighted — it does not stay selected on "Shell".

4. **Settings becomes a real top-level destination.** It shows `SettingsNew` through the normal destination path, replacing the bespoke top-bar `settings_icon` → `TempFragment`/`popChild` entry for the top level; deep settings sub-screens keep the app-bar back affordance. The old special-cased settings entry point is retired.

## What's left to the builder

- Implementation choice for the HUD panel (custom `HudFrame` view vs layer-drawable) and the grid background drawable.
- Which monospace font to bundle into `app/res/font` (from the mono fonts the project already ships).
- Exact composition/order of the home sections within the decided elements, and which tools are "favorites" in quick-access (sensible default: Wi-Fi, LAN, Nmap, Nuclei, Terminal, Hashcrack — owner can retune).
- Reusing/retinting existing tool icon drawables to white strokes.
- Per-screen handling notes for any feature screen whose inline colors render poorly once dark-first lands (flag list for Phase 2, don't fix in Phase 1).

## Later phases (named, not specified here)

- **Phase 2+:** redesign feature screens in order of use (likely Wi-Fi suite, Nmap, terminal, Nuclei/Arsenal, MAC changer, settings detail), migrating their inline colors to tokens as each is done.
- Possible light mono variant.
