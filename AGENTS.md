## Important Note

This is my first spring boot project. Please make your explanations easy to digest. You can use
comparisons to ASP.NET Core as I've done projects in this .NET environment. 
I'm actively trying to LEARN spring boot, not just vibe code and application.
Stay loyal to KISS rule and don't overengineer simple things.

## Project description

This is a microservice API of a Auto Warehouse application. There are automated forklifts in
a warehouse that are given tasks dependent on given orders. Orders can be given by an automated system or user-submitted.
Forklifts are given tasks based on logical foundations - factors included are
- forklift location
- forklift schedule

The system uses Kafka for asynchronous communication.

**Garage** is located near 0,0 coordinates

**Delivery zone** is located near 0, sizeY-1 coordinates

**Drop zone** is located near sizeX-1, sizeY-1 coordinates

Note: road is 2 cells wide meaning that there is right-oriented traffic.

For now, user can draw a warehouse layout - the data structure recevied from the frontend is:
- sizeX (int) - warehouse size (X)
- sizeY (int) - warehouse size (Y)
- cells (Map<String, GridCell>) - map of cells - the key is coordinate in a format "X,Y", so for example "0,1".

GridCell contains such information
- coordinates (int x, int y) - for commodity coordinate information is doubled (map key and here)
- allowedDirections (Set<Direction>) - set of allowed directions from this cell - a direction is an enum (UP, DOWN, LEFT, RIGHT)
- selected (boolean) - is this cell a road
- isShelf (boolean) - is this cell a shelf

Fronted algorithm works in such way that it puts shelf in any cell neighboring a road.

## Code Fromatting

- Indentation: 4 spaces.
- Blank Lines: Use to separate logical blocks of code.
- Line Length: Maximum 120 characters.
- Use IntelliJ IDEA default code style for Java.

## Java Style

- Use UTF-8 encoding.
- Use descriptive names for classes, methods, and variables.
- Avoid `var` keyword, prefer explicit types.
- All method parameters should be `final`.
- All variables should be declared as `final` where possible.
- Preference for immutability:
- Avoid mutations of objects, specially when using for-each loops or Stream API using `forEach()`.
- Avoid magic numbers and strings; use constants instead.
- Check emptiness and nullness before operations on collections and strings.
- Avoid methods using `throws` clause; prefer unchecked exceptions.

- Comments could be applied for: cron expressions, Regex patterns, TODOs or given/when/then separation in tests.
- Use `@Override` annotation when overriding methods.
- Wrap multiple conditions in a boolean variable for better readibility
- Prefer early returns.
- Avoid else statements when not necessary and try early returns.

## Annotations

- **`@Service`**: For business logic classes.
- **`@Repository`**: For data access classes that extend JPA repositories or interact with the database.
- **`@RestController`**: For web controllers.
- **`@Component`**: For generic Spring components.
- **`@Configuration`**: For Spring configuration classes.
- **`@Autowired`**: Prefer constructor injection for production code and field injection only for tests.
- **`@ConfigurationProperties`**: For binding related properties avoid multiple `@Value` annotations. From more than 2 properties, consider using this annotation.
- **`@Transactional`**: Only Service classes should be annotated with @Transactional at class level to avoid transaction management in each method.
- **`@Validated`**: To enable Bean Validation in method parameters or classes.
- **`@PreAuthorize`**: at the controller layer when using Spring Security to enforce method-level security.
- Circular dependencies should be avoided. Avoid `@Order` annotation for dependency resolution.
- 
## Exception Handling

- Custom Exceptions: Create custom domain exception classes extending `RuntimeException`.
- Global Exception Handler: Use `@ControllerAdvice` and `@ExceptionHandler` to handle exceptions globally.
- HTTP Status Codes: Map exceptions to appropriate HTTP status codes in REST controllers.
- Error Response Structure: Define a consistent error response structure

## Testing

- Use JUnit 5 for unit and integration testing.
- Use Mockito for mocking dependencies in unit tests.
- Use `@WebMvcTest(ControllerClass.class)` for testing Spring MVC controllers.
- Use `@SpringBootTest` for integration tests that require the Spring context.
- Use `given/when/then` structure in test methods for clarity.
- Method naming could follow snake_case or camelCaset convention for test methods (e.g., `get_user_by_id_ok`, `get_user_by_id_not_found_ko`).
- Avoid reflection in tests.
- Avoid business logic in tests; focus on behavior verification.

