#!/usr/bin/env python3
"""Verify live ordinal/selected-product references across actual chatbot turns."""
import json,os,pathlib,time,urllib.request,urllib.error
base=os.environ.get('ESHOP_TEST_BASE','http://localhost:8080');token=None

def request(path,body):
 headers={'Content-Type':'application/json'}
 if token:headers['Authorization']='Bearer '+token
 with urllib.request.urlopen(urllib.request.Request(base+path,data=json.dumps(body).encode(),headers=headers),timeout=45) as response:return json.load(response)
report={'checks':[]}
try:
 token=request('/api/v1/public/email/username/login',{'CriteriaValue':os.environ['ESHOP_TEST_ADMIN_USERNAME'],'Password':os.environ['ESHOP_TEST_ADMIN_PASSWORD']})['access_token']
 first=request('/api/ai/admin/chat',{'message':'Show all available products.','language':'en'})
 rows=first['result']['data']['content'];assert len(rows)>1
 expected=rows[1]['id'];conversation=first['conversationId'];time.sleep(3.4)
 second=request('/api/ai/admin/chat',{'message':'Show details for the second product.','conversationId':conversation,'language':'en'})['result']
 report['checks'].append({'check':'ordinal resolves a real displayed product','passed':second['status']=='SUCCESS' and second['data'].get('id')==expected,'intent':second['intent'],'expectedProductId':expected,'actualProductId':second.get('data',{}).get('id')})
 time.sleep(3.4)
 third=request('/api/ai/admin/chat',{'message':'What is the price and stock of this product?','conversationId':conversation,'language':'en'})['result']
 report['checks'].append({'check':'selected product survives the next turn','passed':third['status']=='SUCCESS' and third['data'].get('id')==expected,'intent':third['intent'],'expectedProductId':expected,'actualProductId':third.get('data',{}).get('id')})
except Exception as error:report['error']=type(error).__name__
report['passed']=not report.get('error') and len(report['checks'])==2 and all(c['passed'] for c in report['checks'])
pathlib.Path('.local/test-reports/ai-live-followup.json').write_text(json.dumps(report,indent=2));print(json.dumps(report))
raise SystemExit(0 if report['passed'] else 1)
