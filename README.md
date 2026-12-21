# LogPulse

![CI](https://github.com/SarikaPardeshi7/logpulse/actions/workflows/ci.yml/badge.svg)

Real-time log monitoring and alerting platform built with Java, Spring Boot, Apache Kafka, MySQL, React and Docker. Applications send logs, LogPulse analyzes them in real time, and raises **one clear alert** when something goes wrong.

**Demo**
https://github.com/user-attachments/assets/bb771eee-ea8d-4ffa-8914-9c08a151fbaf

![Dashboard during an outage](docs/overview.png)

## What it does

- Collects logs through a REST API and streams them through Kafka.
- Stores every log once, even if Kafka delivers it twice.
- Counts errors per service in a sliding time window.
- Checks configurable alert rules (threshold and spike) and sends one alert per outage, using a cooldown.
- Shows everything on a React dashboard with login, live charts, alerts and rule management.

## Architecture

```
demo-app (fake logs)
   |  HTTP POST /api/v1/logs  (API key)
   v
ingestion-service --> Kafka: logs.raw --> processor-service --> MySQL (logs, rules)
                                               |      \--> Kafka: logs.dlq (failed messages)
                                               v
                                        Kafka: alerts --> alert-service --> MySQL (alerts) + notifications
                                                                  ^
Browser --> nginx (dashboard, only public port) -----------------+
                 \--> processor-service (rules, stats)
```

| Service | Responsibility |
|---|---|
| ingestion-service | Validates log batches, adds a unique event ID, publishes to Kafka |
| processor-service | Consumes logs, stores them without duplicates, counts errors per window, evaluates rules, manages rules |
| alert-service | Consumes alerts, applies a cooldown, stores them, notifies, handles login (JWT) |
| demo-app | Generates a steady stream of fake logs and simulates outages |
| dashboard | React app served by nginx, which is also the only public entry point |

## Reliability and security

- **At-least-once processing with idempotent storage:** offsets are committed only after the database write, and a unique event ID prevents duplicates.
- **Retries with backoff and dead-letter topics:** temporary failures are retried (1s, 2s, 4s), and unreadable messages go straight to `logs.dlq` without blocking the stream.
- **Alert cooldown stored in the database**, so it survives restarts.
- **JWT login with ADMIN and VIEWER roles**, and an API key for log ingestion.
- **Only the dashboard port is public.** Kafka, MySQL and the services are reachable only inside the Docker network or from localhost.

## Tech stack

Java 17+, Spring Boot, Spring Kafka, Spring Data JPA, Spring Security (JWT), Apache Kafka, MySQL, React, Recharts, nginx, Docker Compose, JUnit 5, Mockito, Testcontainers, JaCoCo, GitHub Actions, AWS EC2.

## Run it

**Requirements:** Docker Desktop.

```
git clone https://github.com/SarikaPardeshi7/logpulse.git
cd logpulse
cp .env.example .env        # then set your own values in .env
docker compose --profile app up -d --build
```

Open **http://localhost:8080** and log in with the admin password from your `.env`.

Start a fake outage:

```
curl -X POST "http://localhost:8082/demo/outage?service=payment-service&seconds=60"
```

The chart line for `payment-service` rises, and alerts appear on the Alerts page.

## Tests

```
cd processor-service
./mvnw verify
```

Unit tests (JUnit, Mockito) cover the sliding window, rule engine, idempotent storage and alert cooldown. Integration tests use Testcontainers with a real Kafka and MySQL (Docker must be running). Coverage reports are in `target/site/jacoco`.

## Deployment

Deployed on an AWS EC2 instance with Docker Compose. nginx serves the React app and forwards `/alert-api` and `/processor-api` to the services, so only one port is exposed. Secrets come from a `.env` file that is not committed.

![Running on AWS](docs/aws.png)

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

## Design decisions

- **Partition key = service name:** one service's logs stay in order.
- **Manual offset commits:** a crash never loses data, and idempotent storage handles the duplicates.
- **Cooldown in the database:** it survives restarts and prevents alert floods.
- **Notifier interface:** new channels (email, SMS) need no changes to the alert logic.
- **Single EC2 instance with Compose** instead of ECS or Kubernetes, and a self-run Kafka instead of managed MSK, to keep the cost low. In production, I would use managed services, HTTPS and several instances.
