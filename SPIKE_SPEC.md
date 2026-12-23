# Antigravity Remote Agents Spike

## Purpose

Validate whether a small Android app can be developed end-to-end using Google's official Antigravity Android app and Remote Agents, with no PC or locally running development environment.

This repository is a disposable evaluation project. It is separate from any other project.

## Scope

Build a minimal native Android task-list app using Kotlin and Jetpack Compose.

Required user-visible behavior:
- Show a task list.
- Add a task with a non-empty title.
- Mark a task complete and incomplete.
- Persist tasks locally so they survive app restarts.
- Provide a clear empty state.
- Keep the UI intentionally small and straightforward.

## Technical constraints

- Native Android application; Kotlin + Jetpack Compose.
- Use the simplest maintainable local persistence approach. No backend, account, network access, analytics, ads, or cloud service.
- Avoid unnecessary architecture, abstractions, and dependencies.
- Use stable, mutually compatible Android Gradle Plugin, Gradle, Kotlin, and Compose versions; document the selected versions.
- Include the Gradle wrapper.
- Add focused automated tests for task behavior and persistence where practical.
- Do not add secrets, API keys, signing keys, personal data, or credentials.
- Do not add paid services, paid runners, or external infrastructure.

## CI

Add a GitHub Actions workflow that:
- Runs on pushes and pull requests targeting `main`.
- Uses standard GitHub-hosted `ubuntu-latest` runners only.
- Sets up a compatible JDK.
- Runs `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`.
- Does not publish, deploy, sign, or upload artifacts.
- Does not require repository secrets.

## Working rules

1. Inspect the repository before changing it.
2. Present a short implementation plan before substantial edits.
3. Implement only the scope above.
4. Run the required tests and Debug build; do not claim success unless the commands actually pass.
5. Review the final diff for accidental files, credentials, personal data, and unnecessary dependencies.
6. Summarize changed files, dependency/version choices, test/build results, and any limitations.
7. Do not merge a pull request or change repository settings.
8. Prefer a small, reviewable change set over speculative future-proofing.

## Acceptance criteria

- The app builds in Debug.
- Automated unit tests pass.
- A user can add, complete/uncomplete, and retain tasks across app restarts.
- The app works without network access.
- GitHub Actions uses only standard hosted runners and no secrets.
- The final diff contains no credentials or personal information.
