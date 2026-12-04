#!/usr/bin/env python3
"""Stream the full gzip corpus, validate CRC and counts, write a verification manifest."""
import argparse
import collections
import gzip
import hashlib
import json
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('path', type=Path)
parser.add_argument('--expected', type=int, default=100_000_000)
args = parser.parse_args()
counts = collections.Counter()
first = last = b''
pending = b''
with gzip.open(args.path, 'rb') as stream:
    while chunk := stream.read(8 * 1024 * 1024):
        joined = pending + chunk
        boundary = joined.rfind(b'\n')
        if boundary < 0:
            pending = joined
            continue
        complete, pending = joined[:boundary + 1], joined[boundary + 1:]
        counts['rows'] += complete.count(b'\n')
        for value in (b'en', b'km'):
            counts[value.decode()] += complete.count(b'"language":"' + value + b'"')
        for value in (b'TRAIN', b'VALIDATION', b'TEST'):
            counts[value.decode()] += complete.count(b'"split":"' + value + b'"')
        counts['draft'] += complete.count(b'"review_status":"DRAFT"')
        if not first:
            first = complete.split(b'\n', 1)[0]
        last = complete.rstrip(b'\n').rsplit(b'\n', 1)[-1]
if pending:
    raise ValueError('Export must end in a newline')
if counts['rows'] != args.expected or counts['draft'] != args.expected:
    raise ValueError(f'Unexpected counts: {counts}')
if counts['en'] != args.expected // 2 or counts['km'] != args.expected // 2:
    raise ValueError(f'Unexpected bilingual counts: {counts}')
if sum(counts[key] for key in ('TRAIN', 'VALIDATION', 'TEST')) != args.expected:
    raise ValueError('Split count mismatch')
digest = hashlib.sha256()
with args.path.open('rb') as stream:
    while chunk := stream.read(8 * 1024 * 1024):
        digest.update(chunk)
result = dict(path=str(args.path.resolve()), compressed_bytes=args.path.stat().st_size,
              sha256=digest.hexdigest(), counts=dict(counts), gzip_crc_verified=True,
              first_record=json.loads(first), last_record=json.loads(last),
              model_training_started=False, live_database_modified=False,
              note='Synthetic template combinations; not independent facts or a curated evaluation benchmark.')
manifest = args.path.with_suffix(args.path.suffix + '.manifest.json')
manifest.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
print(json.dumps({key: value for key, value in result.items()
                  if key not in ('first_record', 'last_record')}, indent=2))
