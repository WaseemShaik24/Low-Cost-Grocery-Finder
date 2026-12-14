CREATE TABLE indian_states (
    id   BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    code VARCHAR(10) NOT NULL UNIQUE
);

CREATE TABLE indian_cities (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    state_id        BIGINT NOT NULL,
    name            VARCHAR(100) NOT NULL,
    default_pincode VARCHAR(10) NOT NULL,
    latitude        DOUBLE NOT NULL,
    longitude       DOUBLE NOT NULL,
    CONSTRAINT uk_state_city UNIQUE (state_id, name),
    CONSTRAINT fk_cities_state FOREIGN KEY (state_id) REFERENCES indian_states(id) ON DELETE CASCADE
);

CREATE TABLE location_caches (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    pincode      VARCHAR(10) NOT NULL UNIQUE,
    state_name   VARCHAR(100),
    city_name    VARCHAR(100),
    latitude     DOUBLE NOT NULL,
    longitude    DOUBLE NOT NULL,
    provider     VARCHAR(50) NOT NULL,
    resolved_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE supported_platforms (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    code             VARCHAR(40) NOT NULL UNIQUE,
    display_name     VARCHAR(80) NOT NULL,
    requires_pincode BOOLEAN NOT NULL DEFAULT FALSE,
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    last_success_at  TIMESTAMP,
    last_error       VARCHAR(255),
    total_requests   BIGINT NOT NULL DEFAULT 0,
    failed_requests  BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE api_sync_logs (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    platform_code     VARCHAR(40) NOT NULL,
    query_text        VARCHAR(200),
    pincode           VARCHAR(10),
    status            VARCHAR(40) NOT NULL,
    http_status       INT,
    result_count      INT NOT NULL DEFAULT 0,
    credits_remaining VARCHAR(40),
    error_message     VARCHAR(255),
    checked_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE users ADD COLUMN preferred_state VARCHAR(100);
ALTER TABLE users ADD COLUMN preferred_city VARCHAR(100);
ALTER TABLE users ADD COLUMN preferred_pincode VARCHAR(10);
ALTER TABLE users ADD COLUMN latitude DOUBLE;
ALTER TABLE users ADD COLUMN longitude DOUBLE;

ALTER TABLE price_history ADD COLUMN state_name VARCHAR(100);
ALTER TABLE price_history ADD COLUMN city_name VARCHAR(100);
ALTER TABLE price_history ADD COLUMN product_url VARCHAR(600);
ALTER TABLE price_history ADD COLUMN eta VARCHAR(60);
ALTER TABLE price_history ADD COLUMN variant VARCHAR(120);

CREATE INDEX idx_api_sync_checked ON api_sync_logs(checked_at);

INSERT INTO supported_platforms (code, display_name, requires_pincode, active) VALUES
('BlinkIt', 'Blinkit', FALSE, TRUE),
('Zepto', 'Zepto', FALSE, TRUE),
('Swiggy', 'Swiggy Instamart', FALSE, TRUE),
('BigBasket', 'BigBasket', FALSE, TRUE),
('DMart', 'DMart Ready', TRUE, TRUE),
('JioMart', 'JioMart', TRUE, TRUE),
('Minutes', 'Flipkart Minutes', TRUE, TRUE);
