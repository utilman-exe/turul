# Operator Redesign — Phase 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give Stryker a coherent monochrome ctOS-style "Operator" look and bottom-nav navigation by building a design-token system, a new navigation shell, and a redesigned home dashboard.

**Architecture:** Add semantic HUD color/type tokens and reusable component styles, then retheme the app dark-first (pinned night mode). Replace the hamburger `DrawerLayout` with a Material `NavigationBarView` (Home · Tools · Shell · Settings), surfacing the full tool set through a new categorized Tools screen that reuses the existing `DRAWER_SPECS` registry and `changeFragment` gating. Rebuild the dashboard in the new language while preserving the engine lifecycle.

**Tech Stack:** Android, Java + XML, Material Components 1.14.0, AppCompat. No Compose. minSdk 24 / targetSdk 37.

**Spec:** `docs/superpowers/specs/2026-12-04-operator-redesign-design.md` (read it alongside this plan — the token table, component list, and resolved decisions live there).

## Global Constraints

- Java + XML only; **no Jetpack Compose**; no new runtime dependencies beyond Material 1.14.0 / AppCompat already present.
- minSdk **24**, targetSdk **37**; every API used must be guarded or available at API 24.
- Do **not** change tool targets, `changeFragment`, or the rootless/VM gating (`ROOT_ONLY_IDS`, `VM_INDEPENDENT_IDS`, their toasts). The registry **may** gain category metadata only.
- All shell UI references **semantic tokens** (spec's token table), never raw hex. Text sizes in `sp`.
- Must not break the `.dev` build variant work on this branch, nor the engine/VM lifecycle on `Dashboard`.
- Build gate for every task: `JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew :app:assembleDebug` succeeds.
- **No unit-test infrastructure exists in this project and none is added in Phase 1.** Per-task verification is: (a) the build gate above, plus (b) a visual acceptance check via `adb` install + screenshot when a device is attached. Where a task has checkable pure logic, it adds a lightweight runtime assertion/log instead of a test harness. Commit after each task.

## Review Focus

- **Rootless/VM mode:** on a rootless VM, root-only tools (HID, USB Arsenal, MAC changer) must still be blocked with the existing toast from the new Tools screen and any nav path — verified in Task 6.
- **Forced dark vs self-branching views:** views that read `uiMode` themselves (`IntroBackgroundView`, `ThanksBackgroundView`, dashboard `AuroraView`) must render their dark branch under pinned night mode even if the phone is set to light — verified in Task 2.
- **Deep tool screen + bottom nav:** opening a tool from Tools, then pressing system Back, returns to Tools with the bottom nav intact and correct selection — verified in Task 5.
- **Many tools / small screen:** the Tools grid scrolls fully without the bottom nav covering the last row — verified in Task 6.
- **First launch / app-intro path:** the pinned night mode and new theme must not break the existing app-intro and `Initializing` flow that runs before the dashboard — verified in Task 2.

---

### Task 1: HUD design tokens, type scale, and mono font

**Files:**
- Modify: `app/src/main/res/values/colors.xml` (add token block)
- Create: `app/src/main/res/values/type.xml` (text-appearance styles)
- Create: `app/src/main/res/font/hud_mono.xml` (or `.ttf`) — bundle one monospace face
- Modify: `app/src/main/res/values/dimens.xml` if present, else Create (spacing/radius tokens)

**Interfaces:**
- Produces: color resources `@color/hud_base`, `hud_surface_1`, `hud_surface_2`, `hud_hairline`, `hud_grid`, `hud_text`, `hud_text_dim`, `hud_text_mute`, `hud_text_faint`, `hud_inverse_bg`, `hud_inverse_fg`, `hud_accent`, `signal_ok`, `signal_warn`, `signal_crit` (exact hex per spec token table). Text appearances `TextAppearance.Stryker.{Brand,Headline,Title,Body,Label,Mono}`. Font family `@font/hud_mono`. Dimens `space_1`..`space_6` (4/8/12/16/20/24dp), `radius_sm` (4dp), `radius_md` (6dp).

- [ ] **Step 1:** Add the token colors to `values/colors.xml` using the exact hex values in the spec's token table. Keep existing colors in place (removed later).
- [ ] **Step 2:** Add a monospace font to `res/font` (reuse one of SourceCodePro / UbuntuMono / ZedMono the terminal module already ships) as `hud_mono`.
- [ ] **Step 3:** Create `type.xml` with the six text appearances. Brand: 800/uppercase/letterSpacing .14. Mono: `fontFamily @font/hud_mono`, uppercase label variants. Sizes per spec (Headline 20sp … Label 12sp).
- [ ] **Step 4:** Add spacing/radius dimens.
- [ ] **Step 5: Verify build.** Run the build gate. Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 6: Commit** (`style: add HUD color tokens, type scale, mono font`).

---

### Task 2: Dark-first retheme + night-mode pin

**Files:**
- Modify: `app/src/main/res/values/themes.xml` and `app/src/main/res/values-night/themes.xml`
- Modify: `app/src/main/java/com/zalexdev/stryker/StrykerApp.java` (pin night mode)
- Modify: `app/src/main/res/values/styles.xml` (point `Widget.Stryker.*` at tokens where they set colors)

**Interfaces:**
- Consumes: Task 1 tokens.
- Produces: `Theme.Stryker` rendering the HUD palette (background `hud_base`, surfaces/text from tokens, status/nav bars `hud_base`). App pinned to night mode at process start.

- [ ] **Step 1:** In `StrykerApp.onCreate` (before other UI setup), call `androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);`.
- [ ] **Step 2:** Retheme `Theme.Stryker` in both `values/themes.xml` and `values-night/themes.xml` so both resolve to the HUD dark palette via tokens (so the look holds regardless of which qualifier wins): `android:colorBackground`/`backgroundColor` → `hud_base`, `colorSurface` → `hud_surface_1`, `colorOnSurface`/text colors → `hud_text`, `statusBarColor`/`navigationBarColor` → `hud_base`, `colorPrimary` → `hud_accent`. Keep `NoActionBar` parents.
- [ ] **Step 3:** Update `Widget.Stryker.*` styles that hardcode light colors to reference tokens.
- [ ] **Step 4: Verify (logic).** Add a one-time `StrykerLog` debug line after Step 1 logging `AppCompatDelegate.getDefaultNightMode()`; confirm it reports `MODE_NIGHT_YES (2)` in logcat on launch.
- [ ] **Step 5: Verify build**, then (device attached) install and screenshot: app launches dark; set the phone to **light** mode and relaunch — app still renders dark; walk the app-intro / `Initializing` path and confirm `IntroBackgroundView` shows its dark branch. (Review Focus: forced dark, self-branching views, first-launch path.)
- [ ] **Step 6: Commit** (`style: dark-first HUD theme, pin night mode`).

---

### Task 3: Reusable HUD components (panel, grid, section header, status row, tile style)

**Files:**
- Create: `app/src/main/java/com/zalexdev/stryker/utils/HudFrame.java` (custom `FrameLayout` drawing hairline border + 4 corner brackets)
- Create: `app/src/main/res/drawable/hud_grid_bg.xml` (tiling grid), `hud_tile_bg.xml` (hairline tile), `hud_nav_indicator.xml`
- Modify: `app/src/main/res/values/styles.xml` (styles `Widget.Stryker.Tile`, `Widget.Stryker.SectionHeader`, `Widget.Stryker.StatusChip`)

**Interfaces:**
- Consumes: Task 1 tokens.
- Produces: `com.zalexdev.stryker.utils.HudFrame` with XML attrs `bracketColor` (default `hud_accent`), `bracketLength` (default 10dp), `android:padding`; drawables `@drawable/hud_grid_bg`, `@drawable/hud_tile_bg`; styles `@style/Widget.Stryker.Tile`, `@style/Widget.Stryker.SectionHeader`.

- [ ] **Step 1:** Implement `HudFrame extends FrameLayout` — reads attrs in all three constructors, draws a 1px `hud_hairline` border and four L-shaped `bracketColor` corner marks in `dispatchDraw` (after children). No child-measurement changes.
- [ ] **Step 2:** Create the grid background drawable (~26dp cell, `hud_grid` lines over `hud_base`) and the tile background (`hud_surface_1` fill, `hud_hairline` 1px stroke, `radius_md`).
- [ ] **Step 3:** Add the component styles (Tile: square-ish, tile bg, centered white icon + mono label; SectionHeader: mono index + label + hairline rule).
- [ ] **Step 4: Verify build.**
- [ ] **Step 5: Verify (visual).** Temporarily host a `HudFrame` + one tile + one section header in the dashboard layout root (or a scratch layout), install, screenshot: brackets render at all four corners, grid texture visible, tile shows white icon on hairline border. Revert the scratch hosting.
- [ ] **Step 6: Commit** (`feat: HUD panel view, grid/tile drawables, component styles`).

---

### Task 4: Category metadata on the tool registry

**Files:**
- Modify: `app/src/main/java/com/zalexdev/stryker/MainActivity.java` (`DrawerSpec`, `buildDrawerSpecs`)

**Interfaces:**
- Produces: `DrawerSpec` gains `final String category;` and a new constructor param (category last). A public enum/constant list of category order: `ESSENTIALS, WIRELESS, NETWORK, OFFENSIVE, TOOLS, ROOT`. A helper `static java.util.List<Integer> toolIdsForCategory(String category)` returning rowIds in registry order.

- [ ] **Step 1:** Add `category` to `DrawerSpec` and its constructor.
- [ ] **Step 2:** Assign every entry its category per the current drawer grouping, verbatim:
  - ESSENTIALS: `dasboard_item`, `terminal_item`, `logs_item`
  - WIRELESS: `wifi_item`, `hs_item`, `wpair_item`
  - NETWORK: `lan_item`, `nmap_item`
  - OFFENSIVE: `nuclei_item`, `arsenal_item`, `metasploit_item`
  - TOOLS: `wordlists_item`, `geomac_item`, `vnc_item`, `manager_item`, `about_item`
  - ROOT: `hid_item`, `usb_arsenal_item`, `macchanger_item`
- [ ] **Step 3:** Add `toolIdsForCategory` and the category-order list.
- [ ] **Step 4: Verify (logic).** Add a debug assertion in `buildDrawerSpecs` (or a static init check) that logs any entry whose `category` is null and the total count; confirm logcat shows **0 uncategorized** and 19 specs on launch.
- [ ] **Step 5: Verify build.**
- [ ] **Step 6: Commit** (`feat: category metadata on tool registry`).

---

### Task 5: Navigation shell (bottom nav + app bar, drawer retired)

**Files:**
- Modify: `app/src/main/res/layout/activity_main.xml` (DrawerLayout → CoordinatorLayout/LinearLayout + content container + `BottomNavigationView` + app bar)
- Create: `app/src/main/res/menu/bottom_nav.xml`
- Create: `app/src/main/res/layout/view_hud_appbar.xml` (logo tile + wordmark + mono sys-readout + optional back)
- Modify: `app/src/main/java/com/zalexdev/stryker/MainActivity.java` (nav wiring; remove drawer wiring; Settings as destination; Shell as action)

**Interfaces:**
- Consumes: Task 3 components, Task 4 registry; existing `Receiver.changeFragment`, `fragmentFor`, gating.
- Produces: bottom nav item ids `nav_home`, `nav_tools`, `nav_shell`, `nav_settings`. `flContent` container retained for fragment swaps. App-bar back affordance shown when a deep fragment is on the back stack.

- [ ] **Step 1:** Create `bottom_nav.xml` with the four items (mono/uppercase titles, HUD icons), and the app-bar include; style the nav with `hud_base` bg, `hud_accent` active, `hud_nav_indicator`.
- [ ] **Step 2:** Rewrite `activity_main.xml`: root container, top app-bar include, `flContent` (weight/fill), `BottomNavigationView` pinned bottom; apply `hud_grid_bg` to the content root.
- [ ] **Step 3:** In `MainActivity`: wire `NavigationBarView.OnItemSelectedListener` — `nav_home` → `changeFragment(R.id.dasboard_item)`; `nav_tools` → show `ToolsFragment` (Task 6) via `fragmentManager.replace(flContent, ...)`; `nav_shell` → launch terminal exactly as the existing `R.id.terminal_item` branch does and **return false** so the item doesn't latch; `nav_settings` → show `SettingsNew`. Default selection `nav_home`.
- [ ] **Step 4:** Remove drawer wiring (`wireDrawerRows`, drawer open/close, hamburger, drawer listener) and the top-bar `settings_icon` → `TempFragment` special case; keep `DRAWER_SPECS`, `changeFragment`, `fragmentFor`, gating. Show app-bar back when `getBackStackEntryCount() > 0`, wired to `onBackPressed`.
- [ ] **Step 5: Verify build.**
- [ ] **Step 6: Verify (visual + Review Focus).** Install, screenshot each destination; from Tools open a tool then press Back → returns to Tools, nav intact; confirm Shell launches the terminal and Home/Tools stays selected. (Review Focus: deep-screen back, Shell-as-action.)
- [ ] **Step 7: Commit** (`feat: bottom-nav shell, retire drawer`).

---

### Task 6: Tools screen (categorized grid from the registry)

**Files:**
- Create: `app/src/main/java/com/zalexdev/stryker/tools/ToolsFragment.java`
- Create: `app/src/main/res/layout/fragment_tools.xml`, `app/src/main/res/layout/item_tool_tile.xml`, `app/src/main/res/layout/item_tool_section.xml`
- Create: `app/src/main/java/com/zalexdev/stryker/tools/ToolsAdapter.java` (RecyclerView, section + tile view types)

**Interfaces:**
- Consumes: Task 4 registry + `toolIdsForCategory`; Task 3 tile style / `HudFrame`; `Receiver.changeFragment`, gating.
- Produces: `ToolsFragment` (no-arg) that `MainActivity` shows for `nav_tools`.

- [ ] **Step 1:** Build `fragment_tools.xml` as a `RecyclerView` on `hud_grid_bg` with bottom padding ≥ nav height + `clipToPadding=false`.
- [ ] **Step 2:** Implement `ToolsAdapter` iterating categories in order, emitting a section header per non-empty category then its tiles (3-column grid via `GridLayoutManager` span lookup: headers span full width). Exclude `dasboard_item` (it's Home); keep the rest.
- [ ] **Step 3:** Tile click → `((Receiver) activity).changeFragment(rowId)` so existing gating/toasts apply unchanged. Render gated (root-only) tiles with a `signal_crit` border/number per spec.
- [ ] **Step 4: Verify build.**
- [ ] **Step 5: Verify (visual + Review Focus).** Install, open Tools: all six categories render in order with correct tiles; scroll to the last row — not covered by the nav. On a rootless VM (or by temporarily forcing the rootless branch), tapping HID/USB Arsenal/MAC changer shows the existing "needs root hardware" toast and does not navigate. (Review Focus: rootless gating, many-tools scroll.)
- [ ] **Step 6: Commit** (`feat: categorized Tools screen`).

---

### Task 7: Home / dashboard redesign

**Files:**
- Modify: `app/src/main/res/layout/fragment_dashboard.xml`
- Modify: `app/src/main/java/com/zalexdev/stryker/dashboard/Dashboard.java`
- Modify (restyle only): `app/src/main/java/com/zalexdev/stryker/utils/VmRingView.java`, `AuroraView.java` usage

**Interfaces:**
- Consumes: Task 3 components, Task 4 registry; existing `Dashboard` engine controls and status polling.
- Produces: redesigned dashboard; **no change to engine start/stop logic or method signatures**.

- [ ] **Step 1:** Rebuild `fragment_dashboard.xml` in the HUD language: a `HudFrame` **status hero** (engine state + `signal_*` dot, arch chip, `root@stryker:~#` readout line with IP/interface/session count, dashed activity bar), a **quick-access** 3-tile grid (default: `wifi_item`, `lan_item`, `nmap_item`, `nuclei_item`, `terminal_item`, `hs_item` — bound to `changeFragment`), and a compact **recent-activity** list linking to Logs. Apply `hud_grid_bg`.
- [ ] **Step 2:** Update `Dashboard.java` to bind the new view ids to the existing engine-status/control code paths; keep every existing control and listener. Replace `AuroraView` decorative background with `hud_grid_bg`; restyle `VmRingView` tint to `hud_accent`/`signal_*`.
- [ ] **Step 3:** Grep the touched layout/class for leftover inline hex; replace shell-level ones with tokens. Any feature screen that now renders poorly under dark is **listed** in the plan's follow-up note, not fixed here.
- [ ] **Step 4: Verify build.**
- [ ] **Step 5: Verify (visual).** Install, screenshot Home: status hero legible, quick-access tiles open their tools, engine start/stop still functions (start the engine from Home and confirm status flips). 
- [ ] **Step 6: Commit** (`feat: HUD home dashboard`).

---

### Task 8: Cleanup + Phase 2 handoff note

**Files:**
- Delete/retire: `app/src/main/res/layout/drawer_content.xml`, `drawer_row.xml` and dead drawer code if fully unreferenced
- Create: `docs/superpowers/specs/phase2-screen-flags.md` (list of feature screens needing rework under dark)

**Interfaces:** none produced.

- [ ] **Step 1:** Confirm (grep) drawer layouts/ids are unreferenced after Task 5; remove them and any now-dead helpers.
- [ ] **Step 2:** Walk the main feature screens once (Wi-Fi, Nmap, Nuclei, Arsenal, MAC changer, settings detail) and record in `phase2-screen-flags.md` which look rough under dark-first, worst first.
- [ ] **Step 3: Verify build** (no missing-resource errors from deletions).
- [ ] **Step 4: Commit** (`chore: remove drawer, record Phase 2 screen flags`).

---

## Notes for the executor

- A device may be intermittently unavailable (the owner mentioned a reinstall). When no device is attached, the **build gate is the hard pass**; capture the screenshot acceptance checks as soon as a device is back before calling a task done.
- Build with `JAVA_HOME=/usr/lib/jvm/java-17-openjdk`. Install the `.dev` variant (`com.zalexdev.stryker.dev`) so it sits beside the official app.
