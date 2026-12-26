# PulseRoute benchmark results

## Status

### Host constraints and reporting method

The workstation has an Intel Core i5-1235U and approximately 7.7 GiB RAM. The current Docker engine reports approximately 3.7 GiB of memory, a tight budget for the full stack. Memory pressure may have contributed to read timeouts and run-to-run variation. Memory-pressure telemetry and the exact allocation during the original runs were not recorded, so the cause remains unconfirmed.

The runner executes strategies in blocks, with repetitions inside each strategy. Warmups are excluded from measured results for all strategies. Some attempts were repeated after startup or host instability. There was no preregistered exclusion threshold, and the decision to rerun was not applied uniformly. The retained measured Round Robin and Least Connections runs include timeouts. This limits fair causal comparisons between strategies.

### Recorded discarded attempts

The following figures are preserved in the run notes. The runner reused output names on reruns, so original JTL files and complete statistics are not available for every attempt. A dash means the value was not recorded. These attempts are excluded from the main tables.

| Scenario / strategy / attempt | Samples | Errors | Error rate | Reason or outcome |
| --- | ---: | ---: | ---: | --- |
| S1 Least Connections run 1, initial measured attempt | 3,316 | 69 | 2.08% | Repeated after the stack warmed; final run had zero measured errors. |
| S1 Least Response Time, cold-start warmup | 254 | 87 | 34.25% | Stopped during startup timeouts. |
| S3 Least Response Time run 1, initial measured attempt | 637 | 83 | 13.03% | Repeated after startup instability; final run had zero measured errors. |
| S3 Least Response Time run 2, initial warmup | 40 | 40 | 100% | Warmup failed; repeated after Docker restart. |

S1 Least Connections run 2 also had 14 warmup errors, with a clean measured window. The warmup sample count was not recorded. Earlier exploratory runs and interrupted attempts are not fully archived, so this table cannot establish an exhaustive attempt history. A future comparison should retain every attempt under a unique ID, predefine a startup readiness rule, and interleave strategies.

The report includes completed three-run matrices for S1, S2, and S3, plus one S4 crash and recovery run. JMeter ran on the local Docker Desktop workstation with 20 virtual users for S1-S3 and 30 users for S4. Each measured run used a 60 second warmup and a 120 second measurement window, except S4, which used a 90 second window. S3 injected 500 ms latency into one Product instance. S4 stopped one Product instance for 10 seconds and restarted it.

## S1 repeated runs (December 22, 2026)

The configured runner was fixed to use a headless Log4j configuration and longer startup request timeouts. JMeter ran with 20 virtual users, a 60 second warmup, and a 120 second measurement window per run. The table contains the final measured repetitions. JMeter p95 values below are the dashboard's 95th percentile (`pct2ResTime`).

| Algorithm | Run | Requests | Errors | Error rate | Mean latency | p95 latency | Throughput |
|---|---:|---:|---:|---:|---:|---:|---:|
| Round Robin | 1 | 7,161 | 0 | 0.00% | 258 ms | 634 ms | 61.8 req/s |
| Round Robin | 2 | 8,400 | 0 | 0.00% | 182 ms | 490 ms | 76.1 req/s |
| Round Robin | 3 | 7,469 | 15 | 0.20% | 196 ms | 486 ms | 70.8 req/s |
| Least Connections | 1 | 5,748 | 0 | 0.00% | 316 ms | 904 ms | 50.8 req/s |
| Least Connections | 2 | 7,723 | 0 | 0.00% | 245 ms | 670 ms | 65.7 req/s |
| Least Connections | 3 | 5,811 | 34 | 0.59% | 347 ms | 1,025 ms | 49.0 req/s |
| Least Response Time | 1 | 17,110 | 0 | 0.00% | 59 ms | 148 ms | 147.3 req/s |
| Least Response Time | 2 | 24,384 | 0 | 0.00% | 31 ms | 68 ms | 210.0 req/s |
| Least Response Time | 3 | 24,826 | 0 | 0.00% | 32 ms | 64 ms | 212.0 req/s |

The initial Least Connections run 1 attempt had 69 errors, but its repeat after the stack was warm completed with zero measured errors. Run 2 had 14 discarded warmup errors but a clean measured window; run 3 had no warmup errors and 34 measured read timeouts. Round Robin run 3 had 15 measured read timeouts. These were client-side read timeouts near 10 seconds, not application HTTP error responses. All three Least Response Time measured runs completed with zero errors. Raw JTL files and dashboards are under `benchmarks/results/jmeter/`.

## S2 mixed workload

All measured S2 runs completed with zero errors. Each used 20 virtual users, a 60 second warmup, and a 120 second measured window.

