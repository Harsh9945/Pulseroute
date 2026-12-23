# Dependency plan

Resolved versions observed in the successful Maven build on 2026-12-21. Spring versions are controlled by the root BOM imports; application modules do not override them.

| Component | Resolved version | Used by |
| --- | --- | --- |
| Java | 21 | all modules |
| Spring Boot | 4.2.1 | all modules |
| Spring Cloud release train | 2026.0.1 | all modules |
| Spring Cloud Gateway / Eureka / LoadBalancer | 5.1.1 | gateway, discovery, clients |
| Spring Framework | 7.1.1 | all Spring applications |
| Spring Data JPA | 4.2.1 | Product and Inventory |
| Hibernate ORM | 7.4.18.Final | Product and Inventory |
| Flyway | 12.11.0 | Product and Inventory |
| PostgreSQL JDBC driver | 42.7.15 | Product and Inventory |
| PostgreSQL container | 16-alpine | local Compose |
| Micrometer | 1.18.1 | Gateway metrics |
| Prometheus image | 3.4.1 | monitoring |
| Grafana image | 12.0.1 | monitoring |

The multi-module build imports `spring-boot-dependencies` and `spring-cloud-dependencies` in the parent POM and compiles for Java 21. Spring Boot 4 splits technology auto-configuration into modules, so Flyway uses `spring-boot-starter-flyway` rather than only `flyway-core`.

## Design decisions and tradeoffs

- **Eureka plus client-side selection:** Eureka publishes live instances; the gateway selects an instance with the custom Spring Cloud LoadBalancer. Registry state can be briefly stale, so passive failure tracking and a GET retry cover transient failures.
- **Gateway-local statistics:** active requests and latency are cheap to update and drive Least Connections and Least Response Time. Multiple gateway replicas would have independent views until a shared store is introduced.
- **PostgreSQL per service:** product and inventory data have separate databases on one local PostgreSQL container, which keeps the Compose setup small while preserving service ownership.
- **Local Compose defaults:** one shared executable image runs each application with a different JAR. Product and Inventory are scaled internally and are reached through the gateway.
- **Development credentials:** local defaults are convenient for a workstation and must be replaced before any shared deployment.

## Dependency tree

The versions above are the resolved runtime versions confirmed by Maven dependency resolution and the executable image build. Generate a complete tree for archival with:

```powershell
docker run --rm -v "${PWD}:/workspace" -w /workspace maven:3.9.9-eclipse-temurin-21 mvn -B dependency:tree
```
