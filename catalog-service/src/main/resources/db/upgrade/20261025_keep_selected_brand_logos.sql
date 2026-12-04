-- Keep the user-selected 30 brand-logo entries without changing their IDs.
BEGIN;
CREATE TEMP TABLE keep_brand_names(name text) ON COMMIT DROP;
INSERT INTO keep_brand_names VALUES
('Nike'),
('Adidas'),
('Apple'),
('Samsung'),
('Sony'),
('Puma'),
('Zara'),
('Uniqlo'),
('LG'),
('New Balance'),
('Under Armour'),
('Converse'),
('Vans'),
('Reebok'),
('ASICS'),
('H&M'),
('Gucci'),
('Louis Vuitton'),
('Rolex'),
('Casio'),
('Dell'),
('HP'),
('Lenovo'),
('ASUS'),
('Acer'),
('Microsoft'),
('Xiaomi'),
('Huawei'),
('Canon'),
('JBL');
UPDATE brand_logos SET name='H&M',updated_at=CURRENT_TIMESTAMP WHERE name='H and M';
DO $$ BEGIN
 IF (SELECT count(*) FROM brand_logos b JOIN keep_brand_names k ON lower(b.name)=lower(k.name)) <> 30
 THEN RAISE EXCEPTION 'Expected exactly 30 retained brands; rolling back'; END IF;
END $$;
DELETE FROM brand_logos b WHERE NOT EXISTS (SELECT 1 FROM keep_brand_names k WHERE lower(k.name)=lower(b.name));
COMMIT;
