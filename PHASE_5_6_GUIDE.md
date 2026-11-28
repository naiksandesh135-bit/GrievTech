# Revised release candidate

See [RELEASE_VERIFICATION.md](RELEASE_VERIFICATION.md) for updated test status and handoff. The installed migration is unchanged.

# GrievTech — Phase 5 and 6 handoff

## Scope
Phase 5 replaces mocked citizen data with the signed-in user's complaints, summary counts, search/status filters, detail and public tracking by ID, real database history, and owner evidence. Refresh is explicit (not a push notification or realtime subscription). Phase 6 adds server-side duplicate matching on new submissions, group counts and root status propagation. Existing Phase 4 GPS/EXIF, authentication, storage and category definitions are retained. The seven category values remain unchanged.

## Open and configure
1. Extract the ZIP. Open the folder containing `settings.gradle.kts` in Android Studio (not its app subfolder). Use your teammate's Android Studio/Gradle versions; original wrapper is Gradle 9.6.0, AGP 9.5.1, compile SDK 35. Install SDK 35 via SDK Manager and let Gradle sync using the configured daemon JDK.
2. Ask the project owner for access to the existing Supabase project and their working `local.properties` configuration. Set `SUPABASE_URL`, `SUPABASE_ANON_KEY` (publishable/anon, never service role), and `MAPS_API_KEY` in root `local.properties`, keeping the Android Studio-generated `sdk.dir`. Register your debug SHA-1 with Maps key restrictions if needed. Do not commit local.properties. The original project contains fallback public Supabase configuration and a dummy Maps key; these are inherited, not new credentials.
3. In Supabase SQL Editor, run `supabase/phase_5_6.sql` in a test copy of the existing Phase 2–4 database first. It assumes the original profiles, complaints, history and is_admin function already exist, and existing Phase 4 columns. It is a migration, not a fresh database installer. After verification, coordinate with your teammate before applying to the shared backend. Run `supabase/phase_6_algorithm_tests.sql` afterwards.
4. Sync Gradle, then select app and an emulator with Google Play services or a physical device. Click Run. From Windows PowerShell in project root: ` .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` (remove leading space). Mac/Linux: `./gradlew :app:assembleDebug :app:testDebugUnitTest`.

## Duplicate policy
Same exact stored category, active root status, root created within 30 days, distance <=100m, distinct-word Jaccard score >=0.50 on title + description. The best candidate wins by score, distance and age. New report retains its own ID, evidence and ownership. The database attaches it to root using duplicate_of and updates report_count on each member; root status updates propagate to children, and the existing history trigger records changes. No ML model is used. Matching is heuristic; similar nearby but separate issues can be grouped, multilingual paraphrases may not match. Existing rows are not automatically regrouped. Admin merge/unmerge UI is future Phase 7. For privacy, anonymous tracking returns category/status/timestamps rather than complaint description/name/evidence/notes. Owners and admins can view those details. The pre-existing public storage bucket is still public; URL access is not private storage security.

## Manual acceptance tests (not executed in this environment)
- Login with an existing citizen: only own complaints appear; search by title/ID, filter by status, refresh; open a card and compare dates/history with database.
- Logout: use landing Track Complaint with a valid ID and an unknown ID; verify status is shown for valid ID, private details hidden, and a not-found state for unknown. Invalid format should not navigate.
- Submit an identical Road complaint twice from the same coordinates (within 100m), preferably using two test users. Check distinct tracking IDs, second row duplicate_of pointing to first, count 2 on both, grouped labels and correct status. Use new titles/locations to avoid existing matches.
- Submit same description >100m away, different category nearby, and different text nearby: each should be independent. Change root status to Assigned then In Progress then Resolved through SQL Editor/table editor as project owner; refresh tracking for both IDs and verify status/history. A new report after root resolution should start a new group.
- Verify Phase 4 location-on/off and media submission; check all five languages, light/dark modes, no internet/retry. Translation review by fluent speakers recommended.

## GitHub contribution workflow
The ZIP has no .git history. Do not initialize a new repository or overwrite main. Clone the existing team repo, create a feature branch and overlay only the changed files listed in PHASE_5_6_CHANGED_FILES.txt (or use the separately supplied patch against the exact original ZIP). Review all diffs and run tests before committing. Example:

```sh
git clone <team-repository-url>
cd GrievTech
git switch -c feature/phase-5-6
git apply --check /path/to/GrievTech-phase-5-6.patch
git apply /path/to/GrievTech-phase-5-6.patch
git status
git diff
git add app supabase PHASE_5_6_GUIDE.md PHASE_5_6_CHANGED_FILES.txt
git commit -m "Implement citizen tracking and duplicate complaint grouping"
git push -u origin feature/phase-5-6
```
Open a pull request to main, describe changes and actual test results. If you don't have write access, fork and submit PR from your fork. If patch fails, your team branch diverged; review and manually merge changed files, do not force push. Configure your own GitHub verified email for attribution. Credit AI assistance if required by your course; explain and test the implementation yourself.

## Verification status
Source changes and XML consistency checked. Android compilation could not run here: Gradle download failed with UnknownHostException and Android SDK is absent. Supabase migration not executed against a live database; SQL and JUnit tests are supplied but unexecuted. No APK is supplied. Validate before merging or presenting as working. Existing public storage, prior raw error logging and inherited Gradle settings are outside this phase and should be reviewed before production.
