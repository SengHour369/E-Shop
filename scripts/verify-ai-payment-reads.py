#!/usr/bin/env python3
"""Read-only ownership, provider-verification and existing QR comparisons. No QR creation/verification POST."""
import json,os,pathlib,time,urllib.request,urllib.error,uuid
base=os.environ.get('ESHOP_TEST_BASE','http://localhost:8080');token=None

def request(port,path,body=None):
 url=(base if port==8080 else 'http://localhost:'+str(port))+path
 headers={'Content-Type':'application/json','Idempotency-Key':str(uuid.uuid4())}
 if token:headers['Authorization']='Bearer '+token
 try:
  with urllib.request.urlopen(urllib.request.Request(url,data=None if body is None else json.dumps(body).encode(),headers=headers),timeout=40) as response:return response.status,json.load(response)
 except urllib.error.HTTPError as error:
  try:return error.code,json.load(error)
  except:return error.code,{}
report={'checks':[],'requestor':'ADMIN'}
def check(name,passed,**details):report['checks'].append({'check':name,'passed':bool(passed),**details})
try:
 _,login=request(8080,'/api/v1/public/email/username/login',{'CriteriaValue':os.environ['ESHOP_TEST_ADMIN_USERNAME'],'Password':os.environ['ESHOP_TEST_ADMIN_PASSWORD']});token=login['access_token']
 sc,payments=request(8084,'/internal/ai/payments/mine')
 tc,t=request(8080,'/api/ai/tools/MY_PAYMENTS',{})
 time.sleep(3.4)
 cc,c=request(8080,'/api/ai/admin/chat',{'message':'Has my payment been verified?','language':'en'})
 check('payment verification fields match service/tool/chat',sc==tc==cc==200 and payments==t.get('data')==c.get('result',{}).get('data') and all(isinstance(p.get('verified'),bool) for p in payments),records=len(payments))
 report['providerVerification']=[{'paymentId':p['id'],'historyStatus':p['status'],'verified':p['verified']} for p in payments]
 _,all_payments=request(8084,'/internal/ai/payments/admin')
 foreign=next((p for p in all_payments if p['id'] not in {p['id'] for p in payments}),None)
 if foreign:
  time.sleep(3.4);code,result=request(8080,'/api/ai/tools/MY_PAYMENT_STATUS',{'id':foreign['id']})
  check('owned payment tool rejects another account payment',code!=200 and 'HTTP 404' in result.get('message',''),http=code)
 _,mine=request(8083,'/internal/ai/orders');_,all_orders=request(8083,'/internal/ai/orders/admin')
 foreign=next((o for o in all_orders if o['id'] not in {o['id'] for o in mine}),None)
 if foreign:
  time.sleep(3.4);code,result=request(8080,'/api/ai/tools/ORDER_GET',{'orderNumber':foreign['orderNumber']})
  check('owned order tool rejects another account order',code!=200 and 'HTTP 404' in result.get('message',''),http=code)
 if payments:
  order=payments[0]['orderId'];qc,qr=request(8084,f'/api/v1/payments/orders/{order}/qr')
  if qc==200:
   time.sleep(3.4);tc,tool=request(8080,'/api/ai/tools/PAYMENT_GET_STATUS',{'orderId':order})
   time.sleep(3.4);cc,chat=request(8080,'/api/ai/admin/chat',{'message':f'Get payment status for order id {order}','language':'en'})
   result=chat.get('result',{})
   check('existing authorized QR/status service/tool/chat equality',tc==cc==200 and qr==tool.get('data')==result.get('data') and result.get('intent')=='PAYMENT_GET_STATUS',toolHttp=tc,chatHttp=cc,intent=result.get('intent'))
  else:report['qrRead']={'http':qc,'verified':False,'reason':'Existing QR read unavailable; no QR was generated'}
 time.sleep(3.4)
 hc,health=request(8080,'/api/ai/tools/ADMIN_SERVICE_STATUS',{})
 report['health']=health.get('data')
 check('live health after Eureka configuration fix',hc==200 and any(r.get('name')=='discovery-server' and r.get('status')=='UP' for r in health.get('data',[])),http=hc)
 _,report['voiceUsage']=request(8080,'/api/ai/voice/usage')
except Exception as error:report['error']=type(error).__name__
report['passed']=bool(report['checks']) and all(c['passed'] for c in report['checks']) and not report.get('error')
pathlib.Path('.local/test-reports/ai-payment-read-comparison.json').write_text(json.dumps(report,indent=2));print(json.dumps(report))
raise SystemExit(0 if report['passed'] else 1)
