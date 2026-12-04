#!/usr/bin/env python3
"""Compare live service -> registered tool -> bilingual chatbot reads. No business writes.
Use ESHOP_TEST_ADMIN_USERNAME/PASSWORD and optional ESHOP_TEST_CUSTOMER_USERNAME/PASSWORD.
Reports contain assertions and counts, not tokens, private contact records or QR payloads.
"""
import argparse,json,os,pathlib,time,uuid
from urllib.request import Request,urlopen
from urllib.error import HTTPError,URLError

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--base',default='http://localhost:8080')
parser.add_argument('--report',default='.local/test-reports/ai-live-data-integration.json')
args=parser.parse_args()
report={'checks':[],'startedAt':time.strftime('%Y-%m-%dT%H:%M:%SZ',time.gmtime())}
last_ai_request = 0.0
def request(base,path,body=None,token=None):
 global last_ai_request
 if path.startswith('/api/ai/'):
  time.sleep(max(0,3.3-(time.monotonic()-last_ai_request))); last_ai_request=time.monotonic()
 headers={'Content-Type':'application/json','Idempotency-Key':str(uuid.uuid4())}
 if token:headers['Authorization']='Bearer '+token
 try:
  with urlopen(Request(base+path,data=None if body is None else json.dumps(body).encode(),headers=headers),timeout=65) as response:return response.status,json.load(response)
 except HTTPError as error:
  try:return error.code,json.load(error)
  except ValueError:return error.code,{}
 except (URLError,TimeoutError):return 0,{}
def check(name,passed,**details):
 report['checks'].append({'check':name,'passed':bool(passed),**details});print(('PASS ' if passed else 'FAIL ')+name,flush=True)
def clean(value):
 if isinstance(value,list):return [clean(x) for x in value]
 if isinstance(value,dict):return {k:clean(v) for k,v in value.items() if k not in ('requestId','traceId','timestamp','checkedAt')}
 return value
def login(prefix):
 username=os.environ.get(prefix+'_USERNAME');password=os.environ.get(prefix+'_PASSWORD')
 if not username or not password:return None
 code,body=request(args.base,'/api/v1/public/email/username/login',{'CriteriaValue':username,'Password':password})
 check(prefix+' login',code==200 and bool(body.get('access_token')),http=code)
 return body.get('access_token')
