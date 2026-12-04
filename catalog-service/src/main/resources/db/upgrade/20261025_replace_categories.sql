-- Replace taxonomy and icons with the selected 30 entries, retaining matching IDs.
BEGIN;
CREATE TEMP TABLE supplied_categories(name text, url text) ON COMMIT DROP;
INSERT INTO supplied_categories VALUES
('Electronics','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/monitor.svg'),
('Mobile Phones','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/smartphone.svg'),
('Laptops','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/laptop.svg'),
('Computers','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/pc-case.svg'),
('Fashion','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/shirt.svg'),
('Men''s Clothing','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/shirt.svg'),
('Women''s Clothing','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/shirt.svg'),
('Shoes','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/footprints.svg'),
('Bags & Luggage','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/backpack.svg'),
('Watches','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/watch.svg'),
('Jewelry','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/gem.svg'),
('Beauty & Cosmetics','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/sparkles.svg'),
('Health & Personal Care','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/heart-pulse.svg'),
('Home & Living','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/house.svg'),
('Furniture','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/sofa.svg'),
('Kitchen & Dining','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/cooking-pot.svg'),
('Home Appliances','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/refrigerator.svg'),
('Sports & Fitness','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/dumbbell.svg'),
('Outdoor & Camping','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/tent.svg'),
('Gaming','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/gamepad-2.svg'),
('Books','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/book-open.svg'),
('Toys & Games','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/puzzle.svg'),
('Baby & Kids','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/baby.svg'),
('Food & Groceries','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/shopping-basket.svg'),
('Pet Supplies','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/paw-print.svg'),
('Automotive','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/car.svg'),
('Motorcycle Accessories','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/bike.svg'),
('Cameras & Photography','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/camera.svg'),
('Audio & Headphones','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/headphones.svg'),
('Office & Stationery','https://cdn.jsdelivr.net/npm/lucide-static@0.468.0/icons/briefcase-business.svg');
-- Abort if unexpected linked categories require a mapping decision.
DO $$ BEGIN
 IF EXISTS (SELECT 1 FROM sub_categories s JOIN categories c ON c.id=s.category_id
 WHERE NOT EXISTS (SELECT 1 FROM supplied_categories k WHERE lower(k.name)=lower(c.name)) AND c.name <> 'Action Figures')
 THEN RAISE EXCEPTION 'Unexpected linked category; explicit remapping required'; END IF;
END $$;
INSERT INTO categories(name,description,icon,status,deleted,version,created_at)
SELECT k.name,k.name || ' products',k.url,true,false,0,CURRENT_TIMESTAMP FROM supplied_categories k
WHERE NOT EXISTS(SELECT 1 FROM categories c WHERE lower(c.name)=lower(k.name));
UPDATE categories c SET icon=k.url,status=true,deleted=false,updated_at=CURRENT_TIMESTAMP,version=c.version+1
FROM supplied_categories k WHERE lower(c.name)=lower(k.name);
UPDATE sub_categories SET category_id=(SELECT id FROM categories WHERE name='Toys & Games'),updated_at=CURRENT_TIMESTAMP
WHERE category_id IN (SELECT id FROM categories WHERE name='Action Figures');
DELETE FROM categories c WHERE NOT EXISTS(SELECT 1 FROM supplied_categories k WHERE lower(k.name)=lower(c.name));
UPDATE category_icons c SET url=k.url,updated_at=CURRENT_TIMESTAMP FROM supplied_categories k WHERE lower(c.name)=lower(k.name);
INSERT INTO category_icons(name,url,created_at) SELECT k.name,k.url,CURRENT_TIMESTAMP FROM supplied_categories k
WHERE NOT EXISTS(SELECT 1 FROM category_icons c WHERE lower(c.name)=lower(k.name));
DELETE FROM category_icons c WHERE NOT EXISTS(SELECT 1 FROM supplied_categories k WHERE lower(k.name)=lower(c.name));
DO $$ BEGIN
 IF (SELECT count(*) FROM categories) <> 30 OR (SELECT count(*) FROM category_icons) <> 30
 THEN RAISE EXCEPTION 'Expected 30 categories and 30 icons'; END IF;
END $$;
COMMIT;
