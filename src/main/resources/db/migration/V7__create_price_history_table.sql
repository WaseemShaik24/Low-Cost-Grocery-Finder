CREATE TABLE price_history (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id            BIGINT NOT NULL,
    source_type           VARCHAR(30) NOT NULL,
    platform              VARCHAR(80) NOT NULL,
    external_product_id   VARCHAR(150),
    external_product_name VARCHAR(255),
    brand                 VARCHAR(100),
    package_size          VARCHAR(60),
    locality              VARCHAR(100),
    postal_code           VARCHAR(20),
    price                 DECIMAL(10, 2) NOT NULL,
    mrp                   DECIMAL(10, 2),
    in_stock              BOOLEAN NOT NULL DEFAULT TRUE,
    observed_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_price_history_product FOREIGN KEY (product_id) REFERENCES items(id) ON DELETE CASCADE
);

CREATE INDEX idx_price_history_product_observed ON price_history(product_id, observed_at);
