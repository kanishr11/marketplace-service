-- V1 baseline schema
CREATE TABLE app_info (
    key VARCHAR(100) PRIMARY KEY,
    value VARCHAR(255) NOT NULL
);

INSERT INTO app_info (key, value)
VALUES ('schema_version', '1');
