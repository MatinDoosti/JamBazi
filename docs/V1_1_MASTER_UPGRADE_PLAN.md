# JamBazi v1.1 Master Upgrade Plan

> **Status:** Planning Blueprint (Read-Only Audit — zero Kotlin/Gradle/res files modified)  
> **Target Branch:** `feat/v1.1-polish-and-games`  
> **Deliverable Scope:** Major leap in Visual Craft, Animation/Juice, Lobby & Social UX, Settings Polish, Game-Design Depth across all **24 existing games**, plus **2 new flagship games** (`DastehJoor` #25 & `TakhtehGachi` #26 → **26 games total, 19/19 hidden-info HPKE sealed**).  
> **Benchmarks:** **Plato**, **Panko**, **GameLand**, **BazamBazi**, **Bazinga** (social gathering energy, instant visual clarity, tactile motion, frictionless rematch/game-switch flow, expressive banter, celebratory podiums).  
> **Internal Visual Baseline:** `Kahroba`, `TajerShahr (Monopoly)`, and the upgraded Card Games (`Hokm`, `ChaharBarg`, `HaftKhabis`, `Uno`).

> [!NOTE]
> **Repository Version Discrepancy Flagged:** `app/build.gradle.kts` currently declares `versionCode = 6`, `versionName = "1.5.0"` (and `CHANGELOG.md:5` tracks **`v1.5.0-rc1`** on top of `v1.5.0`), whereas the prompt mentions `v1.0.0-rc1`. Stack verified directly from `gradle/libs.versions.toml` and `app/build.gradle.kts`: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`, `agp = 9.1.1`, `kotlin = 2.4.21`, `composeBom = 2024.09.00`, `room = 2.7.0`, `tinkAndroid = 1.16.0`, `coroutines = 1.10.2`, `datastorePreferences = 1.1.7`, `214` unit test files, `1` androidTest file. Note also `git` execution was denied by the local sandbox, so version/tag checks are strictly file-backed.

---

## Executive Summary & v1.1 Strategic Pillars

JamBazi already has **extraordinary systems engineering** that rivals or beats commercial party apps: real TCP LAN + TLS `ONLINE_RELAY` (`JBRL`), single-writer Raft consensus with `originPeerId` & `consensusLogicalMs`, `17/17` Tink HPKE-sealed hidden-info games, offline SAF audio DSP (`SongStructureAnalyzer`), deterministic 3-tier AI across 17 games, and 22 Pass-and-Play runners.

**What separates JamBazi today from Plato, Panko, GameLand, BazamBazi, and Bazinga is NOT backend correctness — it is *tabletop life, cohesion, and social momentum*:**

1. **Make the Room Feel Like a Real Gathering (Lobby & Party Flow):** Replace flat seat cards with a live oval tabletop seating ring, animated ready auras, synchronized 3-2-1 brass launch countdown, **zero-disconnect next-game voting inside the same room**, and built-in **Quick / Classic / Pro** preset chips with 1-line Persian rule hints.
2. **Make Every Table Alive & Expressive (Social, Banter & Podium):** Expand `TabletopEmoteOverlay` from **6/24 → 26/26** games with seat-origin arc flights, smarter contextual banter, bot reactions, and auto-presented animated **3-step victory podiums** with rich game-specific awards.
3. **Elevate Motion, Sound & Tactility to a Single Flagship Bar:** Expand `GameSfxSynthesizer` from **27 → 41** procedural cues (adding slap, chalk, timer ticks, card pass, bluff sting, correct/close guess, streak, emote pop, award stamp), enforce a unified `GameSurfaceKit` + `TabletopHaptics` + `drawWithCache` / deferred `graphicsLayer` performance standard, and replace stray raw emojis with cohesive vector crests.
4. **Bring Every Game to ≥ Baseline Bar (`Kahroba` / `TajerShahr` / Card Games):** Add missing `*SettingsSheet.kt` experiences (**12 games currently lack one**), close visual/motion gaps across Board/Action, Social Deduction, and Word/Trivia/Party suites, expand thin word/poetry banks, add high-impact rule variants, and bundle real bug fixes cleanly alongside each game's polish wave.
5. **Ship Two Crowd-Favorite Flagship Games:**
   - **#25 «دسته‌جور» (`dasteh_joor` / `JBDJ`)** — High-adrenaline Persian Pig/Spoons category card-passing & hand-slap game (18th sealed game, multi-touch Pass-and-Play slap pad, human-like reaction bots).
   - **#26 «تخته گچی» (`takhteh_gachi` / `JBTG`)** — Tactile chalkboard Draw & Guess with Team & Individual modes (19th sealed game, **Raft-safe batched & quantized stroke streaming** engineered specifically around JamBazi's `512 KiB` relay ceiling and lack of log compaction!).

---

## 1. Honest Audit Scorecard (1–10)

Scores are calibrated strictly against **Plato, Panko, GameLand, BazamBazi, and Bazinga** (= 9–10 bar) and JamBazi's own **Kahroba / TajerShahr / Card Games** baseline (= ~7.5–8.5 bar).

### 1.1 Shared Platform, Lobby & Social Systems

| System | Visuals | Animation / Juice | Feature Depth | Settings / Polish | Avg | Key Evidence (File Paths) |
|---|---:|---:|---:|---:|---:|---|
| **Home & Game Discovery** | 7.5 | 6.5 | 7.5 | 7.0 | **7.1** | `ui/home/HomeScreen.kt` (1,399L), `SavedTablesHomeSection.kt`, `SoloAiGamePickerDialog.kt` (17 games), `PassAndPlayGamePickerDialog.kt` (22 games) |
| **Room Lobby & Seating** | 6.5 | 5.0 | 7.0 | 6.0 | **6.1** | `ui/session/RoomLobbyScreen.kt` (1,909L), `LobbyTabletopComponents.kt` (card slots, no live circular/oval table), `RoomInviteQrCode.kt` |
| **Party Flow (Next-Game / Rematch)** | 6.0 | 5.0 | 6.0 | 5.5 | **5.6** | `governance/RoomGovernanceCommand.kt` (`OP_UPDATE_LOBBY_SETTINGS=7`, **no voting opcodes** for next-game ballot) |
| **Presets & Room Settings UX** | 6.0 | 5.0 | 6.0 | 5.5 | **5.6** | `ui/components/GameConfigPresetsSection.kt` (Room user-saved presets only; **no built-in Quick/Classic/Pro pills with 1-line hints**), `InGameQuickSettingsSheet.kt:119-124` (card-back allow-list covers only 5 games) |
| **Emotes, Chat & Smart Banter** | 6.5 | 6.0 | 6.5 | 6.0 | **6.3** | `ui/components/TabletopEmoteOverlay.kt` (**wired in only 6/24 games**), `session/TabletopEmotes.kt` (7 static emotes), `SessionChatAndReactionsOverlay.kt` |
| **Post-Match Podium & Awards** | 7.5 | 6.0 | 7.5 | 6.5 | **6.9** | `ui/components/UnifiedVictoryPodium.kt` + `session/MatchAwardResolver.kt` (covers all 24 games, **but buried behind small top-left trigger** `UnifiedPodiumFloatingTrigger` in `ContextualBanterAndPodiumHosts.kt:61-108` instead of celebrating center-stage) |
| **Quick Visual Rules Onboarding** | 7.5 | 5.5 | 7.5 | 7.0 | **6.9** | `domain/model/GameQuickGuideCatalog.kt` (24 guides, vector `GuideVisualKind`, quiz check) + `GameQuickGuideSheet.kt` (1,677L — rich, but dense modal rather than crisp 3-step swipe cards) |
| **Shared Motion, Surface & Audio Kit** | 7.5 | 7.0 | 7.0 | 6.5 | **7.0** | `ui/theme/GameSurfaceKit.kt` (1,274L), `GameBackdropScaffold.kt` (**unused directly by game screens**), `TabletopMotion.kt`, `GameSfxSynthesizer.kt` (27 cues, **missing slap/chalk/tick/pass/bluff/streak/emote cues**), `GameJuiceOverlays.kt` |

### 1.2 All 24 Existing Games Scorecard

| # | Game (`gameId`) | Baseline Tier | Sealed (HPKE) | Visuals | Anim / Juice | Logic / Depth | Settings / Polish | Avg | SettingsSheet | Solo AI | PnP | Emotes | Primary v1.1 Opportunity |
|---:|---|---|:---:|---:|---:|---:|---:|---:|:---:|:---:|:---:|:---:|---|
| 1 | **Kahroba** (`kahroba`) | Baseline | Yes | 8.5 | 8.0 | 8.5 | 6.5 | **7.9** | No | Yes | Yes | No | Add `*SettingsSheet`, `drawWithCache` (6 raw `Canvas`), Emotes, haptics polish |
| 2 | **TajerShahr** (`tajer_shahr`) | Baseline | No | 8.5 | 8.0 | 8.5 | 6.5 | **7.9** | No | Yes | Yes | No | Add `*SettingsSheet`, `GameTableBackground` hook, Emotes, quick trade presets |
| 3 | **Hokm** (`hokm`) | Baseline | Yes | 8.5 | 7.5 | 8.5 | 8.0 | **8.1** | Yes | Yes | **No** | Yes | Add trick-sweep & trump-slam motion, PnP option (or quick bot pass), reduce 2,000L file |
| 4 | **ChaharBarg** (`chahar_barg`) | Baseline | Yes | 8.5 | 7.5 | 8.5 | 8.0 | **8.1** | Yes | Yes | Yes | Yes | Replace 8 raw emoji lines with vector badges, richer *Sur* flourish & capture arcs |
| 5 | **HaftKhabis** (`haft_khabis`) | Baseline | Yes | 8.0 | 7.5 | 8.0 | 8.0 | **7.9** | Yes | Yes | Yes | Yes | Add `Solo*SetupDialog`, Jack multiplier dramatic reveal, suit-change pulse |
| 6 | **Uno** (`uno`) | Baseline | Yes | 8.5 | 8.0 | 8.5 | 8.0 | **8.3** | Yes | Yes | Yes | Yes | Add `Solo*SetupDialog`, convert 5 raw `Canvas`, guard 5 infinite transitions, flip/roulette SFX |
| 7 | **Battleship** (`battleship`) | Board/Action | Yes | 7.5 | 7.0 | 8.0 | 5.5 | **7.0** | No | Yes | Yes | No | Add `*SettingsSheet`, animated radar sweep/water ripples/ship-sink tilt, Emotes |
| 8 | **Chess** (`chess`) | Board/Action | No | 8.0 | 6.5 | 8.5 | 5.5 | **7.1** | No | Yes | Yes | No | Add `*SettingsSheet` + time-control presets, piece slide/capture arcs, check vignette, Emotes |
| 9 | **DotsAndBoxes** (`dots_and_boxes`) | Board/Action | No | 7.0 | 6.5 | 7.0 | 7.0 | **6.9** | Yes | Yes | Yes | Yes | Tactile ink stroke draw-in, box-claim pop chain, chain-combo banner, `Solo*SetupDialog` |
| 10 | **Football** (`football`) | Board/Action | No | 8.0 | 7.5 | 7.5 | 5.5 | **7.1** | No | Yes | Yes | No | Add `*SettingsSheet`, goal net ripple, ball trail/sparks, crowd shake, formation presets |
| 11 | **Mensch** (`mensch`) | Board/Action | No | 8.0 | 7.5 | 8.0 | 7.5 | **7.8** | Yes | Yes | Yes | Yes | Reduce 5 infinite transitions, capture kickback burst, board theme variants |
| 12 | **SnakesAndLadders** (`snakes_and_ladders`) | Board/Action | No | 7.5 | 6.5 | 7.0 | 5.5 | **6.6** | No | Yes | Yes | No | Add `*SettingsSheet`, animated curved snake slide & ladder climb, Emotes, event tiles |
| 13 | **Bluff** (`bluff`) | Social/Bluff | Yes | 7.5 | 7.0 | 8.0 | 5.5 | **7.0** | No | Yes | Yes | No | Add `*SettingsSheet`, dramatic "دروغ!" stamp slam & card fan flip, Emotes, `drawWithCache` |
| 14 | **GolYaPooch** (`gol_ya_pooch`) | Social/Bluff | Yes | 7.5 | 7.0 | 7.5 | 5.5 | **6.9** | No | Yes | Yes | No | Add `*SettingsSheet`, suspense fist-open reveal + spotlight, Emotes, Shah-Gol/Khalif polish |
| 15 | **Khafashi** (`khafashi`) | Social/Bluff | Yes | 7.5 | 6.5 | 7.0 | 7.0 | **7.0** | Yes | **No** | Yes | No | Add Solo bot/practice, animated mission memory flip & buzzer reveal, Emotes |
| 16 | **Mafia (+Narrator)** (`mafia`) | Social/Bluff | Yes | 7.5 | 5.5 | 8.5 | 7.0 | **7.1** | Yes | **No** | Yes | No | Night↔Day atmospheric crossfade, role reveal drama, **upgrade Narrator UI (0 kit/SFX/haptics!)** |
| 17 | **Spy** (`spy`) | Social/Bluff | Yes | 7.5 | 5.5 | 8.5 | 7.5 | **7.3** | Yes | **No** | Yes | No | Decompose 3,006L file, sheriff shot flash & timer tension, Emotes, quick role-peek motion |
| 18 | **Yogi** (`yogi`) | Social/Bluff | No | 8.0 | 6.5 | 7.5 | 7.5 | **7.4** | Yes | **No** | Yes | No | Animated pose-card slide onto body slot, sudden-death tension aura, Emotes |
| 19 | **Codenames** (`codenames`) | Word/Party | Yes | 8.0 | 6.0 | 8.0 | 7.0 | **7.3** | Yes | **No** | Yes* | No | Fix identical `Card3DFlip` faces, themed word packs, Duet PnP, `drawWithCache`, Emotes |
| 20 | **Daberna** (`daberna`) | Word/Party | Yes | 8.0 | 6.0 | 7.0 | 5.0 | **6.5** | No | Yes | Yes | No | Add `*SettingsSheet`, spinning bingo cage visual, stamp slam + haptics + confetti fix, Emotes |
| 21 | **EsmFamil** (`esm_famil`) | Word/Party | Yes | 8.0 | 7.0 | 7.0 | 6.0 | **7.0** | Yes | **No** | **No** | No | Add PnP/Solo + dictionary hints, letter-wheel ticks, stamp reveal, surface `cheatingPlayers` |
| 22 | **Pantomime** (`pantomime`) | Word/Party | Yes | 7.0 | 6.0 | 7.0 | 4.0 | **6.0** | No | **No** | Yes | No | Add `*SettingsSheet`, curtain/spotlight transitions, word bank 240→480+, gate LAN buttons |
| 23 | **SherYadetNare (+SongGuess)** (`sher_yadet_nare`) | Word/Party | Yes | 8.0 | 7.0 | 7.0 | 5.0 | **6.8** | No | Yes | Yes | No | Add `*SettingsSheet`, SongGuess landscape + theme + buzzer + LRC picker, fix `PARTY_RECITE` judge text |
| 24 | **Trivia** (`trivia`) | Word/Party | Yes | 8.0 | 7.0 | 8.0 | 5.0 | **7.0** | No | Yes | Yes | No | Add `*SettingsSheet`, live streak flame aura, `drawWithCache` spotlight, fix sealed disconnect + clock |

*\*Codenames PnP currently supports `CLASSIC_TEAMS` 4–10p only (no `DUET_COOP` or timer in PnP).*  
**Notable Portfolio Parity Counts:** `17` Solo AI (missing: `esm_famil`, `spy`, `codenames`, `pantomime`, `khafashi`, `yogi`, `mafia`) · `22` Pass-and-Play (missing: `esm_famil`, `hokm`) · `12` dedicated `*SettingsSheet.kt` · `6` wired with `TabletopEmoteOverlay`.  
**Typography Note:** `app/src/main/res/font/vazirmatn.ttf` is currently a **single-weight (`400`)** font; dropping authentic `vazirmatn_medium.ttf` (`500`), `vazirmatn_semibold.ttf` (`600`), and `vazirmatn_bold.ttf` (`700`) into `res/font/` is one of the highest-ROI visual clarity upgrades in the entire app!

---

## 2. Shared Platform, Lobby, Party Flow & Social Polish

### 2.1 Live Oval Tabletop Seat Ring (`LobbyTabletopComponents.kt`, `RoomLobbyScreen.kt`)
*Benchmarked against Plato group tables & Bazinga/BazamBazi gathering rooms.*
- Replace flat grid seat cards with **`LobbyOvalTableSeatRing`**: a warm walnut-and-felt oval table canvas (`drawWithCache`) with up to **12 dynamically distributed radial seats** around the perimeter (responsive fallback to compact 2-row amphitheater on short screens/landscape).
- **Rich Seat Medallions:** `PlayerAvatarBadge` + animated ready halo (emerald ring + checkmark pop on toggle), brass host crown, robot badge for bots, subtle connection-quality dot (green/amber/red), speaking/emote speech bubble anchor directly above the seat, and tapping an **empty seat** opens quick **"+ افزودن ربات"** / **"کد دعوت / QR"** actions.
- **Tap-to-Interact:** Tapping any occupied seat opens a clean mini popover: Send Nudge ("آماده شو!"), View Player Profile/Stats, or Host actions (Transfer Host / Kick).
- **Synchronized Ready-Check Launch:** When Ready-Lock completes (Mode A) or Host presses Start (Mode B), trigger a crisp **3-2-1 brass countdown overlay** (`SyncedCountdown.kt`) with tick SFX + haptic thump before entering the match.

### 2.2 Seamless Next-Game Voting & Switching (Same Room, Zero Disconnect)
*Benchmarked against Plato instant rematch & GameLand party playlists.*
- **Current Gap:** `governance/RoomGovernanceCommand.kt` supports `OP_UPDATE_LOBBY_SETTINGS = 7` and `OP_COMPLETE_MATCH = 14`, but has **no democratic game-voting command**.
- **v1.1 Upgrade — New `JBG1` Opcodes (backward-compatible schema bump `SCHEMA_VERSION = 2`):**
  - `OP_PROPOSE_NEXT_GAME_VOTE = 15`: `ProposeNextGameVote(proposerId, voteId, candidateGameIds[2..4], nowLogicalMs)`
  - `OP_CAST_NEXT_GAME_VOTE = 16`: `CastNextGameVote(voterId, voteId, selectedGameId, nowLogicalMs)`
  - `OP_RESOLVE_NEXT_GAME_VOTE = 17`: `ResolveNextGameVote(voteId, nowLogicalMs)` — deterministic winner (highest votes; tie broken by `SHA-256(roomId || voteId || matchCount)`), automatically applies `UpdateLobbySettings` **without disconnecting peers, re-running Raft join, or re-verifying SAS!**
- **Post-Match Action Bar:** Right inside the unified podium overlay, give players 3 crisp actions: **«بازی دوباره!» (Instant Rematch)** · **«رأی بازی بعدی» (Next-Game Ballot Sheet with 4 suggested party picks matching current player count!)** · **«بازگشت به لابی»**.

### 2.3 Modern Room Settings UX: Quick / Classic / Pro Presets + 1-Line Hints
*Benchmarked against Panko & BazamBazi one-tap room creation.*
- Upgrade `ui/components/GameConfigPresetsSection.kt` to render a **two-tier preset header**:
  1. **Built-in Mode Chips (new `BuiltInGamePreset` contract on `GameMetadata` / `GamePlugin`):** Always **3 crisp chips — «سریع» (Quick) / «کلاسیک» (Classic) / «حرفه‌ای» (Pro)**, each displaying a **1-line Persian rule hint** underneath (e.g., *«دور کوتاه، تایمر ۱۰ ثانیه، امتیاز سریع»*). Zero scrolling needed to launch a balanced table!
  2. **User-Saved Custom Presets:** Existing `SavedGameConfigPreset` Room persistence stays right below inside an expandable «تنظیمات دلخواه ذخیره‌شده» row.
- Standardize **all 24 (+2 new = 26)** games to expose a cohesive walnut/brass styled `*SettingsSheet` inside `RoomLobbyScreen` (or a unified **`UniversalGameSettingsSheet`** driven directly by `GamePlugin.settingSpecs` so games #13–#26 don't duplicate boilerplate sheets!).
- Expand `InGameQuickSettingsSheet.kt:119-124` `showCardBackPicker` allow-list to include `dasteh_joor`, `bluff`, and `kahroba` (where card backs appear).

### 2.4 Floating Animated Emotes, Smart Banter & Bot Personalities
- Wire `TabletopEmoteOverlay` (`LocalTabletopEmotes`) across **all 26/26 games** (currently only **6/24**!).
- Upgrade `TabletopEmotes.kt` from 7 static text pills → **12 curated Persian party reactions** grouped into quick-tap radial arc (`عجب حرکتی!`, `بفرما!`, `ای وای!`, `آفرین!`, `شانس آوردی!`, `زود باش!`, `دمت گرم!`, `دروغ نگو!`, `تسلیم!`, `وای سوختم!`, `هوشمندانه!`, `یک دست دیگه!`).
- **Seat-Anchored Arc Flight:** Emotes launch from the sender's avatar corner with a spring pop, gentle bezier arc, and soft `EMOTE_POP` SFX (muted/non-distracting during `DastehJoor` slap alert!).
- **Smart Contextual Banter:** Expand `ContextualQuickPhraseCatalog.kt` & `BotReactionTrigger.kt` so dramatic moments (Kot in Hokm, Sur in ChaharBarg, Bluff caught, Check in Chess, Goal in Football, Exact Guess in TakhtehGachi, False Slap in DastehJoor) trigger subtle, rate-limited banter bubbles.
- **Pass-and-Play Emote Support:** Provide a lightweight local `TabletopEmotesHostState` in `PassAndPlayHostScreen.kt` (missing today!).

### 2.5 Upgraded Post-Match Podium & Fun Awards
- **Current Gap:** `UnifiedVictoryPodiumOverlayModal` already works across all 24 games via `MatchAwardResolver.kt`, but sits tucked behind a small `UnifiedPodiumFloatingTrigger` (`ContextualBanterAndPodiumHosts.kt:61-108`).
- **v1.1 Upgrade:**
  - Auto-present the **Animated 3-Step Podium** cleanly after a brief 900ms final-card/board savor hold (with a 1-tap **"مشاهده میز نهایی"** peek toggle so players can still admire the final board/cards!).
  - **Choreography:** 3rd → 2nd → 1st rising spring pillars, shimmering crown drop on #1, radial confetti burst (respecting `LocalTabletopAnimationsEnabled`!), `VICTORY_FANFARE` + `AWARD_STAMP` SFX.
  - **Richer Fun Awards (`MatchAwardResolver.kt`):** Upgrade from 2 generic badges to up to **3 context-aware playful Persian awards** per match (e.g., *«دست‌برقی»* fastest slap in DastehJoor, *«پیکاسو جمع»* best drawer & *«چشم‌تیز»* fastest guesser in TakhtehGachi, *«بلوف‌زن قهار»* in Bluff/DastehJoor, *«بازگشت طوفانی»* biggest comeback, *«سنگین‌فکر»* slowest consistent winner, *«خوش‌شانس‌ترین»* in Daberna/Snakes). Replace raw emoji fields with optional vector icon tokens for crisp rendering.

### 2.6 Quick Visual Rules Onboarding (3-Step Swipe Cards)
- Refactor `GameQuickGuideSheet.kt` (1,677L) into a crisp, zero-clutter **3-Step HorizontalPager Card Carousel** («هدف»، «نوبت تو»، «راز برد») featuring rich mini `Compose Canvas` illustrations (`GuideVisualKind` extended with `DASTEH_JOOR_SLAP_STACK` and `TAKHTEH_GACHI_CHALKBOARD`), animated page dots, 15–30s read pill, optional 1-question «آزمونک ۲ ثانیه‌ای» on step 4, and a subtle **"اولین باره؟"** badge on unplayed games tracked in DataStore.

### 2.7 Shared `GameSurfaceKit`, `TabletopMotion`, Audio & Haptics Core
- **New `GameSurfaceTheme` Presets (`ui/theme/GameSurfaceKit.kt`):**
  - `CHALKBOARD_GREEN` (classic `#1F3D2B` slate + subtle dust noise + warm beechwood tray)
  - `CHALKBOARD_BLACK` (modern `#1B1E22` charcoal slate + aluminum tray)
  - `SLAP_FELT_EMERALD` (warm felt mat with concentric shockwave guide ring for `DastehJoor`)
  - `NOIR_NIGHT` (deep indigo/starlight gradient with smooth Night↔Day crossfade for `Mafia` / `Spy`)
- **New `TabletopMotion` Primitives (`ui/components/TabletopMotion.kt` & `ui/motion/`):**
  - `BezierArcFlightOverlay`: shared card/token/ballistic flight along quadratic Bezier curves (used by card deal, card pass in DastehJoor, trick sweep in Hokm, chip move in Kahroba, chess capture).
  - `ScreenRecoilModifier`: tunable micro-recoil + vignette flash (slap hit, bluff slam, goal, explosion, check).
  - `ShockwaveRippleOverlay`: radial expanding impact ring (hand slap, Sur, box claim, ball bounce).
  - `TimerUrgencyPulse`: unified last-10s urgency color/scale/tick controller driven strictly by `rememberSyncedCountdownRemainingMs` (eliminating `System.currentTimeMillis()` drift).
  - **Reduced-Motion Compliance:** Guard `ConfettiCannonOverlay` (`GameJuiceOverlays.kt:61`) and all `rememberInfiniteTransition` loops behind `LocalTabletopAnimationsEnabled.current`!
- **Expand `GameSfxSynthesizer.kt` (27 → 41 Procedural Cues — Zero External Audio Bloat):**
  - `SLAP_THUD`, `HAND_BUZZER`, `CARD_PASS_WHOOSH`, `BLUFF_EXPOSE_STING`, `WRONG_BUZZ`, `CHALK_SCRATCH` (soft filtered noise burst, rate-limited), `CHALK_ERASE`, `GUESS_CORRECT_DING`, `CLOSE_GUESS_PING`, `STREAK_UP`, `TIMER_TICK_SOFT`, `TIMER_TICK_URGENT`, `EMOTE_POP`, `AWARD_STAMP`.
- **Expand `TabletopHaptics.kt`:** Add semantic helpers `slapImpact()`, `chalkMicroTick()`, `revealHeartbeat()`, `wrongThud()`, `celebrationBurst()` — ALL strictly gated behind the app's haptics preference (eliminating raw `LocalHapticFeedback` calls).
- **Typography Upgrade:** Bundle multi-weight `Vazirmatn` (`400`, `500`, `600`, `700`) in `app/src/main/res/font/` and wire all weights in `ui/theme/Type.kt`.
- **Compose Performance Standards (enforced in all v1.1 touches):**
  1. Static/semi-static `Canvas` art (`Path`, `Brush`, gradients, noise textures) **must use `Modifier.drawWithCache`**.
  2. Animated floats (`Animatable`, `rememberInfiniteTransition`) **must be read inside `graphicsLayer { }` or `drawBehind`/`drawWithCache`**, never passed as raw `Float` through root screen composables.
  3. Match-scoped `remember` state (`lastPlayedSeq`, `hasPlayedVictory`, `warnedLowTime`) **must use `remember(state.matchId)`**.
  4. Never allocate `Animatable` inside per-option `LazyColumn` loops.
  5. Split >2,000-line gameplay screens (`Spy`: 3,006L, `TajerShahr`: 3,543L, `Uno`: 2,649L, `ChaharBarg`: 2,584L, `Kahroba`: 2,274L, `Battleship`: 2,238L, `Codenames`: 2,122L, `Pantomime`: 2,049L, `Hokm`: 2,000L) into focused phase sub-files as each game is upgraded.

---

## 3. Game-by-Game v1.1 Upgrade Plan (All 24 Existing Games)

### 3.1 Tier 1 — Baseline & Card Games (`Kahroba`, `TajerShahr`, `Hokm`, `ChaharBarg`, `HaftKhabis`, `Uno`)

| Game | Visual & Motion Upgrades | Audio, Haptics & Settings/Rules Upgrades | Perf & Secondary Bug Notes |
|---|---|---|---|
| **Kahroba**<br>`ui/kahroba/*`<br>`game/kahroba/*` | Token-to-hand Bezier flight arc when drafting gems; golden shimmer crest when Noble visits; animated flip refill when a market card is bought; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with Quick/Classic/Pro presets (Cities/Orient toggle, target prestige); add `TabletopHaptics` (`GEM_CHIP_CLINK` + light tap); add `showCardBackPicker` entry. | Convert 6 raw `Canvas` calls to `drawWithCache`; guard 7 `rememberInfiniteTransition` loops with `LocalTabletopAnimationsEnabled`; split 2,274L `KahrobaGameplayScreen.kt`. |
| **TajerShahr**<br>`ui/tajershahr/*`<br>`game/tajershahr/*` | Wire `GameTableBackground` / `tableThemeOverride` consistently; upgrade property deed flip & auction gavel slam animation; coin shower burst on passing GO / paying rent; animated jail bars drop; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with **Quick (12-round Blitz) / Classic / Tycoon** presets + house-rule toggles (Free Parking pot, double GO salary, fast auctions); reduce 3,543L file footprint. | Convert 3 `infiniteTransition` loops to reduced-motion safe; audit `TajerShahrVisuals.kt` (2,301L) allocations; replace 3 raw emoji lines with vector icons. |
| **Hokm**<br>`ui/hokm/*`<br>`game/hokm/*` | Dramatic **Hakem trump suit reveal** (golden burst + suit emblem sweep); smooth Bezier **trick-sweep** flying toward winner's seat; bold **Kot / Hakem-Kot** slam banner with recoil; subtle teammate highlight ring in 4p. | Quick/Classic/Pro presets in `HokmSettingsSheet.kt` (target 3 / 7 / 11 hands, timer); add `TIMER_TICK_URGENT` in last 5s; optional **Pass-and-Play** mode with quick privacy curtain (closes 1 of 2 PnP gaps!). | Split 2,000L `HokmGameplayScreen.kt`; convert 2 remaining raw `Canvas` calls to `drawWithCache`. |
| **ChaharBarg**<br>`ui/chaharbarg/*`<br>`game/chaharbarg/*` | Golden calligraphy **«سور!»** shockwave + coin burst; magnetic card-capture arc sweeping captured cards into team pile; shimmering `11`-sum target hint toggle (off in Pro!). | Replace 8 raw emoji lines with crisp vector suit/badge icons; Quick/Classic/Pro presets in `ChaharBargSettingsSheet.kt` (62 / 104 / Open-Face); add card-slam haptics. | Split 2,584L `ChaharBargGameplayScreen.kt`; convert remaining 1 raw `Canvas` to `drawWithCache`. |
| **HaftKhabis**<br>`ui/haftkhabis/*`<br>`game/haftkhabis/*` | Dramatic suit-change **color wave ripple** on Ace; menacing crimson pulse on stacked `2`s / `7`; golden `×2` Jack-finish multiplier stamp; animated draw pile bounce. | Add **`SoloHaftKhabisSetupDialog.kt`** (currently missing dedicated solo dialog); Quick/Classic/Pro presets in `HaftKhabisSettingsSheet.kt` (penalty limit 50 / 100 / 150, strict 7-stacking). | Guard 3 `infiniteTransition` loops with reduced-motion check; convert 1 raw `Canvas` to `drawWithCache`. |
| **Uno**<br>`ui/uno/*`<br>`game/uno/*` | Flip-side **whole-table 3D rotate/palette sweep** for `FLIP` mode; neon **Color Roulette** wheel spin in `NO_MERCY`; crisp `+4` challenge slam card; elimination shatter effect when hitting Mercy limit. | Add **`SoloUnoSetupDialog.kt`**; Quick/Classic/Pro presets in `UnoSettingsSheet.kt` (Classic, Party Stacking, Flip, No Mercy, All Wild with 1-line hints); add distinct flip/roulette SFX cues. | Convert 5 raw `Canvas` (`UnoCardCanvasArt.kt`) to `drawWithCache`; guard 5 `infiniteTransition` loops; split 2,649L `UnoGameplayAndResultsScreens.kt`. |

### 3.2 Tier 2 — Board & Action Games (`Battleship`, `Chess`, `DotsAndBoxes`, `Football`, `Mensch`, `SnakesAndLadders`)

| Game | Visual & Motion Upgrades | Audio, Haptics & Settings/Rules Upgrades | Perf & Secondary Bug Notes |
|---|---|---|---|
| **Battleship**<br>`ui/battleship/*`<br>`game/battleship/*` | Sweeping green **sonar radar beam** during placement/radar variant; **water plume splash** on miss & **fiery smoke/hull-tilt sink** on ship destroyed; wave ambient shimmer on sea grid; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with **Quick 8×8 / Classic 10×10 / Salvo / Radar** presets + no-adjacent toggle; add crisp cannonball launch whistle before impact SFX; replace remaining raw emoji. | Convert 3 raw `Canvas` calls to `drawWithCache`; split 2,238L `BattleshipGameplayScreen.kt`; guard 2 `infiniteTransition` loops. |
| **Chess**<br>`ui/chess/*`<br>`game/chess/*` | Smooth piece **slide arc & capture pop** (no instant teleport); crimson radial pulse on **Check** & royal crown-tip animation on **Checkmate**; subtle **last-move arrow / captured material tray**; selectable wooden/emerald/marble board palettes; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with **Bullet 1+0 / Blitz 3+2 / Rapid 10+0 / Classic / Chess960** presets + move confirm + draw offer UX; board-flip button for PnP; replace `System.currentTimeMillis()` AI deadline with monotonic `System.nanoTime()` in `ChessBotAi.kt:145,194,231`. | Convert 1 raw `Canvas` to `drawWithCache`; ensure promotion sheet matches tabletop theme. |
| **DotsAndBoxes**<br>`ui/dotsandboxes/*`<br>`game/dotsandboxes/*` | Animated **ink-pen stroke draw-in** (0→100% length); juicy **box-claim pop + player crest stamp + bonus-turn ring pulse**; escalating chain-combo badge (`×2`, `×3`, `×4!` with `STREAK_UP` SFX). | Add **`SoloDotsAndBoxesSetupDialog.kt`**; Quick (4×4) / Classic (5×5) / Pro (7×7+timer) presets in `DotsAndBoxesSettingsSheet.kt`; optional **anti-misclick confirm** on tiny 8×8 grids; replace 3 raw emoji lines. | Split 1,991L `DotsAndBoxesGameplayAndResultsScreens.kt`; convert 1 raw `Canvas` to `drawWithCache`. |
| **Football**<br>`ui/football/*`<br>`game/football/*` | **Elastic goal-net ripple** on score + stadium flash + ball **motion trail / spark bursts** on high-velocity cap collisions; clear **tactile drag slingshot power gauge** with curved aim guide; live stadium crowd ambiance; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with **Quick (First to 2) / Classic (3 Goals) / Pro (Timed + Custom Formation)** presets + team jersey color/crest selector; add whistle kickoff & crossbar clang haptic bump. | Ensure `awaitEachGesture` physics loop keeps `drawWithCache` pitch static; keep `FootballPitchVisuals.kt` allocation-free during 60fps ball updates. |
| **Mensch**<br>`ui/mensch/*`<br>`game/mensch/*` | Dramatic **capture kickback arc** sending bumped pawn soaring back home with `ShockwaveRippleOverlay`; home-column celebration fireworks; tactile dice cup shake before `Dice3D` toss; selectable wooden/carpet board skins. | Quick (2-pawn blitz) / Classic (4-pawn) / Pro (strict triple-6 + safe starts off) presets in `MenschSettingsSheet.kt`; add distinct capture & home-entry SFX cues; replace 4 raw emoji lines. | Guard 5 `infiniteTransition` loops with reduced-motion check; convert 2 raw `Canvas` to `drawWithCache`. |
| **SnakesAndLadders**<br>`ui/snakesandladders/*`<br>`game/snakesandladders/*` | **Curved path animations:** pawns visibly **slide down twisting snakes** with recoil & **climb rung-by-rung up ladders** with rising sparkle chime; special tile pulse in `PARTY_CHALLENGE`; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with **Quick (64-tile Sprint) / Classic (100) / Party Challenge (boost/trap tiles)** presets + finish-rule toggle (Exact / Bounce-back); add dice-cup rattle haptic. | Convert 2 raw `Canvas` to `drawWithCache`; verify zero-drift pawn positioning across aspect ratios. |

### 3.3 Tier 3 — Social Deduction, Bluff & Reflex Party Games (`Bluff`, `GolYaPooch`, `Khafashi`, `Mafia`, `Spy`, `Yogi`)

| Game | Visual & Motion Upgrades | Audio, Haptics & Settings/Rules Upgrades | Perf & Secondary Bug Notes |
|---|---|---|---|
| **Bluff**<br>`ui/bluff/*`<br>`game/bluff/*` | Dramatic **«دروغ!» (Liar!) red stamp slam** with `ScreenRecoilModifier` + suspenseful **face-down pile flip reveal** (`Card3DFlip` wave); pulsing claim-stack counter; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with **Quick (32-card) / Classic Iranian / Ascending Sequence** presets + optional timer; add `BLUFF_EXPOSE_STING` & `CARD_PASS_WHOOSH` SFX; replace 5 raw emoji lines. | Guard 5 `infiniteTransition` loops; split 1,846L `BluffVisuals.kt` for readability. |
| **GolYaPooch**<br>`ui/golyapooch/*`<br>`game/golyapooch/*` | Theatrical **dual-hand breath/sway tension** + dramatic **slow-peel fist open reveal** under a warm golden spotlight beam; shimmering pearl **Gol** gleam on reveal; wire `TabletopEmoteOverlay`. | Add `*SettingsSheet` with **Quick Duel / Classic 2×2 / Pro 3×3 (with Shah-Gol & Khalif rules)** presets + optional guess timer; add suspense heartbeat haptic (`revealHeartbeat()`). | Convert 2 raw `Canvas` calls to `drawWithCache`; replace 2 raw emoji lines with vector hands/pearl icons. |
| **Khafashi**<br>`ui/khafashi/*`<br>`game/khafashi/*` | Crisp **memory-lock card flip** hiding completed rules behind mystical bat/scroll medallions; escalating tension border glow at levels 10/14/18; animated bat-wing sweep on level-up; wire `TabletopEmoteOverlay`. | Add **Solo Memory Practice / Bot companion** (closes 1 of 7 Solo gaps); Quick (Lv 6) / Classic (Lv 10) / Pro (Lv 18) presets in `KhafashiSettingsSheet.kt`; add distinct `WRONG_BUZZ` & level-up chime. | Already clean perf (`rawCanvas=0, drawWithCache=11, infTrans=0`); remove stale `System.currentTimeMillis()` comment note if unused in `KhafashiStateMachine.kt:22`. |
| **Mafia (+Narrator)**<br>`ui/mafia/*`<br>`game/mafia/*` | **Cinematic Night↔Day atmospheric crossfade** (`NOIR_NIGHT` indigo starlight ↔ warm amber dawn); animated role-reveal tarot/wax-seal card flip; dramatic **elimination/saved silhouette flash**; **upgrade `MafiaNarratorScreen.kt` (currently 0 shared kit, 0 SFX, 0 haptics!)** with walnut/noir theme, ambient chimes & haptic cues; wire `TabletopEmoteOverlay`. | Quick (6p fast) / Classic (8–10p) / Pro (12p full roles: Sniper/Det/Doc/Godfather/Lecter/Armored) presets in `MafiaSettingsSheet.kt`; add `ROLE_REVEAL_CHIME`, `NIGHT_TRANSITION_WHOOSH` & final-10s `TIMER_TICK_URGENT`; optional Mafia Narrator audio-prompt mode. | Split 1,915L `MafiaPhasePanels.kt`; add reduced-motion safe transitions; keep HPKE night-action fixed padding intact. |
| **Spy**<br>`ui/spy/*`<br>`game/spy/*` | Spy-dossier **slide-to-reveal anti-peek shield** with subtle wax seal; dramatic **Sheriff gunshot muzzle-flash + recoil** in `BLACK_SPY`; clean **Mr. White interrogation spotlight**; tactile scratch-off elimination grid; wire `TabletopEmoteOverlay`. | Quick (Simple 3m) / Classic (Roles 5m) / Pro (Black Spy / Blind Spy / Mr. White) presets in `SpySettingsSheet.kt` with 1-line mode hints; **expand locations** from 32 → 48 & similar-word pairs 40 → 60; add `TIMER_TICK_URGENT`. | **Decompose 3,006L `SpyGameplayAndRevealScreens.kt`** into phase files; keep `BLIND_SPY` visual parity airtight (zero accidental leaks). |
| **Yogi**<br>`ui/yogi/*`<br>`game/yogi/*` | **Animated pose-card slide** into Green (held) / Orange (body-slot) tray slots with bounce; clear **Sudden-Death trembling halo** & escalating heartbeat timer; crisp card illustrations without clutter; wire `TabletopEmoteOverlay`. | Quick (1-life) / Classic / Guru (hard multi-pose) presets in `YogiSettingsSheet.kt`; add **voice-free visual pose check** countdown ticks & buzzer SFX; optional **Solo/Duo guided randomizer** mode. | Convert 2 raw `Canvas` to `drawWithCache`; keep `YogiPoseCanvasDrawers.kt` cached smoothly. |

### 3.4 Tier 4 — Word, Trivia, Music & Party Games (`Codenames`, `Daberna`, `EsmFamil`, `Pantomime`, `SherYadetNare`, `Trivia`)

| Game | Visual & Motion Upgrades | Audio, Haptics & Settings/Rules Upgrades | Perf & Secondary Bug Notes |
|---|---|---|---|
| **Codenames**<br>`ui/codenames/*`<br>`game/codenames/*` | Proper **parchment→agent-color 3D flip** (`Card3DFlip` currently shows same face on both sides at `CodenamesBoardScreen.kt:1514-1520`!); crisp espionage dossier crest icons replacing raw `"☠ قاتل"`; style `CodenamesTeamSetupScreen.kt` in walnut/brass; `PulsingUrgentTimerBar` in final 10s; wire `TabletopEmoteOverlay`. | Quick (60s) / Classic / Duet presets in `CodenamesSettingsSheet.kt` (styled in walnut/brass); **themed word packs** + filter (keep 462-word base + add Cinema/Tech/Iran packs); distinct right/wrong/neutral/assassin SFX; **add Duet PnP & timer**; expose `KEY_CUSTOM_WORDS` in `settingSpecs`. | Convert 25 tile `Canvas` calls (`CodenamesCardVisuals.kt`) to `drawWithCache`; read `boardDealProgress` inside `graphicsLayer`; fix PnP clue substring check (`"آب"` vs `"آبی"` at `PassAndPlayCardAndCodenamesRunners.kt:195`); auto-promote spymaster on disconnect; show >4 standings (`:1847`); decompose 2,122L file. |
| **Daberna**<br>`ui/daberna/*`<br>`game/daberna/*` | Animated **spinning wooden bingo cage / velvet bag draw** before barrel pop; tactile **ink/glass stamp slam** on daub; unify `DabernaResultOverlay` with `UnifiedVictoryPodiumCard` (replacing raw `🥇🥈🥉`); wire `TabletopEmoteOverlay`. | **Add `DabernaSettingsSheet.kt`** (expose `cards_per_player`, `party_caller`, `auto_draw`, draw pace + **Quick 60-ball / Classic 90-ball / Pro Multi-Card** presets); **add `rememberTabletopHaptics()`** (replacing raw `LocalHapticFeedback` at `DabernaVisuals.kt:1035`); add false-claim cooldown + optional auto-highlight off toggle. | **Fix `ConfettiCannonOverlay` trigger & reduced-motion guard** (`DabernaGameplayScreen.kt:429-432`); key rematch `remember`s to `matchId` (`:132-136`); key `DabernaCardCell` `Animatable` to `number`; pass `State<Float>` instead of raw `tensionPulseScale` float at root (`:218-237`); gate shimmer loop to only active unmarked cells. |
| **EsmFamil**<br>`ui/esmfamil/*`<br>`game/esmfamil/*` | Animated **per-letter ticking wheel spin** (`TIMER_TICK_SOFT`); crisp **wax/ink stamp slam** across notebook when Stop triggers; **check-mark stamp animation** in review + `FloatingDeltaPopup` on scores + confetti burst on rare solo-`20`; style `EsmFamilSettingsSheet.kt` in walnut/notebook palette; wire `TabletopEmoteOverlay`. | **Add Pass-and-Play & Solo AI mode** (powered by compact Persian dictionary bank — closes biggest parity gap!); **inline wrong-first-letter red tint** while typing; opt-in rare letters (`ث ذ ژ ض ظ`) Pro preset + themed category packs (Kids/Classic/Cinema); expose `KEY_LOCK_FLUSH_GRACE_MS` in `settingSpecs`. | **Surface `cheatingPlayers` warning badge** in review/results UI; add host-leave fallback in `handleSetWordScore` (`EsmFamilStateMachine.kt:553`); deduplicate double Stop `HIT_EXPLOSION`; move `wheelProgress`/`badgePopScale` reads into `graphicsLayer`; move per-option `Animatable` out of `LazyColumn` loop (`EsmFamilReviewAndResultsScreens.kt:390-482`). |
| **Pantomime**<br>`ui/pantomime/*`<br>`game/pantomime/*` | **Theatrical velvet curtain open & spotlight sweep** between turns; category icon crests on the 8 picker chips; confetti/starburst on every correct guess (not only match end); `UnifiedVictoryPodium` finish; wire `TabletopEmoteOverlay`. | **Add `PantomimeSettingsSheet.kt`** (expose `KEY_APPLY_FOUL_PENALTY`, `KEY_ENABLED_CATEGORIES`, `KEY_TEAM_COUNT` + **Quick 60s / Classic 90s / Pro 120s** presets); **expand word bank 240 → 480+** + custom words CRUD; **foul reason picker**; optional **Steal rule** & speed bonus; countdown ticks + buzzer alarm at 0s. | **Gate `actionDock` buttons by authorized judge/actor role on LAN** (`PantomimeGameplayScreen.kt:1505-1555`); key `ceremonyBanner`/`warnedLowTimeTurn` to `matchId`; re-seal word on actor disconnect in `ACTOR_PREVIEW`; convert `PantomimeCountdownRing` to `drawWithCache`; split 2,049L file & pin landscape controls. |
| **SherYadetNare (+SongGuess)**<br>`ui/sheryadetnare/*`<br>`game/sheryadetnare/*` | **Poetry:** poet portrait medallions per collection + green/red answer flash + wire `TabletopEmoteOverlay`. **SongGuess:** apply `GameTableBackground` & `tableThemeOverride`, **add dedicated landscape 2-zone TV-show layout**, replace raw emojis (`🎤/🎉/🎵`), smooth frame-interpolated `CutoffCountdownRing`, juicy **party buzz-in button**. | **Add `SherYadetNareSettingsSheet.kt`** (expose `KEY_ENABLED_COLLECTIONS` + Quick/Classic/Pro presets); **expand poetry bank 150 → 250 couplets** (50/poet so 10p×3r won't exhaust 1 poet!); **SongGuess:** player name editor, round-count & timeout pickers, **per-track `.lrc` attach picker**, real-time buzz-in race, deterministic seeded shuffle. | **Fix CRITICAL LAN `PARTY_RECITE` blank judge answer** (`SherYadetNareDealer.kt:162` masks `missingPhraseFa = ""` with no judge copy → seal judge copy!); remove duplicate stacked timer bar in Poetry portrait (`:310-321`); convert `StageSpotlightBackdrop` (`SongGuessVisuals.kt:149-284`) to `drawWithCache` & throttle 5 concurrent infinite transitions. |
| **Trivia**<br>`ui/trivia/*`<br>`game/trivia/*` | Animated **glowing streak flame aura** (with escalating `STREAK_UP` chime); lock-in confirmation pulse + suspense drumroll before simultaneous LAN reveal; crisp vector category emblems replacing raw emojis; show full `funFact` without 1-line ellipsis truncation; wire `TabletopEmoteOverlay`. | **Add `TriviaSettingsSheet.kt`** (expose `KEY_FOCUS_CATEGORIES`, `KEY_PLAY_MODE` + **Quick 5q Blitz / Classic 10q / Pro Survival** presets); configurable question count; **real-time bot pacing indicators** in Solo ("ربات پاسخ داد ✓"); optional **custom question packs**. | **Fix CRITICAL sealed-mode disconnect bug** (`TriviaStateMachine.kt:1086-1099` revealing `correctIndex = -1`); **fix circular handoff** (not `firstOrNull()`); **replace `System.currentTimeMillis()` timer** (`TriviaGameplayScreen.kt:156-174`) with `rememberSyncedCountdownRemainingMs`; convert `TriviaSpotlightOverlay` (`TriviaVisuals.kt:113-181`) to `drawWithCache`; avoid 180ms root recomposition; add scroll inside `TriviaQuestionCard`. |

---

## 4. Technical Blueprint — Game #25: «دسته‌جور» (`dasteh_joor` / `JBDJ`)

> **Genre:** High-adrenaline Persian card-passing & hand-slap game (Pig / Spoons / Donkey style)  
> **Players:** `3..8` players (LAN, Online Relay, Solo AI, Pass-and-Play)  
> **Hidden-Info Slot:** **18th HPKE-sealed plugin** (`PluginCapability.HIDDEN_INFORMATION`, `requiresPrivateSealing = true`, `HpkeHiddenStateSealerHook`)  
> **Wire Magic:** **`JBDJ` (`0x4A42444A`)** — verified zero collisions in `app/src/main/java` (wrapped inside `JGM1`)

### 4.1 Complete Rule Specification
1. **Deck Construction (`N` Players → `N` Categories × `4` Cards = `4N` Cards):**
   - Each player starts with **4 cards** randomly dealt from `N` distinct Persian categories (e.g., for 5 players: *حیوانات، میوه‌ها، مشاغل، شهرها، غذاها* × 4 illustrated cards each).
   - **Auto Re-Deal Rule:** If *any* player's initial 4-card hand forms a complete 4-of-a-kind before turn 1 begins, the engine deterministically increments `redealAttempt` and re-deals automatically (capped at 8 attempts with deterministic permutation fallback), logging a brief «بُر دوباره! یکی از اول جفت بود!» banner.
2. **Card Passing Loop:**
   - **Classic Mode (Turn-Based Circle):** Players pass 1 card clockwise per turn with a **10-second turn timer** (`turnTimerSec = 10`, configurable 8/10/15s).
   - **Anti-Ping-Pong Rule:** You **cannot pass back the exact card instance (`slotId`) you just received** on the immediately preceding pass! Enforced deterministically in `DastehJoorStateMachine` (`lastReceivedSlotByPlayer[playerId]`).
   - **Timeout Auto-Pass:** If the 10s logical timer expires, leader commits `AutoPassOnTimeout`, deterministically passing the player's **oldest valid non-received card** (`passOrder`).
   - **Fast Mode (Simultaneous Pass):** Everyone picks 1 secret outgoing card simultaneously inside the 10s window; once all active players lock (or timer expires), all `N` cards rotate clockwise **in one atomic Raft commit**!
3. **Manual «دست!» Button — ZERO Auto-Hint (Core Skill Mechanic!):**
   - When a player collects 4 matching cards of the same category, **the UI gives ZERO visual glow, ZERO chime, ZERO badge, and ZERO button pulse!** Every player must spot their own 4-of-a-kind and manually tap **«دست!»**.
   - On validation (dealer/peer commitment confirms 4-of-a-kind), the **`HAND_SLAP_RACE`** phase begins immediately.
4. **Silent / Zero-Vibration Popup on Other Phones:**
   - As soon as `HAND_SLAP_RACE` opens, every other phone displays an instant, high-contrast **«بزن رو دست!»** slap button overlay — **strictly SILENT and ZERO vibration** (`sound = OFF`, `haptics = OFF` on popup appearance!). Players must actually watch the screen/table, recreating authentic Pig/Spoons chaos. Only *after* the user taps does their *own* phone play tactile `SLAP_THUD` + `slapImpact()`.
5. **Reaction-Time Fairness & Anti-Cheat (`localReactionMs` + Bounds + Raft Tie-Break):**
   - When `HAND_SLAP_RACE` renders on a client, the client records `popupShownMonotonicMs = SystemClock.elapsedRealtime()`.
   - When the user taps, client submits `SlapHand(playerId, raceEpoch, localReactionMs, clientClaimedAtMs)` where `localReactionMs = now - popupShownMonotonicMs`.
   - **Anti-Cheat Validation Bounds (in `DastehJoorStateMachine`):**
     - Rejects negative values or impossible superhuman taps: **`localReactionMs < 80L`** → clamped/flagged as `SUSPICIOUS_FAST` (treated as `arrivalPenalty` or rejected with cooldown); max accepted reaction window `10_000L` (else DNF / last place).
     - Cross-checks against server-observed arrival envelope: `maxAllowedDrift = max(localReactionMs + NETWORK_GRACE_MS(1_500L), 0L)` vs `leaderElapsedSinceRaceOpenMs`; if `localReactionMs` is absurdly lower than `leaderElapsed - MAX_RTT_TOLERANCE(1_200L)` (i.e. forged `81ms` arriving 4s late!), the leader falls back to `leaderElapsedSinceRaceOpenMs`!
     - **Deterministic Tie-Break:** After all active players slap (or 10s grace expires), sort finishers by:
       1. Valid bounded `effectiveReactionMs` ascending (initiator always ranked **1st** if their 4-of-a-kind is verified!)
       2. Raft commit `consensusLogicalMs` ascending
       3. Raft log commit order / deterministic `SHA-256(matchSeed || round || playerId)`
     - **Zero-trust honesty note:** Clients on LAN can theoretically lie within the `~1.2s` RTT envelope, so Raft receipt bounds strictly cap maximum gain while eliminating unfair Wi-Fi leader bias for honest players!
6. **Official Scoring (`N, N-2, N-3, ..., 0`):**
   - Let `R` = number of players (`N` in prompt = player count).
   - 1st (initiator with verified 4-of-a-kind): **`+N`** points
   - 2nd (fastest valid slap): **`+(N - 2)`** points
   - 3rd: **`+(N - 3)`** points
   - ...
   - `(N-1)`th: **`+1`** point
   - Last (`N`th / timed-out): **`0`** points
   - Example for 5 players: `[5, 3, 2, 1, 0]`. Example for 4 players: `[4, 2, 1, 0]`.
7. **Bluff Mode («دست بلوف»):**
   - Any player *without* 4-of-a-kind may press the **«دست»** button to trigger a **fake** slap race! (All other phones still see the identical silent slap popup.)
   - Race resolves over a short `3.5s` window (or once everyone responds):
     - **Every fooled player who slapped:** **`-1` point**!
     - **Bluffer who fooled ≥1 player:** **`0` penalty** (psychological victory; optional `+1` bonus house rule toggle off by default).
     - **Bluffer if NOBODY slapped (0 fooled):** **`-1` point** (self-burn!).
     - Players who *didn't* slap a fake call: `0` change.
8. **Modes & Custom Categories:**
   - **Modes:** `CLASSIC` (turn-based), `FAST_SIMULTANEOUS` (all pass at once), `BLUFF` (adds fake-hand mind games; toggleable on Classic or Fast!).
   - **Built-in Persian Category Catalog (`DastehJoorCategoryCatalog.kt`):** **16 rich categories × 4 illustrated cards = 64 distinct Persian cards** (حیوانات، میوه‌ها، مشاغل، شهرهای ایران، غذاهای ایرانی، سازهای موسیقی، ورزش‌ها، طبیعت، وسایل نقلیه، لوازم خانه، رنگ‌های سنتی، بناهای تاریخی، لباس‌ها، فناوری، آسمان و فضا، ابزارها) + **Custom Category Creator** (create/edit/toggle up to 8 custom packs × 4 Persian card labels each, validated with `PersianWordNormalizer` dedup!).
   - **Match Length:** `3 / 5 / 7` rounds (Quick / Classic / Pro presets).

### 4.2 Architecture, Data Models & Wire Codec (`game/dastehjoor/`)

| File | Responsibility |
|---|---|
| `DastehJoorModels.kt` | `GAME_ID = "dasteh_joor"`, `MIN_PLAYERS = 3`, `MAX_PLAYERS = 8`, `DastehJoorMode`, `DastehJoorPhase` (`DEALING_PENDING`, `PASSING_TURN`, `PASSING_SIMULTANEOUS`, `HAND_SLAP_RACE`, `BLUFF_RESOLVE`, `ROUND_RESULTS`, `MATCH_FINISHED`), `DastehJoorCard`, `DastehJoorCategory`, `DastehJoorConfig`, `DastehJoorSlapEntry`, `DastehJoorState` (with `redactedForViewer()`). |
| `DastehJoorCategoryCatalog.kt` | 16 built-in Persian categories (64 cards) with vector icon keys, color tokens, + custom pack encoder/decoder & normalizer validation. |
| `DastehJoorWireCodec.kt` | Binary codec **`JBDJ`** (`0x4A42444A`, `schemaVersion = 1`) inside `JGM1`. |
| `DastehJoorDealer.kt` | Reuses **`CardDeckHpkeEngine`** (`game/carddeck/CardDeckSealerAndDealer.kt`) + `HiddenStateCommitHelper` fixed-block padding (`128B` per card hand/pass) + initial-4-of-a-kind auto-redeal generator. |
| `DastehJoorStateMachine.kt` | Pure deterministic state machine enforcing `context.proposerPlayerId` auth, anti-ping-pong, 10s timeouts, reaction-time anti-cheat bounds, `N, N-2, ..., 0` scoring, Bluff penalties, and disconnect safety. |
| `DastehJoorBotAi.kt` | 3-difficulty bots (`EASY`, `MEDIUM`, `HARD`) with human-like reaction-time distributions & bluff logic. |
| `DastehJoorGamePlugin.kt` | `EngineBackedGamePlugin`, `PluginCapability.HIDDEN_INFORMATION`, `TIMED_PHASES`, `requiresPrivateSealing = true`, `HpkeHiddenStateSealerHook`. |

**`JBDJ` Binary Opcodes (Big-Endian inside `JGM1`):**
1. `OP_COMMIT_INITIAL_DEAL` — dealer commits `SealedCardHandPayload` + `slotCommitments` + `redealAttempt`.
2. `OP_PASS_CARD` — `(actorPlayerId, roundIndex, seq, outgoingSlotRef, sealedCardForRecipient)` (Classic turn-based).
3. `OP_SUBMIT_SIMULTANEOUS_PASS` — `(actorPlayerId, roundIndex, seq, sealedCardForRecipient)` (Fast mode; buffer cleared on atomic rotation).
4. `OP_AUTO_PASS_TIMEOUT` — `(expectedTurnSeq, nowLogicalMs)` (leader-driven 10s expiry).
5. `OP_CLAIM_HAND` — `(claimantPlayerId, roundIndex, handSlots[4], salts[4], isBluffDeclaration: Boolean)` — verified against `slotCommitments` via constant-time `SHA-256`; opens `HAND_SLAP_RACE` silently!
6. `OP_SLAP_HAND` — `(playerId, raceEpoch, localReactionMs: Long)` — bounded anti-cheat check & monotonic Raft tie-break.
7. `OP_RESOLVE_SLAP_RACE` — `(raceEpoch, nowLogicalMs)` — leader closes race when all slapped or grace expired; computes `N, N-2..0` or Bluff `-1` penalties.
8. `OP_ADVANCE_NEXT_ROUND` / `OP_CANCEL_DEALER_UNAVAILABLE`.

### 4.3 Tink HPKE Sealing (18th Hidden-Info Game)
- Reuses **`CardDeckHpkeEngine`** (`game/carddeck/CardDeckSealerAndDealer.kt`) **directly** — JamBazi *already* implements:
  - `CardDeckContext.initialHandPurpose(deckEpoch)` → `"deck-hand:$matchId:r$roundIndex:e$deckEpoch"`
  - `CardDeckContext.transferPurpose(passSeq)` → **`"deck-transfer:$matchId:r$roundIndex:seq$passSeq"`**
  - `sealTransferredHandForPlayer` / `openSealedTransferPayload`
- **Zero-Plaintext Pass Guarantee:** Expose a clean `peerHpkePublicKey(PlayerId)` lookup on `SessionSecurityManager` so sender **A** directly HPKE-seals the passing card's `SecretCardSlotEntry` (`cardCode`, `salt`) to neighbor **B**'s verified X25519 key (128-byte fixed block padding via `HiddenStateCommitHelper`). Not even the Raft leader or SQLite WAL sees passed card identities mid-round!
- **Constant-Time Verification on `ClaimHand`:** Claimant reveals the 4 `(slotIndex, cardCode, salt)` entries; every Raft node verifies all 4 against `slotCommitments` with `ConstantTime.equals` before accepting a win or marking it a Bluff!

### 4.4 3-Difficulty Bot AI (`DastehJoorBotAi.kt`)
- **Card Passing Strategy:**
  - `EASY`: Keeps pairs occasionally, 25% random pass, forgets received history beyond forbidden card.
  - `MEDIUM`: Targets the majority category in hand, avoids passing cards from its top 2 categories.
  - `HARD`: Tracks card types already passed to neighbors so it avoids helping opponents complete sets!
- **Human-Like Slap Reaction Times (Deterministic Seeded Log-Normal Distribution):**
  - `EASY`: `620–1,450 ms` (10% chance to slap a Bluff).
  - `MEDIUM`: `380–820 ms` (30% chance to slap a Bluff, occasional 4% fake call in Bluff mode).
  - `HARD`: `220–510 ms` (12% chance to slap a Bluff, smart 15% fake call when leading/tied).

### 4.5 Pass-and-Play Multi-Touch Slap Pad
- Since JamBazi has **zero existing multi-touch handlers**, `DastehJoor` introduces **`MultiTouchRadialSlapPad`**:
  - Uses `Modifier.pointerInput(raceEpoch) { awaitEachGesture { ... } }` reading **all active `event.changes`** keyed by `pointerId` so 3–8 friends sitting around **one phone** can simultaneously slam their own radial wedge on the table!
  - Records exact hardware `uptimeMillis` per player wedge on first `changedToDown()` event, resolving 1st / 2nd / ... / last instantaneously with zero pointer stealing!
  - During the passing phase on 1 device, uses a super-snappy 0.5-second tap-to-peek privacy curtain showing only the current player's 4 cards (NO auto-hint!).

### 4.6 UI, Visuals, Motion & Audio (`ui/dastehjoor/`)
- **Surface Theme:** `GameSurfaceTheme.SLAP_FELT_EMERALD` (warm emerald table mat with carved wooden center ring).
- **Card Art:** Crisp square-rounded illustrated category cards (distinct jewel color per category + custom vector emblem + Persian title + subtle corner pip — **still zero highlight/hint when 4-of-a-kind is formed!**).
- **Motion:** Card deal fan from center; **Bezier arc pass flight** exiting left/right edge of screen; smooth spring hand re-sort; **expanding concentric shockwave + recoil + slap hand stamp** when *you* hit the slap button; dramatic **Bluff reveal mask flip** showing fooled vs unfooled players.
- **Audio:** `CARD_PASS_WHOOSH` on pass, **`SILENT` popup on others' slap trigger**, `SLAP_THUD` on tap, `BLUFF_EXPOSE_STING` on Bluff reveal, `TIMER_TICK_URGENT` only for your own 10s turn timer.
- **Presets:** **سریع** (Fast Simultaneous, 3 rounds, 8s) · **کلاسیک** (Turn-Based, 5 rounds, 10s) · **حرفه‌ای** (Bluff Enabled, 7 rounds, 8s).

### 4.7 DastehJoor Integration Checklist & Tests
- Touches the standard 31-point checklist (see Section 6) including `GameRegistry.kt`, `DastehJoorLifecycleDriver.kt`, `SessionGameCommandHandler`, `SessionSnapshotBuilder`, `SessionTimerCoordinator` (10s turn + race grace), `CompletedMatchRecordExtractor`, `MatchAwardResolver` (awards: *«دست‌برقی»* fastest slap, *«استاد بلوف»* best fake call), `ContextualQuickPhraseCatalog`, `GameQuickGuideCatalog` (`DASTEH_JOOR_SLAP_STACK`), `InGameQuickSettingsSheet.kt` (**add to `showCardBackPicker`**!), `GameBackdropScaffold` (`bg_card_dasteh_joor.xml`), `SoloDastehJoorSetupDialog`, `PassAndPlayHostScreen`, `GameRegistryTest` (`24→25`).
- **Required Tests:** `DastehJoorStateMachineTest` (re-deal on initial 4-of-a-kind, anti-ping-pong, Fast simultaneous atomic rotate, `N, N-2..0` scoring, Bluff `-1` fooled & `-1` zero-fooled self-burn, `localReactionMs < 80ms` & forged drift clamping), `DastehJoorWireCodecTest` (`JBDJ` roundtrip/fuzz), `DastehJoorConfidentialityTest` (HPKE A→B sealing, zero plaintext in Raft log, `redactedForViewer()`), `DastehJoorBotAiTest`, `DastehJoorMultiTouchPadTest` (Robolectric multi-pointer simulation), `DastehJoorLanLoopbackTest`.

---

## 5. Technical Blueprint — Game #26: «تخته گچی» (`takhteh_gachi` / `JBTG`)

> **Genre:** Chalkboard Draw & Guess (Pictionary / Gartic / Skribbl)  
> **Players:** **Team Mode:** `4..12` players (2 teams; live multi-phone OR 1-device Pass-and-Play facing the team) · **Individual Mode:** `3..10` players typing guesses on phones  
> **Hidden-Info Slot:** **19th HPKE-sealed plugin** (`PluginCapability.HIDDEN_INFORMATION`, `requiresPrivateSealing = true`, `HpkeHiddenStateSealerHook`)  
> **Wire Magic:** **`JBTG` (`0x4A425447`)** — verified zero collisions in `app/src/main/java` (wrapped inside `JGM1`)

### 5.1 Complete Rule Specification
1. **Two Core Modes:**
   - **Team Mode (`TEAM_LIVE` & `TEAM_PASS_AND_PLAY`, 4–12 players, 2 balanced teams):**
     - `TEAM_LIVE`: Drawer draws on their phone; everyone's phones render strokes live in sync; teammates shout/confirm or submit official guess; if timer expires without a correct answer → **10-second Steal Window (`STEAL_WINDOW`, 1 guess)** for the opposing team!
     - `TEAM_PASS_AND_PLAY`: Single tablet/phone held by the drawer facing the room (no typing needed), with quick anti-peek word choice, chalkboard canvas, **«تیم ما درست گفت!»**, **«فرصت سرقت حریف (۱۰ ثانیه)»**, and **«تخلف / تقلب»** buttons.
   - **Individual Mode (`INDIVIDUAL_TYPING`, 3–10 players):**
     - Every non-drawer types guesses live in a crisp Persian input bar on their phone.
     - **Scoring:** 1st correct guesser **`+10`**, 2nd **`+8`**, 3rd **`+6`**, 4th+ **`+5`**, Drawer **`+2` per correct guesser**! (Multiplied or added with word-difficulty bonus optional.)
2. **Word Selection, Timer, Swap & Cheat Vote:**
   - Each turn, **3 HPKE-sealed candidate words** are offered to the drawer: **آسان (Easy `1pt`)**, **متوسط (Medium `2pt`)**, **سخت (Hard `3pt`)**.
   - **Drawing Timer:** **`90s`** default (configurable `60 / 90 / 120s` via Quick/Classic/Pro presets).
   - **1 Word Swap (`-10s`):** Drawer may swap their chosen word **once per turn**; swaps immediately seal a fresh replacement word and deduct **10 seconds** from remaining time (`swapUsed = true`).
   - **Majority-Vote Cheat Annulment:** Any non-drawer (or opposing team in Team Mode) may flag **«نوشتن حرف/عدد / تقلب!»**; if **strict majority** of non-drawers confirm (`votes >= floor(nonDrawers / 2) + 1`), the turn is immediately **annulled (`0` points, canvas cleared, drawer penalized optional `-1` in Pro)**.
   - **Turns per Player:** **2 drawing turns per player** (Quick preset: 1 turn; Classic: 2 turns; Pro: 3 turns).
3. **Graceful Drawer Disconnect Handoff:**
   - If the active drawer disconnects mid-turn:
     - **10s reconnect grace** shows a subtle pause banner (*«اتصال نقاش قطع شد — منتظر بازگشت...»*, timer paused).
     - On reconnect within grace: full stroke history replays seamlessly from Raft checkpoint + latest tail!
     - On timeout/leave: already-earned points for players who already guessed correctly are **preserved** (Individual mode), canvas clears, and turn cleanly advances to the next active player without stalling the room.
4. **Word Bank (`TakhtehGachiWordBank.kt`) — 420+ Rich Persian Entries:**
   - **8 Categories:** حیوانات (60), اشیاء و ابزار (60), غذا و خوراکی (55), مشاغل (50), مکان‌ها (50), ضرب‌المثل‌های فارسی (50 — e.g. *«شتر دیدی ندیدی»*, *«کاسه داغ‌تر از آش»*), فیلم و سریال (50), افعال و مفاهیم (45), plus **Custom Words CRUD** (up to 100 normalized custom entries!).
   - Each entry: `TakhtehGachiWord(id, textFa, category, difficulty: EASY|MEDIUM|HARD, synonymsFa: List<String>, hintTagFa)`.

### 5.2 Raft-Safe Batched & Quantized Stroke Streaming (Solves 512 KiB Relay & No-Compaction Constraint!)

> [!IMPORTANT]
> **Critical Architectural Constraint Found in Audit:**  
> `RaftLogDatabase` has **NO log compaction** (`RaftNode.handleInstallSnapshotRequest()` returns `INSTALL_SNAPSHOT_DEFERRED_TO_FUTURE_PHASE`), `maxEntriesPerAppend = Int.MAX_VALUE`, and `RelayProtocolCodec.MAX_FRAME_BYTES = 524_288` (**512 KiB** hard ceiling on Online Relay!). Dumping 60Hz raw `MotionEvent` points into Raft would fsync SQLite 60×/sec and permanently blow past 512 KiB in a single match!

**v1.1 Dual-Channel Hybrid Solution (Butter-Smooth 60fps Live View + Tiny Raft Footprint!):**

```mermaid
flowchart LR
    D["Drawer Finger\n(awaitEachGesture 60Hz)"] --> L["Local Canvas\n(Instant 0ms draw)"]
    D --> RDP["Quantize [0..1000] +\nRDP Simplify + Delta"]
    RDP -->|"Channel A: Ephemeral JBSM\n(12 Hz / <=24 pts, NO fsync)"| P["Live Viewers\n(Smooth cubic interpolation)"]
    RDP -->|"Channel B: Raft JBTG Keyframe\n(On pen-up batch / ~2s, <=8 KiB/turn)"| R["Raft Log + SQLite WAL\n(Durable reconnect + undo/clear)"]
```

1. **Quantized Compact Binary Stroke Format (`TakhtehGachiStrokeCodec.kt`):**
   - Normalized board space mapped to `0..1000` (`x`, `y` independent of screen size/aspect ratio — renders identically on phones & tablets!).
   - Run **Ramer-Douglas-Peucker (`ε = 4` units)** simplification on each completed stroke to eliminate redundant collinear points (typically cuts 60–75% of raw samples with zero visual loss!).
   - **Encoding per stroke:**
     - `1B` header: bits `[0..2]` colorIndex (0..7), `[3..4]` widthIndex (0..2), `[5]` isEraser, `[6..7]` flags
     - `1B` `pointCount` (varint `1..128`)
     - `4B` initial `(x0: uint16, y0: uint16)`
     - Subsequent points: **signed delta `(dx: int8, dy: int8)`** when `|dx|,|dy| <= 127` (2 bytes/point!), escaping with `-128` marker for big jumps!
2. **Concrete Byte-Budget Proof (Safe for 512 KiB `JBRL` Relay!):**
   - Average hand-drawn stroke (post-RDP): `~20 points` → `2 + 4 + (19 × 2) = 44 bytes`!
   - Typical 90s drawing (`~60 strokes`): **`~2.6 KiB` total per turn!**
   - **Worst-case hard cap enforced by codec:** `MAX_TURN_STROKES = 180`, `MAX_TURN_BYTES = 8_192` (`8 KiB`).
   - **Full 12-player × 2-turn match (24 turns):** `24 × 2.6 KiB ≈ 62 KiB` typical, **`192 KiB` absolute worst case** — safely under **`512 KiB` `RelayProtocolCodec.MAX_FRAME_BYTES`** (leaving >300 KiB headroom for Raft headers & governance)!
3. **Ephemeral Live Channel (`JBSM` extension `OP_LIVE_CANVAS_DELTA`):**
   - New lightweight message inside `EncryptedSessionMessageCodec` (`JBSM`, encrypted by `AES-256-GCM` `JBS1`, **zero SQLite write, zero Raft fsync!**).
   - Flushed every **~80–120ms** (`8–12 Hz`) or on `pen-up`.
   - Viewers interpolate incoming points smoothly using quadratic Bezier midpoints at 60fps.
   - **Reconnect Reconstruction:** Rejoining peers receive committed Raft `JBTG` stroke keyframes (guaranteed consistent) + current drawer immediately replays the uncommitted live stroke tail over `JBSM`!
4. **Hardening Undo / Clear:** `Undo` and `Clear` emit tiny `4–8B` Raft `JBTG` commands referencing `strokeSeq` — deterministic across every peer!

### 5.3 Tink HPKE Sealing (19th Hidden-Info Game)
- Reuses the **`PantomimeWordSealer`** pattern (`game/pantomime/PantomimeWordSealer.kt`) directly:
  - Fixed-length block padding **`256B`** (`HiddenStateCommitHelper.padToFixedBlock`) eliminating ciphertext-length hints between short vs long Persian words!
  - Purpose scope: `"game:takhteh_gachi:choices:$matchId:t$turnNum:sw$swapIdx"` (3 options sealed strictly to the active drawer!) and `"game:takhteh_gachi:word:$matchId:t$turnNum:sw$swapIdx"` (active secret word sealed strictly to drawer; commitment `SHA-256` published in Raft!).
  - On guess submission, verification compares against the salted commitment (or dealer verifies in `INDIVIDUAL_TYPING` mode & commits only `GuessOutcome(CORRECT | CLOSE_PRIVATE | WRONG)` — **plaintext correct/close guess is NEVER echoed to public chat!**).

### 5.4 Persian Guess Normalizer, Synonyms, Levenshtein & Letter Hints
- **`PersianFuzzyMatcher.kt` (new pure-Kotlin helper in `game/core/` or `game/takhtehgachi/` — reusable across JamBazi!):**
  - First runs **`PersianWordNormalizer.normalize(raw)`** (`ي→ی`, `ك→ک`, `آ/أ/إ→ا`, strips harakat/tatweel/ZWNJ→space).
  - Checks exact match against `word.textFa` OR any `word.synonymsFa`.
  - Runs **bounded Levenshtein distance** (capped DP row, zero allocation reuse) against target & synonyms:
    - `length <= 4`: distance `== 1` → **«نزدیک شدی!»**
    - `length in 5..8`: distance `<= 2` (or missing single space) → **«نزدیک شدی!»**
    - `length >= 9`: distance `<= 3` → **«نزدیک شدی!»**
  - **Anti-Leak Guarantee:** Exact & close guesses are **intercepted before public chat broadcast**! Correct guessers see a celebratory green chime + switch to a **«تالار برنده‌ها» (already-guessed whisper view)** so they can't spoil the word. Close guessers receive a **private local Toast (`«نزدیک شدی!»` + `CLOSE_GUESS_PING`)** visible on their phone alone.
- **Masked Letter Display & 30s Reveal:**
  - Initially renders clean Persian word slots separating multi-word phrases (e.g., `ـ ـ ـ   ـ ـ ـ ـ` with word count pill «۲ کلمه»).
  - At **`30s` remaining** (logical Raft timer `RevealHintLetter`), deterministically picks **1 unrevealed non-space character index** via `SHA-256(matchSeed || turnNum)` and flips it visible for everyone with a gentle chalk sparkle! (Optional **60s hint** off in Pro mode.)

### 5.5 Chalkboard Texture, Tools & UX (`ui/takhtehgachi/`)
- **Authentic Chalkboard Canvas (`TakhtehGachiChalkboard.kt`):**
  - Two selectable textures: **تخته سبز کلاسیک (`#1F3D2B`)** & **تخته مشکی مدرن (`#1B1E22`)** with cached procedural chalk-dust grain bitmap (`drawWithCache` — rendered **once** at canvas resize, never re-allocated per frame!).
  - Warm beechwood / brushed-aluminum frame with a realistic **bottom chalk tray** holding clickable pastel chalk sticks.
- **Drawing Toolbar:**
  - **6 Pastel Chalk Colors:** White (`#F5F7F2`), Butter Yellow (`#FFE680`), Sky Blue (`#7DD3FC`), Coral Pink (`#FDA4AF`), Mint Green (`#86EFAC`), Peach Orange (`#FDBA74`).
  - **3 Stroke Widths:** Fine (`3dp`), Medium (`7dp`), Bold (`13dp`).
  - **Tools:** Felt **Eraser** (draws board-colored soft wide strokes), **Undo** last stroke, **Clear** entire board (with quick 2-tap confirm to prevent accidents).
  - **Subtle Polish:** Soft dusty outer brush edge (`alpha = 0.25f` halo pass), gentle chalk-dust puff particles on pen-up, subtle `CHALK_SCRATCH` SFX (rate-limited ≥120ms) & light `chalkMicroTick()` haptic.
- **Layout:** Zero-scroll portrait (Board 55% + Tray + Masked Word / Input bar pinned above `imePadding()`) and 2-column landscape studio layout!

### 5.6 `JBTG` Wire Opcodes, Integration & Test Matrix
**`JBTG` Binary Opcodes (`0x4A425447`, `schemaVersion = 1` inside `JGM1`):**
1. `OP_COMMIT_WORD_CHOICES` (HPKE-sealed 3 choices + salted commitments)
2. `OP_SELECT_WORD` (choice index `0|1|2`, starts 90s logical timer)
3. `OP_SWAP_WORD` (once per turn, `-10s`, new sealed word)
4. `OP_COMMIT_STROKE_BATCH` (compact quantized Raft keyframe, hard-capped `<= 8 KiB/turn`)
5. `OP_UNDO_STROKE` / `OP_CLEAR_BOARD`
6. `OP_SUBMIT_GUESS` (normalized; sealed or dealer-checked; never echoes plaintext on exact/close!)
7. `OP_REVEAL_HINT_LETTER` (at 30s remaining, leader-driven)
8. `OP_TEAM_STEAL_GUESS` (10s window, 1 guess in Team mode)
9. `OP_CALL_CHEAT_VOTE` / `OP_CAST_CHEAT_VOTE` (majority annulment)
10. `OP_MARK_TEAM_RESULT` (Team PnP self-judge / host confirm)
11. `OP_ADVANCE_TURN` / `OP_DISCONNECT_HANDOFF` / `OP_CANCEL_DEALER_UNAVAILABLE`.

**Required Tests:** `TakhtehGachiStrokeCodecTest` (RDP simplification, delta encoding roundtrip, 8 KiB cap enforcement, 24-turn relay `< 512 KiB` proof), `PersianFuzzyMatcherTest` (normalization + synonyms + Levenshtein thresholds + non-leak verification), `TakhtehGachiStateMachineTest` (Team live, Team PnP + 10s steal, Individual 10/8/6/5 + 2 drawer scoring, 1 swap `-10s`, majority cheat annulment, 2 turns/player, drawer disconnect grace & partial-point preserve), `TakhtehGachiConfidentialityTest` (HPKE 256B padded choices/word, public chat leak test), `TakhtehGachiCanvasUiTest` (Robolectric stroke capture + toolbar + keyboard `imePadding`), `TakhtehGachiLanLoopbackTest`.

---

## 6. Standard New-Game Integration Checklist (25 Grouped Steps / 31 File Touchpoints)

Both **Game #25 (`dasteh_joor`)** and **Game #26 (`takhteh_gachi`)** wire cleanly with zero changes to `RoomGameRaftBridge.kt`, `AppContainer.kt`, or `AppDestination.kt`:

1. `game/<id>/` package (`*Models`, `*Catalog`/`*WordBank`, `*WireCodec`, `*Dealer`/`*Sealer`, `*StateMachine`, `*BotAi` where applicable, `*GamePlugin`).
2. `core/gameapi/GameRegistry.kt` — register plugin in `DefaultGameRegistry.create()`.
3. `app/src/main/res/drawable/bg_card_<id>.xml` (or WebP in `drawable-nodpi/`).
4. `session/games/lifecycle/<Name>LifecycleDriver.kt`.
5. `session/games/SessionGameCommandHandler.kt` — state lambda & dispatch methods.
6. `session/SessionModelsAndWire.kt` — `LiveSessionUiSnapshot` fields, `SyncedTimerKeys`, (+ `JBSM` `OP_LIVE_CANVAS_DELTA` for `takhteh_gachi`).
7. `session/snapshot/SessionSnapshotBuilder.kt` — `SessionSnapshotInput` + `.redactedForViewer()`.
8. `session/runtime/SessionTimerCoordinator.kt` — leader-driven logical timeouts.
9. `session/LiveSessionRuntimeController.kt` — wire driver, secret maps (cleared on shutdown!), periodic tick calls, command entry points.
10. `session/JamBaziSessionManager.kt` — `SessionGateway` wrappers.
11. `session/CompletedMatchRecordExtractor.kt` — standings extractor branch.
12. `session/MatchAwardResolver.kt` — fun awards, champion titles & score label formats.
13. `session/ContextualQuickPhraseCatalog.kt` — banter family mapping.
14. `domain/model/GameQuickGuideCatalog.kt` — `GuideVisualKind` + 3-step visual guide.
15. `domain/model/PartyTournamentModels.kt` — `PASS_AND_PLAY_GAME_SPECS`.
16. `domain/model/SavedTablePreset.kt` — rule parsing & summary chips.
17. `ui/<id>/` — Gameplay screen, Tabletop visuals, SettingsSheet, Solo setup dialog.
18. `ui/components/GameBackdropScaffold.kt` — drawable lookup entries.
19. `ui/session/LiveSessionScreen.kt` — `<Name>LanActions` + gameplay branch.
20. `ui/session/InGameQuickSettingsSheet.kt` — add `dasteh_joor` to `showCardBackPicker`.
21. `ui/session/RoomLobbyScreen.kt` — config remember blocks, min/max player specs, presets.
22. `ui/home/HomeScreen.kt`, `SoloAiGamePickerDialog.kt` (`dasteh_joor`), `PassAndPlayGamePickerDialog.kt` (both!).
23. `ui/gamedetail/GameDetailScreen.kt` & `ui/passandplay/*` (`PassAndPlaySessionController`, `ViewModel`, `HostScreen`, new runner files).
24. `AppRoot.kt` — wire launch & LAN action callbacks.
25. `app/src/test/java/com/example/core/gameapi/GameRegistryTest.kt` — bump hardcoded `assertEquals(24, ...)` → `25` → `26`.

---

## 7. Sequenced Batch Roadmap (One Safe Antigravity Session per Batch)

> **Release Gate for EVERY Batch:** Zero warnings, plus all three green:  
> `./gradlew compileDebugKotlin compileReleaseKotlin :app:testDebugUnitTest`

| Batch | Focus | Key Deliverables | Risk | Est. Scope |
|---|---|---|---|---|
| **Batch A** | **Shared Visual, Motion, Audio & Perf Core** | Multi-weight `Vazirmatn` (`400/500/600/700`); 14 new `GameSfxCue`s (27→41); semantic `TabletopHaptics`; `GameSurfaceTheme` (`CHALKBOARD_GREEN/BLACK`, `SLAP_FELT_EMERALD`, `NOIR_NIGHT`); `BezierArcFlightOverlay`, `ScreenRecoilModifier`, `ShockwaveRippleOverlay`; reduced-motion guard in `ConfettiCannonOverlay`; `PersianFuzzyMatcher` utility; `showCardBackPicker` expansion. | Low | Shared UI / Core |
| **Batch B** | **Lobby, Party Flow, Social & Podium Leap** | `LobbyOvalTableSeatRing` (12 radial seats + empty seat quick-invite/bot + ready halos); **Raft Next-Game Vote (`JBG1` opcodes 15–17)**; **Built-in Quick/Classic/Pro preset chips + 1-line hints** in `GameConfigPresetsSection` & `UniversalGameSettingsSheet`; **Auto-presented animated 3-step `UnifiedVictoryPodium`** + richer fun awards; **3-step swipe `GameQuickGuideSheet`**; `TabletopEmotes` expansion (7→12) + PnP emote host. | Med | Governance + Shared UI |
| **Batch C** | **Game #25: «دسته‌جور» (`dasteh_joor` / `JBDJ`)** | Full plugin, 16-category Persian catalog + custom packs, `CardDeckHpkeEngine` A→B sealed passing (18th sealed game), `JBDJ` codec, `localReactionMs` anti-cheat + Raft tie-break, Classic/Fast/Bluff modes, 3-difficulty human-like reaction bots, **multi-touch Pass-and-Play slap pad**, full UI/SFX/motion + unit/LAN/confidentiality tests (`24→25` games). | Med–High | New Game #25 |
| **Batch D** | **Game #26: «تخته گچی» (`takhteh_gachi` / `JBTG`)** | Full plugin, 420+ Persian word/proverb bank + custom words, `PantomimeWordSealer` HPKE sealing (19th sealed game), **dual-channel `JBSM` live stroke stream + quantized RDP `JBTG` Raft keyframes (`<=8 KiB/turn`)**, Team Live / Team PnP (+10s steal) / Individual Typing modes, `PersianFuzzyMatcher` private «نزدیک شدی!» anti-leak, 30s letter reveal, majority cheat vote, drawer disconnect handoff, green/black chalkboard UI + tests (`25→26` games). | High | New Game #26 |
| **Batch E** | **Wave 1 Upgrade — Tier 1 Card & Baseline Games** | `Kahroba` (`*SettingsSheet`, `drawWithCache`, Bezier flight, Emotes), `TajerShahr` (`*SettingsSheet`, presets, coin/gavel juice, Emotes), `Hokm` (trump reveal, trick sweep, PnP mode), `ChaharBarg` (*Sur* shockwave, vector badges), `HaftKhabis` (`Solo*Dialog`, ×2 stamp), `Uno` (`Solo*Dialog`, Flip/Roulette FX, `drawWithCache`). | Low–Med | 6 games |
| **Batch F** | **Wave 2 Upgrade — Board & Action Games** | `Battleship` (`*SettingsSheet`, radar sweep, ship sink), `Chess` (`*SettingsSheet`, piece slide arcs, monotonic AI clock), `DotsAndBoxes` (`Solo*Dialog`, ink draw-in, combo streaks), `Football` (`*SettingsSheet`, goal-net ripple, ball trails), `Mensch` (capture kickback, reduced-motion), `SnakesAndLadders` (`*SettingsSheet`, curved snake slide & ladder climb) — Emotes on all 6! | Low–Med | 6 games |
| **Batch G** | **Wave 3 Upgrade — Social Deduction & Bluff** | `Bluff` (`*SettingsSheet`, «دروغ!» stamp slam), `GolYaPooch` (`*SettingsSheet`, fist-open spotlight reveal), `Khafashi` (Solo practice, memory flip), `Mafia` (Night↔Day crossfade + **full `MafiaNarratorScreen` visual/SFX/haptic overhaul**), `Spy` (decompose 3,006L, sheriff muzzle flash, 48 locations / 60 word pairs), `Yogi` (pose slide, sudden-death halo) — Emotes on all 6! | Med | 6 games |
| **Batch H** | **Wave 4 Upgrade — Word, Trivia, Music & Party** | `Codenames` (fix `Card3DFlip` faces, `drawWithCache`, Duet PnP, clue fix, themed packs, decompose 2,122L), `Daberna` (`*SettingsSheet`, spinning cage, haptics + confetti fix, perf), `EsmFamil` (PnP/Solo + dictionary hints, rare letters, `cheatingPlayers` badge, host fallback), `Pantomime` (`*SettingsSheet`, curtains, 480+ words, gate LAN buttons), `SherYadetNare` (`*SettingsSheet`, 250 couplets, fix `PARTY_RECITE` judge text, **SongGuess landscape + theme + LRC picker + buzzer + spotlight cache**), `Trivia` (`*SettingsSheet`, fix sealed disconnect & clock sync, streak aura, `drawWithCache`) — Emotes on all 6! | Med | 6 games |
| **Batch I** | **Visual QA, Accessibility & Release Gate (`v1.1` / `1.6.0`)** | Dual-viewport Robolectric screenshot audit (360dp phone, compact landscape, tablet), RTL/edge-to-edge/IME check across all 26 games, `PluginVerifier` sweep (26/26 games, 19/19 HPKE sealed), `GameRegistryTest` + full unit suite, R8 release build + `proguard-rules.pro` check for `JBDJ`/`JBTG` + docs sync (`PROJECT_STATUS.md`, `GAMES.md`, `SECURITY.md`, `CHANGELOG.md`). | Low | QA & Release |

---

## Success Metrics for JamBazi v1.1

- **26/26** playable games passing `PluginVerifier`, with **19/19** hidden-info games HPKE-sealed & zero plaintext in Raft/SQLite.
- **26/26** games wired with `TabletopEmoteOverlay`, unified `TabletopHaptics`, built-in **Quick / Classic / Pro** presets + 1-line Persian hints, and animated **3-step victory podium** with fun awards.
- **Zero-disconnect next-game voting** inside live LAN/Relay rooms.
- **`TakhtehGachi`** full 12-player × 2-turn match verified **`< 200 KiB` Raft log growth** (strictly under the `512 KiB` `JBRL` relay frame ceiling!).
- **`DastehJoor`** multi-touch slap pad verified on 3–8 simultaneous pointers + strict `localReactionMs` anti-cheat bounds.
- Every existing game elevated to **≥ 8.0 average** on the Visual / Animation / Depth / Settings scorecard.
- `compileDebugKotlin`, `compileReleaseKotlin`, and `:app:testDebugUnitTest` **100% green, 0 warnings** at the end of every batch.