## Logging

- Use `@Slf4j` annotation from Lombok for logging to avoid boilerplate code with Logger instances.
- Log at appropriate levels: `DEBUG`, `INFO`, `WARN`, `ERROR`.
- Include contextual information in logs (e.g., request IDs, user IDs).
- Avoid logging sensitive information.
- Use structured logging for better log management.
- Format log messages with placeholders (e.g., `{}`) instead of string concatenation.

## Cloud course project (security + CI/CD) - decisions and plan

**Keep this section up to date.** Whenever a decision or the plan changes, update it here in the same step,
so work can continue after the conversation context is lost.

### Goal

University cloud course project. Topic: CI/CD pipeline with change promotion and rollback, limited pipeline
permissions, secret protection, control over who can deploy to production. The lecturer emphasises secure
communication between containers and network segmentation, and prefers Azure over PaaS like Railway.
Azure budget: ~78 USD of credits.

### Branches

- `master` - untouched during the project, nothing is merged into it.
- `monorepo-master` - the project's main branch (created from `master`, set as the repo default branch,
  protected: changes only via PR with green checks).
- `monorepo` - working branch. Work goes here, PRs go `monorepo` -> `monorepo-master`.
- The Angular frontend (former separate repo) was added with `git subtree` into `frontend/`.
- The user commits and pushes himself. Do not commit or push without an explicit request.

### Done (on `monorepo`)

- `frontend/Dockerfile`: node 22 builds Angular -> `caddy` serves it from `/srv`.
- `frontend/Caddyfile`: `/api/*` and `/ws*` -> `api-gateway:8080` (prefix kept), other paths -> Angular files
  with SPA fallback to `index.html`, security headers (`nosniff`, `X-Frame-Options DENY`, no `Server`).
- Frontend STOMP `brokerURL` computed from `location` (ws/wss + current host); `/ws` added to `proxy.conf.json`.
- `.dockerignore` in repo root (excludes `frontend`, `.env`, `target`, ...) and in `frontend/`.
- `docker-compose.yml`: new `frontend` service, the only published port is `80`.
  Network tiers, all `internal: true` except `edge`:
  - `edge`: frontend (internet access)
  - `dmz`: frontend, gateway
  - `app`: gateway, order, warehouse, forklift, kafka
  - `data`: order, warehouse, postgres
  - `cache`: gateway, redis
  - api-forklift has no database access/credentials (it does not use a DB); it got the missing `WAREHOUSE_HOST`.
- Service-to-service authentication: `InternalTokenFilter` in `shared-common` (header `X-Internal-Token`,
  constant-time compare, `/actuator/health` skipped, fails on startup with no tokens) + `config/InternalTokenConfig`
  in order, warehouse and forklift (`internal.allowed-tokens`). Callers send their own token:
  gateway routes use `SetRequestHeader` (overwrites anything a browser sends), `WarehouseApiClient` (gateway)
  and `WarehouseLayoutClient` (forklift) use `defaultHeader`.
  Who accepts whom: order <- gateway; forklift <- gateway; warehouse <- gateway, forklift.
- Tokens: `GATEWAY_INTERNAL_TOKEN`, `FORKLIFT_INTERNAL_TOKEN` in `.env` (gitignored), hex from
  `openssl rand -hex 32` (no base64 - `=`/`+`/`/` may break the gateway filter config). Placeholders in `.env.example`.
- Verified in containers: forklift -> order 401 (with and without its token), forklift -> warehouse passes,
  browser -> Caddy -> gateway -> API passes, a fake token from the browser is overwritten.
- Local work runs only in containers (`docker compose up -d --build` after code changes - without `--build`
  old images run). Infrastructure ports are not published to the host.

### Decisions (and why)

- No Kubernetes/AKS: not required by the topic, too expensive for the budget.
- Subscription: Azure for Students, a policy allows only uaenorth, swedencentral, italynorth, germanywestcentral,
  centralindia. Chosen: `swedencentral` (cheapest of the EU ones, v2 B-series available there; old B2ms/B2s are not).
