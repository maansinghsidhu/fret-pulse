# FretPulse (`com.fretpulse` / `io.appfactory.fretpulse`) — Button, Feature & Screen Audit Matrix

**Audit Scope**: Every screen, navigation tab, dialog, toggle, chip, slider, canvas interaction, and native Android superpower across `apps/fret-pulse`.

## 1. Global Navigation & Native Android Superpowers

| ID | Screen / Surface | Control / Element | Expected Real Function | Code Status |
|---|---|---|---|---|
| G01 | Bottom NavigationBar / NavigationRail | `Tuner` (`BenchTab.TUNER`) | Switches active screen to Luthier Tuner; Back from other tabs returns here. | Verified (`AppRoot.kt`) |
| G02 | Bottom NavigationBar / NavigationRail | `Pulse` (`BenchTab.METRONOME`) | Switches active screen to Pulse Metronome. | Verified (`AppRoot.kt`) |
| G03 | Bottom NavigationBar / NavigationRail | `Looper` (`BenchTab.LOOPER`) | Switches active screen to A-B Practice Looper. | Verified (`AppRoot.kt`) |
| G04 | Bottom NavigationBar / NavigationRail | `Bench` (`BenchTab.SETTINGS`) | Switches active screen to Bench Settings. | Verified (`AppRoot.kt`) |
| G05 | App Shortcuts (`shortcuts.xml`) | `Chromatic Tuner`, `Tap Metronome`, `A-B Looper` | Launches `MainActivity` directly to target tab via `ACTION_OPEN_*`. | Verified (`MainActivity.kt`) |
| G06 | Glance Home Widget (`FretPulseWidget`) | `Quick Tuner` / `A-B Looper` buttons | Displays streak, total minutes, last tuned note; launches target tab. | Verified (`FretPulseWidget.kt`) |
| G07 | Share / Open-With Audio Intent | `ACTION_SEND` / `ACTION_VIEW` (`audio/*`) | Navigates to `LOOPER` and decodes shared audio URI into local track. | Verified (`MainActivity.kt`, `AppRoot.kt`) |
| G08 | MediaSession Notification (`PracticePlaybackService`) | `Jump to A`, `Play/Pause`, `-5% Speed`, `Close` | Controls `AudioLooperEngine` via `PracticeTransportBridge` from lock screen/shade. | Verified (`PracticePlaybackService.kt`) |

## 2. Screen 1 — Luthier Tuner (`TunerScreen.kt` + `TunerViewModel.kt`)

| ID | Control / Element | Expected Real Function | Code Status |
|---|---|---|---|
| T01 | `-` (Decrease A4 calibration) | Decreases `referenceA4Hz` by 1 Hz (clamped 415..466 Hz), persists in DataStore, updates string peg Hz. | Verified |
| T02 | `+` (Increase A4 calibration) | Increases `referenceA4Hz` by 1 Hz (clamped 415..466 Hz), persists in DataStore, updates string peg Hz. | Verified |
| T03 | `Strobe` (`FilterChip`) | Toggles `strobeRingEnabled` in DataStore and renders/hides rotating strobe ring on dial. | Verified |
| T04 | Preset Tuning Chips (10 built-in + custom) | Selects active `TuningPreset`, persists ID in DataStore, updates `StringPegBenchCard` (hidden on `Chromatic`). | Verified |
| T05 | Custom Tuning Delete (`IconButton`) | Deletes custom tuning from Room DB and falls back to `guitar_standard` if active. | Verified |
| T06 | `+ Custom` (`OutlinedButton`) | Opens `CreateCustomTuningDialog` to create a 4–12 string custom tuning. | Verified |
| T07 | Dialog `Tuning Name` / `Notes CSV` / Instrument chips / `Save Tuning` / `Cancel` | Validates name & 4–12 notes CSV, persists custom tuning in Room DB, selects it. **Fixed**: inline localized validation error now displays inside the dialog instead of being hidden behind it, and repository validation errors use localized string resources. | Fixed & Verified |
| T08 | String Reference Pegs (`E2`..`E4`, etc.) | Plays synthesized harmonic reference tone via `ReferenceTonePlayer`, runs `PitchDetector`, locks dial, updates `lastTunedNote` + widget. **Fixed**: added `weight(1f)` on peg card title so long locales cannot collide with hint text. | Fixed & Verified |
| T09 | `Start Live Mic Tuner` / `Stop Live Mic Tuner` | Requests `RECORD_AUDIO` permission if needed, starts/stops live 44.1 kHz YIN `AudioRecordTunerSource`. **Fixed**: unavailable/interrupted mic errors now use localized `TunerMicError` string resources instead of hardcoded English. | Fixed & Verified |
| T10 | Bench Pitch Calibrator (`-15¢ Flat`, `0¢ Lock`, `+15¢ Sharp`) | Synthesizes detuned/locked test signal through `PitchDetector` to verify needle, color, and lock indicator. **Fixed**: tightened horizontal button padding and centered multi-line text for long translations. | Fixed & Verified |

