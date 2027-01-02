# Reversi Java

## Overview

This repository is a Java 25 Reversi web app built with Maven and Servlets. The browser sends requests to `POST /FrontController`. The response is JSON containing a list of callbacks for the browser.

## Requirements

- Docker, `jq`, and Python 3 are required on the host.
- Java and Maven are not required on the host. Maven runs in Docker.
- The first Maven run downloads dependencies and can take time. Maven dependencies are stored in `~/.cache/reversijava` by default. `XDG_CACHE_HOME` can change the cache root.

## Commands

```sh
scripts/test.sh [Class | Class#method]
scripts/mvn.sh <args>
scripts/smoke-image.sh <image>       # check that a built image serves a game
scripts/browser-test.sh <image>      # run reversigo browser e2e against a built image
scripts/verify-deploy.sh <url> <sha>  # verify production deployment against Render
scripts/shared-page.sh sync <tag>    # copy a reversigo shared page release
scripts/shared-page.sh check         # compare with scripts/shared-page.version
scripts/shared-hooks.sh sync <sha>   # copy the shared hooks from repo-standards
scripts/shared-hooks.sh check        # compare with scripts/shared-hooks.conf
scripts/hooks-test.sh                # after editing .claude/
scripts/check.sh                     # Java and hook tests in parallel
```

`scripts/test.sh` runs all tests when given no argument. Maven runs with Java 25.

## Architecture

- `src/jp/gr/java_conf/yuta_yoshinaga/reversi/model/` contains game rules, play control, settings, and JSON callback data.
- `src/jp/gr/java_conf/yuta_yoshinaga/reversi/controller/FrontController.java` is the servlet for `POST /FrontController`. Its `func` parameter can be `setSetting`, `resume`, `reset`, `reversiPlay`, `redraw`, or `undo`.
- The board state is stored in the server HTTP session as a `ReversiPlay` value under the key `rvPlay`; active games are also saved in the `reversi-game` cookie for recovery after a restart.
- `FrontController` implements `ReversiPlayInterface`. `ReversiPlay` calls it through `ReversiPlayDelegate` to collect callback data. The response is JSON with a callback list.
- CPU moves use `java.util.Random`. `ReversiPlay.setR` can replace the random source for a test.
- Render runs the root `Dockerfile` in the service `reversijava`, which deploys `master`. There is no development site: CI builds the same image and checks it for each pull request, so try a change locally with `docker run` before a release. The server rebuilds active games by replaying their moves from the `reversi-game` cookie. Ended games are not kept in the cookie. When changing the cookie format, increment its version and keep reading the previous format. When changing `Dockerfile`, run `docker build -t reversijava .` and `scripts/smoke-image.sh reversijava`.
- `GET /version` returns the Render `RENDER_GIT_COMMIT` revision as plain text (or `unknown` when unset). The Verify Deploy workflow compares it with `master`; its site file list must stay aligned with the Render Build Filters. CI also runs reversigo’s live browser test against the built image.
- The Render service has these Build Filters: `Dockerfile`, `.dockerignore`, `pom.xml`, `src/**`, and `WebContent/**`. A push that changes none of these does not deploy, and Render reports no error. `render services update` removes Build Filters not named in the command, and `--build-filter-path` replaces the whole list. For any update, including changes to the health check or other settings, always pass `--health-check-path /` and every `--build-filter-path`, and compare the settings before and after. When the image starts to use another file, add its path to the service and to this list.

## Testing

- Tests are in `src/jp/gr/java_conf/yuta_yoshinaga/reversi/test/`, in the `jp.gr.java_conf.yuta_yoshinaga.reversi.test` package.
- `pom.xml` excludes that package from main compilation and includes it for test compilation. Surefire fails the build when it finds no tests.
- Put new test classes in the same package and end their names with `Test.java`.
- Use Java 25 syntax and APIs.
- Many existing tests use `flag = false; if (cond) flag = true; assertTrue(flag);`. A false condition still fails, but the failure does not show expected and actual values. New tests should compare values with `assertEquals`.
- Keep tests deterministic. CPU moves use randomness; use `ReversiPlay.setR` when a test needs a fixed random source.
- Aim for at least 80% line coverage for each model class changed. `ReversiPlayGameTest` compares every event of whole games with recorded results; change a result only when the behavior should change. `GoldenTest` compares the replies with the recorded games of reversigo in `testdata/golden/`; never change those records to match this server. Do not lower the target.

## File care

- Line endings are mixed. `FrontController.java`, `ReversiPlay.java`, `ReversiConst.java`, `ReversiSetting.java`, and the tests use CRLF. Preserve the existing endings in each file.
- `.github/workflows/api-docs.yml` generates API documentation from `Doxygen/Doxyfile.doxy` and publishes it to https://yuta-yoshinaga.github.io/reversijava/ on every push to `develop`. Pull requests only check that the documentation can be generated. Missing class, member, parameter, or return descriptions make generation fail. Do not commit generated `Doxygen/html/` files. Keep only README images in `docs/`.
- `WebContent/{js,css,images,fonts}`, `manifest.json`, and `index.html` are copies of reversigo. Do not edit them by hand; use `scripts/shared-page.sh sync <tag>`.
- The files listed in `.claude/hooks/shared-hooks.manifest` are copies of repo-standards, and CI fails when one differs. Do not edit them by hand. Fix them in repo-standards, then run `scripts/shared-hooks.sh sync <sha>` with a commit on its `main` branch. Keep Java-specific checks in `java-commit-gate.sh`.

## Git workflow

- `develop` is the default branch and the pull request target.
- Renovate opens pull requests against `develop` every Monday from 00:00 to 09:00 Asia/Tokyo, waits 7 days after release, and never automerges. Major `com.heroku:webapp-runner` updates are disabled because Tomcat 11 also needs `jakarta.servlet-api` 6.1. Updates to `jakarta.servlet:jakarta.servlet-api` are limited to versions below 6.1 because Tomcat 10.1 implements Servlet 6.0. Re-enable an update when its related change is ready. Only JDK versions with long-term support (25, 29, 33, and so on) are offered, in one pull request for every build file; update the JDK number in the documents by hand. It also tracks Doxygen; its pull request changes the release and `DOXYGEN_SHA256` together. Updates to `.github/workflows/release-tag.yml` are grouped separately because pull request checks cannot verify them.
- The commit hook runs tests once when Java files or `pom.xml` are staged and `git commit` is run by itself. If Java changes are unstaged or the commit is joined with other commands, the hook refuses it; run `git add` first, then run `git commit` by itself.
- `dele-receipt` checks Go and frontend code only. Use `scripts/check.sh` for Java changes.
- A push to `develop` does not deploy the site. A push to `master` that changes the site deploys production; every push to `master` creates a version tag and GitHub release. Pushes, pull request creation, and merges need the user's explicit instruction in the current session.

## Commit message format

Use Conventional Commits: `<type>[optional scope]: <description>`. Use a short, lowercase, imperative description without a period. Common types include `feat`, `fix`, `docs`, `refactor`, `test`, and `chore`.

## Core principles

- Keep changes focused and find the cause of a bug.
- Add or update unit tests with implementation changes.
- Make tests deterministic and compare expected values directly.
- Use Java 25 for Java code.

## Skill routing

- Coverage work: `coverage-gate` skill.
- Preparing or landing a pull request: `land-pr` skill.
- Proving a test catches a regression: `mutation-proof` skill.
- Reviewing tests for assertions that do not check behavior: `vacuous-test-hunter` agent.
- Java-specific rules: `.claude/rules/java.md`.
