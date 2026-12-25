-- ADR 0032: a hoodie worn as a top, and what a user changes about a trip's suggested outfits.
-- Only widens a check and adds columns with defaults, so existing clothes and trips keep working unchanged.
ALTER TABLE clothing_items
    DROP CONSTRAINT ck_clothing_items__clothing_type,
    ADD CONSTRAINT ck_clothing_items__clothing_type CHECK (clothing_type IS NULL
        OR (category = 'TOP' AND clothing_type IN (
            'CASUAL_TEE', 'CROP_TOP', 'FITTED_TOP', 'SHORT_KURTI', 'LONG_KURTI', 'KURTA', 'HOODIE', 'OTHER_TOP'))
        OR (category = 'OUTERWEAR' AND clothing_type IN (
            'JACKET', 'BLAZER', 'PULLOVER', 'SWEATER_HOODIE', 'COAT'))
        OR (category = 'ACCESSORY' AND clothing_type IN (
            'EARRINGS', 'BRACELET', 'RING', 'NECKLACE', 'OTHER_JEWELLERY', 'BAG', 'SCARF', 'CAP', 'GLOVES',
            'OTHER_ACCESSORY')));

-- Both outfit columns map a date to clothing item IDs. packed_outfits is set while the suitcase is packed.
ALTER TABLE trips
    ADD COLUMN chosen_outfits jsonb  NOT NULL DEFAULT '{}',
    ADD COLUMN left_out_ids   uuid[] NOT NULL DEFAULT '{}',
    ADD COLUMN packed_outfits jsonb,
    ADD CONSTRAINT ck_trips__chosen_outfits CHECK (jsonb_typeof(chosen_outfits) = 'object'),
    ADD CONSTRAINT ck_trips__left_out_ids CHECK (cardinality(left_out_ids) <= 500),
    ADD CONSTRAINT ck_trips__packed_outfits CHECK (jsonb_typeof(packed_outfits) = 'object');
