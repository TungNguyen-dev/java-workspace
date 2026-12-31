---
name: sample-skill
description: Add an offline unit test for a class that calls an HTTP API. Use when asked to test an HTTP client or API call without network access.
allowed-tools: Bash(mvn -B -ntp verify *)
---

# Offline HTTP test

1. Read the class under test and note the request it sends and the responses it handles.
2. Save representative responses under `src/test/resources/fixtures/`. Never put real keys in them.
3. Start a local stub server, point the client's base URL at it, and assert both the request body and the result.
4. Cover one success and one error response.
5. Run `mvn -B -ntp verify` for the module and report the result.
