# Progress

Last updated: 2026-12-26 21:00

## Now
Backend scaffold finished: "my profile" works end to end. In git on `main`, no remote yet.

## Next
1. Create a remote repository and push.
2. Real AuthHub sign-in in the mobile app: `lib/auth.ts` still uses a placeholder PKCE challenge and never exchanges the code.
3. Profile photos: signed Cloudinary uploads.
4. Swipes and matches.

## Done recently
- 2026-12-26: moved from `dev/Gaze`; renamed Romatic to Gaze; Java 25 and Quarkus 3.33; full schema; `GET` and `PATCH /api/v1/profiles/me`; 14 tests pass.

## Open questions / blockers
- Allowed values for gender, interestedIn and relationshipGoal.
- `gaze-mobile` must be registered as an OAuth client in AuthHub with redirect `gaze://auth/callback`.

## Context to remember
- Minimum age is 18 (decided 2026-12-26).
- Mobile app: `dev/react_native/Gaze`, with its own git repo and uncommitted work.
- Copy the `profile` package when building the next feature.
- `dev/Gaze.zip` is the original backup.
