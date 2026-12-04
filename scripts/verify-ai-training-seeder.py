#!/usr/bin/env python3
"""Verify seed classes against disposable PostgreSQL; never touches the live database."""
import os, pathlib, subprocess, time, uuid
root=pathlib.Path(__file__).resolve().parents[1]
name='eshop-seed-test-'+uuid.uuid4().hex[:8]
def run(args, **kw):
 return subprocess.run(args, check=True, **kw)
try:
 run(['docker','run','--rm','-d','--name',name,'-p','127.0.0.1::5432','-e','POSTGRES_HOST_AUTH_METHOD=trust','-e','POSTGRES_USER=seed_test','postgres:18'],stdout=subprocess.DEVNULL)
 for _ in range(100):
  if subprocess.run(['docker','exec',name,'pg_isready','-h','127.0.0.1','-U','seed_test'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL).returncode==0: break
  time.sleep(.2)
 for file in ['20261011_ai_training.sql','20261012_ai_training_seed_progress.sql','20261025_ai_training_100m.sql','20261025_ai_training_100m.sql']:
  run(['docker','exec','-i',name,'psql','-h','127.0.0.1','-U','seed_test','-v','ON_ERROR_STOP=1','-q'], input=(root/'ai-service/src/main/resources/db/upgrade'/file).read_bytes(),stdout=subprocess.DEVNULL)
 env=dict(os.environ,JAVA_HOME='/usr/lib/jvm/java-17-openjdk-amd64',AI_TRAINING_TEST_URL='jdbc:postgresql://'+subprocess.check_output(['docker','port',name,'5432']).decode().strip()+'/seed_test',AI_TRAINING_TEST_USERNAME='seed_test',AI_TRAINING_TEST_PASSWORD='')
 env['PATH']=env['JAVA_HOME']+'/bin:'+env['PATH']
 run(['mvn','-q','-pl','ai-service','-am','-Dtest=AiTrainingScaleTest,AiTrainingSeedDataTest,AiTrainingDataSeederPostgresTest','-Dsurefire.failIfNoSpecifiedTests=false','test'],env=env,cwd=root)
finally:
 subprocess.run(['docker','rm','-f',name],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