## 3. Screen 2 — Pulse Metronome (`MetronomeScreen.kt` + `MetronomeViewModel.kt`)

| ID | Control / Element | Expected Real Function | Code Status |
|---|---|---|---|
| M01 | Beat Accent Bars (`BeatAccentBar` 1..N) | Cycles each beat between `ACCENT` -> `MEDIUM` -> `NORMAL` -> `MUTE` and updates `MetronomeAudioEngine`. | Verified |
| M02 | BPM Stepper `-5` / `+5` / `-1` / `+1` | Adjusts BPM (clamped 20..320), updates tempo marking & `MetronomeAudioEngine`, persists in DataStore. | Verified |
| M03 | Tempo Slider (`Slider`) | Continuously updates BPM across `20..320` and persists in DataStore. | Verified |
| M04 | Meter Chips (`2/4`, `3/4`, `4/4`, `5/4`, `6/8`, `7/8`, `9/8`, `12/8`) | Changes `TimeSignature`, resets beat accent count/defaults, persists in DataStore. | Verified |
| M05 | Subdivision Chips (`♩ 1x`, `♫ 2x`, `3 3x`, `♬ 4x`) | Changes `Subdivision`, updates live engine & persists in DataStore. | Verified |
| M06 | `TAP TEMPO` (`OutlinedButton`) | Records tap timestamps, shows tap count, updates BPM from rolling interval average. **Fixed**: centered label text for wrapped locales. | Fixed & Verified |
| M07 | `START PULSE` / `STOP PULSE` (`Button`) | Starts/stops sample-exact `MetronomeAudioEngine` (with timer fallback); logs practice session if >= 30s. **Fixed**: centered label text for wrapped locales. | Fixed & Verified |
| M08 | `Click Audio On` / `Muted` (`FilterChip`) | Toggles `metronomeSoundEnabled` in live engine & DataStore. | Verified |
| M09 | `Haptic Pulse On` / `Haptics Off` (`FilterChip`) | Toggles `metronomeHapticsEnabled` in live engine & DataStore. | Verified |

## 4. Screen 3 — A-B Practice Looper (`LooperScreen.kt` + `LooperViewModel.kt`)