| Algorithm | Run | Requests | Errors | Error rate | Mean latency | p95 latency | Throughput |
|---|---:|---:|---:|---:|---:|---:|---:|
| Round Robin | 1 | 10,472 | 0 | 0.00% | 150 ms | 376 ms | 90.4 req/s |
| Round Robin | 2 | 13,467 | 0 | 0.00% | 102 ms | 284 ms | 115.7 req/s |
| Round Robin | 3 | 18,219 | 0 | 0.00% | 54 ms | 125 ms | 156.9 req/s |
| Least Connections | 1 | 17,932 | 0 | 0.00% | 58 ms | 140 ms | 156.3 req/s |
| Least Connections | 2 | 19,093 | 0 | 0.00% | 51 ms | 121 ms | 164.3 req/s |
| Least Connections | 3 | 19,259 | 0 | 0.00% | 50 ms | 111 ms | 164.4 req/s |
| Least Response Time | 1 | 25,095 | 0 | 0.00% | 31 ms | 63 ms | 214.4 req/s |
| Least Response Time | 2 | 20,393 | 0 | 0.00% | 44 ms | 93 ms | 175.7 req/s |
| Least Response Time | 3 | 23,634 | 0 | 0.00% | 35 ms | 77 ms | 203.2 req/s |

## S3 slow Product instance

S3 injected 500 ms latency into Product chaos instance 1. All nine measured runs are now complete. Least Response Time runs 1 and 2 were repeated after initial attempts encountered host startup or warmup failures.

| Algorithm | Run | Requests | Errors | Error rate | Mean latency | p95 latency | Throughput |
|---|---:|---:|---:|---:|---:|---:|---:|
| Round Robin | 1 | 5,748 | 5 | 0.09% | 310 ms | 746 ms | 53.6 req/s |
| Round Robin | 2 | 6,604 | 28 | 0.42% | 289 ms | 644 ms | 56.6 req/s |
| Round Robin | 3 | 8,183 | 0 | 0.00% | 224 ms | 597 ms | 70.5 req/s |
| Least Connections | 1 | 10,824 | 0 | 0.00% | 157 ms | 630 ms | 92.3 req/s |
| Least Connections | 2 | 5,617 | 0 | 0.00% | 286 ms | 1,087 ms | 50.3 req/s |
| Least Connections | 3 | 2,380 | 56 | 2.35% | 762 ms | 3,389 ms | 21.7 req/s |
| Least Response Time | 1 | 16,882 | 0 | 0.00% | 68 ms | 214 ms | 145.3 req/s |
| Least Response Time | 2 | 12,181 | 0 | 0.00% | 121 ms | 324 ms | 105.0 req/s |
| Least Response Time | 3 | 17,046 | 0 | 0.00% | 61 ms | 144 ms | 150.4 req/s |

The first Least Response Time run 1 attempt had 83 timeouts among 637 requests. Its repeat completed with zero errors, as did runs 2 and 3. Startup and host conditions may have influenced the difference. See the discarded-attempt notes above.

## S4 crash and recovery

Round Robin ran with 30 virtual users for 90 seconds. Product chaos instance 2 was stopped after 30 seconds and restarted after 10 seconds. The run completed 3,743 requests with 7 errors (0.19%), 622 ms mean latency, 1,544 ms p95, and 43.3 req/s. The errors were during the interruption/recovery interval.

## Findings and next steps

- The adaptive strategy race was fixed by selecting from one captured set of instance scores. Final S1 and S3 repetitions for both adaptive strategies completed without measured errors; selected Round Robin and Least Connections repetitions still had intermittent read timeouts.
- Load-balancer race regression tests passed: 2 tests, 0 failures, 0 errors, and 0 skipped. Inventory idempotency regression tests also passed: 2 tests, 0 failures, 0 errors, and 0 skipped in the test-enabled Docker Maven build.
- Product controller regression tests passed locally: 6 tests, 0 failures, 0 errors, and 0 skipped. They cover pagination/sorting, category filtering, product creation, duplicate SKU conflict, and missing-product handling.
- All S2 repetitions completed without measured errors. S1 and S3 showed intermittent timeouts in selected Round Robin and Least Connections repetitions, so interpret those runs with the host-stability caveat.
- Per-instance gateway counters confirmed Round Robin distributed the S1 load across all three Product instances.
- S1, S2, and S3 are complete across all three strategies and three repetitions. S4 crash and recovery completed once. Intermittent read timeouts remain in selected S1 and S3 runs; treat these as local workstation measurements.
- Inventory idempotency and Product controller behavior both have automated regression coverage.

## Environment follow-up

After Docker Desktop restarted, all Compose services came up using the existing local images. Eureka registered the service instances; the Product list and Inventory lookup returned HTTP 200 through the gateway. The first Product request returned 503 while services were still registering, then passed after startup completed.
