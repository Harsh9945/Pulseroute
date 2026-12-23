# PulseRoute

PulseRoute is a Spring Cloud platform for comparing service discovery and client side load balancing strategies.

## Architecture

```mermaid
flowchart LR
  Client --> Gateway[API Gateway :8080]
  Gateway --> LB[Custom Load Balancer]
  LB --> Eureka[Eureka :8761]
  Eureka --> Products[Product Service x3]
  Eureka --> Inventory[Inventory Service x2]
  Products --> ProductDB[(PostgreSQL product_db)]
  Inventory --> InventoryDB[(PostgreSQL inventory_db)]
  Gateway --> Prometheus[Prometheus :9091]
  Prometheus --> Grafana[Grafana :3000]
```

## Run locally

1. Copy `.env.example` to `.env` and set local passwords.
2. Build and start the stack:

   ```powershell
   docker compose up --build -d
   ```

3. Wait for the Eureka dashboard and all six application instances to finish startup. The business service containers listen internally on port 8080 and are reached through the gateway.

   - Gateway: `http://localhost:8080`
   - Eureka: `http://localhost:8761`
   - Prometheus: `http://localhost:9091`
   - Grafana: `http://localhost:3000` (user `admin`, password from `GRAFANA_ADMIN_PASSWORD`)

## API examples

```powershell
Invoke-RestMethod 'http://localhost:8080/api/products?page=0&size=20'
Invoke-RestMethod 'http://localhost:8080/api/products/search?q=product%202'
Invoke-RestMethod 'http://localhost:8080/api/inventory/42'
```

Runtime algorithm control uses `/admin/lb` and the `X-Admin-Key` header:

```powershell
$headers = @{ 'X-Admin-Key' = 'local-pulseroute-admin-key-change-before-use-2026' }
Invoke-RestMethod 'http://localhost:8080/admin/lb/algorithms' -Headers $headers
Invoke-RestMethod 'http://localhost:8080/admin/lb/PRODUCT-SERVICE/algorithm' -Method Put -Headers $headers -ContentType 'application/json' -Body '{"algorithm":"LEAST_CONNECTIONS"}'
Invoke-RestMethod 'http://localhost:8080/admin/lb/PRODUCT-SERVICE/stats' -Headers $headers
```

The current strategies are `ROUND_ROBIN`, `LEAST_CONNECTIONS`, and `LEAST_RESPONSE_TIME`. Stats are held in gateway memory and are local to that gateway process.

## JMeter benchmarks

The JMeter plan is `benchmarks/jmeter/products.jmx`. The PowerShell runner uses the JMeter installation under the current user’s Downloads folder by default; override `-JMeterPath` if it is installed elsewhere. It uses the project headless logger in `benchmarks/jmeter/log4j2-headless.xml`. Each algorithm/run gets a 60 second warmup and a measured run. JTL data and a JMeter HTML dashboard are written under `benchmarks/results/jmeter/` on D:. On Windows, run PowerShell with Administrator access if JMeter reports denied Java Preferences registry access. The smoke run below is only a runner check; use the SRS sample sizes for reported results.

### S1: baseline

```powershell
.\benchmarks\run-jmeter.ps1 -Scenario S1 -Runs 3 -Vus 20 -WarmupSeconds 60 -DurationSeconds 120
```

Use `-StartRun 2 -Runs 2` to resume a strategy at runs 2 and 3 without overwriting run 1.

### S2: uneven workload

```powershell
.\benchmarks\run-jmeter.ps1 -Scenario S2 -Runs 3 -Vus 20 -WarmupSeconds 60 -DurationSeconds 120
```

S2 mixes product list, search, and detail requests.

### S3: slow instance

Start the chaos overlay so each Product instance has a stable host port, then run:

```powershell
docker compose -f docker-compose.yml -f docker-compose.chaos.yml up --build -d
.\benchmarks\run-jmeter.ps1 -Scenario S3 -ChaosUrl 'http://localhost:18081' -LatencyMs 500 -Runs 3 -Vus 20 -WarmupSeconds 60 -DurationSeconds 120
```

The runner applies 500 ms latency to Product instance 1 and resets its chaos state after each run.

### S4: crash and recovery

With the chaos overlay running, execute:

```powershell
.\benchmarks\run-jmeter-crash.ps1 -Vus 30 -CrashAfterSeconds 30 -DownSeconds 10
```

It stops Product instance 2 during a 90 second load run and restarts it.

For a quick plan check, use `-Runs 1 -Vus 1 -WarmupSeconds 0 -DurationSeconds 10`; do not use smoke-run output in the benchmark report.

## Dependency and design notes

The resolved baseline versions and the V1 design tradeoffs are recorded in [docs/dependency-plan.md](docs/dependency-plan.md). Key choices: Eureka owns discovery, the gateway owns per-request selection, the custom load balancer owns strategy selection and passive instance health, and PostgreSQL databases are separated per service.

## Current runtime note

The core Compose services have been started and manually checked. Prometheus and Grafana are defined in the default Compose file; if Docker Hub image pulls time out, retry `docker compose up -d prometheus grafana` after the images are available.

The default credentials in `.env.example` are for local development only.

The repeated JMeter measurements, including S4 recovery, are recorded in [docs/benchmark-results.md](docs/benchmark-results.md). Regression tests cover the adaptive load-balancer strategies, Inventory idempotency, and Product controller behavior. Several load runs recorded read timeouts on this workstation, so use the per-run results and host-stability notes when interpreting the benchmark.
