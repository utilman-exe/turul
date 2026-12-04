# Stryker × Kali NetHunter integration — design

**Date:** 2026-12-04
**Status:** Design — awaiting approval to implement
**Origin:** Pentest-phone setup session (OnePlus 6 "enchilada", LineageOS 22.2, Magisk 31.1, NetHunter 2026.3). The user's own app and phone; authorized.

## Intent and why

Stryker ships and mounts **its own** Kali-like chroot at `/data/local/stryker/release` (~4 GB), which largely duplicates the full **Kali NetHunter** chroot already on the phone at `/data/local/nhsystem/kali-arm64` (~9.3 GB, Kali Rolling). Goal: keep Stryker's one-tap UI as the front end but run its flows against **NetHunter's** chroot, so the user gains NetHunter's complete toolset and drops the duplicated 4 GB.

**Success (first milestone):** one existing Stryker action runs successfully inside `/data/local/nhsystem/kali-arm64`, plus this document with a file-level change list. Larger refactors only after the user confirms scope and approach.

## Hard prerequisite (user action, not code)

Magisk 31.1 removed reactive root prompts — apps must be **pre-granted** root in **Magisk → Superuser**. `com.zalexdev.stryker.dev` currently has **no grant**; every chroot action (`busybox chroot`, bind mounts) needs root. The user must grant it before any of this works. This is on the phone and cannot be done from code.

## How Stryker uses its chroot today (as-built)

Two authorities define the chroot root, and they must stay in sync:

1. **Java:** `Core.CHROOT_ROOT = "/data/local/stryker/release"` ([Core.java:99](../../../app/src/main/java/com/zalexdev/stryker/utils/Core.java)). `CHROOT_MARKER = CHROOT_ROOT + "/6.5"` is Stryker's own version stamp.
2. **Shell:** `assets/bootroot_env` sets `MNT="/data/local/stryker/release"`. `assets/chroot_exec` sources it and runs `busybox chroot "$MNT" … $cmd`. `assets/bootroot` does Stryker's own bind mounts (`/proc`, `/sys`, `/dev`, DNS) into `$MNT`.

Command path: Java `Core.EXECUTE = <files>/chroot_exec` → `chroot_exec` → `bootroot_env` (`$MNT`) → `busybox chroot $MNT …`.

Lifecycle: `Core.mountCore()` runs `<files>/bootroot`; `isMounted()`/`isChrootMounted(CHROOT_ROOT)` check mounts under the root; `GuestCore` installs/extracts Stryker's chroot and writes the `6.5` marker; onboarding (`Slide3`) extracts the downloaded chroot tarball into `/data/local/stryker`.

## Approaches

**#1 — Shared chroot path (CHOSEN for the proof-of-concept).**
Point Stryker's chroot root at `/data/local/nhsystem/kali-arm64` and let its existing flows run there. Least code; the work is the hardcoded paths, the install/marker logic, mount ownership, and the delete guard. Best first proof.

**#2 — Delegate to NetHunter Terminal** via `com.offsec.nhterm/.ui.term.NeoTermRemoteInterface` intents. Keeps the apps separate and lets NetHunter own the chroot lifecycle (mounts, networking). Good once #1 proves the model; larger UI-plumbing change.

**#3 — Local job daemon inside the Kali chroot** (Unix socket / localhost port, JSON in/out); Stryker becomes a thin UI over it. Cleanest and most scriptable long-term, most work. Target to migrate stable parts to after #1.

**Plan:** prove **#1**, then migrate stable parts toward **#3**. This doc specifies #1; #2/#3 are recorded for direction only.

## Approach #1 — file-level change list

**A. Chroot root (the two authorities)**
- `app/src/main/java/com/zalexdev/stryker/utils/Core.java:99` — `CHROOT_ROOT` → `/data/local/nhsystem/kali-arm64`. Prefer a single source: read it from one constant (or a `BuildConfig`/pref) that both Java and the script use, rather than editing two files that can drift.
- `app/src/main/assets/bootroot_env` — `MNT="…kali-arm64"`. Keep it in sync with the Java constant (ideally Stryker writes `MNT` into an env file at runtime from `CHROOT_ROOT`, so there is one authority).
- `Core.CHROOT_MARKER` (`…/6.5`) — NetHunter's chroot has **no** Stryker `6.5` stamp. Relax the "installed?" check to also accept a valid external chroot (e.g. presence of `/usr/bin` + `/etc/os-release` under the root) so Stryker recognizes NetHunter's chroot as ready.

