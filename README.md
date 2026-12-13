# Nightmare Night (Fabric 1.21.11)

Server-side Fabric mod. Clients do not need it installed.

## What it does
- At dusk each in-game day there is a chance (default 25%) that a chat vote opens:
  "A nightmare is coming to invade you..." with clickable [ACCEPT] / [IGNORE] buttons,
  or type `/nightmareAccept` / `/nightmareIgnore`. A live `Accept 0/N | Ignore 0/N` counter shows on the action bar.
- If accepted: time jumps to a full-moon midnight, weather clears, **sleeping is blocked**.
- Two spinning wheels appear on every player's screen: one picks the **saviour**, one picks the **nightmare**.
  The nightmare wheel has an **ALL NIGHTMARES** slice (special wave: 10 nightmares vs 1 buffed saviour,
  and every player is buffed too).
- Kill every nightmare before the 5-minute timer ends to win XP and a reward.

## Admin / test commands (need gamemaster)
| Command | Effect |
|---|---|
| `/nightmare vote` | open the vote now |
| `/nightmare start` | skip the vote, normal wave |
| `/nightmare special` | skip the vote, special wave |
| `/nightmare stop` | cancel the event |

Leftover mobs (e.g. after a crash): `/kill @e[tag=nightmare_night]`

## Tuning
Constants at the top of `NightmareManager.java` (`NIGHT_CHANCE`, `SPECIAL_CHANCE`, `VOTE_TICKS`, `MAX_FIGHT_TICKS`).

## Build
Push to GitHub: the Actions workflow builds the jar and uploads it as an artifact.
Tag `v0.1.0` and push the tag to get a GitHub Release with the jar attached.
