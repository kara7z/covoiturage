# Security access matrix

This document records the intended access rules for the carpooling API from
Brief 2. It is a planning reference; it does not itself enforce authorization in
the application.

## General rules

- Protected routes require an authenticated user.
- Determine the user's role and profile from the authenticated account. Do not
  trust a `driverId` or `passengerId` from a URL, request body, or query string
  as proof of identity.
- A missing or invalid authentication credential returns **401**.
- An authenticated user with a disallowed role or access to another user's
  resource receives **403**.
- Keep the existing JSON error format: timestamp, code, type, message, and path.

## Route access

| Route | Driver | Passenger | Rule |
|---|---|---|---|
| `POST /api/auth/register/driver` | Public | Public | Register a driver |
| `POST /api/auth/register/passenger` | Public | Public | Register a passenger |
| `POST /api/auth/login` | Public | Public | Sign in |
| `POST /api/auth/refresh` | Public with refresh token | Public with refresh token | Renew tokens |
| `POST /api/auth/logout` | Public with refresh token | Public with refresh token | Revoke refresh token |
| `GET /api/drivers`, `GET /api/drivers/search` | Read | Read | Authenticated profile list/search |
| `GET /api/drivers/{id}` | Read | Read | Authenticated profile detail |
| `PUT /api/drivers/{id}` | Own profile only | Denied | Driver edits own profile |
| `DELETE /api/drivers/{id}` | Denied | Denied | Deletion is outside the brief |
| `GET /api/passengers`, `GET /api/passengers/search` | Read | Read | Authenticated profile list/search |
| `GET /api/passengers/{id}` | Read | Read | Authenticated profile detail |
| `PUT /api/passengers/{id}` | Denied | Own profile only | Passenger edits own profile |
| `DELETE /api/passengers/{id}` | Denied | Denied | Deletion is outside the brief |
| `/api/drivers/{driverId}/vehicles/**` | Own vehicles only | Denied | Driver may manage only vehicles belonging to their own profile; passengers have no vehicle access, including reads |
| `GET /api/trajets` | Public | Public | Trips with public driver and vehicle display fields, ordered stops, fares and availability |
| `GET /api/trips/search`, `GET /api/trips/{id}` | Read | Read | Authenticated trip search/detail |
| `POST /api/trips` | Allow | Denied (403) | Drivers publish trips for themselves |
| `PATCH /api/trips/{id}/complete` | Own trip only | Denied | Driver completes their own trip |
| `PATCH /api/trips/{id}/cancel` | Own trip only | Denied | Driver cancels their own trip |
| `PUT /api/trips/{id}`, `DELETE /api/trips/{id}` | Denied | Denied | Trip update/hard delete are outside the brief |
| `POST /api/reservations` | Denied (403) | Allow | Passengers reserve seats for themselves |
| `GET /api/reservations` | Own-trip reservations only | Own reservations only | Filter results using the authenticated user |
| `GET /api/reservations/{id}` | Own-trip reservation only | Own reservation only | Route does not currently exist; add if individual reservation reads are needed |
| `PATCH /api/reservations/{id}/cancel` | Denied | Own reservation only | Passenger cancels their own reservation |
| `PUT /api/reservations/{id}`, `DELETE /api/reservations/{id}` | Denied | Denied | Reservation update/hard delete are outside the brief |
| `GET /api/passengers/{id}/reservations` | Reservations for own trips only | Own history only | Ignore caller-supplied identity as proof of access |

## Existing API gaps to address

1. `SecurityConfig` currently uses Basic Auth and requires authentication for all
   non-auth routes, but does not distinguish roles.
2. Profile update and vehicle routes receive IDs from the caller. The eventual
   authorization checks must compare these IDs to the authenticated account's
   linked profile.
3. The current reservation list returns all reservations. It must be filtered:
   passengers see only their own reservations; drivers see reservations for
   their trips.
4. Reservation history currently accepts `requestingPassengerId` as a query
   parameter. Authorization must instead use the authenticated account.
5. There is no `GET /api/reservations/{id}` route. Add it if needed to support
   individual reservation reads and the cross-passenger access-denial test.
6. Existing profile DELETE, trip PUT/DELETE, and reservation PUT/DELETE
   operations are not part of the brief, so the agreed policy is to deny them
   until a separate requirement is approved.

## Completion checks

- [ ] Every route above has a role rule.
- [ ] Ownership comes from the authenticated user's profile, not request IDs.
- [ ] Reservation list/history results are filtered by the user's role and
      ownership.
- [ ] Anonymous requests receive 401; wrong-role and wrong-owner requests
      receive 403 in the existing JSON format.
