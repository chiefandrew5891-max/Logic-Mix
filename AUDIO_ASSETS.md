# Background music

The app builds and runs without any music files. When none exist, the music settings still work and nothing plays
(Logcat, tag `MusicController`: `No music_NN files in res/raw`).

## Directory and filenames

`app/src/main/res/raw/` — `music_01.m4a`, `music_02.m4a`, `music_03.m4a`, `music_04.m4a`, `music_05.m4a`.

The list is not limited to five: any `music_NN.m4a` up to `music_50` (two digits, lowercase) is picked up
automatically, in numeric order. Gaps are fine. For a name outside this pattern, append it to
`MusicPlaylist.extraTrackNames` (`core/audio/MusicPlaylist.kt`). Android resource names allow only `a-z`, `0-9`, `_`.

Original (Suno) file names are NOT picked up: rename the files to `music_01.m4a`, `music_02.m4a`, ... Order of play is
the numeric order of the names; the playlist then loops.

## Startup audio logo

`app/src/main/res/raw/vortex_revelation.m4a` (Opus in MP4, 48 kHz stereo, 8.81 s), used unmodified: no trimming, speed
change or looping. `SplashAudio` plays it once per cold start, started together with the splash animation, and follows
the effects switch and effects volume. The splash lasts `max(9.1 s, file length + 0.3 s)` = 9.11 s. Timeline: orbit
accelerates 0.5-3.5 s; the audio climax is at about 4.2 s, so the logo reveal starts at `SplashMotion.LOGO_START` = 4.2 s
(reveal 1 s); the logo is then fully visible with a residual glow until 0.9 s before the audio file's end, then a 0.9 s fade to black ending with the file
(ExoPlayer `STATE_ENDED` is awaited, 2 s safety timeout) and a 0.25 s black hold (minimum total 9.35 s; longer when the audio is longer, so the sound is never cut). The home screen then fades in from black over 0.85 s (`MainActivity.HomeReveal`).
The logo audio fades in from silence: volume is 0 at start and rises along a smooth (smootherstep) curve to the user's effects level over the first 5 s, holds the level, then falls smoothly to exactly 0 over the last 2 s of the file (`SplashMotion.audioEnvelope`, applied by `SplashAudio.fadeStep` from the player position, so it is pause-safe). The 0.9 s fade to black is timed to end with the file, so the screen is fully black at volume 0. The file, its duration and speed are unchanged.
Background music starts 0.2 s after the home screen is fully visible and fades in over 0.7 s. If the file is missing the splash is silent (Logcat tag `SplashAudio`).

## Music per category

`MusicPlaylist.categoryTracks` maps a category to raw resource names. Matchsticks: `matchstick_music01.m4a`,
`matchstick_music02.m4a` in `res/raw` (lowercase: Android rejects `Matchstick_music01`). Entering the category fades to
its list (first track, then the second, looping); moving between levels does not restart it. Menus use the general
list; Arcade shuffles everything, themed tracks included. Categories without an entry use the general list. To theme
another category, add its files and one line to `categoryTracks`.

## Sound effects

Put the 34 WAV files directly into `app/src/main/assets/sfx/` (no subfolders) with the exact names below.
`SoundEffectsController` (`core/audio/SoundEffectsController.kt`, SoundPool, loaded once at startup) plays them over the
music without touching it. It follows the existing Settings: effects switch and effects volume (independent of music),
no sound while the app is in the background. A missing/broken file is logged (tag `SoundEffects`) and skipped.
Anti-chaos rules live in `core/audio/SfxRules.kt` (double-trigger guard, rate limit for move sounds, UI clicks never
overlap each other or a major reward).

Status: **wired** = hooked to a real event; **pending** = the game event does not exist yet (call `Sfx.X` there later).

