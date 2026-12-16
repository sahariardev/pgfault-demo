# pgFault + Spring Boot `@Transactional` demo

A small Spring Boot 4 / Hibernate / PostgreSQL project that compares:

- **Correct** (`CorrectCheckoutService`) — one `@Transactional` around the order + payment inserts.
- **Wrong** (`WrongCheckoutService`) — `@Transactional` is present on `doCheckout()`, but the public
  entry point calls it via `this.doCheckout(...)` (self-invocation), which bypasses Spring's proxy.
  No transaction is started, so each repository call commits on its own.

With a pgFault rule that drops `INSERT INTO payments` in safe mode, the correct flow rolls back
cleanly (0 rows), while the wrong flow leaves an orphan `PENDING` order behind (1 row, 0 payments).

## Run it

```bash
docker compose up -d --wait
./mvnw spring-boot:run
```

In a second terminal:

```bash
# Windows
powershell -ExecutionPolicy Bypass -File scripts/demo.ps1

# macOS / Linux
bash scripts/demo.sh
```
