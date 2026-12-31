# dasurvia

Appointment scheduling for small therapy clinics. The front desk books visits
without double-booking anyone, and several clinics share one system without
seeing each other's data. All data is made up.

**Status:** in development. So far there is a page, an app that serves it, and a
health check. Booking comes next. The full plan is in
[docs/dasurvia-implementation-plan.md](docs/dasurvia-implementation-plan.md).

## Run it

You need Java 25 and Docker with Compose. Docker Desktop and Colima both work.
Maven and Node are downloaded by the build.

```bash
docker compose up -d --wait     # PostgreSQL 18, not used by the app yet
cd backend
./mvnw spring-boot:run          # builds the page, then starts the app
```

Open <http://127.0.0.1:8080>. The page says whether the server is running. Only
your own computer can connect, because there is no sign-in yet.

## Test it

```bash
cd backend
./mvnw verify                   # page and app: lint, build and every test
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
