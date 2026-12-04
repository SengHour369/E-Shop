#!/usr/bin/env python3
"""Real chatbot requests; credentials must be provided through environment variables."""
import datetime, json, os, pathlib, subprocess, time, uuid, urllib.request, urllib.error

base=os.environ.get('ESHOP_TEST_BASE','http://localhost:8080')
report={'checks':[], 'startedAt':datetime.datetime.now(datetime.timezone.utc).isoformat()}
token=None

def request(path, body=None):
    headers={'Content-Type':'application/json'}
    if token: headers['Authorization']='Bearer '+token
    if '/tools/' in path: headers['Idempotency-Key']=str(uuid.uuid4())
    data=None if body is None else json.dumps(body).encode()
    try:
        with urllib.request.urlopen(urllib.request.Request(path if path.startswith("http") else base+path,data=data,headers=headers),timeout=65) as response:
            return response.status,json.load(response)
    except urllib.error.HTTPError as error:
        return error.code,json.load(error)

def database_counts():
    return subprocess.check_output(['docker','exec','e-shop-ai-db-1','sh','-c',
        'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Atc "SELECT review_status,count(*) FROM ai_training.examples GROUP BY review_status ORDER BY review_status;"']).decode().strip()

try:
    before=database_counts()
    status,login=request('/api/v1/public/email/username/login',{'CriteriaValue':os.environ['ESHOP_TEST_ADMIN_USERNAME'],'Password':os.environ['ESHOP_TEST_ADMIN_PASSWORD']})
    if status!=200: raise RuntimeError('Login failed: '+str(status))
    token=login['access_token']
    for language,message in [
        ('en','The payment QR for wireless headphones has expired. What should I do before trying again?'),
        ('km','QR ទូទាត់សម្រាប់ កាសឥតខ្សែ ផុតកំណត់ហើយ។ តើខ្ញុំគួរធ្វើដូចម្តេច?'),
    ]:
        status,response=request('/api/ai/chat',{'message':message,'language':language})
        result=response.get('result',{})
        report['checks'].append({'check':'seed-backed '+language+' chatbot guidance','http':status,
            'passed':status==200 and result.get('status')=='SUCCESS' and ('QR' in result.get('message','')) and (('expired' in result.get('message','').lower() and ('do not' in result.get('message','').lower() or "don't" in result.get('message','').lower())) if language=='en' else 'កុំបង់ប្រាក់' in result.get('message','')), 
            'response':response})
        time.sleep(3.5)
    status,catalog=request('http://localhost:8082/internal/ai/catalog/products?page=1&size=20')
    report['catalogStatus']=status
    if status!=200: raise RuntimeError('Direct catalog API failed: '+str(status))
    status,chat=request('/api/ai/chat',{'message':'Show all available products.','language':'en'})
    result=chat.get('result',{});rows=result.get('data',{}).get('content',[])
    report['checks'].append({'check':'live catalog still uses PRODUCT_LIST','passed':status==200 and result.get('intent')=='PRODUCT_LIST' and len(rows)>0 and [(r['id'],r['name']) for r in rows]==[(r['id'],r['name']) for r in catalog.get('content',[])],'http':status,'intent':result.get('intent'),'productCount':len(rows)})
    time.sleep(3.5)
    status,guidance=request('/api/ai/tools/KNOWLEDGE_SEARCH', {'query':'The payment QR for wireless headphones has expired.'})
    data=guidance.get('data',{})
    report['checks'].append({'check':'registered knowledge tool reads synthetic seed with honest source labels',
        'passed':status==200 and guidance.get('status')=='SUCCESS' and data.get('reviewStatus')=='DRAFT'
                 and data.get('sourceVerified') is False and data.get('sources',[{}])[0].get('type')=='synthetic_seed',
        'http':status,'response':guidance})
    after=database_counts()
    report['checks'].append({'check':'seed retrieval does not approve or modify database examples','passed':before==after,'before':before,'after':after})
    logs=subprocess.check_output(['docker','logs','--since',report['startedAt'],'e-shop-ai-inference-1'],stderr=subprocess.STDOUT).decode()
    context=[line for line in logs.splitlines() if 'AI reference context phase=' in line]
    report['referenceContextLogs']=context
    report['checks'].append({'check':'running inference received synthetic seed references for routing','passed':any('phase=routing' in line and 'synthetic=0' not in line for line in context)})
    report['checks'].append({'check':'running conversation model received synthetic seed references','passed':any('phase=conversation' in line and 'synthetic=0' not in line for line in context)})
except Exception as error:
    report['error']=type(error).__name__+': '+str(error)
report['passed']=not report.get('error') and all(row['passed'] for row in report['checks'])
path=pathlib.Path('.local/test-reports/ai-seed-chat.json');path.parent.mkdir(exist_ok=True,parents=True)
path.write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
print(json.dumps(report,ensure_ascii=False,indent=2))
raise SystemExit(0 if report['passed'] else 1)
