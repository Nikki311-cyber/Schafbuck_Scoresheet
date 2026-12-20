# Schafbuck Scoresheet

A digital score sheet for **Schafbuck**, a Bavarian trick-taking card game based on Schafkopf. Instead of a pen-and-paper table, the app keeps track of every round, checks your input and does the final settlement for you, including who pays whom.

Built with Kotlin and Jetpack Compose. The app's interface is in German.

<!-- Screenshots
<p align="center">
  <img src="docs/screenshot-dashboard.png" width="250" />
  <img src="docs/screenshot-scoresheet.png" width="250" />
  <img src="docs/screenshot-result.png" width="250" />
</p>
-->

## Features

**Game setup**
- 4 to 8 players, with the correct round sequence for each player count (rising and falling card counts, plus Ober, Unter and Ramsch rounds)
- Reminder at game start which deck you need: 32 cards (without 6s) or 36 cards (with 6s)
- Rename players mid-game without losing any scores

**Score sheet**
- One continuous table with running totals, the current round highlighted and auto-scrolled into view
- Quick **+15** button on every input field for a correctly called bid
- Plausibility check: the tricks derived from the entered points must match the cards dealt in that round, otherwise the app asks before saving
- **−5 penalty** for cutting the deck when not allowed, shown in red in the table
- Tap any entry to correct it, with an "old → new" confirmation
- Screen stays on while the score sheet is open

**History & undo**
- Every action is logged with a timestamp (up to 100 entries)
- Restore any earlier state, including an accidentally started new game; restoring can itself be undone

**Final settlement**
- Ranking by actual total points
- Money settlement: totals rounded to the nearest ten, last place pays first place, second to last pays second, and so on; with an odd number of players the middle player pays nothing
- 10 points difference = €0.50

**Other**
- Built-in rules screen covering the Schafbuck rules and how to use the app
- Optimized for phones and tablets (larger rows and fonts on tablets)
- Game state and history are saved locally on the device; no account, no internet, no data collection

## Tech stack

- Kotlin
- Jetpack Compose, Material 3
- Local persistence via `SharedPreferences` (JSON)
- compileSdk / targetSdk 36, edge-to-edge layout

## Roadmap

- Light/dark mode toggle
- Reworked theme based on `MaterialTheme` colors
- Landscape layout, especially for tablets
- Ideas: sticky header with player names, input check for Ramsch rounds, statistics across multiple game nights

## About Schafbuck

Schafbuck is played with a Bavarian deck and builds on Schafkopf. Each round, players announce how many tricks they will take. Hitting your bid exactly earns 15 bonus points plus 1 point per trick; missing it earns only 1 point per trick. Special rounds include Ramsch (take as few tricks as possible), Ober/Geier and Unter/Wenz. The full rules are available inside the app.
