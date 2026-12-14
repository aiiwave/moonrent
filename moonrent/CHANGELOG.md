# Changelog

## 1.0.0

- MoonRent: public car catalog with photos, filters, availability, price quote and map.
- Booking with server-side price, extras and overlap protection.
- Rental request statuses REQUESTED, APPROVED, RENTED, REJECTED, CANCELLED with a locked approve action.
- Registration, login with JWT, roles USER, MANAGER, ADMIN, account blocking.
- Two Maven modules: `domain` without Spring, `app`.
- Dockerfile, CI `verify` on PostgreSQL 16, CD to Render through a deploy hook.
