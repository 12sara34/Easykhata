# EasyKhata (Smart Kirana)

## Run
Needs Java 17+, Maven, Node 18+, MySQL 8.

Backend (Eclipse: Import > Existing Maven Projects > backend). Set these environment
variables (Run Configurations > Environment), then run App.java or `mvn spring-boot:run`:
- DB_PASSWORD (and DB_USER if not root)
- ADMIN_PASSWORD (used once, to create the user `admin`)

Frontend: `cd frontend && npm install && npm run dev`, then open http://localhost:5173

The database and tables are created on first start. The OTP is printed in the backend console.

## Before real use
- SMS: set SMS_PROVIDER=fast2sms and FAST2SMS_API_KEY. For DLT also set SMS_ROUTE=dlt, SMS_SENDER_ID, SMS_TEMPLATE_ID (template variables: OTP, then amount).
- Serve over HTTPS: login uses HTTP Basic, kept in sessionStorage. Consider JWT or sessions.
- Add login rate limiting, mobile verification at registration and password change/reset.
- Add automated tests, pagination and database migrations (Flyway).
