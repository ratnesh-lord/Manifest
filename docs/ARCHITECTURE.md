# Architecture and roadmap

## Flow
Compose screen → ViewModel (StateFlow) → DAO / repository / service → Room, DataStore, private files.
`domain/` is pure Kotlin. Hilt provides the database, coroutine scope and `CoachService`.

## Database schema (version 1)
| Table | Key | Relationships and indexes |
|---|---|---|
| user_profile | id (single row) | |
| goals | id | index state |
| goal_actions, goal_events | id | goalId → goals, cascade |
| vision_boards | id | |
| vision_elements | id | boardId → vision_boards, cascade |
| affirmations | id | index category |
| playlists | id | |
| playlist_items | playlistId + affirmationId | both cascade |
| journal_entries | id | goalId → goals, set null; indexes day, goalId |
| gratitude_entries | day | |
| habits | id | |
| habit_logs | habitId + day | cascade; index day |
| daily_intentions | day | |
| practice_369 | day | |
| daily_practice | day + type | drives the streak |
| visualization_scripts, visualization_sessions | id | sessions indexed by startedAt |
| notification_preferences | type | |
| coach_messages | id | |

## Roadmap
| Phase | State |
|---|---|
| 1–9: setup, design, screens, coach, reminders, settings | built; main screens pass the emulator walk-through |
| 10: testing | automated tests pass; physical phone testing pending |
| 11: APK | debug APK built by GitHub Actions; signed release pending |
