# Distributed tracing lab

This is one Maven multi-module repository containing two independently runnable Spring Boot services plus the Kubernetes and OpenTelemetry Collector configuration. The Maven parent at the repository root shares version and Java settings; `order-service` and `greeting-service` are the modules.

The services run in the `nova-intl` Kubernetes namespace:

```text
curl → order-service → greeting-service
           │                 │
           └─ OTLP traces → OpenTelemetry Collector → Jaeger
```

`order-service` is the entry point. It calls `greeting-service` using Spring's auto-configured `RestClient.Builder`. Micrometer Tracing creates HTTP server/client spans and propagates the W3C `traceparent` header. Both services send all spans to the OpenTelemetry Collector using OTLP/HTTP. The Collector keeps every trace marked as an error and samples 10% of other traces, then forwards kept traces to Jaeger.

## Build and deploy

To resume the existing local cluster after it has been stopped:

```sh
docker start uscentral-dev-az-002-control-plane
kubectl get nodes
```

Requirements: Docker Desktop, `kubectl`, and the existing `kind-uscentral-dev-az-002` cluster. Maven is run inside the Docker build, so it does not need to be installed on your Mac.

```sh
# Build both images for the kind node architecture, then load them into kind.
docker build --platform linux/arm64 -f order-service/Dockerfile -t tracing-lab/order-service:1.0 .
docker build --platform linux/arm64 -f greeting-service/Dockerfile -t tracing-lab/greeting-service:1.0 .
kind load docker-image tracing-lab/order-service:1.0 tracing-lab/greeting-service:1.0 --name uscentral-dev-az-002

# Deploy Jaeger, then the Collector. The Collector waits for trace spans
# before deciding what to keep, so it must receive spans before the apps switch.
kubectl apply -n nova-intl -f k8s/jaeger.yaml
kubectl apply -n nova-intl -f k8s/otel-collector.yaml
kubectl rollout status -n nova-intl deployment/jaeger
kubectl rollout status -n nova-intl deployment/otel-collector

# Redirect both services through the Collector. This restarts their pods.
kubectl apply -n nova-intl -f k8s/services.yaml
kubectl rollout status -n nova-intl deployment/greeting-service
kubectl rollout status -n nova-intl deployment/order-service
```

If `kind load` reports a missing cluster, inspect `kind get clusters` and use the name that owns the current context.

## Make and inspect a trace

In terminal 1, expose the demo endpoint:

```sh
kubectl port-forward -n nova-intl service/order-service 18080:8080
```

In terminal 2, make a request:

```sh
curl http://localhost:18080/order/42
# Controlled failure: greeting-service returns HTTP 500.
curl -i 'http://localhost:18080/order/42?name=fail'
```

In terminal 3, open Jaeger:

```sh
kubectl port-forward -n nova-intl service/jaeger 16686:16686
```

Open <http://localhost:16686>, select `order-service`, then click **Find Traces**. Open a trace to see the inbound request, the outbound call to `greeting-service`, and the greeting service's inbound request grouped under one trace ID.

## What to notice

- A **trace** represents the whole request journey. One trace ID ties the work across both services together.
- A **span** represents one timed operation. The browser request, the outgoing HTTP call, and the greeting service's request are separate spans.
- The order service's HTTP client propagates W3C trace context in the `traceparent` header. The greeting service continues the same trace and creates a child span.
- Each app exports every span to the Collector using OTLP. The Collector groups spans by trace ID, waits up to 10 seconds, and applies its rules: keep all traces with an `ERROR` span, plus a random 10% of the rest.
- The Collector sends only selected traces to Jaeger. Jaeger stores them in memory for this lab, so traces disappear if Jaeger restarts.
- Spring sampling is set to 100% so the apps do not discard traces before the Collector can inspect them. The Collector is a single replica here so all spans for a trace reach the same sampler. Tail sampling buffers spans in memory; production systems need adequate capacity and must route each trace consistently to one Collector.
- `?name=fail` is a learning switch that makes the greeting service return HTTP 500, so you can confirm that error traces are retained.

## Useful checks

```sh
kubectl get pods,services -n nova-intl
kubectl logs -n nova-intl deployment/order-service
kubectl logs -n nova-intl deployment/greeting-service
kubectl logs -n nova-intl deployment/otel-collector
```

To remove the lab while keeping the namespace:

```sh
kubectl delete -n nova-intl -f k8s/services.yaml
kubectl delete -n nova-intl -f k8s/otel-collector.yaml
kubectl delete -n nova-intl -f k8s/jaeger.yaml
```

## Next exercise: break propagation

In `order-service/src/main/java/dev/learning/orders/OrderController.java`, change the injected, auto-configured `RestClient.Builder` to `RestClient.create(...)`. Rebuild and redeploy just the order service, make another request, and compare the trace in Jaeger. The automatic client instrumentation and trace propagation depend on Spring's configured builder.
