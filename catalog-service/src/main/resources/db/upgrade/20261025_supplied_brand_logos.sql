-- Replace the 30 supplied brand logos by name; preserve database IDs and references.
BEGIN;
CREATE TEMP TABLE supplied_brand_logos(name text,url text) ON COMMIT DROP;
INSERT INTO supplied_brand_logos VALUES
('Nike','https://www.google.com/s2/favicons?domain=nike.com&sz=128'),
('Adidas','https://www.google.com/s2/favicons?domain=adidas.com&sz=128'),
('Apple','https://www.google.com/s2/favicons?domain=apple.com&sz=128'),
('Samsung','https://www.google.com/s2/favicons?domain=samsung.com&sz=128'),
('Sony','https://www.google.com/s2/favicons?domain=sony.com&sz=128'),
('Puma','https://www.google.com/s2/favicons?domain=puma.com&sz=128'),
('Zara','https://www.google.com/s2/favicons?domain=zara.com&sz=128'),
('Uniqlo','https://www.google.com/s2/favicons?domain=uniqlo.com&sz=128'),
('LG','https://www.google.com/s2/favicons?domain=lg.com&sz=128'),
('New Balance','https://www.google.com/s2/favicons?domain=newbalance.com&sz=128'),
('Under Armour','https://www.google.com/s2/favicons?domain=underarmour.com&sz=128'),
('Converse','https://www.google.com/s2/favicons?domain=converse.com&sz=128'),
('Vans','https://www.google.com/s2/favicons?domain=vans.com&sz=128'),
('Reebok','https://www.google.com/s2/favicons?domain=reebok.com&sz=128'),
('ASICS','https://www.google.com/s2/favicons?domain=asics.com&sz=128'),
('H&M','https://www.google.com/s2/favicons?domain=hm.com&sz=128'),
('Gucci','https://www.google.com/s2/favicons?domain=gucci.com&sz=128'),
('Louis Vuitton','https://www.google.com/s2/favicons?domain=louisvuitton.com&sz=128'),
('Rolex','https://www.google.com/s2/favicons?domain=rolex.com&sz=128'),
('Casio','https://www.google.com/s2/favicons?domain=casio.com&sz=128'),
('Dell','https://www.google.com/s2/favicons?domain=dell.com&sz=128'),
('HP','https://www.google.com/s2/favicons?domain=hp.com&sz=128'),
('Lenovo','https://www.google.com/s2/favicons?domain=lenovo.com&sz=128'),
('ASUS','https://www.google.com/s2/favicons?domain=asus.com&sz=128'),
('Acer','https://www.google.com/s2/favicons?domain=acer.com&sz=128'),
('Microsoft','https://www.google.com/s2/favicons?domain=microsoft.com&sz=128'),
('Xiaomi','https://www.google.com/s2/favicons?domain=mi.com&sz=128'),
('Huawei','https://www.google.com/s2/favicons?domain=huawei.com&sz=128'),
('Canon','https://www.google.com/s2/favicons?domain=canon.com&sz=128'),
('JBL','https://www.google.com/s2/favicons?domain=jbl.com&sz=128');
UPDATE brand_logos b SET url=s.url, updated_at=CURRENT_TIMESTAMP
FROM supplied_brand_logos s
WHERE lower(trim(b.name))=lower(s.name)
   OR (s.name='H&M' AND lower(trim(b.name))='h and m');
DO $$ BEGIN
 IF (SELECT count(*) FROM supplied_brand_logos s WHERE EXISTS (
 SELECT 1 FROM brand_logos b WHERE b.url=s.url AND
 (lower(trim(b.name))=lower(s.name) OR (s.name='H&M' AND lower(trim(b.name))='h and m')))) <> 30
 THEN RAISE EXCEPTION 'Expected all 30 supplied brands to match; rolling back'; END IF;
END $$;
COMMIT;
