# E-Shop live AI integration — 25 October 2026

**Certification status: incomplete — live customer credentials have not been supplied.**

This report distinguishes deployed verification from unit tests and unavailable fixtures. It does not certify a customer login or a populated business flow that was not tested.

## Root causes corrected

1. PostgreSQL retained an old `ai_executions_intent_check`. New voice/chat intents failed while saving execution history. Applied the expanding, repeatable migration without removing executions.
2. Four existing AI permission definitions had not been migrated into the live identity database. Applied `20261008_ai_function_permissions.sql`; user/group grants were not modified. Existing `AccountAccessService` still resolves roles and active permission definitions.
3. Generic product extraction swallowed service, category, brand and user requests. Added permission-filtered bilingual live-read routing and stopped those nouns becoming product keywords.
4. Browsing all products required a non-empty search keyword. Added a bounded, paginated catalog endpoint and a registered `PRODUCT_LIST` tool; requests no longer search for the literal words “all products”.
5. Catalog category/subcategory/brand metadata, owned identity, payment history and refund reads lacked registered adapters. Added fixed, authorized service adapters.
6. The orchestrator could only dispatch one operation. Added `READ_BATCH` for up to four independent registered reads, plus the owned commerce overview. Every batch grant/schema is checked before dispatch; writes and recursive batches are rejected. Each source reports its own failure. Cached batch responses recheck child permissions.
7. Admin monitoring only reported a scheduler tick. Added real health probes, forwarded JWTs to protected health endpoints, installed missing Actuator dependencies, and included configured Eureka and AI inference probes. Inventory is in catalog-service; returns/refunds are in order-service. There is no config-server module in this checkout.
8. New browse results initially failed the Redis verified-reference guard. Browse now establishes both verified search IDs and display IDs; the regression is tested against real Redis.
9. Generic chat text hid actual records. The presenter now includes grounded data, concise product names/descriptions/current prices/availability, and pagination. Khmer input receives Khmer live-data text. Existing product cards are reused through the supported `content` envelope; the Angular layout was not replaced.
10. Voice results omitted execution diagnostics. They now carry a safe error code/message alongside minimized data. Existing contact/credential/QR filtering remains in place.

## Added live read capabilities

| Tool | Source | Scope |
|---|---|---|
| `PRODUCT_LIST` | Catalog | Active products; page/size/query; SKU attributes, prices, stock and promotion fields |
| `CATALOG_METADATA` | Catalog | Categories, subcategories, descriptions and registered brand names |
| `MY_PROFILE` | Identity | Current caller's username, roles and live permissions |
| `MY_PAYMENTS` | Payment | Current caller's payment history, transaction reference, method and status |
| `MY_REFUNDS` | Order | Current caller's refund requests and settlement status |
| `ADMIN_REFUNDS` | Order | Refunds subject to `RETURN_VIEW_ALL` |
| `MY_COMMERCE_OVERVIEW` | Order, Payment, Notification | Owned orders/payments/returns/refunds/notifications; per-source outcomes |
| `READ_BATCH` | Existing registry | Up to four authorized read-only tools; no arbitrary URLs or SQL |

Existing product search/detail/SKU/inventory, order, return, payment QR/status, notification, admin report and tool-discovery adapters are retained. Owned order responses now include item quantities and prices. AI audit history can be read without inventing a request ID; an explicit request ID still filters it.

## Data and deployment

Observed database counts before final verification: 12 products, 54 SKUs, 54 inventory rows, 30 categories, 10 subcategories, 30 brand records, 16 orders, 26 order items, 2 payments, 28 notifications, 2 users, zero promotions and zero return requests. These are existing database records, including catalog seed records; production answers are not hardcoded from these counts.

The changed Java services and inference adapter were rebuilt and deployed into the existing Docker stack. Runtime settings were preserved. No customer permission grant, payment, stock adjustment, order creation or refund settlement was performed by this verification.

