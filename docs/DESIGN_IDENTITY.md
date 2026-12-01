# Design Identity — FretPulse

> **Status**: Completed before UI implementation per `.agents/skills/android-design-craft/SKILL.md`.

## 1. Archetype
**Tactile Instrument** — *Analog Atelier & Teenage-Engineering-Inspired Luthier Bench*.
Designed to feel like a pocket precision acoustic workbench: machined anodized surfaces, warm luthier bench paper, illuminated oscilloscope traces, crisp detent toggles, and zero decorative clutter.

## 2. Brand Mood
Focused, tactile, studio-grade acoustic precision. Musicians opening FretPulse on a music stand or pedalboard get immediate live pitch telemetry, a drift-free haptic pulse, and an unlimited offline loop deck with zero login walls, zero ads, and zero neon purple generic templates.

## 3. Color System (Light / Dark)

### Light Mode — Warm Luthier Paper-Ivory
- `background` / `surface`: `#F7F4EC` (Warm Paper-Ivory)
- `surfaceContainerLowest`: `#FFFFFF`
- `surfaceContainerLow`: `#F1EDE2`
- `surfaceContainer`: `#EAE4D6`
- `surfaceContainerHigh`: `#E2DAC9`
- `surfaceContainerHighest`: `#D8CFBC`
- `onSurface`: `#181715` (Machined Charcoal Ink)
- `onSurfaceVariant`: `#5A564E`
- `primary`: `#B45309` (High-contrast Deep Amber for >= 4.5:1 AA text/button labels) / `onPrimary`: `#FFFFFF`
- `primaryContainer`: `#FDE6C4` / `onPrimaryContainer`: `#3B1A02`
- `secondary`: `#047857` (Deep Anodized Emerald for >= 4.5:1 AA text) / `onSecondary`: `#FFFFFF`
- `secondaryContainer`: `#D1FAE5` / `onSecondaryContainer`: `#022C22`
- `tertiary`: `#475569` (Brushed Steel Slate) / `onTertiary`: `#FFFFFF`
- `error`: `#B91C1C` / `onError`: `#FFFFFF`
- `outline`: `#7A7467` / `outlineVariant`: `#CFC7B5`

### Dark Mode — Matte Bakelite Studio
- `background` / `surface`: `#131417` (Matte Bakelite)
- `surfaceContainerLowest`: `#0C0D10`
- `surfaceContainerLow`: `#191B20`
- `surfaceContainer`: `#20232A`
- `surfaceContainerHigh`: `#282C34`
- `surfaceContainerHighest`: `#323741`
- `onSurface`: `#F2EFE7` (Warm Ivory Ink)
- `onSurfaceVariant`: `#B3AEA1`
- `primary`: `#F59E0B` (Luminous Amber) / `onPrimary`: `#1C1202`
- `primaryContainer`: `#4A2B04` / `onPrimaryContainer`: `#FDE68A`
- `secondary`: `#34D399` (Luminous Signal Emerald) / `onSecondary`: `#022C22`
- `secondaryContainer`: `#064E3B` / `onSecondaryContainer`: `#A7F3D0`
- `tertiary`: `#94A3B8` / `onTertiary`: `#0F172A`
- `error`: `#F87171` / `onError`: `#450A0A`
- `outline`: `#8A8579` / `outlineVariant`: `#353943`

### Semantic Luthier Bench Tokens (`LuthierTokens`)
- **Amber Oscilloscope Needle / Waveform Playhead**: `#D97706` (light) / `#F59E0B` (dark)
- **Anodized Signal-Emerald In-Tune Lock**: `#059669` (light) / `#10B981` (dark)
- **Sharp / Flat Excursion Indicator**: `#DC2626` (light) / `#F87171` (dark)
- **Material You Dynamic Color**: Supported as an **optional** toggle in Settings (`dynamicColor = false` by default so the signature Luthier Bench palette always defines first launch).

## 4. Typography Pairing
All fonts are bundled locally in `app/src/main/res/font/` under SIL OFL 1.1 (zero network font downloads):
- **Display & Headline Hierarchy**: `Space Grotesk` (`space_grotesk_bold.ttf`, `space_grotesk_medium.ttf`) — technical geometric character for screen headers, note names, chord labels, and section titles.
- **Body & Accessible Labels**: `Atkinson Hyperlegible` (`atkinson_hyperlegible_regular.ttf`, `atkinson_hyperlegible_bold.ttf`) — open apertures and distinct glyphs that remain legible up to 1.5x system font scaling.
- **Tabular Metrics & Readouts**: `JetBrains Mono` (`jetbrains_mono_regular.ttf`, `jetbrains_mono_medium.ttf`) with `fontFeatureSettings = "tnum"` on ALL live Hz, cents offset, BPM, A-B timestamps, speed %, semitone offsets, and streak counters so values never jitter horizontally at 30–60fps.

## 5. Signature Micro-Interaction & Haptics
1. **Oscilloscope Needle & Strobe Lock Dial (`TunerOscilloscopeCanvas`)**:
   - Custom Jetpack Compose `Canvas` combining an analog oscilloscope arc (`-50¢` to `+50¢`) with an animated concentric strobe ring whose phase velocity is proportional to cent detune and snaps dead-still in anodized Signal Emerald (`#059669`) when `|cents| <= 3.0f`, firing a subtle tactile `HapticFeedbackType.LongPress` lock pulse.
2. **Tactile Waveform Scrubber & A-B Detent Markers (`WaveformLooperCanvas`)**:
   - Dragging the machined `A` and `B` loop markers triggers `HapticFeedbackType.TextHandleMove` detents, while the Tap-Tempo metronome pad uses spring scale compression + synchronized beat haptic feedback.

## 6. Native Android Superpowers
1. **MediaSession Lock-Screen & Ongoing Notification Practice Controls (`PracticePlaybackService`)**: Hands-free `Jump to A`, `Play/Pause`, and `-5% Speed` controls accessible while holding an instrument.
2. **Android Share Target (`ACTION_SEND` / `ACTION_VIEW` for `audio/*`)**: Open or share backing tracks and recordings directly into the A-B Looper & Chord Lab.
3. **Jetpack Glance Home Screen Widget (`FretPulseWidget`)**: Resizable light/dark-aware widget displaying practice streak, total minutes, last tuned note, and 1-tap shortcuts to **Tuner** and **Looper**.
4. **Static App Shortcuts (`shortcuts.xml`)**: Direct launcher shortcuts for **Chromatic Tuner**, **Tap Metronome**, and **A-B Looper**.
