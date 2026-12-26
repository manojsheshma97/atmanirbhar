# Atmanirbhar: notes for AI coding agents

Local jobs and selling in Hindi and English. Spring Boot 4.2 with plain SQL through `JdbcClient` in `server/`, Next.js 16 in `web/`, PostgreSQL 15. See README.md for how to start it.

## Commands
- Server tests: `cd server && mvn test` (needs Docker and Java 21+; check `JAVA_HOME`)
- Website: `cd web && npm test && npm run typecheck && npm run build`
- Whole app: `./start.sh` and `./stop.sh`. Logs are in `.run/`

## Rules that keep people safe
- A phone number leaves the server only for its owner, or in a request with status `ACCEPTED`. `ApiTest` checks this.
- New listings start as `PENDING`. Only an admin makes them `LIVE`.
- An edit sets a listing back to `PENDING` and raises `version`. Approving and rejecting need the version the admin read.
- Reports never hide a listing by themselves, and the owner must not learn who reported it.
- Call `Limits.count` in the controller, before the action and outside any transaction, so failed tries count.
- Next.js passes on `X-Forwarded-For` as the visitor sent it. Only `ClientAddress` may read it.
- Public text cannot contain a phone number (`Text.hasPhoneNumber`).
- `app.test-codes` returns the sign-in code to the browser. Keep it off outside the `local` profile and tests.
- `Accounts.signIn` must not be transactional, or wrong guesses stop being counted.
- Never store an uploaded photo as it came. `Photos.redraw` removes its location.
- Every change request needs the `X-Atmanirbhar` header (`CrossSiteGuard`).

## Conventions
- Every visible word goes in `web/lib/words.ts` in both languages. The server sends short error codes and that file turns them into messages.
- Categories and cities are defined once, in `Category.java` and `City.java`. A new category also needs an icon in `web/components/ui.tsx`.
- Never translate or change what a person wrote.
- Voice is an extra: everything must also work by typing and tapping.
- To try things without touching the local data, create another database and start with `DB_URL=… ./start.sh`.
- Once a migration is pushed, do not edit it. Add a new one.
- Design: Apple style, system font, one green accent, rounded cards without borders, 44px touch targets, 375px wide, light and dark.

## Do not
- Copy code from the 2021 Atmanirbhar repo. It has no licence.
- Add real payments, text messages or AR unless asked.
- The Developer page (`web/public/developer.html`) shows measured numbers from `docs/measure.py`. Change them only by measuring again.