| ID | Control / Element | Expected Real Function | Code Status |
|---|---|---|---|
| L01 | `Import` / `Import Audio` (`Button`) | Opens document picker (`audio/*`), decodes audio via `AudioDecoder` to 44.1 kHz WAV, saves to Room DB. **Fixed**: imported artist fallback uses localized `looper_imported_artist` string resource. | Fixed & Verified |
| L02 | Track Selector Chips & Delete (`IconButton`) | Switches active practice track; deletes user-imported tracks from Room DB and disk. | Verified |
| L03 | Interactive Waveform (`WaveformLooperCanvas`) | Tap seeks playhead (`SeekMs`); drag adjusts A/B loop markers (`SetBounds`). | Verified |
| L04 | Pro Chord Timeline Chips (`ChordTimelineStrip`) | Visible in PRO; tapping a chord chip seeks playhead to chord start timestamp. | Verified |
| L05 | `Jump A` (`OutlinedButton`) | Seeks playhead to `loopStartMs` and syncs MediaSession notification if playing. | Verified |
| L06 | `Play Loop` / `Pause` (`Button`) | Starts/pauses `AudioLooperEngine` and `PracticePlaybackService` foreground media controls. | Verified |
| L07 | `Loop` / `Once` (`FilterChip`) | Toggles continuous A-B loop wrapping vs single play-through. | Verified |
| L08 | `Set A` / `Set B` / `Full Track` (`OutlinedButton`) | Sets A or B loop bound to current playhead, or resets bounds to `0..durationMs`, persists to Room DB. | Verified |
| L09 | WSOLA Tempo (`-5%`, `50%`, `75%`, `100%`, `125%`, `+5%`) | Adjusts WSOLA playback speed (`35%..150%`) without altering pitch, persists to Room DB. | Verified |
| L10 | Pitch Transpose (`-1 st`, `+1 st`, `0` reset) | Transposes pitch (`-12..+12` semitones), persists to Room DB; `0` reset button appears when non-zero. | Verified |
| L11 | `Try Pro` (`ProPreviewUnlockBar`, 3 locations) | Unlocks `AppTier.PRO` via `LocalPreviewEntitlementRepository`, revealing Chord Lab, Focus/Ramp & Export controls. | Verified |
| L12 | `Analyze` (`OutlinedButton`, PRO) | Runs on-device `ChordKeyBpmAnalyzer` (chroma Viterbi + BPM + Smart Capo), updates Room DB & UI. **Fixed**: status banner capo summary now uses localized string resources instead of English `CapoRecommendation.summary`. | Fixed & Verified |
| L13 | Voicing Instrument Chips (`Guitar`, `Ukulele`, `Piano`, PRO) | Switches `ChordDiagramCanvas` between 6-string guitar, 4-string ukulele, and 2-octave piano diagram. | Verified |
| L14 | Focus Mode Chips (6 modes, PRO) | Runs `FocusIsolator` / `HpssSeparator` on-device and updates `AudioLooperEngine` + persists selection. | Verified |
| L15 | `Progressive Speed-Ramp Trainer` (`Switch`, PRO) | Enables/disables auto speed-ramp (`65% -> 100%`, `+5%` every 2 loop wraps). | Verified |
| L16 | `.cho` / `PDF` / `WAV Loop` (`OutlinedButton`, PRO) | Exports ChordPro chart, A4 PDF sheet with chord diagrams, or rendered A-B WAV clip and opens system share sheet. **Fixed**: added localized fallback error string `looper_status_export_failed`. | Fixed & Verified |
| L17 | `Preset Title`, `Practice Notes`, `Save Song Practice Preset` | Edits and persists song title & notes in Room DB. **Fixed**: `notesDraft` now uses `rememberSaveable(song.id, song.notes)` so notes survive rotation/restore, and Save button disables when title is blank. | Fixed & Verified |

## 5. Screen 4 — Bench Settings (`SettingsScreen.kt` + `SettingsViewModel.kt`)

| ID | Control / Element | Expected Real Function | Code Status |
|---|---|---|---|
| S01 | `FREE Tier` / `PRO Preview` (`FilterChip`) | Switches runtime entitlement tier (`AppTier.FREE` / `AppTier.PRO`) in DataStore. **Fixed**: status banner now resolves localized `tier.labelRes` instead of raw enum `tier.name`. | Fixed & Verified |
| S02 | `+10m Session` (`OutlinedButton`) | Logs a 10-minute practice session in Room DB, updates streak/minutes, refreshes Glance widget. | Verified |
| S03 | Theme Chips (`System`, `Paper Ivory`, `Bakelite`) | Switches `ThemeMode` in DataStore and updates live Material 3 theme & system bar style. | Verified |
| S04 | `Material You Dynamic Color` (`Switch`) | Toggles Android 12+ dynamic color scheme in DataStore. | Verified |
| S05 | `Strobe Ring Analyzer` (`Switch`) | Toggles `strobeRingEnabled` in DataStore (synced with Tuner screen). | Verified |
| S06 | `Language` Row + `LanguagePickerDialog` (System + 13 locales) | Opens language picker and applies per-app locale via `LocaleManager` (API 33+) / `AppLocaleManager`. | Verified |
| S07 | `Export JSON` -> `BackupExportDialog` (`Copy Full JSON`, `Close`) | Encodes songs, custom tunings, and stats to JSON; copies to clipboard. **Fixed**: `Copy Full JSON` now updates button to `Copied JSON` and sets localized clipboard status message. | Fixed & Verified |
| S08 | `Restore JSON` -> `BackupImportDialog` (`Restore`, `Cancel`) | Validates tenant-scoped JSON backup and restores songs, custom tunings, and stats into Room DB. | Verified |
| S09 | `Privacy Policy` -> `PrivacyPolicyDialog` (`Open Online Privacy Policy`, `Close`) | Displays offline/cloud privacy summary and launches external web policy URL safely. | Verified |
| S10 | Play-Flavor Account Controls (`Sign In`, `Sync Backup`, `Sign Out`, `Delete Account`, `Delete Account Portal`) | Handles Google OAuth + Firebase Auth/Firestore (with Local Preview fallback) and account deletion confirmation dialog (`play` flavor). | Verified (`PlatformAccountAuthRepository`, `PlatformCloudSyncRepository`) |