## Evidence

- `scripts/verify-ai-live-data.py`: direct service -> registered tool -> actual chatbot comparisons, bilingual requests, pagination, multi-service requests, execution persistence, and denial checks. It respects rate limiting and writes no business records.
- `.local/test-reports/ai-live-data-integration.json`: final live assertions and observed health matrix.
- `.local/test-reports/ai-live-database-counts.json`: read-only database counts.
- `scripts/verify-ai-live-call.mjs`: uses the same Google Live SDK and backend tool bridge as Angular; tests actual model tool calls and audio generation, without microphone capture.
- `.local/test-reports/ai-google-live-integration.json`: actual provider results when run.
- `scripts/verify-ai-intent-migration.py`: disposable PostgreSQL accepts every current Java intent, preserves old rows, tolerates repeat application and rejects unknown intent names.
- Java focused regression suite includes authorization, JWT forwarding, fixed tool discovery, write confirmation isolation, multi-service batch validation and actual Redis reference merging.
- Python inference suite: **146 tests passed** (JUnit XML and test output retained).

## Limits requiring explicit verification

- Existing customer credentials were requested through `.env.local` but were not present at the time of the audit. Signed-in customer reads and foreign-account rejection must be run with `ESHOP_TEST_CUSTOMER_USERNAME` and `ESHOP_TEST_CUSTOMER_PASSWORD`; admin-owned reads are not evidence of a customer ownership test.
- Zero live promotions/return requests mean only empty-result behavior can currently be verified for those domains. No synthetic promotional discount, return or refund settlement was presented as a real result.
- QR data remains in the authorized shop UI. An existing owned QR/status record was compared across service, registered tool and chatbot without generating a QR or initiating/confirming a payment.
- Real server/microphone playback is distinct from provider audio generation. A browser microphone conversation is only certified if separately recorded below.
- Independent batched reads are not a distributed transaction; each source is fetched live and may reflect a slightly different instant.

## Confirmed verification results

- **35 live assertions passed, zero failed** in `ai-live-data-integration.json`. These compare the real service response with the registered tool response and the chatbot response, including Khmer catalog browsing, pagination, SKU stock, owned and admin orders/payments/returns/refunds, identity, notifications, metadata, promotions, service health, tool discovery, audit history and multi-service requests. Correct authorization/validation denials count as passed assertions, not successful unauthorized reads.
- **89 focused Java tests passed, zero failures**, including real Redis ownership/reference/quota tests, the existing orchestration/security regression suite, health probes and provider-payment verification logic. This is a focused suite, not a claim that every Maven test in every module ran.
- **146 Python inference tests passed**; evidence is in `ai-inference-tests.xml` and `ai-inference-tests.log`.
- **57 intent values passed real PostgreSQL migration checks**; prior rows were preserved and unknown intent names were rejected.
- **Real Google Live model session passed two turns and generated 90 audio chunks.** The model automatically chose `list_products`, then `get_my_commerce_overview`. Both tool calls returned SUCCESS. The retained spoken transcript's 12 product names and price ranges, plus three quoted order statuses/totals, matched fresh service records (`ai-spoken-fact-comparison.json`). This does not certify microphone capture or browser speaker playback.
- **Conversation follow-ups passed:** “the second product” and “this product” both resolved to the actual second displayed product via `PRODUCT_GET`; see `ai-live-followup.json`.
- **Angular UI observation:** the existing assistant displayed the Khmer live-data heading, total 12 products, page 1/1 and its existing product cards. No Angular layout was replaced. Evidence is `ai-angular-ui-observation.json`; a stable screenshot was not retained.

The main live report lists 53 currently enabled tools. It records 22 distinct automatically selected chat intents, plus separate SKU and conversation-follow-up checks. Registered operations that were not separately exercised are explicitly listed under `unverifiedRegisteredTools`; no claim is made that every write or every alias was run.

