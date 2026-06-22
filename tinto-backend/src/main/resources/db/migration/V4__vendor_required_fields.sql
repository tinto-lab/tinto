-- Make address, country, latitude, longitude mandatory on vendors
ALTER TABLE vendors
    ALTER COLUMN address   SET NOT NULL,
    ALTER COLUMN country   SET NOT NULL,
    ALTER COLUMN latitude  SET NOT NULL,
    ALTER COLUMN longitude SET NOT NULL;
