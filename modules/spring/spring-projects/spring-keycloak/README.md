# spring-keycloak

Keycloak with two Spring Boot apps:

| App | Port | Shows |
| --- | --- | --- |
| [spring-keycloak-web](spring-keycloak-web) | 8097 | OIDC login (authorization code with PKCE), Thymeleaf pages, calls to the API with the user's token and refresh, logout from Keycloak |
| [spring-keycloak-api](spring-keycloak-api) | 8098 | Bearer token resource server (issuer and audience checks), authorization by realm role, user management through the Keycloak Admin API |

Keycloak 26.8 runs from [compose.yaml](compose.yaml) on port 8180 and imports the `demo` realm from [realm/demo-realm.json](realm/demo-realm.json). Every password and secret here is for the demo only.

## Run

Docker must be running. From the repository root:

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-keycloak/spring-keycloak-api spring-boot:run
mvn -pl modules/spring/spring-projects/spring-keycloak/spring-keycloak-web spring-boot:run   # in another terminal
```

Either app starts Keycloak through Spring Boot's Docker Compose support and leaves it running. The web app reads the issuer's metadata at startup, so it waits until the container is healthy; the first start takes a while. Both apps look for `../compose.yaml`, which fits `spring-boot:run`; when starting them from another directory, start Keycloak yourself and set `SPRING_DOCKER_COMPOSE_ENABLED=false`:

```bash
docker compose -f modules/spring/spring-projects/spring-keycloak/compose.yaml up -d --wait
docker compose -f modules/spring/spring-projects/spring-keycloak/compose.yaml down
```

`down` also discards the users you created, and the next start imports the realm again. An existing container keeps its realm, so run `down` after editing the realm file.

Open everything on `localhost`, not `127.0.0.1`: the issuer must match exactly.

## Try it

Sign in at <http://localhost:8097>:

| User | Password | Realm roles |
| --- | --- | --- |
| `alice` | `alice-password` | `user` |
| `bob` | `bob-password` | `user`, `admin` |

- As `alice`, open Profile and Notes. There is no Users link, and the API refuses `/admin/users` with 403.
- As `bob`, open Users, create a user and assign the `user` role. A new user cannot read the notes until then, and the role applies from the next sign-in.
- The access token lives 120 seconds; the web app refreshes it on its own.
- Sign out ends the Keycloak session too.

The Keycloak admin console is at <http://localhost:8180> (`admin`/`admin`).

## API

| Endpoint | Access |
| --- | --- |
| `GET /api/public/ping` | anyone |
| `GET /api/me` | any valid token |
| `GET /api/notes` | role `user` |
| `GET /api/admin/users` (first 100), `POST /api/admin/users` | role `admin` |
| `POST /api/admin/users/{id}/roles` with `{"role":"user"}` or `{"role":"admin"}` | role `admin` |

A token that was not issued for the API is rejected. `admin-cli` tokens have no `demo-api` audience:

```bash
TOKEN=$(curl -s -d grant_type=password -d client_id=admin-cli -d username=alice -d password=alice-password \
  http://localhost:8180/realms/demo/protocol/openid-connect/token | sed 's/.*"access_token":"\([^"]*\)".*/\1/')
curl -i http://localhost:8098/api/me -H "Authorization: Bearer $TOKEN"
```

## Clients in the realm

| Client | Used for |
| --- | --- |
| `demo-web` | Login of the web app. Adds the `demo-api` audience to access tokens and the realm roles to ID tokens |
| `demo-api` | Audience only |
| `demo-admin` | Service account of the API with `view-users` and `manage-users`. Keycloak 26.8 also requires the `kc-admin-api` client scope for Admin API calls |

## Settings

| Variable | Default | App |
| --- | --- | --- |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8180/realms/demo` | both |
| `KEYCLOAK_ADMIN_URI` | `http://localhost:8180/admin/realms/demo` | API |
| `KEYCLOAK_ADMIN_CLIENT_SECRET` | `demo-admin-secret` | API |
| `KEYCLOAK_WEB_CLIENT_SECRET` | `demo-web-secret` | web |
| `DEMO_API_URL` | `http://localhost:8098` | web |

## Test

```bash
mvn -pl modules/spring/spring-projects/spring-keycloak/spring-keycloak-api,modules/spring/spring-projects/spring-keycloak/spring-keycloak-web -am verify
```

`KeycloakRealmTest` starts a real Keycloak with the realm file and is skipped without Docker; the other tests need neither Docker nor Keycloak.
