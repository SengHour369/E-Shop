> Historical investigation notes. See [the full live integration report](ai-live-data-integration-report.md) for the latest deployed behavior, evidence and remaining limitations.

# AI service access fixes — 2026-10-25

## Findings and changes

- `ADMIN_SERVICE_STATUS` previously called `/api/v1/admin/monitor`, which reports only the admin scheduler/database maintenance tick. It did not inspect other services. The tool now calls `/api/v1/admin/monitor/services` through the existing JWT-forwarding Feign client.
- The new admin endpoint requires staff authorization at both HTTP and service layers. It discovers actual application instances and probes `/actuator/health` with bounded connection/request timeouts. The caller JWT is forwarded to protected health endpoints. No caller-supplied URL or database credentials are accepted. Missing discovery registration is `UNKNOWN`; failed instance probes are `DOWN`; mixed probe results are `DEGRADED`. Only successful HTTP health responses containing `UP` count as healthy.
- Exact routing recognized only two admin-monitor phrases. Added explicit service-list, service-health and AI-tool-list requests in English and Khmer; shortcuts still require the corresponding tool to be present in the permission-filtered catalog.
- Chat presentation previously gave generic text for tool and service results. It now includes actual tool names/descriptions/permissions and service names/status/descriptions/diagnostics. Voice minimization preserves health timestamps and enabled flags.
- `ADMIN_TOOL_LIST` already uses the existing registry and live permissions. No registry/authorization failure was reproduced in the focused tests. Its results now also expose the registered enabled flag; this is configuration availability, not a guarantee of downstream connectivity.

## Architecture and scope

Catalog owns inventory; order-service owns returns. There is no separate inventory, return or config-server Maven module in this checkout. Discovery-server does not register itself with Eureka. The new endpoint reports registered application services plus the expected application modules; it does not claim to probe an unregistered discovery/config server. Existing catalog, order, payment, user, notification and audit reads continue through registered service clients and their domain authorization. No arbitrary SQL, unrestricted database read, filesystem read or new write capability was introduced.

## Verification

- `ServiceHealthServiceTest`: real local HTTP health server, successful health, failed HTTP health, missing registration and authorization denial before discovery.
- `AdminAiServiceAccessTest`: registry discovery, live permission revocation, customer isolation, fixed tool metadata, JWT forwarding.
- `AdminReadPresentationTest`: service name, actual status and error diagnostic in the answer.
- `AiOrchestrationTest`: existing HTTP/security and orchestration regression suite (H2 execution/audit persistence and mocked domain clients).
- `ai-inference/tests/test_admin_behavior.py`: 23 passed, including English and Khmer service requests and unsupported/write-request rejection.

Run Java checks using JDK 17:

```sh
mvn -pl admin-service,ai-service -am test -Dtest=ServiceHealthServiceTest,AdminAiServiceAccessTest,AdminReadPresentationTest,AiOrchestrationTest -Dsurefire.failIfNoSpecifiedTests=false
```

Live PostgreSQL/domain-service reads and deployed gateway connectivity still require runtime verification with an authorized account. These tests do not prove every production service or database is reachable. Deploy/restart admin-service, ai-service and ai-inference together for the new endpoint and routing changes to take effect.

Live unauthenticated probes: admin-service, api-gateway and discovery-server returned HTTP 200 UP; auth, catalog, order, payment and notification returned HTTP 401 (health requires JWT); ai-service port 8085 was unreachable. The new probes forward the caller JWT; authorized deployed health and database reads remain unverified.

## Live voice investigation

The real PostgreSQL `ai_executions_intent_check` contained an old intent list. It rejected `ADMIN_TOOL_LIST`, `ADMIN_SERVICE_STATUS`, and other newer voice operations. HTTP tests against the running gateway reproduced HTTP 409 before the migration; the same operations returned HTTP 200 afterward, including 42 authorized tools. The H2 regression suite did not reproduce this PostgreSQL schema drift.

Applied `20261025_ai_execution_intents.sql` to the local AI database without deleting records. `scripts/verify-ai-intent-migration.py` verifies all 49 current Java intents against disposable PostgreSQL, preserves a pre-existing row, applies the migration twice, and rejects unknown intents.

Voice model responses now include the safe execution message and error code, alongside minimized data. `LiveVoiceControllerTest` checks that actual product names/descriptions survive voice response minimization while private contact data is removed.

Correction: no host port 8085 is expected. AI is intentionally exposed through the gateway from Docker; absence of that host listener does not mean the service is unavailable.

Deployment limitation: rebuilding/recreating the AI containers did not preserve their runtime-only Gemini API key because `.env.local` has no saved key. The user supplied a replacement key; it was saved to ignored, mode-0600 `.env.local` and both AI containers were restarted. Live call verification follows below. Backend tool reads do not require a Gemini key.

### Verified deployed call tool path

After restoring Gemini configuration, an authenticated ADMIN voice session was created successfully (HTTP 200, real Google token provisioning). Through `/api/ai/voice/sessions/{id}/tools`:

- `admin_tool_list`: HTTP 200 SUCCESS, 42 tools.
- `search_products` with `Astronaut`: HTTP 200 SUCCESS, real catalog name `Astronaut Explorer Figure` present inside `modelResult.data` returned to the call bridge.
- `admin_service_status`: HTTP 200 SUCCESS, eight service rows.

The verification session was ended afterward. Evidence: `.local/test-reports/ai-call-live-reads.json`. No token or key is saved in that report. This verifies the deployed voice backend tool path and provider token issuance, not microphone input, model tool selection, or audible playback.

Remaining health limitation: auth/catalog/order/payment/notification return HTTP 500 for `/actuator/health` with the caller JWT; these modules lack the actuator dependency in this checkout. Their business-data APIs can still succeed (catalog search was verified). The monitor's failed health probe should not be interpreted as proof those business APIs are down. Full health coverage needs health endpoints in those modules.

Focused voice regression tests: 13 `LiveVoiceControllerTest` plus 4 `AdminAiServiceAccessTest`, all passed. PostgreSQL migration verification: all 49 intents passed.
