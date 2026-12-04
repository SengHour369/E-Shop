-- Add footwear brand options under Shoes using existing brand-logo records.
-- Re-running does not duplicate subcategories or images.
BEGIN;
DO $$
DECLARE
 shoes_id bigint;
 logo record;
 image_id_value bigint;
 added integer := 0;
BEGIN
 SELECT id INTO STRICT shoes_id FROM categories WHERE name='Shoes' AND deleted=false;
 PERFORM id FROM categories WHERE id=shoes_id FOR UPDATE;
 IF (SELECT count(*) FROM brand_logos WHERE name IN ('Nike','Adidas','Puma','New Balance','Under Armour','Converse','Vans','Reebok','ASICS')) <> 9
 THEN RAISE EXCEPTION 'Expected all nine footwear brands'; END IF;
 FOR logo IN SELECT name,url FROM brand_logos WHERE name IN ('Nike','Adidas','Puma','New Balance','Under Armour','Converse','Vans','Reebok','ASICS') ORDER BY id
 LOOP
  IF NOT EXISTS(SELECT 1 FROM sub_categories WHERE category_id=shoes_id AND lower(name)=lower(logo.name) AND (deleted=false OR deleted IS NULL)) THEN
   INSERT INTO images(url_image,created_at) VALUES(logo.url,CURRENT_TIMESTAMP) RETURNING id INTO image_id_value;
   INSERT INTO sub_categories(name,description,status,deleted,category_id,image_id,created_at)
   VALUES(logo.name,logo.name || ' footwear',true,false,shoes_id,image_id_value,CURRENT_TIMESTAMP);
   added := added+1;
  END IF;
 END LOOP;
 RAISE NOTICE 'Added % footwear subcategories to Shoes', added;
END $$;
COMMIT;
