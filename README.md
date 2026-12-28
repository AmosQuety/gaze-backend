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

## Deploy on Render

Create a web service from this repository with the **Docker** runtime; Render finds the `Dockerfile` by itself. Set
`DATABASE_JDBC_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, the three `CLOUDINARY_*` values and `CORS_ORIGINS`
(see `.env.example`). Render sets `PORT`. Use `/q/health` as the health check path: it also checks the database.

The image build skips the tests, because they need Docker; run `mvn verify` before merging.

Startup waits for a database that is still waking, such as a paused Neon project: up to 30 seconds per connection and
10 more tries 10 seconds apart. A wrong password, host or port still stops it with the real error in the log. The
`DATABASE_ACQUISITION_TIMEOUT`, `DATABASE_LOGIN_TIMEOUT`, `DATABASE_CONNECT_RETRIES` and
`DATABASE_CONNECT_RETRIES_INTERVAL` settings change these waits.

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

## Photos

The app uploads each photo straight to Cloudinary, so files never pass through this service, and the Cloudinary secret
never leaves it.

1. `POST /api/v1/profiles/photos/upload-signature` signs one upload into the person's own folder.
2. The app posts the file and the signed fields to Cloudinary.
3. `POST /api/v1/profiles/photos` with `publicId`, `version` and `signature` from Cloudinary's answer. The signature proves
   Cloudinary stored that file, so nobody can add a file they did not upload.

`PUT /api/v1/profiles/photos/order` sets the order, and the first photo is the main one. `DELETE
/api/v1/profiles/photos/{id}` removes the row, then the file. A person has at most 5 photos.

Set `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY` and `CLOUDINARY_API_SECRET` (see `.env.example`); without them the photo
endpoints answer `503 PHOTOS_UNAVAILABLE`. Tests use made-up values and never reach Cloudinary.

### Photo review

Every photo starts as `PENDING`. Cloudinary's automatic check runs first, and a moderator decides the rest:

- An automatic approval makes the photo `APPROVED`.
- An automatic rejection keeps it `PENDING` and puts it at the top of the review queue, because the check also flags
  ordinary swimwear and gym photos.
- Without a result, the photo waits for a moderator.
- A moderator's decision is final. A later automatic result never changes it.

The automatic check is off until `CLOUDINARY_MODERATION` is set, for example to `aws_rek` once the Amazon Rekognition AI
Moderation add-on is installed in Cloudinary. Each upload then asks for the check, and Cloudinary sends the result to
`POST /api/v1/cloudinary/notifications`, which accepts only notifications signed with the API secret. The address comes
from `GAZE_PUBLIC_URL`, or from `RENDER_EXTERNAL_URL`, which Render sets. A result that arrives before the app confirms the
upload waits in `photo_automatic_checks`.

Moderators are people whose row in `users` has the role `MODERATOR` or `SUPER_ADMIN`. Set it in the database:

```sql
UPDATE users SET role = 'MODERATOR' WHERE email = 'moderator@example.com';
```

- `GET /api/v1/admin/access` tells the app whether to show the review screen.
- `GET /api/v1/admin/photos?status=PENDING` lists up to 50 photos, flagged ones first, then the oldest.
- `POST /api/v1/admin/photos/{id}/review` with `{"decision": "APPROVED"}` or `"REJECTED"` decides one photo and adds a row
  to `admin_audit_logs`.

Everyone else gets `403 AUTH_FORBIDDEN`. Photos are not hidden from other people yet, because nothing shows other
people's photos so far. Discovery must show only `APPROVED` ones.

## Where this differs from the design documents

The design documents are in a private repository. Paths such as `docs/...` in the code refer to them.

- **Realtime:** Quarkus WebSockets instead of Socket.IO, which is a Node library.
- **`gaze-authhub.md`:** describes a file-storage product with workspaces. Only its token parts apply here.
- **Added:** users must be at least 18 (confirmed 2026-12-26).
- **Photos:** a profile counts as complete without a photo for now, so the app's setup steps still work.
- **`Gaze Prompt.docx`:** still says Romatic and Express. The architecture document replaces it.
