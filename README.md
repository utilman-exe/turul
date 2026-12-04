# Turul

> A free and open-source mobile pentest suite for Android. Authorized testing only.

**Turul** is a reworked, rebranded fork of [zalexdev's **Stryker**](https://github.com/zalexdev/strykerapp) — a curated set of network, wireless and web security tools bundled into a single rooted-Android application and exposed through one unified UI. This fork keeps the original engine but gives it a new identity, a redesigned interface, and a new backend: instead of shipping its own Debian chroot, Turul runs its tools inside an existing **Kali NetHunter** `chroot`, so heavyweight tools (Nmap, Metasploit, Nuclei, Hydra, SearchSploit, etc.) execute natively on the device against the rootfs NetHunter already manages. A built-in terminal (bottom nav → **Shell**, or the **Turul Terminal** launcher icon) drops straight into that chroot — no external shell app required.

> *Turul* is the mythological falcon of Hungarian tradition — the name the rework flies under.

- **Package**: `com.zalexdev.stryker` (release) · `com.zalexdev.stryker.dev` (side-by-side dev build)
- **Version**: 6.5.1
- **Min SDK**: 24 (Android 7.0) · **Target SDK**: 37 · **Compile SDK**: 37
- **License**: [GNU GPL v3.0](LICENSE) (bundled third-party components keep their own licenses — see in-app *About → Open-source licenses*)
- **Source**: [github.com/utilman-exe/turul](https://github.com/utilman-exe/turul)
- **Upstream**: forked from [github.com/zalexdev/strykerapp](https://github.com/zalexdev/strykerapp)

---

## What's different in this fork

- **Kali NetHunter backend** — Turul attaches to NetHunter's existing Kali `chroot` at `/data/local/nhsystem/kali-arm64` instead of installing and mounting its own ~4 GB Debian rootfs. NetHunter owns the mount state; Turul only runs tools inside it. An in-app engine switch still falls back to the rootless QEMU/UML core when root or NetHunter is unavailable.
- **"Mono + signal" ctOS redesign** — a monochrome, Watch Dogs-inspired HUD. The shell is strictly black-and-white; red / amber / green are reserved for status and severity. Hamburger drawer replaced by a **bottom navigation** bar (Home · Tools · Shell · Conf).
- **Command Deck home** — a live operator dashboard: chroot/engine status, host/AP/key metrics, a nearby-wireless radar, a nearby-**Bluetooth** scanner, and one-tap Scan / Shell actions.
- **Turul identity** — new falcon app icon, all user-facing *Stryker* naming replaced, and the shared storage folder moved from `/sdcard/Stryker` to `/sdcard/Turul` (the old path stays readable for migration).
- **Side-by-side dev variant** — the debug build installs as a separate app (`.dev` suffix, "Turul Dev") so it can live next to a release install.

Everything below describes the toolkit the fork inherits and builds on.

---

## Capabilities

| Module | Description |
|---|---|
| **Command Deck** | Live overview of the chroot/engine, host/AP/key counts, a nearby-wireless radar and a nearby-Bluetooth scanner, with quick Scan / Shell actions. |
| **WiFi networks** | Scan, deauth, handshake capture, WPS attacks (Pixie Dust, common pins, custom pins) via external monitor-mode adapters. |
| **Handshakes** | Local handshake storage with rename, share, export to OnlineHashCrack and on-device cracking via Hashcat. |
| **MAC changer** | Inline + dedicated MAC randomizer with persistent profiles. |
| **WhisperPair (BLE)** | Fast Pair device discovery, CVE-2025-36911 vulnerability check and full exploit chain (RAW/RETROACTIVE/EXTENDED_RESPONSE), post-pair account-key write and HFP audio capture/passthrough. |
| **Local network** | Nmap host discovery, port scans, OS fingerprinting, per-device exploit dispatch with a live terminal. |
| **Nmap** | Direct Nmap interface with custom scripts, NSE, and exported reports. |
| **Web scanner (Nuclei)** | Multi-target Nuclei scans with severity-grouped findings and per-finding evidence. |
| **Arsenal** | Custom exploit / scanner database with template arguments (`{IP}`, `{PORT}`, `{MAC}`, `{GW}`, `{MASK}`). |
| **HID Attacks** | DuckyScript-compatible USB HID injection — pure-Java parser (Hak5 v1 + v3 superset), 7 bundled keyboard layouts (US/GB/DE/FR/ES/IT/RU), live execution log and bundled sample payloads. |
| **USB Arsenal** | USB-gadget profile manager — toggle HID keyboard/mouse, mass-storage, RNDIS/ECM/ACM functions on the fly, customise VID/PID/serial, mount `.img`/`.iso` images as removable disks. |
| **Metasploit** | Native MSF console inside the chroot with sessions, payload generation and module browser. |
| **GeoMac** | OSM-based map of captured BSSIDs / handshakes with WiGLE-style export (KML/CSV). |
| **VNC desktop** | Stand-up an in-chroot XFCE/Xfce-VNC session and view it locally. |
| **Core manager** | Mount / unmount / repair the chroot, manage installed components. |

---

## Requirements

- **Rooted Android device** (Magisk or KernelSU recommended).
- **Kali NetHunter installed**, with its Kali `chroot` present at `/data/local/nhsystem/kali-arm64`. (Without NetHunter, use the rootless engine fallback via *Conf → Engine*.)
- **~1 GB free internal storage** for bundled tools, signatures and captures.
- **External monitor-mode USB Wi-Fi adapter** for handshake capture and deauthentication (Atheros AR9271 / Realtek 88XXAU recommended).
- **Gadget-capable kernel (optional)** for HID Attacks and USB Arsenal. Required kernel options:
  - `CONFIG_USB_CONFIGFS=y`
  - `CONFIG_USB_CONFIGFS_F_HID=y`
  - `CONFIG_USB_CONFIGFS_MASS_STORAGE=y` (for mass-storage profiles)
  - `CONFIG_USB_CONFIGFS_RNDIS=y` / `CONFIG_USB_CONFIGFS_ECM=y` (for network profiles)
  - kernel ≥ 3.19, `/sys/class/udc/` populated
  - NetHunter / KernelSU-Next kernels and most modern OEM kernels meet these requirements out of the box.

---

## Build

Standard Android Gradle build. Java 8 sources, ndk-build for native code, R8 minification for release. A JDK 17 toolchain is required for the Android Gradle Plugin.

```bash
# Debug APK (installs side-by-side as "Turul Dev")
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew assembleDebug

# Release APK (minified + R8)
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew assembleRelease

# Install on a connected device
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew installDebug

# Lint
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew lint
```

Output APKs land in `app/build/outputs/apk/`.

### Release signing

Configure these in `~/.gradle/gradle.properties` (or pass via `-P` / environment):

```properties
TURUL_RELEASE_STORE_FILE=/path/to/keystore.jks
TURUL_RELEASE_STORE_PASSWORD=...
TURUL_RELEASE_KEY_ALIAS=...
TURUL_RELEASE_KEY_PASSWORD=...
```

If the variables are not set, the release build is left unsigned so CI / contributors can still produce an APK.

---

## Installation (end users)

1. Install [Kali NetHunter](https://www.kali.org/get-kali/#kali-mobile) so its Kali chroot is present at `/data/local/nhsystem/kali-arm64`.
2. Install the Turul APK on a **rooted** device (`adb install turul-6.5.1.apk` or sideload).
3. On first launch the in-app installer (`AppIntroActivity`) will:
   - Request root (`su`).
   - Request runtime permissions (storage, location, notifications, Bluetooth, audio).
   - Attach to the existing NetHunter chroot (or set up the rootless engine if NetHunter is absent).
   - Install optional components (Metasploit, Nuclei, Hydra, SearchSploit) into the chroot.
4. Open the built-in terminal (bottom nav → **Shell**) for a shell straight into the chroot.
5. Plug in a supported USB Wi-Fi adapter for monitor-mode features.

---

## Project layout

```
app/
├── src/main/java/com/zalexdev/stryker/
│   ├── MainActivity.java            # Single-Activity host, bottom-nav shell
│   ├── about/                       # About / info page
│   ├── appintro/                    # First-launch installer & slides
│   ├── arsenal/                     # Custom exploit/scanner database
│   ├── coremanger/                  # Chroot manage / repair UI
│   ├── custom/                      # POJO domain models
│   ├── dashboard/                   # Command Deck home (live scanners)
│   ├── geomac/                      # OSM map for captured BSSIDs
│   ├── handshakes/                  # Handshake browser + cracking
│   ├── hid/                         # HID Attacks: DuckyScript engine, keymaps, executor, UI
│   ├── hydra/                       # Hydra integration
│   ├── localnetwork/                # LAN scan + exploit dispatch
│   ├── macchanger/                  # MAC randomizer
│   ├── metasploit/                  # MSF integration
│   ├── nmap/                        # Nmap UI
│   ├── nuclei/                      # Web vuln scanner
│   ├── searchsploit/                # ExploitDB browser
│   ├── settings/                    # User settings & engine switch
│   ├── usbarsenal/                  # USB Arsenal: gadget profiles, configfs orchestration
│   ├── utils/                       # Core helpers, HUD widgets, process wrappers
│   ├── vnc/                         # In-chroot VNC desktop
│   ├── wifi/                        # WiFi scan / attack
│   └── wpair/                       # WhisperPair (BLE Fast Pair) module
├── src/main/jni/                    # Native code (ndk-build)
├── src/main/assets/                 # Chroot mount scripts, wordlists, busybox
└── src/main/res/                    # Layouts, drawables, strings, HUD themes
```

> The Java package namespace remains `com.zalexdev.stryker.*` to preserve the fork's history and keep diffs against upstream legible; only the user-facing identity is renamed.

---

## Contributing

PRs and issues are welcome at [github.com/utilman-exe/turul](https://github.com/utilman-exe/turul).

When adding a feature:

- Keep modules self-contained under `com.zalexdev.stryker.<module>`.
- Reuse `Core.java` helpers for SharedPreferences, SQLite, asset extraction and root process execution rather than re-rolling them.
- Funnel root commands through `Core.generateSuProcess()` (direct `su` or chroot dispatch).
- Match the **mono + signal** HUD language — the shell stays monochrome (`hud_*` tokens); reserve `signal_ok` / `signal_warn` / `signal_crit` for status and severity only.
- Keep `targetSdk = 37` and the storage / permission code paths in sync when raising it.

---

## Credits

Turul is a fork of **Stryker** by **zalexdev** — the original author built the toolkit, the chroot tooling and nearly every module this fork inherits. Please support the upstream project:

- Upstream source: [github.com/zalexdev/strykerapp](https://github.com/zalexdev/strykerapp)
- Project site: [stryker.zalexdev.com](https://stryker.zalexdev.com)

---

## License

Turul is free software: you can redistribute it and/or modify it under the
terms of the **GNU General Public License v3.0** as published by the Free Software
Foundation, either version 3 of the License, or (at your option) any later version.
The full text is in [`LICENSE`](LICENSE).

```
Stryker — a mobile pentest suite for Android.
Copyright (C) 2021-2026 zalexdev

Turul — a reworked/rebranded fork of Stryker.
Copyright (C) 2026 the Turul contributors

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <https://www.gnu.org/licenses/>.
```

This fork preserves the original copyright and license. Bundled third-party
components (terminal emulator, SDL/Xorg, custom-tabs, wordlists, PoCs, etc.) are
distributed under their own GPLv3-compatible licenses — see
[`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md) and the in-app
*About → Open-source licenses* screen for attributions.

---

## Disclaimer

Turul is provided **for authorized security testing, education and research only**. You are responsible for complying with all applicable laws and obtaining explicit permission before testing any system or device you do not own. The authors accept no liability for misuse.
