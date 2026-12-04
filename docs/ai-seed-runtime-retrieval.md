# Runtime seed retrieval for E-Shop AI

The running chatbot searches seed examples when it prepares a model-based intent
request or conversational reply. Matching examples are included in a bounded
reference block beside the current user request. This is retrieval at question
time, not model training.

## What is searched

`AiSeedReferenceService` indexes 10,000 canonical English/Khmer product/topic
examples directly from `AiTrainingSeedData`. The 100-million-row export expands
these same answers with styles and request contexts. The runtime index collapses
those repetitions; it does not open or scan the 2.64 GiB gzip file per request.
Changes to the Java seed class require rebuilding/redeploying the AI service.
Arbitrary additions to the compressed export are not automatically indexed.

The local inverted index uses English words and Khmer character trigrams. It
returns up to three distinct response examples and returns none for unmatched
questions. It is lexical retrieval, so unfamiliar paraphrases may not match.
The immutable index is built once on first use, with no live database bulk load.

## Request flow

- `AiInferenceClient` retrieves matching seed references before model-based
  routing. Exact read shortcuts in the inference service continue to use the
  current message and caller's allowed tools.
- `AiConversationService` prioritizes approved database examples, then fills the
  remaining reference slots with code-generated synthetic examples.
- `AiKnowledgeService` searches approved knowledge first. If no approved training
  example matches, it can return code-generated seed guidance with
  `referenceOnly=true`, `sourceVerified=false`, `reviewStatus=DRAFT`, and
  `sources[].type=synthetic_seed`. The registered knowledge tool is also used by
  the existing voice `get_shop_guidance` alias.
- Procedural English/Khmer questions may fall back to seed-backed conversation
  when routing cannot find an operation. Requests for current status, prices,
  counts and verification continue through live tools.
- Exact greetings and existing deterministic help responses do not need a model
  request and can bypass retrieval.

Reference examples are sent as user-context data, not system instructions. The
model instructions forbid treating them as current facts, permissions, successful
operations, or sources of missing IDs/tool parameters. Registry authorization,
JWT/RBAC, ownership, write confirmations, and audit execution remain in place.
No draft database content is automatically approved. Synthetic code examples are
separate from arbitrary user-authored drafts.

## Configuration and diagnostics

`AI_TRAINING_SEED_REFERENCE_ENABLED` defaults to `true`. Set it to `false` and
restart the AI service to disable code-seed references. Existing approved-database
retrieval remains controlled by `AI_TRAINING_RETRIEVAL_ENABLED`.

Metrics: `ai.seed.references.queries` and `ai.seed.references.matches`.
Inference logs include reference counts for `phase=routing` and
`phase=conversation`, without logging reference text or credentials.

## Verification, 26 October 2026

Evidence is saved in `.local/test-reports/ai-seed-chat.json` and
`.local/ai-training/reference-java-tests.log`.

Live tests send actual authenticated chatbot questions through the gateway in
English and Khmer, inspect reference-count logs from running inference, compare
product IDs/names with the direct Catalog API, call the registered knowledge tool,
and verify that database example approval counts do not change.

The inference suite passes 148 tests. Java tests cover bilingual matching,
nonmatches, disabled retrieval, canonical response coverage, actual HTTP reference
payloads, synthetic source labels, procedural-vs-live routing, and existing live
read/presentation behavior. The database-only approved-example test is skipped
when `AI_TRAINING_TEST_URL` is absent; this change does not alter that SQL query.

Live voice audio was not retested for this change. The shared registered knowledge
tool is tested; that alone is not a claim of voice-call verification.

Final results: all 7 live checks passed; 24 focused Java tests passed with 1
optional database test skipped; all 148 inference tests passed. The registered
knowledge tool returned synthetic guidance with DRAFT/unverified source labels.
English and Khmer chatbot calls both returned successful expired-QR guidance,
and both routing and conversation logs recorded three synthetic references.
