# Atmanirbhar

A website for finding local work and selling products or skills, made for people who find reading or typing hard. It works in Hindi and English, on phones first.

<p>
  <img src="docs/home-hindi.jpg" width="260" alt="Home page in Hindi, with voice search">
  <img src="docs/jobs-hindi.jpg" width="260" alt="Job list in Hindi">
</p>

## What it does

- **Find work or buy local:** browse jobs, products and services by type and city, then apply or ask to buy.
- **Post for free:** offer a job, product or service with a price and photo.
- **Search by voice:** say "मुझे जयपुर में सिलाई का काम चाहिए" and it finds tailoring in Jaipur, even if the listing is in English.
- **Listen:** any listing can be read aloud, in the language it was written in.
- **Stay safe:** an admin checks each listing before it appears. Phone numbers are shared only after the owner accepts a request.
- **Report a problem:** anyone signed in can report a listing. The admin decides whether it stays, and the owner is never told who reported it.
- **Edit:** changes are checked again before people see them.
- **Delete your account:** removes your listings, photos and requests at once.

It is made to run on your own computer. It has no real text messages or payments, so do not put it online yet.

## Start

You need [Docker Desktop](https://www.docker.com/products/docker-desktop/), Java 21 or newer, Maven, and Node.js 24.

```sh
./start.sh
```

Open <http://127.0.0.1:3100>. Stop it with `./stop.sh`. Your data is kept.

Sign in with any 10-digit mobile number that starts with 6 to 9. The code is shown on screen because no text message is sent. The database starts with made-up listings, and `9000000001` is the admin who checks new ones.

The **Developer** page at <http://127.0.0.1:3100/developer.html> shows how it works and how well search does.

![Architecture](web/public/architecture.svg)

## Test

```sh
cd server && mvn test        # needs Docker; uses its own temporary database
cd web && npm ci && npm test && npm run typecheck
```

## How it works

```mermaid
flowchart LR
    P[Phone or computer] --> W[Next.js website<br>port 3100]
    W -- /api --> S[Spring Boot server<br>port 8085]
    S --> D[(PostgreSQL)]
```

- **Search in two languages:** filler words are dropped, then each remaining word must match the listing's text, or its category or city in either language.
- **Sign-in:** codes last five minutes, work once and allow five tries. Codes and sessions are stored only as hashes.
- **Photos:** each one is redrawn as a new JPEG, which removes hidden details such as GPS location.
- **Edits and approval:** every edit gets a new version number. An admin can approve only the version they read, so nobody can swap the text at the last moment.
- **Limits:** codes and sign-ins are limited per internet address. Listings, photos, requests and reports are limited per person per day. Any address sending over 600 requests a minute is turned away.
- **Personal data:** deleting an account keeps only reports that person sent, without their name. Phone numbers and addresses held for limits are cleared within about two days.
- **Voice:** uses the browser's own speech features. Some browsers, including Chrome, send the recording to their maker to turn it into text. If a browser has no speech input, the microphone is hidden and typing still works.

## Settings

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | local Docker database | Database connection |
| `ADMIN_PHONE` | none | Mobile number of the person who checks listings |
| `PROXIES` | `0` | How many of your own proxies are in front of the website and add the visitor's address to `X-Forwarded-For`. At 0, all visitors share one set of address limits |
| `SERVER_URL` | `http://127.0.0.1:8085` | Where the website finds the server. Set it when building |

The `local` profile, used by `start.sh`, turns on test codes, sample listings and the sample admin. Never use it on a public server: anyone could sign in as anyone.

## Before going live

- Connect a text message service for sign-in codes
- Set `PROXIES` to match the hosting, and check that a made-up `X-Forwarded-For` does not avoid the limits
- Ask Hindi speakers to check the wording

## Credit

Inspired by the [2021 Atmanirbhar team project](https://github.com/VikasSinghaiAndroid/Atmanirbhar). This version was written from scratch and uses none of its code.
