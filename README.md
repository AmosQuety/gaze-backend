# Gaze backend

The API for Gaze, a slow-discovery dating app. Java 25, Quarkus 3.33 and PostgreSQL. AuthHub handles sign-in; this
service only checks its tokens. The mobile app is in `../../react_native/Gaze`.

## Run it

```bash
docker compose up -d     # PostgreSQL on port 5433
mvn quarkus:dev          # http://localhost:8080, reloads when you save
```

- API browser: http://localhost:8080/q/swagger-ui
- Health: `/q/health` (includes the database) and `/api/v1/health` (used by the mobile app)

```bash
mvn verify               # tests and format check; Docker must be running
mvn spotless:apply       # fix formatting
```

If Maven fails because your own settings point to a proxy you cannot reach, add `-s <file>`, where the file holds only
`<settings/>`.

If Docker Desktop is stopped, run `export DOCKER_HOST=unix:///var/run/docker.sock` to use the system Docker engine.

## How it is organised

One package per feature under `com.gaze`. A request goes through these layers:

| Class | Job |
|---|---|
| `ProfileResource` | HTTP only: path, method, input validation |
| `ProfileService` | The steps of the operation, in one transaction |
| `ProfileRules` | Business rules, with no HTTP or database code |
| `ProfileRepository` | Database access |
| `ProfileUpdateRequest`, `ProfileResponse` | What clients send and see; entities never leave the service |

`profile` is the finished example: copy its shape for the next feature. `account` links the AuthHub user to a Gaze
account. `shared` holds the response format, error handling and token check. The other packages contain only a
`package-info.java` that says what belongs there. All tables already exist in `V1__initial_schema.sql`.

To refuse a request from anywhere, throw `ApiException` with an `ErrorCode`. `ErrorMappers` turns it into the response.

## Where this differs from the design documents

The design documents are in a private repository. Paths such as `docs/...` in the code refer to them.

- **Realtime:** Quarkus WebSockets instead of Socket.IO, which is a Node library.
- **`gaze-authhub.md`:** describes a file-storage product with workspaces. Only its token parts apply here.
- **Added:** users must be at least 18 (confirmed 2026-12-26).
- **`Gaze Prompt.docx`:** still says Romatic and Express. The architecture document replaces it.
