# Foodie

<p align="center">
  <img src="src/main/resources/static/img/foodie-logo.png" alt="Foodie logo" width="180">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 4.1.2">
  <img src="https://img.shields.io/badge/Maven-Wrapper-C71A36?logo=apachemaven&logoColor=white" alt="Maven Wrapper">
  <img src="https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL 17">
  <img src="https://img.shields.io/badge/RabbitMQ-Messaging-FF6600?logo=rabbitmq&logoColor=white" alt="RabbitMQ">
  <img src="https://img.shields.io/badge/Prometheus-Monitoring-E6522C?logo=prometheus&logoColor=white" alt="Prometheus">
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white" alt="Docker Compose">
</p>

<p align="center">
  <strong>Food ordering and delivery across independent services</strong><br>
  Spring Boot · Thymeleaf · REST · PostgreSQL · RabbitMQ
</p>

Foodie is a distributed food ordering platform developed for the Distributed Systems course. Customers browse restaurants, submit pickup or delivery orders and follow their progress. Restaurant owners manage their menus, availability and incoming orders.

The application integrates two independently running services. **Courier Service** manages delivery creation and tracking over REST. **HUANOC** provides phone validation and SMS functionality, including asynchronous order notifications through RabbitMQ. PostgreSQL stores Foodie's application data.

## Contents

