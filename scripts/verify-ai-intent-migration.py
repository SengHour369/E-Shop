#!/usr/bin/env python3
"""Check every Java AI intent against a real disposable PostgreSQL constraint."""
import pathlib
import re
import subprocess
import time
import uuid

root = pathlib.Path(__file__).resolve().parents[1]
name = 'eshop-ai-intents-test-' + uuid.uuid4().hex[:8]
def command(args, payload=None):
    result = subprocess.run(args, input=payload, capture_output=True)
    if result.returncode:
        raise RuntimeError(result.stderr.decode()[-1500:])
    return result.stdout

def sql(statement):
    return command(['docker', 'exec', '-i', name, 'psql', '-U', 'intent_test', '-d', 'intent_test', '-v', 'ON_ERROR_STOP=1', '-q'], statement.encode())

try:
    command(['docker', 'run', '--rm', '-d', '--name', name, '--network', 'none', '-e', 'POSTGRES_HOST_AUTH_METHOD=trust', '-e', 'POSTGRES_USER=intent_test', 'postgres:18'])
    for _ in range(60):
        if subprocess.run(['docker', 'exec', name, 'pg_isready', '-h', '127.0.0.1', '-U', 'intent_test'], capture_output=True).returncode == 0:
            break
        time.sleep(.25)
    else:
        raise RuntimeError('PostgreSQL did not start')
    sql("CREATE TABLE ai_executions (intent varchar(40) CONSTRAINT ai_executions_intent_check CHECK(intent IN ('PRODUCT_GET'))); INSERT INTO ai_executions VALUES ('PRODUCT_GET');")
    migration = (root / 'ai-service/src/main/resources/db/upgrade/20261025_ai_live_read_intents.sql').read_text()
    sql(migration)
    sql(migration)
    source = (root / 'ai-service/src/main/java/com/example/eshop/ai/enums/AiIntent.java').read_text().split('public enum AiIntent {', 1)[1]
    intents = re.findall(r'\b[A-Z][A-Z_]+\b', source)
    for intent in intents:
        sql("INSERT INTO ai_executions VALUES ('" + intent + "');")
    count = sql('SELECT count(*) FROM ai_executions;').decode()
    assert str(len(intents) + 1) in count, 'Existing execution was not preserved'
    rejected = subprocess.run(['docker', 'exec', name, 'psql', '-U', 'intent_test', '-d', 'intent_test', '-v', 'ON_ERROR_STOP=1', '-c', "INSERT INTO ai_executions VALUES ('UNREGISTERED_TOOL');"], capture_output=True)
    assert rejected.returncode != 0, 'Unknown intent accepted'
    print(f'PASSED: {len(intents)} Java intents persist; existing row preserved; migration repeatable; unknown intent rejected')
finally:
    subprocess.run(['docker', 'rm', '-f', name], capture_output=True)
