# Progress

Last updated: 2026-12-27

## Now
Profile photos with signed Cloudinary uploads, on branch `feat/profile-photos`.

## Next
1. Swipes and matches.
2. Decide whether a profile needs a photo to count as complete.

## Done recently
- 2026-12-27: photos: signed upload, confirm, reorder, delete, limit of 5, first photo is the main one.
- 2026-12-26: moved from `dev/Gaze`; renamed Romatic to Gaze; Java 25 and Quarkus 3.33; full schema; `GET` and `PATCH /api/v1/profiles/me`; 14 tests pass.

## Open questions / blockers
- Photo moderation: every photo stays `PENDING` until moderation is built.
- Allowed values for gender, interestedIn and relationshipGoal: the app has first suggestions, and the API still accepts any text.

## Context to remember
- This repository is public. Design documents and open security points go in `dev/private-docs/gaze`.
- Minimum age is 18 (decided 2026-12-26).
- Mobile app: `dev/react_native/Gaze`, with its own git repo. Sign-in and profile setup are built.
- A bio has at most 150 characters (product spec, section 2).
- Copy the `profile` package when building the next feature.
- `dev/Gaze.zip` is the original backup.