- Azure target: one VM (`Standard_B2as_v2`, 2 vCPU / 8 GB, ~0.078 USD/h) with docker compose;
  Postgres Flexible `Standard_B1ms` (~0.02 USD/h). Running only while working: VM deallocate + Postgres stop,
  for longer breaks delete the resource group and recreate it from Bicep. Infra as Bicep, the portal only to inspect. PostgreSQL Flexible Server in a private subnet (VNet
  integration, TLS enforced); Key Vault + VM Managed Identity for secrets; NSG; auto-shutdown and budget alerts.
  Avoid Bastion, Azure Firewall, Application Gateway, NAT Gateway (cost). Azure SQL is SQL Server - not used.
- Caddy as the single entry point (frontend files + reverse proxy + automatic HTTPS on Azure). Same origin,
  so no CORS. Not using Static Web Apps / separate Container App for the frontend.
- No own CA / mTLS between containers: traffic inside one host does not leave it. TLS only where traffic
  leaves the host (browser -> Caddy, VM -> Postgres). Documented as a conscious decision, next step: service mesh.
- Service-to-service: network tiers + static per-caller tokens (Docker networks cannot filter traffic inside
  a network; per-connection networks were tried - 13 networks, rejected as unreadable). HMAC signing and JWT
  were considered and rejected: sniffing traffic on a single host requires root anyway.
- Out of scope (documented as limitations): Kafka SASL/ACL (any service can read/write any topic),
  `X-Guest-Id` generated by the browser (application layer), per-endpoint permissions for callers.
- Pipeline first, Azure second (pipeline is free and Azure deploy needs its SHA-tagged images).

### Next steps

1. Pipeline (`.github/workflows/maven.yml`), triggers on `monorepo-master`:
   - PR: Maven tests, build all 5 images (incl. frontend) without pushing, Trivy blocking on CRITICAL
     (`exit-code: '1'`, keep `ignore-unfixed`), `docker compose up` + smoke tests (front 200, `/api` through
     gateway not 401, forklift -> order 401).
   - Push to the default branch: push to GHCR with tags = commit SHA and `latest`.
   - Minimal `permissions:` per job; publish condition based on
     `github.event.repository.default_branch`, not a hardcoded branch name.
   - Status: workflow written by the user (jobs `backend-test`, `frontend-test` with `ng test --watch=false`,
     `publish-docker` with `matrix.include` of service + context, local build with `load: true`, Trivy on the
     local image, login + `docker push --all-tags` only on the default branch, matrix `fail-fast: false`).
     First PR monorepo -> monorepo-master is green. Trivy blocked it twice, which was fixed: spring-webmvc CVEs
     (`spring-framework.version` 7.0.9 property in the root pom - drop it once Spring Boot ships 7.0.9+), caddy
     image CVEs (`caddy:2.11.9-alpine` + `apk upgrade`). Frontend default specs now set required inputs.
     Smoke tests with `docker compose up` still to do. GHCR packages are private (Azure VM will need pull access).
2. Branch protection on `monorepo-master` (required checks, no direct pushes).
3. Azure: Bicep infra in `infra/main.bicep`, written step by step (done: VNet 10.0.0.0/16, subnet `vm`
   10.0.1.0/24 with NSG allowing only 80/443 from the internet, subnet `db` 10.0.2.0/24 delegated to Postgres;
   VM `Standard_B2as_v2` Ubuntu 24.04 with system-assigned managed identity, static public IP with a DNS label
   (for Caddy HTTPS), SSH key login only (port 22 closed in NSG), cloud-init `infra/cloud-init.yaml` installs
   docker + compose, daily auto-shutdown 22:00 CET, disk/NIC deleted together with the VM;
   compiles, not deployed yet; next: Postgres + private DNS, Key Vault).
   To solve on Azure: compose networks `app`/`data` are `internal: true` (no route out of the VM), so the APIs
   cannot reach Azure Postgres at 10.0.2.x - `data` needs to be a non-internal network (or similar) on Azure.
   Then:  OIDC federated credential (no Azure secrets in GitHub), deploy via
   `az vm run-command` (no SSH / port 22), secrets from Key Vault into `.env`, GitHub environment `production`
   with required approval, rollback = redeploy a previous SHA + automatic rollback when the health check fails.
4. Optional: `REVOKE CONNECT ... FROM PUBLIC` in Postgres, Redis password/ACL, non-root containers,
   pin `apache/kafka` version, remove forklift DB from init-scripts, HSTS/CSP on Azure, staging slot.

### Report notes

Keep a threat model ("an attacker took over one container"), a before/after table and the limitations above.
