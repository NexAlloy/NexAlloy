# AGENTS.md

Never stage or commit new test files or test cases. Delete temporary tests after verification.

Do not fix upstream bugs.

Wait for a background task through its completion notice, not a fixed `sleep`. Never wait with `while pgrep -f <pattern>` or `until ! pgrep -f <pattern>`: the pattern matches the waiting shell itself, so the loop never ends. If you must poll, wait on the PID (`tail --pid=<pid> -f /dev/null`) or on an exit line in the log.

In a throwaway worktree, run `git submodule update --init --depth 1` (30 MB instead of 630 MB). Leave out `--depth 1` if you will merge upstream or need submodule history: bumping a pin on a shallow clone is very slow.