| File | Event | Where | Status |
|---|---|---|---|
| sfx_button_tap | the single sound for every card/tab tap: Rewards, Daily, Career, Endless, categories, Continue, Settings | MainActivity | wired |
| sfx_menu_open | unused (Settings now uses button_tap) | - | unused |
| sfx_menu_close | the single Back sound (arrow, system Back, gesture); only when a screen was actually left | MainActivity.goBack | wired |
| sfx_screen_transition | unused | - | unused |
| sfx_toggle | settings switches | SettingsViewModel | wired |
| sfx_card_select | unused (categories use button_tap) | - | unused |
| sfx_correct | right answer (Number Sequences) | GameViewModel.submit | wired |
| sfx_wrong | wrong answer | GameViewModel.submit | wired |
| sfx_matchstick_pickup / _move / _place | grab, new target while dragging (rate-limited), valid drop; plus sfx_correct / level_complete / xp_gain on win, sfx_wrong when moves run out, sfx_hint | MatchstickViewModel | wired |
| Sudoku sounds | number_input / number_delete / wrong (conflict) / hint / level_complete / xp_gain; undo, redo, reset use button_tap | SudokuViewModel | wired |
| sfx_letter_select | first letter of a swipe | WordSearchViewModel.onTrace | wired |
| sfx_word_trace_base | next letters of a swipe; pitch rises along a major scale up to +12 semitones, resets per gesture | WordSearchViewModel.onTrace | wired |
| sfx_word_found | main or extra word | WordSearchViewModel.submit | wired |
| sfx_word_invalid | unknown/duplicate word | WordSearchViewModel.submit | wired |
| sfx_puzzle_move / _place | puzzle pieces | - | pending |
| sfx_xp_gain | XP actually awarded | GameViewModel, WordSearchViewModel | wired |
| sfx_bonus_points, sfx_coin_reward, sfx_reward | - | - | pending (no such rewards yet) |
| sfx_combo | `playCombo(multiplier)`: x2 +0, x3 +2, x4 +4, x5 +5, x6 +7, x7+ +9 semitones, rate = 2^(n/12) | SoundEffectsController | pending (no combo yet) |
| sfx_streak, sfx_achievement, sfx_daily_complete | - | - | pending (no such events yet) |
| sfx_level_complete | level solved | GameViewModel, WordSearchViewModel | wired |
| sfx_level_up | player level increased | same | wired |
| sfx_hint | hint used | GameViewModel, WordSearchViewModel | wired |
| sfx_timer_warning, sfx_game_over | - | - | pending (no timer/fail state) |
| sfx_letter_input / _delete | crossword | - | pending (no crossword) |
| sfx_number_delete | each digit actually removed (also while holding backspace; empty field is silent) | GameViewModel.onInput | wired |
| sfx_number_input | each digit typed in the answer field (Number Sequences); no button_tap on the same press | GameViewModel.onInput | wired |

## Format

AAC in an M4A container (`.m4a`), played with AndroidX Media3 ExoPlayer. Keep files modest in size: they go into the APK.

## Adding tracks

1. In Android Studio switch the Project view to **Project** and open `app/src/main/res/raw`.
2. Copy the `.m4a` files there, renamed to `music_01.m4a`, `music_02.m4a`, ...
3. **Build > Rebuild Project** and run on the device. No code changes are needed.
4. Commit: `git add app/src/main/res/raw/*.m4a && git commit -m "feat(audio): add background music" && git push`.

## Behaviour

- One app-wide player (`core/audio/MusicController.kt`): tracks play in order, the playlist loops, no shuffle.
  Navigation does not restart it. `skipToNext()` is ready for a future button.
- Settings > Music switch and Music volume (existing DataStore settings) apply immediately and persist.
- Music pauses when the app goes to the background and resumes on return if enabled. Calls and other apps are handled
  through audio focus. Unplugging headphones pauses it. No foreground service or notification.
- Sound effects will use the separate effects volume; music uses only the music volume.
- A broken track is skipped; if all fail, playback stays silent.

## Testing on a device

Add files, rebuild, open the app: music starts. Toggle the switch and move the slider; press Home (pauses) and return
(resumes); start a call or another player (music yields).

## Orb Lines
Uses existing effects (WRONG blocked, HINT, GAME_OVER, XP_GAIN, LEVEL_UP, BUTTON_TAP). Dedicated effects: ORB_SELECT, ORB_MOVE, ORB_SPAWN, ORB_POP (sfx_orb_*.wav; must be placed in assets/sfx).

## Плеер на главном экране

Стартовый трек выбирается случайно (последний проигранный избегается). Previous/Next переключают трек в единственном ExoPlayer, Play/Pause = глобальная настройка музыки. Новые `music_*` в `res/raw` подхватываются автоматически.

## Правило для всех экранов: два стандартных UI-звука

- Нажатие на любую карточку/кнопку/пункт — `Sfx.BUTTON_TAP` (+ лёгкая вибрация).
- Закрытие, отмена, выход с экрана — `Sfx.MENU_CLOSE`.
- В Compose: `withTap { ... }` / `withBack { ... }` (`core/audio/UiFeedback.kt`) или `LocalUiFeedback.current.tap()/back()`. Дубли в пределах 120 мс отсекает `SfxGate`.
- Громкость ползунков переводится через `volumeGain` (квадратичная кривая): 50% ≈ −12 дБ, 1% почти не слышно.
- Вибрация зависит только от своего переключателя (разрешение `VIBRATE`).
