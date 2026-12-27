# Fishbowl Spending

A personal spending tracker. Create an account, record purchases, and see where the month's money went.

- Record expenses, and filter them by month, category, payment type, card or merchant
- Set a limit for the month, each week and each category, and follow them on the dashboard
- Name your cards to track which one paid for what
- See spending by category and over the last six months

- `backend/`: REST API in Java 21 and Spring Boot 4, with PostgreSQL
- `frontend/`: React, TypeScript and Tailwind CSS, built with Vite

## Run it locally

You need JDK 21 or newer, Node 22 or newer, and Docker for the database.

```sh
docker compose up -d          # PostgreSQL on localhost:5433

cd backend
./mvnw spring-boot:run        # API on localhost:8080 (on Windows: mvnw.cmd)

# in a second terminal
cd frontend
npm install
npm run dev                   # app on http://localhost:5173
```

To use a PostgreSQL you already have, create a `fishbowl` database and set the variables below. The
tables and categories are created when the API starts.

| Variable | Default |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5433/fishbowl` |
| `DB_USER`, `DB_PASSWORD` | `fishbowl`, `fishbowl` |
| `PORT` | `8080` |
| `COOKIE_SECURE` | `false`; set to `true` when serving over HTTPS |

## Tests

```sh
cd backend && ./mvnw test     # needs the database running; uses the separate fishbowl_test database
cd frontend && npm test
```

## Design notes

- **Login** uses a server-side session in an HttpOnly cookie, so page scripts can't read it. Writes also
  need a CSRF token. Sessions are held in memory, so restarting the API logs everyone out.
- **Money** is `NUMERIC(12,2)` in the database and `BigDecimal` in Java. All totals are calculated by the
  API, never in the browser.
- **Schema changes** go in new files under `backend/src/main/resources/db/migration`. Don't edit one that
  has already run.
- **Profile pictures** are the files in `frontend/public/avatars`. To add one, also add its key to
  `frontend/src/lib/avatars.ts` and `AvatarKey.java`.
- **Cards** are names only, never numbers. A removed card keeps its row, so past expenses still show it, and an
  expense's payment method always follows its card's type.
- **Budgets** carry forward: a row in `budgets` applies from its starting month until a later row replaces it,
  so changing a budget never alters earlier months. `BudgetWeek` defines the four weeks of a month.
- **`transactions.source`** is `MANUAL` for everything today. `RECEIPT` is reserved for receipt uploads, which
  are half built and set aside in `paused/receipts`.

Before putting this on the public internet, add a limit on repeated login attempts and change the
database password.
