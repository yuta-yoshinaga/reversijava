---
name: land-pr
description: Check the required CI results and review notes for a pull request.
allowed-tools: Read, Grep, Glob, Bash
argument-hint: "<pr-number> [expected-head-sha]"
---

# Land PR

Run `bash .claude/skills/land-pr/scripts/merge-gate.sh <pr-number> [expected-head-sha]` to check the PR head and completed checks. Required checks are `Hook Tests`, `Java Tests (JDK 8)`, and `Java Tests (JDK 21)`. Review all PR and inline comments before reporting readiness. The script is read-only and never merges.
