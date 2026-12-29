# Testing

## Automated (every push, GitHub Actions)
- `LogicTest`: 12 tests on streaks, reminder timing, formatting, rich text and the offline coach.
- On Android 10 (API 29) and Android 16 (API 36) emulators: `DatabaseTest` (cascade delete) and `SmokeTest`
  (onboarding, a vision board, every practice screen, saving a goal and journal entry, activity recreation),
  then a force-stop and relaunch that must land on Home.

## Run by hand
- `backend/server.test.mjs`: 4 tests (`node --test backend/*.test.mjs`).

## Not yet verified
- A physical phone, release (minified) build, notification delivery, audio output, exported image contents,
  backup/restore, offline mode, TalkBack, and the online AI coach against a real model.

## Checklist on the phone
1. Install, finish onboarding, force-stop and reopen: you land on Home.
2. Add a goal, journal entry and gratitude; reopen and confirm they remain.
3. Turn on airplane mode and repeat step 2; the coach should still reply.
4. Vision: add photos and text; drag, pinch, rotate, layer; export and compare the PNG with the editor.
5. Set a board as the app background.
6. Play affirmations with a sound; leave the app and confirm audio stops.
7. Set a reminder two minutes ahead and lock the phone.
8. Export a backup, delete all data, restore, and check photos return.
9. Turn on TalkBack and large font; check Home, the calendar and the board toolbar.
10. Switch Light, Dark and System themes.
