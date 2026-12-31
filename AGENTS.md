# Repository Engineering & Anti-Slop Contract (`AGENTS.md`)

This contract applies to all contributors and automated coding agents working in `road-mobile-rash`.

## 1. Repository Architecture Boundaries
- **Legacy Android app (`app/`):** Native Kotlin / Compose / 2.5D Canvas. Governed by `.github/scripts/check_repo_hygiene.py` and `.github/workflows/android-ci.yml` (no `INTERNET` permission, no Filament/OpenGL bloat, AAB size cap). Do **not** mix Unity artifacts or `Library/` into `app/`.
- **Unity 6 URP client (`unity/`):** `6000.0.32f1`, URP Forward+, Vulkan primary, ARM64 IL2CPP.
  - `SignalTrap.Core` (`unity/Assets/_Project/Scripts/Core/`) MUST remain **pure C# 9.0** (`noEngineReferences: true`, zero `UnityEngine`/`UnityEditor` imports).
  - Assembly dependencies (`.asmdef`) MUST remain strictly acyclic:
    `Core -> {Audio, Rendering, Services} -> Gameplay -> UI -> Editor`.
  - Keep `GarageTurntableController` keyed strictly by `VehicleDef.carKind`, never by numeric `id`.
  - All vehicle/track/operator/audio catalogs MUST remain **100% fictionalized** (zero trademarked car/brand names).

## 2. Anti-Slop Rules (Enforced by `verify_harness.py`)
- Never ship stubs (`throw new NotImplementedException`, Kotlin `TODO()`), untracked `TODO`/`FIXME`/`HACK`/`XXX` comments (use `TODO(TICKET-123)` if legitimately deferred), or fake `return true` production implementations.
- Never write empty `catch {}` blocks; log, rethrow, or document why ignoring is safe inside the block.
- Never leave debug residue (`Debug.Log("test")`, `Console.WriteLine`, commented-out code blocks >= 5 lines).
- Never silence errors with `#pragma warning disable` without a specific diagnostic code + inline reason, or `@Suppress("ALL")`.
- Never use bare inline waivers. If a rule legitimately needs a waiver, use `// harness-allow: RULE-ID concrete reason`. `SEC-01` secret checks **cannot** be waived.
- Keep new Unity scripts cohesive (`<= 1000` lines soft cap).
- Always run the harness and fix new findings rather than appending to `.github/harness-baseline.json`.

## 3. Performance Invariants
- **Zero `using System.Linq;` in Unity runtime assemblies** (`Core`, `Gameplay`, `Rendering`, `Audio`, `UI`).
- **Zero hot-path allocations or scene lookups** inside `Update`, `FixedUpdate`, or `LateUpdate` (`GetComponent*`, `Find*`, `Camera.main`, `SendMessage`, `Instantiate`/`Destroy`, `new List/Dictionary/StringBuilder`, `string.Format`, `Regex.*`). Cache references in `Awake`/`OnEnable` and reuse `MaterialPropertyBlock` instances.
- Mobile TBDR shader discipline: avoid `#pragma target 5.0`, loops > 16 iterations, and `discard`/`clip()` in opaque master shaders (`RoadAsphaltWet`, `CarClearcoat`).
- Keep heavy binary assets tracked via Git LFS (`unity/.gitattributes`) and avoid non-LFS binaries > 2 MB.
- Guard legacy `UnityEngine.Input` calls strictly inside `#else` of `#if INPUT_SYSTEM_ENABLED`.
- Keep C# files with nullable reference annotations marked with `#nullable enable` (avoid `CS8632`).
- Keep `RaceHud.uss` / screen USS free of unsupported CSS `order:` (reorder in C#).

## 4. Security & Privacy Invariants
- Never commit secrets, tokens, private keys, `.jks`/`.keystore`/`.p12`/`.pem`/`.ulf`, `.env`, `keystore.properties`, or `google-services.json`.
- Never bypass TLS validation, enable `usesCleartextTraffic="true"`, or introduce plain `http://` URLs outside allowlisted localhost/XML schemas.
- Never enable `"allowUnsafeCode": true` in `.asmdef` files, or call `BinaryFormatter`, `Process.Start`, `Assembly.Load`, `eval(`, or unguarded WebView JS bridges.
- Never store credentials/tokens/receipts in unencrypted `PlayerPrefs`. Keep `SaveRepository` writes atomic (temp file + replace/move).
- GitHub Actions workflows MUST declare top-level least-privilege `permissions:`, per-job `timeout-minutes:`, never pipe `curl`/`wget` into a shell, and never interpolate `${{ github.event.* }}` directly inside `run:` blocks (pass through `env:`).
- Unity `Packages/manifest.json` MUST use HTTPS/UPM semver versions or commit-SHA-pinned git URLs.

## 5. Verification Commands
Run these before committing or opening a PR:
```bash
# Install local git hooks (one-time)
./scripts/install-hooks.sh

# Fast staged-file check (runs automatically in pre-commit)
python3 .github/scripts/verify_harness.py --staged --strict

# Full harness + SignalTrap.Core C# 9.0 compile + harness self-tests
./scripts/check.sh all

# Android legacy hygiene only
python3 .github/scripts/check_repo_hygiene.py --root .
```

## 6. Commit & PR Discipline
- Use Conventional Commits (`feat:`, `fix:`, `chore:`, `refactor:`, `test:`, `docs:`, `ci:`, `perf:`, `build:`, `style:`), matching `.github/workflows/pr-checks.yml`.
- Update `.github/harness-baseline.json` **only** to shrink it (remove fixed entries), never to hide regressions.
- Never claim Unity Editor / PlayMode / real-device verification passed unless actually executed on Unity `6000.0.32f1` / Android hardware.
