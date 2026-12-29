# Kibana observability workflows

## Start the stack

From the repository root:

```sh
docker compose --profile observability up -d --build
docker compose --profile observability ps
```

Open Kibana at [http://localhost:5601](http://localhost:5601). Filebeat reads the
application's structured JSON log and sends events to the `covoiturage-app-*`
data stream. Elasticsearch is available at [http://localhost:9200](http://localhost:9200).

The Kibana data view is named **Covoiturage application logs**. It matches
`covoiturage-app-*` and uses `@timestamp` as its time field. On a fresh Kibana
volume, import [`covoiturage-observability.ndjson`](covoiturage-observability.ndjson)
from **Stack Management → Saved Objects → Import**. The export contains the data
view and three Discover saved searches.

## Saved searches and KQL filters

In Discover, select the **Covoiturage application logs** data view and a time
range that includes the operation. The saved searches provide these starting
filters:

| Saved search | KQL |
|---|---|
| Covoiturage: 401 and 403 security events | `event.action : ("security.authentication_failed" or "security.access_denied")` |
| Covoiturage: reservation lifecycle | `event.action : ("reservation.created" or "reservation.cancelled")` |
| Covoiturage: full trips and late cancellations | `event.action : ("business.trip_full" or "business.cancellation_window_expired")` |

To trace one reservation, add its ID to the lifecycle filter:

```kql
event.action : ("reservation.created" or "reservation.cancelled") and reservationId : 6
```

Replace `6` with the ID returned by `POST /api/reservations`. The creation
event includes both `reservationId` and `tripId`; cancellation includes the
`reservationId`. The current development data has a completed example with
`reservationId: 6` and `tripId: 6`.

For one full trip or late cancellation, narrow the conflict filter by ID:

```kql
event.action : "business.trip_full" and tripId : 6
```

```kql
event.action : "business.cancellation_window_expired" and reservationId : 8
```

Use the IDs from the response/error workflow in your environment; IDs can
change when the PostgreSQL volume is recreated.

## Reproduce the workflows

For a fresh database, register one driver and two passengers using the auth
routes in the [README](../README.md#authentification-de-lapi), then log them in
to obtain bearer tokens. Seeded demo profiles predate account authentication and
do not have login credentials. Create a vehicle for the driver at
`POST /api/drivers/{driverId}/vehicles` before publishing trips.

### Find 401 and 403 responses

1. Open the saved search **Covoiturage: 401 and 403 security events**.
2. A request to a protected endpoint without a bearer token returns 401 and is
   logged as `security.authentication_failed`. Unknown `userId` and `userRole`
   are omitted for this anonymous request.
3. Log in as a passenger and send a driver-only request, for example
   `PATCH /api/trips/{tripId}/complete`. It returns 403 and is logged as
   `security.access_denied` with the authenticated user's ID and role.
4. Inspect `endpoint`, `httpStatus`, `userId`, `userRole`, `timestamp`, and
   `environment` in Discover.

### Follow a reservation from creation to cancellation

Use a passenger bearer token and a published trip with at least one available
seat. For a new run, replace example trip ID `123` with that trip's ID. Create
the reservation:

```http
POST /api/reservations
Authorization: Bearer <passenger-access-token>
Content-Type: application/json
```

```json
{
  "tripId": 123,
  "boardingPoint": "Rabat",
  "dropOffPoint": "Casablanca",
  "numberOfSeats": 1,
  "totalAmount": 40,
  "reservationDate": "2026-12-13T10:00:00",
  "status": "CONFIRMED"
}
```

Copy the returned `id`, then cancel it while the trip departs more than 24 hours
in the future:

```http
PATCH /api/reservations/<reservationId>/cancel
Authorization: Bearer <same-passenger-access-token>
```

The successful responses are 201 and 204. Filter Discover by the returned
reservation ID with the KQL above to see both events in timestamp order.
The existing local example is `reservationId: 6` on `tripId: 6`; trip 6 is now
full, so use another published trip to replay the create/cancel requests.

### Diagnose full-trip and expired-cancellation 409s

Create a one-seat trip with the driver's bearer token at `POST /api/trips`:

```json
{
  "vehicleId": 123,
  "offeredSeats": 1,
  "stopPoints": [
    {"city": "Rabat", "passingTime": "2026-12-13T10:00:00", "priceFromDeparture": 0},
    {"city": "Casablanca", "passingTime": "2026-12-13T12:00:00", "priceFromDeparture": 40}
  ]
}
```

Replace the vehicle ID and stop times; the departure must be in the future and
the arrival time must be later. Book the only seat as passenger A, then submit
another reservation as passenger B for the same trip. The second request
returns 409 and creates `business.trip_full` with `errorCode: TRIP_FULL` and the
`tripId`.

For the cancellation window, publish a second trip whose departure is still in
the future but less than 24 hours away (for example, two hours from now). Create
a reservation, then cancel it. The API returns 409 and creates
`business.cancellation_window_expired` with
`errorCode: CANCELLATION_TOO_LATE`, `tripId`, and `reservationId`.

Use the saved conflict search, then filter by the trip or reservation ID. Check
`httpStatus`, `errorCode`, `endpoint`, `userId`, and `userRole` to distinguish
the capacity conflict from the late-cancellation rule. The current local examples
are `tripId: 6` for `TRIP_FULL` and `reservationId: 8` / `tripId: 7` for
`CANCELLATION_TOO_LATE`.

## Sensitive-data review

Audit events use a fixed message (`application audit event`) and structured
fields for `event.action`, `environment`, `userId`, `userRole`, `endpoint`,
`httpStatus`, and available trip/reservation IDs. Unknown values are omitted.
Passwords, bearer headers, access/refresh tokens, email addresses, and signing
secrets are not part of these events. Do not paste tokens into Discover queries
or screenshots.
