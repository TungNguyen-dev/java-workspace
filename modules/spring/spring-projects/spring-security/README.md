# spring-security

Form and basic login, self-issued JWT resource server, method security.

## Run

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-security spring-boot:run
```

## Try it

```bash
TOKEN=$(curl -s -u admin:admin-password -X POST localhost:8091/token)
curl localhost:8091/api/admin -H "Authorization: Bearer $TOKEN"
```

Users: `user`/`user-password`, `admin`/`admin-password`. Store them in H2 with `-Dspring-boot.run.profiles=jdbc`.
