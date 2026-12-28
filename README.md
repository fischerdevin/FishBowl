# Fishbowl Spending

A personal spending tracker. Create an account, record purchases, and see where the month's money went.

- Record expenses, and filter them by month, category, payment type, card or merchant
- Set a limit for the month, each week and each category, and follow them on the dashboard
- Name your cards to track which one paid for what
- See spending by category and over the last six months
- Compare this month with last month, or with an average month from the last 3, 6 or 12, on the Insights page
- Repeat an expense weekly or monthly, and review each one before it's added
- Download the expenses you've filtered as a CSV file
- Log in with a username or email and a password, or with Google
- Confirm your email address, and reset a forgotten password by email

- `backend/`: REST API in Java 21 and Spring Boot 4, with PostgreSQL
- `frontend/`: React, TypeScript and Tailwind CSS, built with Vite

## Run it locally

You need JDK 21 or newer, Node 22 or newer, and Docker for the database and the test inbox.

```sh
docker compose up -d          # PostgreSQL on localhost:5433, and an email inbox on localhost:8025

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
| `APP_URL` | `http://localhost:5173`; where people open the web app. Links in emails and Google's redirect start with it |
| `SMTP_HOST`, `SMTP_PORT` | `localhost`, `1025`, which is the test inbox |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | empty |
| `SMTP_STARTTLS` | `false`; set to `true` for a real email provider, usually with port 587 |
| `MAIL_FROM` | `Fishbowl Spending <no-reply@fishbowl.test>`; a real provider only accepts an address you've verified with it |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | empty, which leaves out Google sign-in |
| `FORWARD_HEADERS` | `none`; set to `native` behind a proxy that sets `X-Forwarded-For`, so that rate limits count each visitor separately |

Locally, set them in a `.env` file: copy `.env.example`, fill it in and restart the API. Git ignores `.env`, so secrets
belong there or in the server's environment, and never in a file that git tracks. Write values without quotes.

### Try the emails

Locally, every email lands in the [Mailpit](https://mailpit.axllent.org) inbox at http://localhost:8025, and nothing
is really sent, so any made-up address works.

- **Confirming an address:** create an account. Open the email, then choose **Confirm Email** on the page it opens.
  Settings can send the link again or change the address.
- **Resetting a password:** log out, choose **Forgot password?** and enter the same address. Open the email and choose
  a new password. That signs the account out everywhere and sends another email saying so.

To see an expired link, run this before opening it:

```sh
docker compose exec db psql -U fishbowl -c "UPDATE email_links SET expires_at = now()"
```

To send real emails, fill in the email part of `.env`. With Gmail, the password is an
[app password](https://myaccount.google.com/apppasswords), which needs 2-Step Verification, not your usual password.

### Google sign-in

1. In the [Google Cloud console](https://console.cloud.google.com/auth/clients), create a project if you have none, fill
   in the consent screen, and create an OAuth client of the type **Web application**.
2. Add this exact **Authorized redirect URI**. For another address, replace the start with your `APP_URL`.

   ```
   http://localhost:5173/api/auth/oauth2/callback/google
   ```

3. Put the client's id and secret in `.env` as `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`, then restart the API.

Fishbowl only asks for the email address, so anyone can log in even while the consent screen is in testing. Without
credentials, you can try everything against a stand-in for Google, where you type in whichever account you want:

```sh
cd backend
./mvnw spring-boot:test-run -Dspring-boot.run.main-class=com.fishbowl.spending.FishbowlWithFakeGoogle
```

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
- **Links in emails** hold a random token, and the database keeps only its hash. A token follows a `#` in the address, so
  it never reaches a server's logs. Everything that changes how an account is signed in to locks its row in `users`
  first, which is why a link can't be used twice.
- **Usernames** work for logging in, as does the email. They're unique whatever their capital letters, and can't contain
  an `@`, so the two are never confused. An account without one shows the start of its email.
- **Email addresses** that were never confirmed are replaced right away, which fixes a typo from sign-up. A confirmed
  one stays until the new one is confirmed.
- **Google** accounts are found by Google's permanent id, never by email. If the email already has a Fishbowl account,
  its owner logs in with their password and connects Google in Settings. `users.password_hash` is null for people who
  only use Google.
- **Changing the address, or connecting or disconnecting Google**, needs a login or a confirmed password from the last
  10 minutes.
- **Rate limits** are in `AuthLimits.java`. They're held in memory like the sessions, so they cover one API server and
  start again when it restarts.
- **Schema changes** go in new files under `backend/src/main/resources/db/migration`. Don't edit one that
  has already run.
- **Profile pictures** are the files in `frontend/public/avatars`. To add one, also add its key to
  `frontend/src/lib/avatars.ts` and `AvatarKey.java`.
- **Cards** are names only, never numbers. A removed card keeps its row, so past expenses still show it, and an
  expense's payment method always follows its card's type.
- **Budgets** carry forward: a row in `budgets` applies from its starting month until a later row replaces it,
  so changing a budget never alters earlier months. `BudgetWeek` defines the four weeks of a month.
- **Recurring expenses** are templates in `recurring_templates`. Nothing is added on its own: confirming the next one
  creates the expense and moves the template to its next date.
- **`transactions.source`** is `MANUAL` for everything today. `RECEIPT` is reserved for receipt uploads, which
  are half built and set aside in `paused/receipts`.

Before putting this on the public internet, change the database password, serve it over HTTPS with `COOKIE_SECURE=true`,
and set `APP_URL` and a real email provider.
