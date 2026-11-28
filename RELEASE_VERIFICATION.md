# GrievTech Phase 5–6 release candidate

## Changes since the first Phase 5–6 ZIP
- Runtime location and camera permission requests; camera output uses FileProvider-compatible cache path.
- Media decoding/compression runs on the I/O dispatcher; compressed images use JPEG MIME and extension.
- Bounded high-accuracy GPS, last-known GPS and modern geocoder callbacks; cancel stale requests.
- Prevent repeated submit taps and submitting while location/media processing is incomplete.
- Explicit insert payload leaves generated IDs, status, grouping and timestamps database-owned.
- Avoid deleting evidence after ambiguous insert failure; instruct user to refresh before retry. This can leave orphaned objects after actual insert failures.
- Reduced raw request exception logging and display.
- Added insert-payload unit test and rollback-only database integration test.
- Original installed migration is unchanged; do not rerun it for this revision.

## Verification
- Earlier Android build/unit-test task and seven SQL algorithm checks passed, as reported by user for the first ZIP. Login and empty dashboard confirmed by user. These are not new-build or end-to-end test results.
- Prior Logcat shows fatal Android system-process crash, not a confirmed app-process crash.
- 10 standalone Java validation assertions passed here; all 18 Android XML files parsed.
- Revised Android build attempted but blocked by Gradle download DNS failure and missing Android SDK. No live Supabase admin session, PostgreSQL server or Android emulator available here. New Android and SQL integration tests not executed. No APK or GitHub push performed.
- Existing public Supabase storage remains public; the tracking RPC hides private fields but known media URLs are accessible. Matching remains heuristic (100 m, 30 days, 0.50 Jaccard, same stored category).

## Remaining checks before merge
1. Keep your existing local.properties and working gradle-wrapper.properties (local ZIP URL). Use the incremental patch in your existing project or extract the release candidate and copy these two local files over. Never commit a machine-specific wrapper URL or local.properties.
2. Run in Android Studio PowerShell: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest`. Inspect `app/build/reports/tests/testDebugUnitTest/index.html`.
3. With teammate approval run `supabase/phase_5_6_integration_tests.sql` as one complete query, ideally on a test copy, with two existing citizen test profiles. It ends with ROLLBACK; never change it to COMMIT. It tests triggers and RPC privacy, not direct authenticated RLS writes or networking.
4. Install on API 35 or a physical Android phone. Submit a test photo complaint with GPS; check tracking ID, search/filter, detail and actual history. Submit a similar report at the same location under another test account; verify separate IDs, grouping and counts, and change root status on the test database to confirm both statuses/history. Check GPS-off geotag fallback, public tracking without private fields, and unknown ID. Use only designated test data and coordinate cleanup with teammate.

## Git handoff
Use the complete patch against the exact original Phase 1–4 team repo, or incremental patch if your branch already contains the first Phase 5–6 patch. Clone existing repository and create your feature branch, not a new repository. Review diffs and resolve divergence manually if apply check fails.

```powershell
git switch -c feature/phase-5-6
git apply --check "$HOME/Downloads/GrievTech-Phase5-6-complete.patch"
git apply "$HOME/Downloads/GrievTech-Phase5-6-complete.patch"
git status
git diff --check
git diff --stat
```

After validating, configure Git identity to your verified GitHub email. The ZIP retains inherited public Supabase fallback and dummy Maps key; review with teammate and configure valid values locally. Never commit a service-role key, local.properties, machine-specific wrapper URL, or build output.

```powershell
git add app supabase PHASE_5_6_GUIDE.md PHASE_5_6_CHANGED_FILES.txt RELEASE_VERIFICATION.md
git diff --cached --check
git diff --cached --stat
git commit -m "Implement citizen tracking and duplicate complaint grouping"
git push -u origin feature/phase-5-6
```

Open a PR to main and disclose actual test status and AI assistance according to course rules. Do not claim end-to-end completion before live testing.


## GitHub baseline review (2026-11-28)
- Repository: https://github.com/naiksandesh135-bit/GrievTech; checked main commit `8d2f55b48c25b1d5a6db601615b6672c0c3066c2`.
- All root entries, nested app/gradle tree hashes and file modes in the original Phase 4 ZIP match the GitHub tree. The complete patch applies cleanly to that baseline; no content conflicts. The wrapper's executable bit is intentionally corrected for Unix.
- New CI workflow `.github/workflows/android-ci.yml` runs the Android debug build and JVM tests on GitHub using JDK 25, SDK 35 and non-production placeholder credentials. CI does not contact the shared Supabase project, and does not verify emulator or database behavior. The workflow has not yet been run on GitHub.
- The connected GitHub account has read but not push permissions on the upstream repository. Use an authorized collaborator account or fork, and open a pull request; do not force-push or overwrite main.
- Use `GrievTech-GitHub-ready.patch` from the verified clone. `git apply --check --index` followed by `git apply --index` stages only the intended changes, including the workflow and executable bit. Check the staged diff before committing. If the upstream main has changed, repeat the apply check and resolve any conflict rather than forcing it.
