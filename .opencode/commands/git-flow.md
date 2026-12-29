---
description: Create a modification branch from develop (creating develop from main if needed), run docs-and-test, and merge back into develop
---

Follow this Git workflow for the current task:

1. **Ensure `develop` exists**:
   - Check local and remote branches (`git branch -a`).
   - If only `main` exists (no `develop`), create `develop` from `main` and switch to it (`git checkout main && git checkout -b develop`).
   - Otherwise, switch to `develop` and ensure it is up to date (`git checkout develop`).

2. **Create a working branch from `develop`**:
   - Create and switch to a descriptive branch based on `develop` (e.g., `git checkout -b feat/<short-name>`, `fix/<short-name>`, or `refactor/<short-name>`).

3. **Implement, document, and validate**:
   - Apply the requested code changes on the new branch.
   - Run the `/docs-and-test` workflow: update relevant files under `docs/` and `README.md`, write unit and integration tests, and execute the test suites.
   - Do not proceed to merge if any test fails.

4. **Commit and merge into `develop`**:
   - Stage and commit all changes with a clear, descriptive message (Conventional Commits style, e.g., `feat: ...`, `fix: ...`).
   - Switch back to `develop` (`git checkout develop`).
   - Merge the working branch into `develop` (`git merge --no-ff <branch-name>`).
   - Keep `main` untouched unless explicitly instructed to open a release/PR to `main`.