**B. Mount ownership (avoid conflicts — one owner)**
- `app/src/main/assets/bootroot` + `Core.mountCore()` ([Core.java:738](../../../app/src/main/java/com/zalexdev/stryker/utils/Core.java)) — do **not** run Stryker's own bind mounts when NetHunter already mounted the chroot. `mountCore()` should: if `isMounted()` (mounts already present under the root) → no-op; else reuse NetHunter's start scripts (`bootkali` / NetHunter chroot helpers) instead of Stryker's `bootroot`. NetHunter is the single owner of mount state.
- `Core.isMounted()` / `isChrootMounted(CHROOT_ROOT)` ([Core.java:822](../../../app/src/main/java/com/zalexdev/stryker/utils/Core.java)) — already parameterized on the root; will work once the root changes. Verify it detects NetHunter's existing mounts.

**C. Install / onboarding (skip for an external chroot)**
- `app/src/main/java/com/zalexdev/stryker/engine/GuestCore.java:36-68` — the extract-and-stamp install path must be **skipped** when attaching to NetHunter's chroot (don't extract Stryker's CORE/exploits over it, or do so into a Stryker-owned subdir only). Decide where Stryker's own helper payloads (`CORE/`, `exploits/`) live — a subdir under the Kali chroot it may write, not the whole root.
- `app/src/main/java/com/zalexdev/stryker/appintro/slides/Slide3.java:180,214-215,364,401-403` — the onboarding that downloads+extracts Stryker's chroot into `/data/local/stryker` should detect NetHunter's chroot and offer "attach" instead of "download".
- `app/src/main/java/com/zalexdev/stryker/appintro/slides/Slide2.java:179` — `/data/local/stryker/release/sdcard/Stryker` path check → derive from `CHROOT_ROOT`.
- `EngineType` / `EnginePayload.outdated` / `isChosen` ([engine/](../../../app/src/main/java/com/zalexdev/stryker/engine)) — ensure the CHROOT engine is considered "chosen & current" when a valid external chroot is attached.

**D. Delete guard (critical safety)**
- `app/src/main/java/com/zalexdev/stryker/settings/SettingsHomeFragment.java:304` — `safeDeleteTree("/data/local/stryker")` must **never** touch `/data/local/nhsystem/...`. When attached to NetHunter's chroot, "delete chroot" must be disabled or clearly scoped to Stryker's own subdir only. **NetHunter owns those files.**
- `app/src/main/res/values/strings.xml:207` + `values-zh/strings.xml:192` — "Wiping /data/local/stryker" copy → reflect that only Stryker's own data is removed.
- `Core.java:837` — `/data/local/stryker/beta/sdcard/Stryker` beta check → derive from `CHROOT_ROOT` or retire.

**E. Guest-path mapping**
- `Core.java:630-631` (`CHROOT_ROOT + guestPath`) — already derives from `CHROOT_ROOT`; no change beyond the constant.

## Cross-cutting design rules (from the setup session)

- **One long-lived `su` root shell** — don't spawn `su` per command.
- **NetHunter is the single owner** of the chroot files and mount state; Stryker attaches and must not mutate the chroot from a second app while NetHunter runs. Reuse NetHunter's `bootkali`/chroot helpers for mounts.
- **Wi-Fi adapter is exclusive** — only one tool may hold the adapter at a time; serialize this in Stryker's orchestration.
- **Version coupling / preflight** — a LineageOS update replaces the kernel and can break the NetHunter module Stryker now depends on. Before running, Stryker must check the chroot dir **and** kernel/module are present and fail with a clear message if not.
- **Drop Stryker's own ~4 GB chroot** only after #1 is proven working.

## Proof-of-concept milestone

1. User grants `com.zalexdev.stryker.dev` root in Magisk → Superuser.
2. Point `CHROOT_ROOT` + `bootroot_env` `MNT` at `/data/local/nhsystem/kali-arm64`; relax the marker check (A); make `mountCore()` no-op when already mounted (B); guard delete (D).
3. Run one existing Stryker action (e.g. an Nmap scan, which shells into the chroot) and confirm it executes inside NetHunter's Kali.
4. Report back; then decide how far to take #1 vs begin #3.

## What's left to the builder / open questions for the user

- Where Stryker's own helper payloads (`CORE/`, `exploits/`, scripts) should live inside or beside NetHunter's chroot.
- Whether to keep a fallback to Stryker's own chroot (dual-mode) or commit fully to NetHunter.
- Which single Stryker action is the PoC target (suggest Nmap or the terminal).
- Confirm NetHunter's exact start-script entry points to reuse for mounts (read from the phone during implementation).