try:
 admin=login('ESHOP_TEST_ADMIN');assert admin,'Admin test credentials required'
 cases=[
 ('catalog browse',8082,'/internal/ai/catalog/products?page=1&size=20','PRODUCT_LIST',{},'Show all available products.'),
 ('catalog Khmer browse',8082,'/internal/ai/catalog/products?page=1&size=20','PRODUCT_LIST',{},'តើមានផលិតផលអ្វីខ្លះ?'),
 ('catalog descriptions prices',8082,'/internal/ai/catalog/products?page=1&size=20','PRODUCT_LIST',{},'Show product names, descriptions, and prices.'),
 ('catalog metadata',8082,'/internal/ai/catalog/metadata','CATALOG_METADATA',{},'Show categories and brands'),
 ('catalog pagination',8082,'/internal/ai/catalog/products?page=2&size=20','PRODUCT_LIST',{'page':2},'Show products page 2'),
 ('owned orders',8083,'/internal/ai/orders','MY_ORDERS',{},'Show my orders'),
 ('latest order',8083,'/internal/ai/orders/latest','MY_ORDER_STATUS',{},'What is the status of my latest order?'),
 ('owned payments',8084,'/internal/ai/payments/mine','MY_PAYMENTS',{},'Has my payment been verified?'),
 ('owned refunds',8083,'/internal/ai/refunds','MY_REFUNDS',{},'Show my refunds'),
 ('admin promotions',8082,'/api/v1/admin/promotions?page=1&size=20','ADMIN_PROMOTION_LIST',{},'Show promotions'),
 ('admin refunds',8083,'/internal/ai/refunds/admin','ADMIN_REFUNDS',{},'Show refunds'),
 ('Nike stock empty search',8082,'/internal/ai/products?query=Nike%20shoe&inStock=true','PRODUCT_SEARCH',{'query':'Nike shoe','inStock':True},'Which Nike shoes are currently in stock?'),
 ('Khmer iPhone stock',8082,'/internal/ai/products?query=iPhone','PRODUCT_SEARCH',{'query':'iPhone'},'តើ iPhone នៅសល់ប៉ុន្មានក្នុងស្តុក?'),
 ('owned returns',8083,'/internal/ai/returns','MY_RETURNS',{},'Show my return requests.'),
 ('owned notifications',8086,'/api/notifications?page=1&size=20','MY_NOTIFICATIONS',{},'Show my notifications'),
 ('owned identity',8081,'/internal/ai/profile','MY_PROFILE',{},'Show my roles and permissions'),
 ('admin users',8081,'/internal/ai/users','ADMIN_USER_LIST',{},'Show users'),
 ('admin orders',8083,'/internal/ai/orders/admin','ADMIN_ORDER_LIST',{},'Show orders'),
 ('admin payments',8084,'/internal/ai/payments/admin','ADMIN_PAYMENT_LIST',{},'Show payments'),
 ('admin returns',8083,'/internal/ai/returns/admin','ADMIN_RETURN_LIST',{},'Show returns'),
 ('admin low stock',8082,'/internal/ai/inventory/low-stock?threshold=10','INVENTORY_LOW_STOCK',{},'Show low stock'),
 ('health',8087,'/api/v1/admin/monitor/services','ADMIN_SERVICE_STATUS',{},'Show the actual health of all microservices.'),
 ]
 for name,port,path,tool,params,question in cases:
  dc,direct=request('http://localhost:'+str(port),path,token=admin)
  if name=='admin promotions': direct=direct.get('data')
  if name=='health':
   direct=direct.get('data'); report['health']=direct
  tc,tool_result=request(args.base,'/api/ai/tools/'+tool,params,admin)
  cc,chat=request(args.base,'/api/ai/admin/chat',{'message':question,'language':'km' if name=='catalog Khmer browse' else 'en'},admin)
  result=chat.get('result',{})
  direct_clean=clean(direct);tool_clean=clean(tool_result.get('data'));chat_clean=clean(result.get('data'))
  matches = direct_clean==tool_clean==chat_clean
  if name=='health' and all(isinstance(v,list) for v in [direct_clean,tool_clean,chat_clean]):
   matches = {x['name'] for x in direct_clean} == {x['name'] for x in tool_clean} == {x['name'] for x in chat_clean} and all(x.get('status') in ('UP','DOWN','DEGRADED','UNKNOWN') and x.get('checkedAt') for rows in [direct,tool_result.get('data',[]),result.get('data',[])] for x in rows)
   report['healthObservations']={'service':direct,'tool':tool_result.get('data'),'chat':result.get('data')}
   report['health']=result.get('data')
  check(name+' service/tool/chat equality',dc==tc==cc==200 and result.get('intent')==tool and matches,serviceHttp=dc,toolHttp=tc,chatHttp=cc,intent=result.get('intent'),errorCode=result.get('errorCode'))
  if isinstance(direct,list):report['checks'][-1]['records']=len(direct)
  if isinstance(direct,dict) and 'totalElements' in direct:report['checks'][-1]['totalRecords']=direct['totalElements']
  if name=='owned orders' and result.get('executionId'):
   hc,h= request(args.base,'/api/ai/executions/'+result['executionId'],token=admin)
   check('chat execution persisted with correlation ID',hc==200 and bool(result.get('requestId')),http=hc)
  if name=='catalog browse' and isinstance(direct,dict) and direct.get('content'):
   first=direct['content'][0]
   check('chat includes actual product name',first['name'] in result.get('message',''))
   sku=next((s for p in direct['content'] for s in p.get('skus',[])),None)
   if sku:
    sc,stock=request('http://localhost:8082','/internal/ai/skus/'+str(sku['id']),token=admin)
    st,stock_tool=request(args.base,'/api/ai/tools/PRODUCT_STOCK_CHECK',{'skuId':sku['id']},admin)
    check('database-backed SKU inventory',sc==st==200 and clean(stock)==clean(stock_tool.get('data')),skuId=sku['id'])
 for question,tool in [('Show AI execution history','ADMIN_AUDIT_LOG'),('List all registered AI tools.','ADMIN_TOOL_LIST'),('Show my orders and payments','MY_COMMERCE_OVERVIEW'),('Show products and my orders','READ_BATCH')]:
  cc,chat=request(args.base,'/api/ai/admin/chat',{'message':question,'language':'en'},admin);r=chat.get('result',{})
  if tool=='ADMIN_TOOL_LIST' and isinstance(r.get('data'),list): report['registeredTools']=r['data']
  check('chat '+tool,cc==200 and r.get('intent')==tool and r.get('status')=='SUCCESS' and r.get('data') is not None,http=cc,intent=r.get('intent'))
 # Public browsing still works; admin operations remain inaccessible without a JWT.
 for bad,params in [('PRODUCT_LIST',{'page':0}),('PRODUCT_LIST',{'size':51}),('READ_BATCH',{'requestsJson':json.dumps([{'tool':'CART_ADD','parameters':{}}])})]:
  nc,nr=request(args.base,'/api/ai/tools/'+bad,params,admin)
  check('reject invalid or write batch '+bad,nc in (400,403,422),http=nc)
 gc,guest=request(args.base,'/api/ai/chat',{'message':'តើមានផលិតផលអ្វីខ្លះ?','language':'km'})
 _,access=request('http://localhost:8087','/api/v1/storefront/access-settings')
 flags=access.get('data',access)
 guest_allowed=flags.get('guestBrowsing',True)
 check('guest catalog respects storefront access',gc==200 and guest.get('result',{}).get('intent')=='PRODUCT_LIST' if guest_allowed else gc==403,http=gc,guestBrowsing=guest_allowed)
 denied,_=request(args.base,'/api/ai/tools/ADMIN_TOOL_LIST',{})
 check('anonymous admin tool denied',denied in (401,403),http=denied)
 customer=login('ESHOP_TEST_CUSTOMER')
 if customer:
  for tool in ['MY_ORDERS','MY_PAYMENTS','MY_RETURNS','MY_PROFILE','MY_NOTIFICATIONS']:
   code,r=request(args.base,'/api/ai/tools/'+tool,{},customer);check('customer '+tool,code==200 and r.get('status')=='SUCCESS',http=code)
  for tool in ['ADMIN_TOOL_LIST','ADMIN_SERVICE_STATUS','ADMIN_USER_LIST']:
   code,r=request(args.base,'/api/ai/tools/'+tool,{},customer);check('customer denied '+tool,code in (401,403),http=code)
  for question,intent in [('Show my orders, payments, returns and notifications','MY_COMMERCE_OVERVIEW'),('Show my roles and permissions','MY_PROFILE')]:
   code,body=request(args.base,'/api/ai/chat',{'message':question,'language':'en'},customer)
   result=body.get('result',{})
   check('customer chatbot '+intent,code==200 and result.get('intent')==intent and result.get('status')=='SUCCESS',http=code)
  # An admin-owned latest order/payment must not be readable by a different customer.
  code,owned=request('http://localhost:8083','/internal/ai/orders/latest',token=admin)
  if code==200:
   code,r=request(args.base,'/api/ai/tools/ORDER_GET',{'orderNumber':owned['orderNumber']},customer)
   check('foreign order ownership enforced',r.get('status')!='SUCCESS' and ('HTTP 404' in r.get('message','') or 'HTTP 403' in r.get('message','') or code==403),http=code)
  pc,payments=request('http://localhost:8084','/internal/ai/payments/mine',token=admin)
  if pc==200 and payments:
   pc,r=request(args.base,'/api/ai/tools/MY_PAYMENT_STATUS',{'id':payments[0]['id']},customer)
   check('foreign payment ownership enforced',r.get('status')!='SUCCESS' and ('HTTP 404' in r.get('message','') or 'HTTP 403' in r.get('message','') or pc==403),http=pc)
 else:report['customerVerification']='NOT_RUN: customer credentials not configured'
except Exception as error:
 report['failure']=type(error).__name__
finally:
 report['passed']=sum(c['passed'] for c in report['checks']);report['failed']=sum(not c['passed'] for c in report['checks'])
 report['certificationComplete']=not report.get('customerVerification','').startswith('NOT_RUN') and not report.get('failure') and report['failed']==0
 pathlib.Path(args.report).parent.mkdir(parents=True,exist_ok=True)
 pathlib.Path(args.report).write_text(json.dumps(report,ensure_ascii=False,indent=2))
 print('Report:',args.report,'Passed:',report['passed'],'Failed:',report['failed'])
raise SystemExit(1 if report.get('failure') or report['failed'] else 0)
