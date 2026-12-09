---
name: run-live-it
description: Run a *LiveIT test against real services using dev.env.
disable-model-invocation: true
---

Ask for the module and the IT class if not given, check the conditions in `docs/guides/testing.md`, then run in one Bash call without printing any env values:

```bash
set -a; source dev.env; set +a; mvn -pl <module> verify -Dtest=<IT> -Dsurefire.failIfNoSpecifiedTests=false
```

Live runs cost API money: run only the requested class.
