"""Exact live-data questions, limited to the request's authorized catalog."""
import re

def extract_live_read(message, tools):
    command = message.split('\nPrevious backend result references', 1)[0]
    command = re.sub(r'\s+', ' ', command.strip().lower()).rstrip('.!?។៖')
    command = re.sub(r'^please ', '', command)
    reads = {
        'PRODUCT_LIST': ('show all available products', 'show all products', 'list all products', 'show products', 'list products', 'show product names, descriptions, and prices', 'តើមានផលិតផលអ្វីខ្លះ', 'បង្ហាញផលិតផលទាំងអស់'),
        'CATALOG_METADATA': ('show categories', 'list categories', 'show subcategories', 'show brands', 'list brands', 'show categories and brands', 'បង្ហាញប្រភេទផលិតផល', 'បង្ហាញម៉ាក'),
        'MY_REFUNDS': ('show my refunds', 'show my refund status', 'បង្ហាញការសងប្រាក់របស់ខ្ញុំ'),
        'ADMIN_PROMOTION_LIST': ('show promotions', 'list promotions', 'បង្ហាញការបញ្ចុះតម្លៃ'),
        'ADMIN_REFUNDS': ('show refunds', 'list refunds'),
        'MY_PROFILE': ('show my profile', 'show my roles and permissions', 'who am i', 'បង្ហាញគណនីរបស់ខ្ញុំ'),
        'MY_PAYMENTS': ('has my payment been verified', 'show my payments', 'show my payment status', 'តើការទូទាត់របស់ខ្ញុំបានផ្ទៀងផ្ទាត់ហើយឬនៅ'),
        'MY_RETURNS': ('show my return requests', 'show my returns', 'បង្ហាញការស្នើសុំត្រឡប់ទំនិញរបស់ខ្ញុំ'),
        'MY_COMMERCE_OVERVIEW': ('show my orders and payments', 'show my orders, payments, returns and notifications', 'show my commerce overview', 'show my order and payment status', 'បង្ហាញការបញ្ជាទិញ និងការទូទាត់របស់ខ្ញុំ'),
        'ADMIN_AUDIT_LOG': ('show ai execution history', 'show execution history', 'បង្ហាញប្រវត្តិប្រតិបត្តិការ AI'),
        'ADMIN_TOOL_LIST': ('list all registered ai tools', 'list all ai tools'),
        'ADMIN_SERVICE_STATUS': ('show the actual health of all microservices', 'show all microservices', 'show all services and their status'),
    }
    available = {tool.name for tool in tools}
    for name, phrases in reads.items():
        if command in phrases and name in available:
            return name, {}
    if command in ('show products and my orders', 'បង្ហាញផលិតផល និងការបញ្ជាទិញរបស់ខ្ញុំ') and {'READ_BATCH','PRODUCT_LIST','MY_ORDERS'} <= available:
        import json
        return 'READ_BATCH', {'requestsJson': json.dumps([{'tool':'PRODUCT_LIST','parameters':{}},{'tool':'MY_ORDERS','parameters':{}}],separators=(',',':'))}
    page = re.fullmatch(r'(?:show|list) products page ([1-9][0-9]*)', command)
    if page and 'PRODUCT_LIST' in available:
        return 'PRODUCT_LIST', {'page': int(page[1])}
    return None
