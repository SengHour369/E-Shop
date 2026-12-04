import pytest
from app.services.live_reads import extract_live_read
from app.services.product_search import extract_product_search
from tests.support import tool

@pytest.mark.parametrize('message,intent',[
 ('Show all available products.','PRODUCT_LIST'),
 ('តើមានផលិតផលអ្វីខ្លះ?','PRODUCT_LIST'),
 ('Show product names, descriptions, and prices.','PRODUCT_LIST'),
 ('Show brands','CATALOG_METADATA'),
 ('Show promotions','ADMIN_PROMOTION_LIST'),
 ('Show refunds','ADMIN_REFUNDS'),
 ('Has my payment been verified?','MY_PAYMENTS'),
 ('Show my orders and payments','MY_COMMERCE_OVERVIEW'),
 ('Show the actual health of all microservices.','ADMIN_SERVICE_STATUS'),
])
def test_exact_live_questions(message,intent):
 assert extract_live_read(message,[tool(intent,'Live read')])==(intent,{})
 assert extract_live_read(message,[]) is None

@pytest.mark.parametrize('message',['show users','show categories','show brands','show the actual health of all microservices','show payments'])
def test_business_requests_do_not_become_product_keywords(message):
 assert extract_product_search(message) is None

def test_product_pagination_preserves_page():
 assert extract_live_read('show products page 2',[tool('PRODUCT_LIST','Browse',page='integer')])==('PRODUCT_LIST',{'page':2})
