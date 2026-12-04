Orderflow: Build, Deploy and Performance Plan
Prepared for Maulik Gondaliya · December 2026 · 4 weeks, one project
1. Where it goes on your resume
Put it in the Projects section, not Experience. Experience is for employment. A personal project listed there misstates where the work happened, and it is exactly the kind of thing that surfaces in background checks and interview follow-ups. Rules to follow:
• Heading: Orderflow: Event-Driven Order and Payment Platform (Personal Project) with a GitHub link, a live demo or dashboard link, and the month/year.
• Place it above the Face Recognition project and trim that one to two bullets.
• Say deployed on a cloud VM and load-tested with synthetic traffic. Do not say production or real users.
• Never reuse code, data, designs or numbers from Roche/LightCycler or HCL. Use synthetic data only.
• Add Kafka, Debezium, OpenTelemetry, Prometheus, Grafana and k6 to Skills only after you have built with them.
Bullet template (replace every bracket with a real measured number):
• Built an event-driven order platform (Java 21, Spring Boot, Kafka, PostgreSQL) using orchestrated sagas and a Debezium transactional outbox; sustained [X] orders/s at SLO with [0] lost or duplicated events across [N] chaos scenarios.
• Deployed to a cloud VM and load-tested with k6 plus OpenTelemetry/Grafana; found and fixed [N] bottlenecks (e.g. [hot-row lock contention]), cutting p99 from [X] ms to [Y] ms and raising throughput [Z]%.
2. Ground rules and assumptions
• Time budget: about 2 h on weekdays and 5-6 h on weekends, roughly 70 hours total. If you have less, use the cut list in section 12.
• Build the straightforward version first and do not pre-optimize. The load tests should find real problems, and you need honest before/after numbers.
• Pin every tool and library version on day 1 and record them in the README.
• The environment is prod-like (real cloud VM, public URL, TLS, monitoring) but traffic is synthetic. Call it that.
• Keep a dated engineering log from day 1. It becomes your README and interview material.
3. Architecture
Services (each is its own Spring Boot app with its own database; all databases live in one Postgres instance to save RAM, which you state in the README):
• order-service: REST API, saga orchestrator, order DB, outbox.
• inventory-service: stock reservation and release.
• payment-service: charges through a simulated provider with configurable latency and failure rate.
• notification-service: pure consumer of order outcomes that writes to a notifications table (stand-in for email). Useful for consumer-scaling tests.
• Infrastructure: Kafka (KRaft mode), Kafka Connect with Debezium, Schema Registry, Postgres, Caddy reverse proxy.
Happy path
1.  POST /orders with an Idempotency-Key header. The order-service saves Order(PENDING) and an outbox row ReserveStock in one DB transaction.
2.  Debezium publishes the outbox row to inventory.commands. The inventory-service reserves stock and writes outbox StockReserved in the same transaction.
3.  The order-service consumes StockReserved, sets STOCK_RESERVED, and writes outbox ChargePayment to payment.commands.
4.  The payment-service charges, writes PaymentCompleted. The order-service sets CONFIRMED and writes OrderConfirmed to order.events. The notification-service consumes it.
Failure paths: insufficient stock sets REJECTED. Payment failure writes ReleaseStock, then the order becomes CANCELLED. No reply within the timeout means a sweeper marks TIMED_OUT and compensates.
Topics (all keyed by orderId so per-order ordering holds; 12 partitions leaves headroom to scale to 12 consumers per group; RF1 because there is one broker, a limitation you document):
Topic
Producer
Consumer
inventory.commands
order-service
inventory-service
inventory.events
inventory-service
order-service
payment.commands
order-service
payment-service
payment.events
payment-service
order-service
order.events
order-service
notification-service
*.retry-N and *.dlq
Spring Kafka retry framework
same services, plus a DLQ viewer
Data model
• order-service: orders(id, customer_id, status, total, idempotency_key UNIQUE, created_at, updated_at, version), order_items, outbox(id, aggregate_id, type, payload, trace_context, created_at), processed_messages(message_id, consumer, PK(message_id, consumer)).
• inventory-service: inventory(sku PK, available, reserved, version), reservations(order_id, sku, qty, status), plus processed_messages.
• payment-service: payments(id, order_id UNIQUE, amount, status, provider_ref), plus processed_messages.
• Indexes to start with: orders(customer_id, created_at DESC) and orders(status, updated_at) for the sweeper.
Consistency rules (the heart of the project)
1.  A state change and its outbox row are written in the same DB transaction. Never publish to Kafka directly from business code.
2.  Every consumer inserts (message_id, consumer) into processed_messages in the same transaction as its business change. A duplicate insert means skip.
3.  Reserve stock with one atomic statement: UPDATE inventory SET available = available - :q, reserved = reserved + :q WHERE sku = :s AND available >= :q, and check the affected row count.
4.  Payments are idempotent through UNIQUE(order_id).
5.  Producers use acks=all and enable.idempotence=true. Consumers commit offsets only after the DB transaction commits.
6.  With Debezium, you can insert and delete the outbox row in the same transaction. The WAL still carries the event and the table never bloats.
4. Tech stack
Area
Choice
Language / framework
Java 21, Spring Boot 3.x, Spring Kafka (@RetryableTopic), Resilience4j
Data
PostgreSQL 16, Flyway migrations, JPA for order queries (so N+1 can show up naturally), JdbcTemplate for the inventory hot path
Messaging
Kafka 3.x (KRaft), Kafka Connect + Debezium Postgres connector with the outbox EventRouter, Avro with Apicurio or Confluent Schema Registry (start with JSON)
Observability
Micrometer, OpenTelemetry Java agent, Prometheus, Grafana, Tempo, Loki, kafka-exporter, postgres_exporter, node_exporter, cAdvisor
Testing
JUnit 5, Testcontainers, Toxiproxy, k6
Delivery
Docker (multi-stage or Jib), GitHub Actions, GHCR, Docker Compose, Caddy, Trivy scan
5. Hosting and deployment
Topology
• VM-A (the system): 4 vCPU, 16 GB RAM, 80 GB+ SSD, Linux. Runs all services, Kafka, Postgres, Debezium and the monitoring stack under Docker Compose. Rough RAM budget: Kafka 1-2 GB, Postgres 2 GB, Debezium 1 GB, four services about 0.5 GB each, Prometheus/Grafana/Tempo/Loki about 2-3 GB.
• VM-B (load generator): 2 vCPU, 4 GB, same region. Runs only k6. Never load-test from the machine under test.
Provider options. AWS EC2 fits your Cloud Practitioner cert, and you can stop instances when idle. Oracle Cloud's Always Free ARM tier is generous but availability varies (build multi-arch images). Hetzner or DigitalOcean offer cheap fixed-price VMs. Prices change, so check current pricing; expect tens of USD per month if left running. Set a billing alert on day 1.
Security baseline: SSH keys only (no passwords), firewall open to 80/443 and SSH from your IP only, Kafka/Postgres/Connect/Prometheus never exposed, Grafana behind auth, secrets in .env or GitHub Secrets (never in git), non-root containers, Dependabot, Trivy in CI.
Pipeline: push → GitHub Actions runs unit and Testcontainers tests → builds images → pushes to GHCR → SSH deploy runs docker compose pull && docker compose up -d with health checks. Roll back by redeploying the previous image tag. Caddy gives automatic HTTPS (use a cheap domain or a free DNS name).
Container settings: set memory and CPU limits per container, -XX:MaxRAMPercentage=70, restart policies and health checks. Document these; they matter in the tests.
Stretch (only if ahead): k3s with Helm and an HPA for the stateless services.
6. Day-by-day plan
Week 1: Foundation (local)
Day
Tasks
Done when
1
Repo, version pinning, Compose with Kafka, Postgres, Schema Registry; Flyway; four Spring Boot skeletons with health endpoints
docker compose up starts everything
2
order-service: POST/GET /orders, Idempotency-Key, persistence, status enum with legal transitions
Unit tests for transitions pass
3
inventory-service: schema, seed endpoint, atomic reserve/release, reservations
100-thread concurrent test never goes negative
4
payment-service: simulator (latency distribution, failure %), UNIQUE(order_id)
Duplicate charge attempt is rejected
5
Kafka wiring, topics with 12 partitions, orchestrator in order-service, happy path (direct produce for now)
End-to-end order reaches CONFIRMED
6
Failure paths: reject, payment fail → compensation, timeout sweeper
One integration test per path
7
Buffer, full E2E test, README skeleton, CI (build + test)
CI is green
Week 2: Reliability
Day
Tasks
Done when
8
Outbox table; add Debezium Connect; EventRouter routing by type
Events appear on topics from the outbox
9
Replace all direct produces with outbox; add trace_context column
Killing the app between commit and publish still delivers the event
10
Idempotent consumers with processed_messages
Publishing one message 5 times changes state once
11
@RetryableTopic with backoff, non-retryable → DLQ, DLQ viewer and replay endpoint
Poison message lands in DLQ without blocking the partition
12
Avro + Schema Registry, BACKWARD compatibility, one schema-evolution test (droppable)
Old and new consumers both work
13
Chaos tests (Testcontainers + Toxiproxy): kill consumer mid-processing, restart Kafka, stop Debezium, inject duplicates and out-of-order events; write reconcile.sql
Invariants (section 8) hold after every scenario
14
notification-service, ADRs 1-3, buffer
Docs updated
Week 3: Deploy, observe, baseline
Day
Tasks
Done when
15
Provision VM-A and VM-B, harden, install Docker, domain + TLS, billing alert
HTTPS responds on your domain
16
CD pipeline to GHCR and SSH deploy; prod Compose with limits and health checks
Smoke test passes through the public URL
17
Micrometer, OTel agent, Prometheus, exporters, Tempo, Loki, provisioned Grafana (dashboards as code in repo)
All targets show UP
18
Dashboards, alerts, SLOs, business metrics (section 7)
One order traced across HTTP → Kafka → DB in a single trace
19
k6 scripts (seed, scenarios, thresholds); run from VM-B; smoke test
Script valid; k6 CPU under 70%
20
Baseline step test to find the knee; save k6 JSON, Grafana snapshots, git SHA
Knee RPS recorded
21
Rest and buffer; write hypotheses about what will break first
Hypotheses written
Week 4: Find, fix, prove
Day
Tasks
Done when
22
Stress, spike and hot-key tests; log evidence for every anomaly
Issue log has entries with evidence
23
Start 3-4 h soak test (run while away); review next day for leaks, lag, disk, vacuum
Soak results saved
24
Scalability tests (1/2/4 instances, 3/6/12 partitions) and failure-under-load tests
Throughput-vs-instances curve plotted
25
Fix top 2-3 issues, one change at a time, with regression test each; re-run same test
Before/after recorded
26
Fix remaining issues; final full-suite run on final git SHA
Reconcile passes; dashboards updated
27
README with Mermaid diagram, results graphs, issue log, ADRs, runbook; 3-minute demo GIF/video
A stranger can run it locally in one command
28
Resume bullets with real numbers, GitHub pin, mock interview (section 13); stop or shrink VMs
Bullets contain no brackets
7. Observability spec
Metrics to collect
• Per service (RED): request rate, errors, duration histograms.
• JVM: heap, GC pause, threads. HikariCP: active, pending, timeouts.
• Kafka: consumer lag per group and partition, producer batch size and request latency, Debezium milliseconds-behind-source.
• Postgres: connections, lock waits, deadlocks, transactions/s, dead tuples, replication slot retained WAL.
• Host and containers: CPU, memory, disk, network, container CPU throttling.
• Business: orders by status, saga end-to-end duration histogram, DLQ depth, stuck (non-terminal) orders.
Starting SLOs (adjust after the baseline, they are targets not facts):
SLO
Target
POST /orders availability
99.9%
POST /orders latency
p99 under 300 ms
Saga completion
p99 under 3 s (given simulated payment latency)
Consumer lag
under 1,000 messages or 5 s
Outbox/Debezium lag
p99 under 1 s
Duplicate charges
exactly 0
Alerts: SLO burn rate, lag rising for 5 min, DLQ depth above 0, retained WAL above 1 GB, disk above 80%, stuck orders for 10 min. Tracing: 100% sampling during tests, about 10% otherwise; trace ID in structured JSON logs.
8. Performance and scalability test plan
Principles
• Use an open model (k6 ramping-arrival-rate) so slow responses cannot hide load.
• Generate load from VM-B. Exclude a 2-3 minute warm-up from results.
• Fixed dataset: for example 10,000 SKUs and 100,000 customers.
• Run each test 3 times and report the median. Record git SHA, config and VM size.
• Change one variable at a time. Save every result in a results/ folder.
• Traffic mix: 85% POST /orders (1-5 items), 10% GET /orders/{id}, 5% GET /orders?customerId=; SKU popularity follows a Zipf distribution; payment simulator 5% failures, p50 100 ms, p99 800 ms.
#
Test
Shape
What you learn
1
Smoke
5 rps for 5 min
Scripts and environment work
2
Step / baseline
Raise rate about 20% every 5 min until an SLO breaks
The knee: max sustainable RPS
3
Load
60-70% of the knee for 30 min
SLOs hold at normal load
4
Stress
Beyond the knee until failure
Does it degrade gracefully and recover?
5
Spike
5x for 2 min
Recovery time and lag drain time
6
Soak
60% of knee for 3-4 h
Leaks, bloat, disk growth, latency drift
7
Hot key
80% of traffic on 1% of SKUs, then a single SKU
Lock contention, p99 behavior
8
Scalability
1/2/4 instances per service; 3/6/12 partitions
Scaling efficiency = T(n) / (n × T(1)); where the bottleneck moves
9
Failure under load
Kill payment-service 2 min; restart Postgres; stop Debezium 3 min; add 200 ms latency to payments; restart Kafka
Zero loss or duplicates; recovery time
10
Correctness audit
Run after every test
Invariants below
Invariants checked by reconcile.sql after every test
1.  Every order reaches a terminal state (CONFIRMED, REJECTED, CANCELLED, TIMED_OUT) within the timeout.
2.  Stock is conserved: initial stock = current available + reserved + units in CONFIRMED orders.
3.  No SKU is ever negative.
4.  At most one payment per order; charged payments equal CONFIRMED orders.
5.  Outbox events published equal events seen on the topics.
Reading results: find the knee, then check each resource with the USE method (utilization, saturation, errors) to see what saturates first. Sanity-check pool sizes with Little's Law: concurrency = throughput × latency. Fix the first bottleneck, re-run, and see what moves next. Useful tools: JFR, async-profiler flame graphs, EXPLAIN (ANALYZE, BUFFERS), pg_stat_statements, pg_locks, kafka-consumer-groups.sh --describe, kafka-producer-perf-test, and vmstat/iostat/ss.
9. Candidate issues to hunt
These are likely problems, not promises. Report only what you actually measure. If the system never breaks on VM-A, push harder or reduce container CPU limits to find the limit.
Suspected issue
How to confirm
Typical fix
Hot-row lock contention on popular SKUs
Lock waits in pg_stat_activity, p99 spikes in Zipf test
Shard stock into N buckets, shorten transactions, keep the payment call out of the transaction
Connection pool exhaustion
Hikari pending above 0, timeouts, blocked threads
Size pool with Little's Law, shorten transactions
Consumer lag with concurrency below partitions
Per-partition lag, single busy consumer thread
Set concurrency, batch listeners, find slow handler in traces
Rebalance storms
Frequent rebalance logs, sawtooth lag
Cooperative sticky assignor, static membership, tune max.poll.interval.ms and max.poll.records, graceful shutdown
Hot partition
One partition with high lag or bytes
Check key distribution and re-evaluate keys
Debezium lag or WAL retention
Retained WAL growing, disk filling
Alert on slot lag, heartbeat events, tune connector batching, remove outbox rows quickly
Outbox/table bloat and autovacuum
Dead tuples, slowing queries
Insert-and-delete pattern, tune autovacuum, review indexes
N+1 queries on GET /orders?customerId=
Many JDBC spans per request in traces
Fetch join or projection, pagination
Missing or wrong indexes
pg_stat_statements, EXPLAIN ANALYZE
Composite indexes (check write cost)
Thread starvation or blocking calls
Busy Tomcat threads at max, queueing, virtual-thread pinning
Timeouts, bulkheads, tuning
GC pauses or memory growth
GC logs, heap growth in soak, container OOM
Heap sizing, MaxRAMPercentage, fix leaks (JFR)
Container CPU throttling
cAdvisor throttled-periods metric
Raise or remove CPU limits
Retry storm
Retry-topic traffic growing as payments degrade
Backoff with jitter, circuit breaker, retry budget
Stuck orders (saga leaks)
Non-terminal orders past timeout
Sweeper, idempotent compensation, alert
Producer misconfiguration
Tiny batches, high send latency
linger.ms, batch.size, compression
Disk fill (Kafka, Loki, Docker logs)
Disk usage trend
Retention limits, log rotation
10. Fix workflow
For every issue, add an entry to the issue log with: ID, symptom and evidence (graph or trace link), hypothesis, root cause and how you proved it, the change (PR link), before/after metrics from the same test, a regression test, and trade-offs.
• Fix only what you can prove with evidence.
• One change at a time; re-run the same test 3 times.
• Keep failed experiments in the log. They show engineering judgment.
• Add an alert if the issue could recur.
• Prioritize by impact on SLOs divided by effort.
11. Deliverables and definition of done
• Public repo with a README: what and why, Mermaid architecture diagram, one-command local run, how to run tests, how to deploy.
• ADRs: orchestration vs choreography, outbox vs dual write, Debezium vs polling publisher, partition keys, idempotency strategy, RF1 limitation.
• results/ with graphs, k6 outputs and the issue log; runbook (stuck order, DLQ replay, connector restart, slot lag).
• Live URL, a read-only Grafana snapshot link, a demo GIF or video, and a CI badge.
• Meaningful test coverage (do not chase a number).
Numbers to capture for your resume: knee RPS at SLO, p50/p95/p99 before and after fixes, saga end-to-end p99, peak lag and drain time, scaling efficiency, chaos scenarios with zero loss or duplicates, issues fixed, test coverage.
12. If you fall behind
Cut in this order: Avro (use JSON) → notification-service → Loki (use Docker logs) → k3s stretch → shorten soak to 1 h → replace Toxiproxy tests with manual kill tests.
Never cut: the outbox, idempotent consumers, the deployment, the baseline test, and at least one fix with before/after numbers.
Risks: VM out of memory (set limits, drop Loki first); Debezium setup eating time (budget 2 days; fall back to a polling publisher and record it in an ADR); cloud cost (billing alert, stop VMs when idle); load generator saturating before the system (watch k6 CPU); dashboard-building time sink (import community dashboards for JVM, Kafka and Postgres).
13. Interview questions to prepare
1.  Why orchestration over choreography, and when would you switch?
2.  Debezium vs a polling outbox: what happens if the connector is down for 10 minutes?
3.  Show me exactly where a duplicate charge is prevented.
4.  Why partition by orderId, and what happens if you add partitions later?
5.  What was the first bottleneck, how did you prove it, what did you change, and what became the next bottleneck?
6.  Why doesn't throughput scale linearly with instances?
7.  A flash sale hits one SKU. How do you design for it?
8.  You ran a single broker with RF1. What changes for real production (RF3, min.insync.replicas=2, rack awareness)?
9.  How did you choose SLOs and your load model, and what is coordinated omission?
10.  What would break first at 100x the load, and what would you change?
