import json,pathlib,re,urllib.request,os
username=os.environ['ESHOP_TEST_ADMIN_USERNAME'];password=os.environ['ESHOP_TEST_ADMIN_PASSWORD']
r=urllib.request.Request('http://localhost:8080/api/v1/public/email/username/login',data=json.dumps({'CriteriaValue':username,'Password':password}).encode(),headers={'Content-Type':'application/json'})
with urllib.request.urlopen(r,timeout=10) as response:token=json.load(response)['access_token']
def get(port,path):
 with urllib.request.urlopen(urllib.request.Request(f'http://localhost:{port}'+path,headers={'Authorization':'Bearer '+token}),timeout=15) as response:return json.load(response)
voice=json.loads(pathlib.Path('.local/test-reports/ai-google-live-integration.json').read_text())
spoken=voice['turns'][0]['transcript'];data=get(8082,'/internal/ai/catalog/products?page=1&size=20')['content'];checks=[]
for product in data:
 line=next((line for line in spoken.splitlines() if product['name'] in line),'')
 prices=[s.get('effectivePrice',s.get('basePrice')) for s in product['skus'] if s.get('effectivePrice',s.get('basePrice')) is not None]
 checks.append({'productId':product['id'],'nameMatched':bool(line),'priceRangeMatched':bool(prices) and all(f'{p:.2f}' in line for p in [min(prices),max(prices)])})
spoken=voice['turns'][1]['transcript'];orders=get(8083,'/internal/ai/orders');payments=get(8084,'/internal/ai/payments/mine')
quoted=[]
for order in orders:
 line=next((l for l in spoken.splitlines() if order['orderNumber'] in l),'')
 if line:quoted.append({'orderId':order['id'],'statusMatched':order['status'].lower() in line.lower(),'totalMatched':f"{order['totalAmount']:.2f}" in line})
report={'products':checks,'quotedOrders':quoted,'orderCountMatched':f'{len(orders)} orders' in spoken,'paymentCountMatched':f"{sum(p['status']=='COMPLETED' for p in payments)} completed payment" in spoken,'allMatched':all(x['nameMatched'] and x['priceRangeMatched'] for x in checks) and bool(quoted) and all(x['statusMatched'] and x['totalMatched'] for x in quoted)}
report['allMatched']=report['allMatched'] and report['orderCountMatched'] and report['paymentCountMatched']
pathlib.Path('.local/test-reports/ai-spoken-fact-comparison.json').write_text(json.dumps(report,indent=2));print(json.dumps({'products':len(checks),'quotedOrders':len(quoted),'allMatched':report['allMatched']}))

raise SystemExit(0 if report['allMatched'] else 1)