### Additional corrections from verification

- Expired **unconnected** voice reservations no longer consume the day's reserved quota after their credential lease has expired. Cleanup is atomic in Redis and preserves connected/used call counts and the one-call concurrency lease. This was verified with real Redis tests; the five-call limit was not raised.
- Health probes now distinguish unavailable/unauthenticated/timed-out health observations (`UNKNOWN`) from an actual service health response declaring `DOWN`. Eureka's probe uses the same bound Eureka client configuration as discovery, instead of an unrelated localhost fallback.
- Payment history now exposes a separate `verified` flag. A COMPLETED history label cannot set it: it requires a SUCCESS transaction for the same customer/order/amount/currency, a verification time and a valid provider hash, matching the existing authoritative payment verification rules. Provider payloads and hashes are not exposed.

## Running the checks again

Set test credentials in the process environment (never paste them into the report):

- `ESHOP_TEST_ADMIN_USERNAME` and `ESHOP_TEST_ADMIN_PASSWORD`
- `ESHOP_TEST_CUSTOMER_USERNAME` and `ESHOP_TEST_CUSTOMER_PASSWORD` for a real non-admin customer

Run `python3 scripts/verify-ai-live-data.py`. It respects the existing rate limit and therefore takes several minutes. `certificationComplete` remains false if customer checks were not run. Then run the conversation and payment checks with `scripts/verify-ai-live-followup.py`, `scripts/verify-ai-payment-reads.py`, and `scripts/verify-ai-spoken-facts.py`.

The optional Google Live check (`node scripts/verify-ai-live-call.mjs`) consumes a real free call through the normal connected acknowledgment. It uses the frontend's installed Google SDK; set `ESHOP_GOOGLE_SDK_PATH` if that package is elsewhere. Do not rerun it when the daily call allowance is exhausted. The saved transcript can be compared with services without opening another call.

## Final deployment snapshot

The final evidence totals **42 successful live assertions, zero failures**: 35 core assertions, two conversation-reference assertions, and five additional payment/ownership/health assertions. See `ai-integration-summary.json`, `ai-payment-read-comparison.json` and `ai-tool-coverage.json`.

**24 distinct chat tools and one additional registered stock-read tool were exercised.** No exercised tool failed its final assertion. Confirmation-protected writes and reads/aliases that were not independently exercised are marked individually in the coverage report; registration is not labeled as successful execution.

The additional payment checks verified the actual `verified` field, an existing authorized QR/status read, and rejection of another account's order and payment through the owner-scoped tools. These negative requests used an ADMIN test token against owner-only APIs; they do not replace the outstanding non-admin customer test. The underlying services returned HTTP 404 for foreign records; the existing AI failure envelope maps that to HTTP 502 with the downstream HTTP 404 diagnostic.

| Service | Latest observed health |
|---|---|
| admin-service | UP |
| ai-inference | UP |
| ai-service | UP |
| api-gateway | UP |
| auth-service | UNKNOWN — Health probe failed: HttpTimeoutException |
| catalog-service | UP |
| discovery-server | UP |
| notification-service | UP |
| order-service | UP |
| payment-service | UP |

Identity data reads succeed despite the auth health-probe timeout. Mail-health failures were observed in auth-service logs; no healthy status is invented for a timed-out probe. Eureka and all other probes in this final snapshot returned UP. There is no separate config-server, inventory-service or return-service module to connect in this architecture.

The final live voice test used the account's remaining normal free call. The observed allowance is **5 used / 5 daily, zero reserved**, resetting at **00:00 on 26 October 2026, Asia/Phnom_Penh**. No used-call counter was cleared and no limit was increased.

Full certification remains **incomplete** because a real non-admin customer login was not provided, populated promotion/return/refund cases are absent, the auth health timeout remains observable, and microphone/speaker capture was not exercised. The final summary deliberately retains `certificationComplete: false`.
