# Fanny Trainer (v0.2) - training-ground test bot for MLBB, fully on-phone

## Build the APK from your phone (no PC)
1. Install Termux from F-Droid (the Play Store version is outdated).
2. On github.com (phone browser): create an empty repo, and a classic personal access token
   with the `repo` and `workflow` scopes.
3. In Termux:
       pkg install -y git unzip
       termux-setup-storage
       cd ~ && unzip ~/storage/downloads/FannyTrainer.zip && cd FannyTrainer
       git config --global user.name "you" && git config --global user.email "you@example.com"
       git init -b main && git add . && git commit -m init
       git remote add origin https://github.com/YOURNAME/REPO.git
       git push -u origin main
   (username = GitHub username, password = the token)
4. GitHub builds it (Actions tab, ~5 min). Open Releases, download app-debug.apk, install it.
5. Sideloaded apps can't enable accessibility until you allow it:
   Settings -> Apps -> Fanny Trainer -> (three dots) -> Allow restricted settings.

## First run
1. Enable the accessibility service, then start screen capture.
2. Training ground -> "Calibration shot" -> switch to the game, wait 5 s, come back.
   cyan = joystick, green = buttons, blue = hero, gray box = scan zone, red = detected target.
   Adjust the fractions in Config.kt until the rings match (edit on GitHub, push, rebuild).
3. Keep "Dry run" ON first and watch "Last action". Turn it off for real taps.
4. "Start bot", then switch to the game with all skills ready (sets the cooldown baseline).
   It auto-stops after 10 minutes, or use the notification's Stop action.

## How it adapts (on the phone)
Each combo runs with one of 5 timing scales (x0.6 ... x1.5). After the combo the bot measures how much
of the target's HP bar disappeared, and an epsilon-greedy tuner favours the scales that do more damage.
Results persist between sessions; "Learned" in the app shows mean reward and tries per scale.
Only learns with Dry run off.

## Known limits
- Button positions and base timings are guesses. Tune Config.kt / FannyBrain.kt.
- Targets are found by red HP-bar pixels: use a single dummy.
- No wall detection, so no real cable chaining yet. The combo runs open-loop.
- The reward is a rough proxy, so the tuner is noisy and slow. It tunes timing only; it is not a pro-level policy.
- Energy detection is off until you calibrate Config.energyRegion / energyColor.
