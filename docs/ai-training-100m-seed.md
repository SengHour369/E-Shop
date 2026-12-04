# E-Shop 100 million example seed class

`AiTrainingSeedData` supports deterministic random access to 100,000,000 synthetic
Khmer/English examples. `AiTrainingDataSeeder` writes bounded, committed batches
and resumes using `ai_training.seed_progress`. Existing records and human reviews
are preserved. The default application seed target remains 100,000.

These are template combinations with repeated answers, not 100 million independent
facts. They are DRAFT, not automatically approved. They do not train model weights,
replace live tool calls, or constitute an independent evaluation dataset. Product
names, prices, inventory, payments, and ownership must come from authorized services.
The added request contexts preserve the original first 10 million examples.

## Offline generation

From the repository root, with JDK 17 installed:

```bash
scripts/export-ai-training-seed.sh 100000000
python3 scripts/verify-ai-training-export.py \
  .local/ai-training/eshop-100000000.jsonl.gz --expected 100000000
```

The exporter uses a 256 MB Java heap, gzip compression, and a temporary `.partial`
file that is renamed only on success. It refuses to overwrite a file and stops
when free disk space drops below 5 GiB. An interrupted export must be restarted
with a new output path or after manually removing its partial file. Database
seeding supports committed-checkpoint resume; the offline single-file export does
not. Generated files are ignored by Git.

The verifier reads the entire gzip stream, checks its CRC, counts lines, languages,
splits and draft markers, parses the first and last records, and hashes the
compressed artifact. The adjacent `.manifest.json` contains actual results.
It does not independently assess every example's semantic quality.

## Database seeding

Apply `20261025_ai_training_100m.sql` after the existing training migrations before
using a target above 10 million. This migration expands the progress constraint;
it does not insert records. Configure:

```text
AI_TRAINING_SEED_ENABLED=true
AI_TRAINING_SEED_TARGET=100000000
AI_TRAINING_SEED_BATCH_SIZE=1000
```

Do not enable this on the current host without additional database capacity.
The existing database is approximately 96 MB with 100,012 examples; this host had
80 GB available before export. Database tables, indexes, and WAL for 100 million
records can exceed that capacity. The compressed offline artifact is substantially
smaller. No live database target was changed for this task.

## Seed-class verification

```bash
python3 scripts/verify-ai-training-seeder.py
```

This starts a disposable PostgreSQL 18 container on a random localhost port,
applies the training schema and expansion migration twice, runs nine Java tests,
and removes the container. It checks generation, bilingual splits, random access,
resumable commits, rollback, preserved approvals, and the 100 million checkpoint
limit. It does not insert 100 million database rows.

## Verified artifact (25 October 2026)

- File: `.local/ai-training/eshop-100000000.jsonl.gz`
- Compressed size: 2,837,152,048 bytes (2.64 GiB).
- Full-stream verification: 100,000,000 newline-terminated records and valid gzip CRC.
- Languages: 50,000,000 English and 50,000,000 Khmer.
- Splits: 80,000,000 TRAIN; 12,000,000 VALIDATION; 8,000,000 TEST.
- Draft markers: 100,000,000.
- SHA-256: `8f5720cbcc21ec6048c0cfa1e1bdd5e899064ebdf5b60deb728080ddf1a24c57`.
- Java verification: 9 tests passed, zero failures/errors/skips, including 3
  actual PostgreSQL seed tests. Migration applied twice in disposable PostgreSQL.
- Evidence: `.local/ai-training/eshop-100000000.jsonl.gz.manifest.json`,
  `.local/ai-training/class-tests.log`, `.local/ai-training/export.log`.
- Live database not bulk seeded; new expansion migration not applied to live DB.
- No model training started. These split labels do not establish an independent
  benchmark because examples share templates and response patterns.

## Runtime retrieval update

The chatbot now retrieves code-seed examples at question time. See
[Runtime seed retrieval](ai-seed-runtime-retrieval.md) for the exact search scope,
source labels, configuration, and actual live-chat verification. The runtime uses
canonical examples from the seed class; it does not scan the large gzip export.
