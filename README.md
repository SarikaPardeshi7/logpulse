
# LogPulse

![CI](https://github.com/SarikaPardeshi7/logpulse/actions/workflows/ci.yml/badge.svg)

Real-time log monitoring and alerting platform built with Java, Spring Boot, Apache Kafka, React.js, Docker and MySQL.

**Demo**
https://github.com/user-attachments/assets/bb771eee-ea8d-4ffa-8914-9c08a151fbaf

> **Status: in progress.** AWS deployment are on the roadmap below.

## What it does
Applications send their logs to LogPulse. The platform stores them, counts errors per service in a sliding time window, checks configurable alert rules, and raises one clear alert when something looks wrong, instead of hundreds.

## Architecture
demo-app (fake logs)
   |  HTTP POST /api/v1/logs
   v
ingestion-service --> Kafka topic: logs.raw --> processor-service --> MySQL (logs, rules)
                                                      |
                                                      v
                                              Kafka topic: alerts
                                                      |
                                                      v
                                               alert-service --> MySQL (alerts) + notifications

## Services
| Service | Port | Responsibility |
|---|---|---|
| ingestion-service | 8081 | Validates log batches, adds a unique event ID, publishes to Kafka |
| demo-app | 8082 | Generates a steady stream of fake logs and simulates outages |
| processor-service | 8083 | Consumes logs, stores them without duplicates, counts errors per window, evaluates rules, manages rules via REST |
| alert-service | 8084 | Consumes alerts, applies a cooldown, stores them, sends notifications, exposes alerts via REST |

Infrastructure (Docker Compose): Kafka on port 9092 and MySQL on port 3307.

## Tech stack
Java, Spring Boot, Spring Kafka, Spring Data JPA, Hibernate, Apache Kafka, MySQL, Docker Compose, Maven.

## Implemented features
- REST API to ingest log batches with input validation
- Kafka topics with 3 partitions, keyed by service name so each service's logs stay in order
- At-least-once processing: offsets are committed only after the database write succeeds
- Idempotent storage: a unique event ID prevents duplicate log records
- Sliding-window error counting per service
- Configurable alert rules (threshold and spike detection) managed through a REST API
- Alert cooldown, so one outage creates one alert per rule instead of many
- Pluggable notifications (console output, optional Slack webhook)
- Outage simulator for demos
- Retries with exponential backoff (1s, 2s, 4s) for temporary failures
- Dead-letter topics (logs.dlq, alerts.dlq) so one bad message never blocks the stream
- Unreadable messages skip retries and go straight to the DLQ
- Graceful shutdown for all services
- JWT login with VIEWER and ADMIN roles, and an API key for log ingestion
- Unit tests (JUnit 5, Mockito), integration tests with real Kafka and MySQL (Testcontainers), Prometheus metrics, JaCoCo coverage, GitHub Actions CI

## Roadmap
- [x] Phase 1: ingestion service
- [x] Phase 2: demo log generator
- [x] Phase 3: processor with idempotent storage and sliding window
- [x] Phase 4: alert rules, alert service and cooldown
- [x] Phase 5: retries with backoff and a dead-letter topic
- [x] Phase 6: JWT login and API keys
- [x] Phase 7: React.js dashboard with live updates
- [x] Phase 8: unit and integration tests (Testcontainers), CI
- [x] Phase 9: load test with measured results
- [ ] Phase 10: Dockerized services and AWS deployment

## Run locally
**Requirements:** Java 17 or newer, Docker Desktop.
1. Start Kafka and MySQL:
   docker compose up -d
  
2. In four separate terminals, start each service in this order from the repo folder:
   cd ingestion-service
   .\mvnw spring-boot:run
   Then the same for `processor-service`, `alert-service` and finally `demo-app`.
   On Mac or Linux, use `./mvnw` instead of `.\mvnw`.

3. Run React.js app:
   cd dashboard, npm install, npm run dev

## Try it
Start a 45-second fake outage on one service:
Invoke-RestMethod -Uri "http://localhost:8082/demo/outage?service=payment-service&seconds=45" -Method Post

See the alerts that were raised:
Invoke-RestMethod http://localhost:8084/api/v1/alerts
Invoke-RestMethod http://localhost:8084/api/v1/alerts/stats

## Run tests
.\mvnw verify in each service folder (Docker must be running).

## Note
Local development uses default credentials (admin/admin123, viewer/viewer123). Real credentials are set through environment variables.

## Design decisions
- **Partition key = service name.** Logs from one service always land in the same partition, which preserves their order.
- **Manual offset commits.** A message is acknowledged only after it is saved, so a crash never loses data. Duplicates are possible, so storage is idempotent.
- **Cooldown stored in the database.** It survives restarts and prevents alert floods during an outage.
- **Notifier interface.** New channels (email, SMS) can be added without changing the alert logic.

## Performance
Measured on a laptop: AMD Ryzen 5 5500U with Radeon Graphics, 6 cores, 7 GB RAM, Docker limited to 3.5 GB, Java 21.0.13.1, Everything (Kafka, MySQL and all services) ran on the same machine.

| Test | Result |
|---|---|
| Ingestion at 1,000 logs/s | p95 latency 120 ms, 0% errors |
| Processor drain, 1 consumer | 350 logs/s |
| Processor drain, 3 consumers | 600 logs/s |
| Log-to-alert latency, 5 s rule interval | median 3.4 s, p95 5.6 s |
| Log-to-alert latency, 1 s rule interval | median 1.6 s, p95 2.4 s |
| Correctness under load | 20,000 logs sent, 20,000 stored, 0 duplicates |

Tests: k6 scripts in `load-test/`.
