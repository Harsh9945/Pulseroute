# PulseRoute

**A Spring Boot microservices lab for service discovery, client-side load balancing, failure handling, and repeatable performance tests.**

![Maven tests](https://github.com/Harsh9945/Pulseroute/actions/workflows/maven.yml/badge.svg)

PulseRoute routes Product and Inventory API traffic through Spring Cloud Gateway. Eureka provides the list of service instances; a custom Spring Cloud LoadBalancer chooses one using **Round Robin**, **Least Connections**, or **Least Response Time**. Prometheus collects metrics, Grafana presents them, and JMeter exercises normal, mixed, slow-instance, and crash-recovery workloads.

## Results at a glance

**Key takeaways**

- Least Response Time had the lowest combined P95 in S1, S2 and S3 on this workstation.
- Round Robin and Least Connections had occasional client read timeouts. All final S2 runs had zero measured errors.
- The strategies ran in blocks, so changes in host load and warmup may influence comparisons. The S1 throughput gap does not establish a causal speedup.

The table reports the mean across three measured runs for S1 (baseline Product list), S2 (mixed list/search/detail), and S3 (one Product instance slowed by 500 ms). Latency is sample-weighted; P95 is calculated across the combined measured JTL samples. Throughput is the mean of the three JMeter run throughputs. The local Docker host had intermittent client read timeouts in selected Round Robin and Least Connections runs, so treat the figures as workstation evidence, not an SLA.

| Scenario | Strategy | Requests | Errors | Mean latency | Combined P95 | Mean throughput |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| S1 baseline | Round Robin | 23,030 | 15 (0.07%) | 210 ms | 534 ms | 69.6 req/s |
| S1 baseline | Least Connections | 19,282 | 34 (0.18%) | 297 ms | 789 ms | 55.2 req/s |
| S1 baseline | Least Response Time | 66,320 | 0 (0.00%) | 38 ms | 103 ms | 189.8 req/s |
| S2 mixed | Round Robin | 42,158 | 0 (0.00%) | 93 ms | 267 ms | 121.0 req/s |
| S2 mixed | Least Connections | 56,284 | 0 (0.00%) | 53 ms | 124 ms | 161.7 req/s |
| S2 mixed | Least Response Time | 69,122 | 0 (0.00%) | 36 ms | 78 ms | 197.8 req/s |
| S3 slow instance | Round Robin | 20,535 | 33 (0.16%) | 269 ms | 656 ms | 60.2 req/s |
| S3 slow instance | Least Connections | 18,821 | 56 (0.30%) | 272 ms | 880 ms | 54.8 req/s |
| S3 slow instance | Least Response Time | 46,109 | 0 (0.00%) | 83 ms | 196 ms | 133.6 req/s |

S4 stopped one Product instance for 10 seconds during a 90-second Round Robin run: **3,743 requests, 7 errors (0.19%), 622 ms mean, 1,544 ms P95, 43.3 req/s**. S4 was run once. See the [full benchmark report](docs/benchmark-results.md) for each repetition and the host-stability notes.

### Benchmark method and hardware

The runner loops over strategies first and repetitions second. The default order is RR runs 1–3, LC runs 1–3, then LRT runs 1–3. Startup and host instability prompted some reruns, while several mid-run Round Robin and Least Connections timeouts were retained. There was no fixed exclusion threshold, and rerun decisions were not uniform. The [report](docs/benchmark-results.md#recorded-discarded-attempts) lists the recorded discarded attempts and identifies gaps in the historical record. The published results were not collected in an interleaved sequence. Each S1–S3 run used 20 virtual users, 60 seconds of warmup and 120 seconds of measurement.

The workstation has a 12th Gen Intel Core i5-1235U (10 cores, 12 logical processors) and approximately 7.7 GiB RAM. The current Docker engine reports 12 CPUs and approximately 3.7 GiB available memory. The exact Docker allocation at benchmark time was not recorded. This is a tight memory budget for the full stack, and memory pressure may have contributed to timeouts and run-to-run variation. No memory-pressure telemetry was captured to establish the cause.

## Grafana dashboard

The provisioned dashboard shows request rate by algorithm and instance, Product latency percentiles, failures, active requests, and the per-instance EWMA latency score.

![PulseRoute Grafana dashboard with live Product request metrics](docs/images/pulseroute-grafana-dashboard.png)

Captured from the local dashboard after a short Product workload. Open the [local Grafana dashboard](http://localhost:3000/d/pulseroute-v1/pulseroute-v1-overview) or view its [provisioned definition](monitoring/grafana/provisioning/dashboards/json/pulseroute.json).

## Architecture

```mermaid
flowchart LR
  Client[Browser / Postman / JMeter] -->|HTTP :8080| Gateway[API Gateway and custom load balancer]
  Gateway -->|instance list| Eureka[Eureka Registry :8761]
  Gateway -->|custom strategy selects one| Product[Product Service x3]
  Gateway -->|custom strategy selects one| Inventory[Inventory Service x2]
  Product --> ProductDB[(PostgreSQL product_db)]
  Inventory --> InventoryDB[(PostgreSQL inventory_db)]
  Prometheus[Prometheus :9091] -. scrapes .-> Gateway
  Prometheus -. discovers via .-> Eureka
  Grafana[Grafana :3000] --> Prometheus
  Product -. register and heartbeat .-> Eureka
  Inventory -. register and heartbeat .-> Eureka
```

**Request flow:** the client calls the gateway; the gateway resolves the route through Eureka-backed discovery; PulseRoute's load balancer selects a healthy candidate using the active strategy; the service reads or updates its own database; the gateway returns the response with `X-Request-Id`, `X-Served-By`, and `X-Algorithm` headers and records timing and outcome metrics.

### Design decisions

- A strategy interface keeps selection algorithms independent. The registry switches the active strategy per service at runtime.
- The tracking filter runs at order `10151`, after the reactive load-balancer filter at `10150`, so it can read the selected destination.
- `doFinally` finishes request tracking on completion, error or cancellation and decrements the active count once for that tracked invocation.
- Least Connections and Least Response Time read each score once per selection. This prevents changing scores from leaving an empty candidate set during selection.

## Features and project scope

- Three runtime-switchable strategies: `ROUND_ROBIN`, `LEAST_CONNECTIONS`, and `LEAST_RESPONSE_TIME` (EWMA, alpha 0.3).
- Per-instance in-flight counts, request/failure counters, average/P95 samples, EWMA latency, exclusion cooldown, and serialized trial recovery.
- A bounded retry for GET requests on configured transient 5xx responses.
- Product CRUD, paging, sorting, category filtering, and search; Inventory lookup, atomic reserve/release, and idempotency-key replay protection.
- Flyway-managed PostgreSQL schemas and sample data, Docker Compose replicas, Actuator/Micrometer, Prometheus, and a provisioned Grafana dashboard.
- JMeter scenarios S1-S4 and Maven regression tests, including a Testcontainers integration test against real PostgreSQL.

The included SRS also proposes future work such as Weighted Round Robin, Adaptive balancing, Redis rate limiting, Config Server, Order/Feign/circuit breaker, Kafka, and tracing. Those are **not implemented in this repository**.

## Quick start

Requirements: Docker Desktop with the Linux engine and Docker Compose. Java 21 and Maven are needed to run tests locally.

1. Create local environment settings from the example and replace its development values:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Build and start the default stack:

   ```powershell
   docker compose up --build -d
   docker compose ps
   ```

3. Wait for Product and Inventory instances to register in Eureka. First startup can take a few minutes on a laptop.

| Component | Local URL |
| --- | --- |
| API Gateway | [http://localhost:8080](http://localhost:8080) |
| Eureka | [http://localhost:8761](http://localhost:8761) |
| Prometheus | [http://localhost:9091](http://localhost:9091) |
| Grafana | [http://localhost:3000](http://localhost:3000) |

The default Grafana password is in `.env.example`; replace it in `.env` for local use. Compose uses one PostgreSQL container with separate `product_db` and `inventory_db` databases. Product has three replicas and Inventory has two. Business-service containers listen on internal port 8080 and are reached through the gateway.

## API examples

```powershell
Invoke-RestMethod 'http://localhost:8080/api/products?page=0&size=20'
Invoke-RestMethod 'http://localhost:8080/api/products/search?q=product%202'
Invoke-RestMethod 'http://localhost:8080/api/inventory/42'
```

### Protected load-balancer admin API

The committed value in `.env.example` is explicitly a **development placeholder**. The gateway rejects admin requests while that placeholder is configured. Before using admin endpoints, put a unique value in your untracked `.env` file:

```dotenv
PULSEROUTE_ADMIN_KEYS=replace-with-a-unique-local-secret
```

Restart the gateway after changing the environment. Then send the configured value in the `X-Admin-Key` header:

```powershell
$headers = @{ 'X-Admin-Key' = $env:PULSEROUTE_ADMIN_KEYS }
Invoke-RestMethod 'http://localhost:8080/admin/lb/algorithms' -Headers $headers
Invoke-RestMethod 'http://localhost:8080/admin/lb/PRODUCT-SERVICE/algorithm' `
  -Method Put -Headers $headers -ContentType 'application/json' `
  -Body '{"algorithm":"LEAST_CONNECTIONS"}'
Invoke-RestMethod 'http://localhost:8080/admin/lb/PRODUCT-SERVICE/stats' -Headers $headers
```

Gateway statistics and selected strategy are in memory and local to that gateway process.

## Tests and continuous integration

GitHub Actions runs `mvn --batch-mode --no-transfer-progress test` on pushes and pull requests targeting `main`, using Temurin Java 21 and Maven dependency caching. The Inventory integration test starts PostgreSQL 16 through Testcontainers, runs the real reservation service against it, and checks persisted stock and idempotent replay. The CI Ubuntu runner provides Docker for Testcontainers.

Run the suite locally:

```powershell
mvn test
```

The Testcontainers integration test requires Docker to be running. Focused tests cover Product controller behavior, load-balancer score-read concurrency, and Inventory idempotency.

## JMeter benchmarks

The benchmark scripts require Windows PowerShell. The Docker Compose commands work on Windows, macOS and Linux with Docker Compose installed.

The JMeter plan is `benchmarks/jmeter/products.jmx`. The PowerShell scripts use the JMeter installation in the current user's Downloads folder by default; pass `-JMeterPath` to override it. Generated JTL files and HTML dashboards are written under `benchmarks/results/jmeter/` and are intentionally git-ignored. Use the SRS sample sizes below for reportable runs; the ten-second example is only a smoke check.

### S1: baseline Product list

```powershell
.\benchmarks\run-jmeter.ps1 -Scenario S1 -Runs 3 -Vus 20 -WarmupSeconds 60 -DurationSeconds 120
```

### S2: mixed list, search, and detail workload

```powershell
.\benchmarks\run-jmeter.ps1 -Scenario S2 -Runs 3 -Vus 20 -WarmupSeconds 60 -DurationSeconds 120
```

### S3: 500 ms latency on one Product instance

Start the chaos overlay, then run the benchmark. The script resets chaos latency after each run.

```powershell
docker compose -f docker-compose.yml -f docker-compose.chaos.yml up --build -d
.\benchmarks\run-jmeter.ps1 -Scenario S3 -ChaosUrl 'http://localhost:18081' -LatencyMs 500 -Runs 3 -Vus 20 -WarmupSeconds 60 -DurationSeconds 120
```

### S4: stop and restart one Product instance

```powershell
.\benchmarks\run-jmeter-crash.ps1 -Vus 30 -CrashAfterSeconds 30 -DownSeconds 10
docker compose up -d --remove-orphans
```

## Repository map

| Path | Contents |
| --- | --- |
| `api-gateway/` | Gateway routes, strategy/admin wiring, tracking filter, and metrics. |
| `pulseroute-lb/` | Strategy interface, algorithms, custom Spring Cloud LoadBalancer, and stats. |
| `discovery-server/` | Eureka server. |
| `product-service/` | Product API, schema migrations, and controller tests. |
| `inventory-service/` | Inventory and reservation APIs, migrations, unit tests, and PostgreSQL integration test. |
| `monitoring/` | Prometheus config and Grafana dashboard provisioning. |
| `benchmarks/` | JMeter plan, k6 plan, and PowerShell runners. |
| `docs/` | Full benchmark results and dependency/design notes. |
| `.github/workflows/maven.yml` | Java 21 Maven test workflow. |

## Design notes and limitations

The resolved versions and design tradeoffs are documented in [docs/dependency-plan.md](docs/dependency-plan.md). Eureka supplies a periodically refreshed registry view; request-level failure tracking helps handle stale or unhealthy instances. Gateway statistics are process-local. The local Compose setup and benchmark runs are for learning and evaluation, not a production SLA. Review [docs/benchmark-results.md](docs/benchmark-results.md) for per-run values and timeouts before drawing performance conclusions.

`.env` and other `.env.*` files are ignored by Git; `.env.example` remains tracked as a template. The committed admin key is a placeholder and is rejected by the gateway. Never put real credentials in the repository.
