# Project instructions

Java 25 multi-module Maven project.

## Commands

- Build and test one module: `mvn -pl <module> -am verify`
- Format before committing: `mvn fmt:format`

## Conventions

- Utility classes end in `Utils`.
- Unit tests run offline; stub HTTP instead of calling real services.

## Boundaries

- Never read `*.env` files.
- Do not commit on `main`; open a pull request from a feature branch.

See @README.md for the module list.
