# MoonRent

Car rental in Almaty, Astana and Shymkent: a public catalog with photos, prices and a map, online booking, and a staff area where a manager approves requests and gives access.

Live: `https://moonrent.onrender.com` (replace with the real Render URL)
Swagger UI: `/swagger-ui.html` · Health: `/actuator/health`

## Product

MoonRent lets a customer find a free car for chosen dates, see the exact price before booking (discount for long rentals, optional child seat and GPS) and file a rental request. A manager reviews every request and either approves or rejects it, then hands the car over. An admin watches the whole business read-only.

## Core item

The core item is the **rental request** (`RR-1001`, `RR-1002`, ...). It points to one customer, one car and one date range, keeps the price that was shown at booking time, and moves through a fixed set of statuses. Everything else (cars, locations, users) exists to create and decide rental requests.

## Status table

Five statuses exist: REQUESTED, APPROVED, RENTED, REJECTED, CANCELLED. RENTED, REJECTED and CANCELLED are final.

| From | To | Allowed | Why |
|---|---|---|---|
| REQUESTED | APPROVED | yes | A manager checked the customer and the car and accepted the request. |
| APPROVED | RENTED | yes | The car was physically handed over at the pick-up point. |
| REQUESTED | RENTED | **no** | A car cannot leave the lot before anybody approved the request. |
| RENTED | REQUESTED | **no** | A car that was handed over cannot go back to "waiting for approval". |

The full policy also allows REQUESTED→REJECTED, REQUESTED→CANCELLED and APPROVED→CANCELLED. Every other move is refused with `409 INVALID_TRANSITION`.

## Forbidden — why

- **REQUESTED → RENTED:** approval is the control point of the business. Skipping it would let a booking hand over a car nobody checked. The approve action is locked to MANAGER in the URL rules and again in the service.
- **RENTED → REQUESTED:** a handed-over rental is history. Reopening it would rewrite price, dates and who is responsible. A new booking is a new request.
- **Any move out of RENTED, REJECTED, CANCELLED:** final statuses never change, so reports and prices stay stable (`TerminalStatusRule`).
- **A customer cancelling someone else's booking:** answered with 404, not 403, so request numbers cannot be probed.
- **Booking a car that is busy:** two requests for overlapping dates cannot both pass. The car row is locked inside the booking transaction (`FOR UPDATE`) and availability is checked again under the lock (`409 CAR_UNAVAILABLE`).

## Roles and rules

| Role | Can | Cannot |
|---|---|---|
| Guest | browse cars, locations, quotes, register, log in | anything with bookings |
| USER | book, see and cancel own bookings, edit own profile | see other customers, approve |
| MANAGER | approve, reject, hand over, cancel; add or hide cars; give roles; block accounts | — |
| ADMIN | read-only overview of requests and people | any POST on rental requests, change roles |

The locked action is **approve**: only MANAGER. Sign-up always creates a USER; a manager promotes accounts later.

## Architecture

Modular monolith, two Maven modules:

- `domain` — rules only: statuses, transition policy, booking period, price calculation, access policy. No Spring and no web dependency; an architecture test enforces it.
- `app` — Spring Boot: REST controllers, security, services, PostgreSQL access (JdbcTemplate and JPA), Flyway migrations, the static frontend.

```mermaid
flowchart LR
  B[Browser SPA] -->|HTTPS + JWT| C[Controllers]
  C --> S[Services]
  S --> D[domain: rules and prices]
  S --> P[(PostgreSQL)]
  S -->|after commit| N[Notification service]
  B -.->|map tiles| OSM[OpenStreetMap]
```

External systems: PostgreSQL (Render managed), OpenStreetMap tiles for the map, a notification service reached over HTTP. What could become a separate service later: notifications and the catalog, because they have their own data and no transactions shared with bookings.

## Downstream

When a request is approved the app tells the notification service. This is a side effect **after the commit**: the status change is saved first. If the downstream times out (2 seconds) or fails, the request stays APPROVED and the failure is logged with the correlation id. Calling approve twice never notifies twice.

## Configuration (Render environment variables)

| Name | Meaning |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `CSS_DB_URL` | `jdbc:postgresql://<internal-host>:5432/<db>` |
| `CSS_DB_USER` | database user |
| `CSS_DB_PASSWORD` | database password |
| `CSS_JWT_SECRET` | at least 32 random characters |
| `APP_DOWNSTREAM_BASEURL` | base URL of the notification service |
| `CSS_ADMIN_PASSWORD` | password of the first admin, created on first start |
| `CSS_MANAGER_PASSWORD` | password of the first manager, created on first start |

Values live in the Render dashboard and in GitHub secrets (`RENDER_DEPLOY_HOOK`). The repository holds names only.

JWT: HS256, issuer `moonrent`, 15 minutes, role names in the `roles` claim without the `ROLE_` prefix. The token is kept in memory only.

## Run locally

```
docker compose up -d
mvn -B -ntp verify
mvn -pl app spring-boot:run
```

Open `http://localhost:8080`. PostgreSQL is on host port 5433, pgAdmin on `http://localhost:5050`. The `dev` profile seeds three demo accounts, shown only in the collapsed "For reviewers" block of the login page.

## Deploy

1. Render → New → PostgreSQL. Copy host, database, user, password.
2. Render → New → Web Service from this repository, runtime Docker, **auto-deploy off**, health check path `/actuator/health`.
3. Add the environment variables from the table above.
4. Service → Settings → Deploy Hook → copy the URL into GitHub → Settings → Secrets → `RENDER_DEPLOY_HOOK`.
5. Every push to `main` runs `verify`, then the `deploy` job calls the hook.

## Public URLs

| What | URL |
|---|---|
| Site | `https://moonrent.onrender.com` |
| API docs | `https://moonrent.onrender.com/swagger-ui.html` |
| Health | `https://moonrent.onrender.com/actuator/health` |
| Database created | `<date>` |
