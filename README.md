# dasurvia

Appointment scheduling for small therapy clinics. The front desk books visits
without double-booking anyone, and several clinics share one system without
seeing each other's data. All data is made up.

**Status:** in development. The booking API works, and refuses double bookings. The
booking page comes next. The API is described in [api/openapi.yaml](api/openapi.yaml),
and the full plan is in
[docs/dasurvia-implementation-plan.md](docs/dasurvia-implementation-plan.md).

## Run it

You need Java 25 and Docker with Compose. Docker Desktop and Colima both work.
Maven and Node are downloaded by the build.

```bash
docker compose run --rm migrate # starts PostgreSQL 18, then adds the tables and two sample clinics
cd backend
./mvnw spring-boot:run          # builds the page, then starts the app
```

Open <http://127.0.0.1:8080>. The page says whether the server is running. Only
your own computer can connect, because there is no sign-in yet.

Run the `migrate` line again after pulling changes. It only adds what is missing.
To start over with an empty database, run `docker compose down -v` first.

## Test it

```bash
cd backend
./mvnw verify                   # page and app: lint, build and every test
```

The tests start their own PostgreSQL in Docker. With Colima, tell them where Docker is:

```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

To run only the race tests: `./mvnw test -Dtest=BookingServiceTest`.

## Try the API

With the app running, this shows what can be booked at the first sample clinic:

```bash
curl http://127.0.0.1:8080/api/v1/orgs/alon-rehab/booking-options
```

## Work on the page

With the app running, start a server that reloads as you type. It needs Node 26,
and the build leaves a copy in `frontend/.node/node`.

```bash
cd frontend
export PATH="$PWD/.node/node:$PATH"
npm run dev                     # http://localhost:5173
```

## Licence

Copyright © 2026 Francis Jason Talampas. All rights reserved.

This code is public so it can be read as part of my portfolio. It is not open
source. Please ask me before copying, changing, or using it in another product.

## Disclaimer

This is a personal project, developed solely with my own resources. It is not
affiliated with or endorsed by any company.
