# UniConnect operations

## Account approval

Production defaults to `APP_APPROVAL_REQUIRED=true`. Registration creates a pending
student account without issuing a token. An administrator must independently
verify the student's university identity through an approved university channel,
then approve the account in Administration → Registered Users. Administrators can
also suspend access. This is a manual verification workflow, not email ownership
verification or university SSO.

Flyway V3 marks existing administrators approved and existing students pending.
Plan a review and approval window before deploying V3. Do not set the flag false
in production. The dev and test profiles intentionally bypass approval for local
development. Configure a strong unique JWT secret and bootstrap an administrator
using the documented environment variables. Remove bootstrap credentials from
runtime configuration after provisioning when appropriate.

## Capacity and overload

The API limits in-flight requests, expensive authentication and multipart uploads
per instance. Excess requests receive HTTP 503 with Retry-After. Authentication
and upload budgets return 429 when exhausted. Defaults are starting values, not
measured capacity. Configure `TRAFFIC_MAX_REQUESTS`, `TRAFFIC_MAX_AUTH`,
`TRAFFIC_MAX_UPLOADS`, `TRAFFIC_AUTH_PER_MINUTE` and
`TRAFFIC_UPLOADS_PER_MINUTE` for the host. Tune Tomcat and Hikari settings
alongside available CPU, memory and database connections.

The application budgets use the socket peer address and are local to each
instance. The bundled Nginx config limits auth requests per client IP at the
edge. Behind another proxy, configure trusted client-IP handling at that ingress.
Do not trust arbitrary forwarded headers. Compose raises the API peer budget
because all clients share the Nginx peer. Campus NATs may share an IP, so tune
limits with real traffic. A multi-replica deployment needs shared edge limits
and sufficient total database connections.

Remote MySQL connections default to `DB_SSL_MODE=VERIFY_IDENTITY`. Configure the
JVM truststore for the database CA and use the certificate hostname. The bundled
Compose database uses an isolated local network with TLS disabled.

Use HTTPS, private database networking, persistent object storage or persistent
volumes, backups with restore drills, and health monitoring. Use readiness checks
to remove unhealthy replicas from the load balancer. Scale horizontally only
after testing shared storage and database connection budgets. Storage cleanup
after a committed transaction is best effort; periodically reconcile orphaned
objects. Scan uploads for malware before serving them in production. Signature
checks alone cannot establish file safety.

## Testing capacity

Start with a staging environment and a representative dataset. The included
read-only tool uses concurrent GET requests and reports status counts and p95
latency. It does not measure browser rendering or write throughput.

    python scripts/load-check.py --users 10 --requests-per-user 20
    python scripts/load-check.py --url http://127.0.0.1:8080/api/dashboard --users 50

The second command requires a valid student token in the
`UNICONNECT_LOAD_TOKEN` environment variable. Keep it out of logs and shell
history. Health checks bypass the application guard, so use an authenticated
endpoint for meaningful application load tests. Remote targets require
`--allow-remote` and authorization. Increase load gradually in staging, monitor
CPU, memory, DB pool waits and error rates, and stop if service degrades.
Test uploads and writes separately with disposable accounts and data.

## Deployment checks

Run backend tests with `mvn test` using JDK 21, and build the frontend with
`npm ci` then `npm run build`. Test against MySQL and the actual storage backend
before release. H2 integration tests do not replace MySQL migration testing.
Verify registration, approval, login, suspension, upload/download and backup
restoration in staging. Configure TLS and monitor 429/503 rates.