- [System architecture](#system-architecture)
- [Business flows](#business-flows)
- [Project structure](#project-structure)
- [Local setup](#local-setup)
- [Configuration](#configuration)
- [Connect the external services](#connect-the-external-services)
- [Independent Python clients](#independent-python-clients)
- [Nginx reverse proxy](#nginx-reverse-proxy)
- [API and web interfaces](#api-and-web-interfaces)
- [Failure handling](#failure-handling)
- [Observability](#observability)
- [Tests and evidence](#tests-and-evidence)
- [Course extensions](#course-extensions)
- [Troubleshooting](#troubleshooting)
- [Shutdown](#shutdown)

## System architecture

<p align="center">
  <img src="docs/components.svg" alt="Foodie component diagram showing application layers, Courier, HUANOC, databases, RabbitMQ, Prometheus and external providers" width="100%">
</p>

The component diagram shows the local architecture. Foodie owns orders, menus and users. Courier owns delivery records in its own in-memory H2 database, which is reset when the service restarts in the current development configuration. HUANOC exposes phone validation and SMS operations and consumes order notifications from RabbitMQ. PostgreSQL, RabbitMQ, Prometheus and Nginx run as separate Docker containers in the local setup. The optional Python clients call the Foodie REST API directly or through Nginx.

Blue arrows represent HTTP calls, purple arrows represent persistence, and orange arrows represent messaging. Grey arrows show internal calls. The dashed green line represents Prometheus scraping Foodie metrics. The dashed blue line represents the configured SMTP connection.

### Order creation flow

The animation below shows what happens **when a customer creates an order**. Foodie validates and stores the order and its items, then publishes an SMS notification after the transaction commits. HUANOC consumes the message and attempts to send the SMS. Courier dispatch happens later when a delivery order reaches `READY`.

<p align="center">
  <img src="docs/architecture-flow.gif" alt="Animated customer order creation, database commit, RabbitMQ publication and HUANOC SMS processing" width="100%">
</p>

| Component | Responsibility | Local address |
| --- | --- | --- |
| Foodie | Web UI, REST API and business rules | http://localhost:8080 |
| PostgreSQL | Foodie relational data and transactions | localhost:5432 |
| Courier Service | Delivery creation, status and estimates | http://localhost:8082 |
| HUANOC | Phone validation, lookup and SMS consumer | http://localhost:8081 |
| RabbitMQ | Order notification queue and dead-letter queue | localhost:5672 |
| RabbitMQ Management | Queue inspection and broker metrics | http://localhost:15672 |
| Prometheus | Metrics collection | http://localhost:9090 |

### Application boundaries

- **Web layer** — Spring MVC controllers and Thymeleaf templates handle customer and owner interactions. REST resources expose JSON operations.
- **Service layer** — Business rules validate orders, menu changes and state transitions. Transactional operations define the local database boundary.
- **Persistence layer** — Spring Data JPA repositories access PostgreSQL. Flyway manages the schema migrations under `src/main/resources/db`.
- **Integration layer** — Ports and adapters isolate external HTTP calls. Transactional events trigger Courier dispatch and SMS publication after the order transaction commits.
- **Infrastructure** — RabbitMQ transports notification messages. Prometheus scrapes application metrics from the Actuator endpoint.

The component diagram is available as [an SVG](docs/components.svg). The order creation GIF is generated from [docs/architecture_flow.py](docs/architecture_flow.py) using Python and Pillow. Both images are included in the repository.

## Business flows

### Create an order

1. A customer selects a restaurant and menu items, then chooses pickup or delivery.
2. Foodie checks that the restaurant is open, the items belong to it and are available, and the total meets its minimum order amount.
3. Delivery orders require an address. Foodie stores the order and its items in a local transaction with status `PENDING`.
4. After a successful commit, Foodie publishes an order-created SMS message to RabbitMQ.
5. HUANOC consumes the message and attempts to send the notification.

The customer can cancel a pending order. Order status changes are checked against the transitions defined in `OrderStatus`.

### Courier dispatch and tracking

1. The owner processes a delivery order through preparation and marks it `READY`.
2. After the local transaction commits, `OrderReadyCourierListener` calls `CourierPort`.
3. The adapter sends `POST /api/v1/deliveries` with the order details and a stable key of the form `foodie-order-{orderId}`.
4. Courier returns a tracking ID, delivery status and estimated minutes. Foodie stores them and changes the order to `DISPATCH_PENDING`.
5. Loading **My Orders** refreshes active deliveries that have a stored tracking ID through `GET /api/v1/deliveries/{trackingId}`.
6. `IN_TRANSIT` maps to `OUT_FOR_DELIVERY`. A completed Courier delivery can move the Foodie order to `DELIVERED` through the completion callback or a status refresh.

Courier status changes are requested through its API. The service does not automatically advance a delivery on a timer. Its initial simulated estimate is 20–59 minutes, then 15 minutes at `IN_TRANSIT` and 0 at `DELIVERED`.

### Asynchronous SMS

Foodie publishes a JSON message to `foodie.order-created.sms` after committing the order. The message contains `orderId`, `correlationId`, `e164` and `content`. HUANOC consumes the message, invokes its selected SMS implementation and logs successful processing.

The consumer allows three processing attempts under its configured retry policy. Messages that cannot be processed are routed to `foodie.order-created.sms.dlq`. Invalid messages are rejected without requeueing. If the consumer stops before acknowledgement, RabbitMQ can redeliver the message. An SMS may therefore be sent more than once.

The publication occurs after the database commit. A broker publication failure can leave a stored order without its notification. The current implementation does not include a durable outbox.

## Project structure

```text
src/
  main/
    java/gr/dit/hua/Foodie/
      config/                 Application and integration configuration
      core/
        model/                Domain entities and order states
        repository/           Spring Data repositories
        service/              Business services, events and mappers
        port/                 External-service interfaces and adapters
        security/             Application identity components
      web/
        ui/                   Spring MVC controllers
        rest/                 JSON REST resources and error responses
        filter/               Request correlation
    resources/
      db/                     Flyway migrations
      templates/              Thymeleaf pages
      static/                 Images and styles
      application.yaml        Application configuration
  test/java/                  Automated tests
docs/
  components.svg              Component architecture
  architecture-flow.gif       Animated architecture overview
  architecture_flow.py        GIF generator
clients/
  order_monitor.py            JWT-protected order lookup
  restaurant_browser.py       Open restaurant and menu browsing
nginx/
  default.conf                Local reverse proxy configuration
docker-compose.yml            Local infrastructure
prometheus.yml                Metrics scrape configuration
```

## Local setup

### Prerequisites

- Java 21 or a compatible newer JDK.
- Docker with Docker Compose.
- The included Maven Wrapper.
- Separate local checkouts of **Courier-Service** and **DS-Lab-NOC** for the complete workflow.
- Python 3 for the independent REST clients or optional launcher. Regenerating the architecture GIF also requires Pillow.

### 1. Prepare the projects

A convenient local directory layout is

```text
workspace/
  Foodie/
  Courier-Service/
  DS-Lab-NOC/
```

Clone Foodie from [GitHub](https://github.com/PashalisKoukos/Foodie-app). Place the two service projects alongside it. Each service has its own Maven build and runs as an independent process.

### 2. Create local configuration

From the Foodie directory, copy the example file.

```powershell
Copy-Item .env.example .env
```

Edit the local file before starting the application. Set database and RabbitMQ credentials, the application signing secret, and the Courier connection values. Use the same values wherever two local services need to communicate. Keep actual credentials in local configuration and outside version control.

The application imports `.env` from its working directory. Docker Compose also reads it for infrastructure variables. See [Configuration](#configuration) for the main settings.

### 3. Start infrastructure

Run from the Foodie directory.

```powershell
docker compose up -d
docker compose ps
```

Wait for PostgreSQL and RabbitMQ to become healthy. Compose starts PostgreSQL, RabbitMQ with its management interface, Prometheus and Nginx. Flyway applies Foodie's database migrations when the application starts.

### 4. Start Foodie

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, use `./mvnw spring-boot:run`. Open http://localhost:8080 after the application starts.

### 5. Start Courier Service

In a separate terminal, open the Courier-Service project and prepare its local `.env` from its example. Match its API username, password and callback token with the corresponding Foodie settings.

```powershell
Copy-Item .env.example .env
.\mvnw.cmd spring-boot:run
```

Courier listens on port 8082 by default. Its local H2 database is in memory with `create-drop` schema management. Delivery records are lost when the service stops.

### 6. Start HUANOC

In another terminal, open DS-Lab-NOC. Copy its example configuration and set the RabbitMQ credentials to match Foodie's broker. The service selects the configured Routee implementation when provider credentials are available, otherwise it selects the local mock.

```powershell
Copy-Item .env.example .env
.\mvnw.cmd spring-boot:run
```

HUANOC listens on port 8081. The mock reports an unsuccessful send, which exercises the retry and DLQ path. Live SMS delivery requires the service owner's provider configuration and may incur provider charges.

### Optional multi-process launcher

`run_foodie_noc_courier.py` starts Docker Compose and launches the three Maven applications. Its paths currently expect a parent directory containing `Foodie-app`, `DS-Lab-NOC` and `Courier-Service`. Place the script in that parent and ensure the Foodie directory name matches its configured path before running it.

```powershell
python run_foodie_noc_courier.py
```

Use Ctrl+C to stop the launched application processes. Docker containers remain running until stopped separately. Manual startup is useful when the checkout names differ.

## Configuration

| Setting | Purpose |
| --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | PostgreSQL network address and database name |
| `DB_USER`, `DB_PASSWORD` | PostgreSQL connection credentials |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | Broker address, defaulting to localhost and 5672 |
| `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | Broker credentials shared by Foodie and HUANOC |
| `COURIER_BASE_URL` | Courier API base URL, normally http://localhost:8082 |
| `COURIER_API_USERNAME`, `COURIER_API_PASSWORD` | Credentials matching the Courier service configuration |
| `FOODIE_CALLBACK_URL` | Foodie endpoint receiving delivery completion callbacks |
| `COURIER_CALLBACK_TOKEN` | Shared value configured in Foodie and Courier for callbacks |
| `NOC_BASE_URL` | HUANOC HTTP base URL, normally http://localhost:8081 |
| `NOC_CONNECT_TIMEOUT_MS`, `NOC_READ_TIMEOUT_MS` | HTTP connection and read timeouts, defaulting to 2000 and 3000 ms |
| `NOC_MAX_GET_RETRIES` | Additional attempts for eligible phone-validation GET failures |
| `JWT_SECRET` | Local application token signing configuration |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | Optional mail transport configuration |

The default local values in `application.yaml` are intended for processes running on the host. A container's `localhost` refers to that container. When moving a service into a container, use network-reachable hostnames and ports for all outbound calls and callbacks.

### Database connection

Foodie constructs its JDBC URL from the database settings:

```text
jdbc:postgresql://<DB_HOST>:<DB_PORT>/<DB_NAME>
```

The Compose PostgreSQL service exposes port 5432 to the host. Spring Data JPA uses the connection to persist users, restaurants, menu items and orders. Flyway manages migrations and Hibernate validates the schema. Order creation stores the order and its items in one transaction.

To inspect the local container state:

```powershell
docker compose ps
docker compose logs postgres
```

## Connect the external services

### Courier Service

Foodie calls Courier through `CourierPort` and `CourierPortImpl`. Set `COURIER_BASE_URL` to the service address, and use matching API credentials in both projects. The callback URL must be reachable **from Courier**, and both applications must use the same callback token.

| Direction | Operation | Purpose |
| --- | --- | --- |
| Foodie → Courier | `POST /api/v1/deliveries` | Create or replay a delivery request |
| Foodie → Courier | `GET /api/v1/deliveries/{trackingId}` | Retrieve current status and estimate |
| Courier → Foodie | `POST /api/v1/courier/callback` | Report a completed delivery |

The initial POST uses the same idempotency key on each attempt. A repeated request with the same key and payload returns the existing delivery. A different payload with the same key results in a conflict. The Courier database has a unique key constraint; concurrent request behavior should be verified separately.

Inspect the contract at [Courier Swagger UI](http://localhost:8082/swagger-ui/index.html). To observe the full flow, create a delivery order in Foodie, advance it to READY as the owner and open My Orders as the customer. Update Courier status through its API to observe subsequent state changes.

### HUANOC and RabbitMQ

HUANOC exposes HTTP endpoints and a RabbitMQ consumer. Foodie uses the HTTP phone-validation endpoint during registration and publishes order SMS messages to the broker after order creation.

| Connection | Operation |
| --- | --- |
| Foodie → HUANOC | `GET /api/v1/phone-numbers/{phoneNumber}/validations` |
| Foodie → RabbitMQ | Publish to `foodie.order-created.sms` |
| RabbitMQ → HUANOC | Consume order SMS messages |
| HUANOC → SMS provider | Send through the selected SMS implementation |
| RabbitMQ → DLQ | Route rejected messages to `foodie.order-created.sms.dlq` |

Use the same broker host, port, credentials and queue names in both applications. Open [RabbitMQ Management](http://localhost:15672) to inspect the queues. Successful messages can be consumed too quickly to remain visible as Ready; consult the consumer logs and message rates as well.

Phone validation is cached in Foodie by the raw input number for 60 seconds after insertion. A repeated call within the TTL can reuse the result. The cache is local to each Foodie instance and may retain a stale result until expiry.

## Independent Python clients

The scripts in `clients/` run as separate processes and use Python's standard library. Both request a JWT from `POST /api/v1/auth/client-tokens` and send it as a bearer token to protected endpoints. Enter an existing API client ID and its secret when prompted. A read-only client needs `INTEGRATION_READ`. The scripts do not store credentials or print the token.

With Foodie running, use an existing customer ID:

```powershell
python clients/order_monitor.py --customer-id 1
python clients/restaurant_browser.py
```

The order monitor retrieves `GET /api/v1/orders/customer/{customerId}`. An empty list means no orders were returned for that ID. The restaurant browser lists open restaurants from `GET /api/v1/restaurants`, accepts an ID from that list and displays available items from `GET /api/v1/restaurants/{restaurantId}/items`.

To demonstrate rejection of an invalid JWT after successful client authentication:

```powershell
python clients/order_monitor.py --customer-id 1 --invalid-token
```

Expect HTTP 401. An authenticated client without the required role receives HTTP 403. HTTP and connection failures are reported in the terminal and the scripts exit with a nonzero status. For course evidence, capture a successful menu or order retrieval and the rejected request without exposing secrets or tokens.

## Nginx reverse proxy

Foodie runs on the host at `http://localhost:8080`. Nginx listens on host address `127.0.0.1:8088` and forwards requests to `host.docker.internal:8080`. Its configuration is in `nginx/default.conf`. It forwards the Host and client/protocol headers. The Compose host-gateway mapping enables the host name on Docker installations that need it.

```powershell
docker compose up -d nginx
docker compose ps
curl.exe -i -H "X-Request-ID: proxy-demo-01" http://localhost:8088/actuator/health
```

Open [Foodie through Nginx](http://localhost:8088). The health response should include HTTP 200, `Server: nginx`, the request ID and `"status":"UP"` when Foodie is healthy. Search the Foodie logs for `proxy-demo-01` to correlate the request.

The Python clients can also use the proxy for a local demonstration:

```powershell
$env:FOODIE_BASE_URL = "http://localhost:8088"
python clients/restaurant_browser.py
Remove-Item Env:FOODIE_BASE_URL
```

This setup demonstrates local forwarding. It does not configure a public domain, public DNS or TLS. If Nginx returns 502, check that Foodie is running on port 8080 and that the container can reach the host.

## API and web interfaces

- [Foodie UI](http://localhost:8080)
- [Foodie Swagger UI](http://localhost:8080/swagger-ui/index.html)
- [Foodie OpenAPI group](http://localhost:8080/v3/api-docs/api)
- [HUANOC Swagger UI](http://localhost:8081/swagger-ui.html)
- [Courier Swagger UI](http://localhost:8082/swagger-ui/index.html)

Representative Foodie endpoints are listed below. Consult Swagger for current request schemas, responses and authorization requirements.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/v1/restaurants` | List restaurants |
| GET | `/api/v1/restaurants/region/{region}` | Filter by region |
| GET | `/api/v1/restaurants/cuisine/{cuisine}` | Filter by cuisine |
| GET | `/api/v1/restaurants/{restaurantId}/items` | List menu items |
| POST | `/api/v1/orders` | Create an order |
| GET | `/api/v1/orders/customer/{customerId}` | Retrieve customer orders |
| PATCH | `/api/v1/orders/{orderId}/status` | Request an order status change |
| POST | `/api/v1/orders/{orderId}/cancellation` | Cancel a pending order |
| GET | `/api/v1/orders/{orderId}/delivery` | Refresh delivery details |

## Failure handling

| Scenario | Current behavior |
| --- | --- |
| Courier POST socket timeout | Up to three attempts with the same key, waiting 200 ms and 400 ms between attempts |
| All POST attempts time out | The order remains READY. Courier may already have created a delivery; the result is unconfirmed |
| Courier GET fails | My Orders retains the last stored delivery details and tries again on a later page load |
| SMS processing fails | HUANOC retries according to its listener policy and rejects exhausted messages to the DLQ |
| Consumer stops before acknowledgement | RabbitMQ may redeliver the message, potentially causing a duplicate SMS |
| RabbitMQ publication fails after commit | The order remains stored; the notification may be lost |
| Local order transaction fails | The database transaction rolls back its related writes |

There is no automatic later reconciliation of an unconfirmed Courier dispatch. GET refresh requires a stored tracking ID. Callback failures are logged by Courier and are not automatically retried. The callback is synchronous and may occur before the Courier transaction commits.

## Observability

Foodie exposes the following local endpoints.

| Endpoint | Purpose |
| --- | --- |
| [Actuator health](http://localhost:8080/actuator/health) | Application health checks |
| [Prometheus metrics](http://localhost:8080/actuator/prometheus) | Scrapeable application metrics |
| [Prometheus UI](http://localhost:9090) | Query collected time series |
| [Prometheus targets](http://localhost:9090/targets) | Inspect scrape status |

Request logs include a correlation ID. Order SMS messages carry a correlation ID for tracing processing across Foodie and HUANOC. Relevant events include `request_started`, `request_completed`, `order_sms_queued` and `order_sms_processed`.

An example order-creation SLO measures the share of requests without HTTP 5xx responses over a defined time window. The technical report records a local observation and its sample size. A successful health response does not prove that every remote operation will succeed.

## Tests and evidence

Run the Foodie test suite from the repository root.

```powershell
.\mvnw.cmd test
```

For macOS or Linux use `./mvnw test`. Integration tests need a reachable PostgreSQL instance and the configuration expected by the test. In particular, `OrderRollbackTest` targets the `foodie_rollback_test` database on localhost:5432. Prepare this dedicated test database before running it.

The application-context and PostgreSQL rollback tests require a configured database. The NOC context test can log a broker connection warning when RabbitMQ is offline. Consult the current Surefire reports for test counts and results.

To run the Foodie tests that do not require PostgreSQL on Windows use

```powershell
.\mvnw.cmd "-Dtest=*Test,!OrderRollbackTest" test
```

Run `./mvnw test` or `.\mvnw.cmd test` from each separate Courier-Service and DS-Lab-NOC repository to run their suites.

To run the external-service adapter tests on Windows:

```powershell
.\mvnw.cmd "-Dtest=CourierPortImplTest,EmailNotificationPortImplTest,LookupPortImplTest,SmsNotificationPortImplTest" test
```

These tests use mocks. They do not send real SMS or email and do not require a running Courier or HUANOC instance.

To run the business and cache unit tests without the rollback test on Windows:

```powershell
.\mvnw.cmd "-Dtest=OrderServiceImplTest,RestaurantItemServiceImplTest,RestaurantServiceImplTest,UserServiceImplTest,UserDataServiceImplTest,PhoneValidationCacheTest" test
```

| Test class | Main coverage |
| --- | --- |
| `OrderServiceImplTest` | Order rules, status transitions, Courier tracking refresh, mismatched responses and delivery callbacks |
| `OrderRollbackTest` | Forced transaction failure and rollback of order and item rows |
| `RestaurantItemServiceImplTest` | Menu changes and business validation |
| `RestaurantServiceImplTest` | Restaurant retrieval and store status |
| `UserServiceImplTest` | Registration outcomes and notification failure handling |
| `UserDataServiceImplTest` | User data mapping |
| `PhoneValidationCacheTest` | TTL, cache hit and controlled expiry |
| `CourierPortImplTest` | Delivery POST and tracking GET, Basic Authentication, empty responses, timeout retries, attempt limits and the same idempotency key across retries |
| `LookupPortImplTest` | Role lookup, username validation, missing users, communication retries and retry limits |
| `SmsNotificationPortImplTest` | SMS payload, optional authentication and correlation ID, input validation and provider errors |
| `EmailNotificationPortImplTest` | Email composition, HTML escaping, line breaks, inline logo and message creation failure |
| `FoodieApplicationTests` | Spring application context startup |
| `CourierCallbackResourceTest` | Valid callback token applies the update and returns 204, while missing or invalid tokens return 401 without calling the order service |
| `OrderSecurityTest` | Real JWT filter and MVC security, 401/403, ownership, validation errors and business conflict responses |
| `CourierHttpFailureTest` | Loopback HTTP read timeouts, bounded retries, HTTP 503 and malformed JSON |
| `OrderCreatedSmsListenerTest` | Order SMS payload, correlation ID, missing phone and broker publication failure |

The four adapter classes contain 41 tests in total. The Courier retry tests verify attempt counts, outcomes and preservation of the idempotency key. The adapter tests do not verify live provider behavior or the full RabbitMQ and Courier flows.

The three callback tests invoke the resource directly with a mocked order service. They do not exercise HTTP routing or a live Courier callback.

Run the security and HTTP failure tests on Windows with

```powershell
.\mvnw.cmd "-Dtest=OrderSecurityTest,CourierHttpFailureTest" test
```
The HTTP failure tests use a local server and do not contact a real courier.
The separate Courier-Service repository also contains
`CourierConcurrentIdempotencyTest`, which checks that concurrent requests
leave one delivery in its test database. A losing insert may raise a unique
constraint error; the test does not guarantee both callers receive a successful response.
The NOC repository's `OrderSmsRabbitConsumerTest` checks message validation,
provider failures and the possibility of duplicate sends on repeated delivery.
These unit tests do not replace the live broker ACK/redelivery demonstration.

Review the current results in `target/surefire-reports`. Tests of Courier delivery transitions and idempotency are in the separate Courier-Service repository. RabbitMQ redelivery and DLQ behavior can also be demonstrated with the running services and broker management UI.

## Course extensions

| Extension | Implementation | Evidence to present |
| --- | --- | --- |
| A1 — Asynchronous broker | Order SMS messages through RabbitMQ and HUANOC | Producer and consumer logs, queue, DLQ and redelivery demonstration |
| A2 — Idempotency | Stable Courier creation key and unique database constraint | Duplicate and conflicting request tests; concurrency needs separate evidence |
| A3 — External GET cache | Phone validation cache with a 60-second TTL | TTL, cache-hit and expiry tests |
| A5 — Deployment / networking | Nginx reverse proxy on port 8088 | Compose configuration, HTTP 200 through Nginx and correlated Foodie log |
| A6 — Observability | Correlated logs, Actuator and Prometheus | Request traces, metrics and a measured SLO window |
| A9 — Independent client | Python order monitor and restaurant browser using JWT | Separate process, successful API workflow and invalid-token 401 |

The extension rubric awards points for demonstrated behavior. The maximum for each criterion depends on its required evidence. The report should state the current limitations of the implementation, including the lack of durable dispatch reconciliation and exactly-once SMS delivery.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| PostgreSQL connection refused | Run `docker compose ps` and check the host, port and database settings |
| Flyway migration fails | Confirm the database exists and the configured user can access the intended local database |
| RabbitMQ connection fails | Check the broker health, port and matching credentials in Foodie and HUANOC |
| SMS appears in the DLQ | Inspect HUANOC logs and the selected SMS implementation; the mock reports sends as unsuccessful |
| Courier request fails | Confirm Courier is running on the configured base URL and both projects use matching local configuration |
| Delivery estimate does not change | Check that the order has a tracking ID and reload My Orders after updating Courier status |
| Callback is not received | Check the callback URL from the Courier process and the matching callback configuration |
| Prometheus target is down | Confirm Foodie is running on port 8080 and the configured scrape target is reachable from the container |

## Shutdown

Stop the three Spring Boot processes with Ctrl+C. Then stop local infrastructure from the Foodie directory.

```powershell
docker compose down
```

Named volumes retain PostgreSQL, RabbitMQ and Prometheus data across normal container restarts. Removing volumes would delete that local data.

## Repository

[Foodie-app on GitHub](https://github.com/PashalisKoukos/Foodie-app)

The technical report and editable diagrams accompany the course workspace. Diagrams cover system context, components, deployment, the data model and successful and failed delivery sequences.
