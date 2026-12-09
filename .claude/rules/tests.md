---
paths:
  - "**/src/test/**"
---

- Unit tests are `<Class>Test` and need no network or keys; tests calling real services are `<Name>LiveIT` guarded by `@EnabledIfEnvironmentVariable`.
- Stub external HTTP with `StubServer` and read fixtures with `FixtureUtils` (both in `java-testing`).
- Never put real secrets in tests or fixtures.

Details: [docs/guides/testing.md](../../docs/guides/testing.md).
