CREATE TABLE roles (
    id   BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE users (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name          VARCHAR(120) NOT NULL,
    email              VARCHAR(150) NOT NULL UNIQUE,
    password           VARCHAR(255) NOT NULL,
    phone              VARCHAR(20),
    preferred_locality VARCHAR(100),
    active             BOOLEAN NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
);

CREATE TABLE categories (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL UNIQUE,
    slug          VARCHAR(100) NOT NULL UNIQUE,
    description   VARCHAR(255),
    icon          VARCHAR(50),
    display_order INT NOT NULL DEFAULT 0,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE items ADD COLUMN description VARCHAR(500);
ALTER TABLE items ADD COLUMN category_id BIGINT;
ALTER TABLE items ADD COLUMN brand VARCHAR(100);
ALTER TABLE items ADD COLUMN image_url VARCHAR(500);
ALTER TABLE items ADD COLUMN unit_size VARCHAR(60);
ALTER TABLE items ADD COLUMN available BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE items ADD COLUMN average_rating DOUBLE NOT NULL DEFAULT 0.0;
ALTER TABLE items ADD COLUMN review_count INT NOT NULL DEFAULT 0;
ALTER TABLE items ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE items ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE items ADD CONSTRAINT fk_items_category FOREIGN KEY (category_id) REFERENCES categories(id);

ALTER TABLE shops ADD COLUMN address VARCHAR(255);
ALTER TABLE shops ADD COLUMN locality VARCHAR(100);
ALTER TABLE shops ADD COLUMN city VARCHAR(80) NOT NULL DEFAULT 'Chennai';
ALTER TABLE shops ADD COLUMN state VARCHAR(80) NOT NULL DEFAULT 'Tamil Nadu';
ALTER TABLE shops ADD COLUMN postal_code VARCHAR(20);
ALTER TABLE shops ADD COLUMN latitude DOUBLE;
ALTER TABLE shops ADD COLUMN longitude DOUBLE;
ALTER TABLE shops ADD COLUMN contact_phone VARCHAR(30);
ALTER TABLE shops ADD COLUMN contact_email VARCHAR(120);
ALTER TABLE shops ADD COLUMN image_url VARCHAR(500);
ALTER TABLE shops ADD COLUMN opening_hours VARCHAR(100);
ALTER TABLE shops ADD COLUMN rating DOUBLE NOT NULL DEFAULT 0.0;
ALTER TABLE shops ADD COLUMN review_count INT NOT NULL DEFAULT 0;
ALTER TABLE shops ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE shops ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE shops ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

CREATE TABLE store_products (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    store_id       BIGINT NOT NULL,
    product_id     BIGINT NOT NULL,
    price          DECIMAL(10, 2) NOT NULL,
    mrp            DECIMAL(10, 2),
    in_stock       BOOLEAN NOT NULL DEFAULT TRUE,
    stock_quantity INT NOT NULL DEFAULT 50,
    last_updated   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_store_product UNIQUE (store_id, product_id),
    CONSTRAINT fk_store_products_store FOREIGN KEY (store_id) REFERENCES shops(id) ON DELETE CASCADE,
    CONSTRAINT fk_store_products_product FOREIGN KEY (product_id) REFERENCES items(id) ON DELETE CASCADE
);

CREATE INDEX idx_items_category ON items(category_id);
CREATE INDEX idx_items_name ON items(name);
CREATE INDEX idx_shops_locality ON shops(locality);
CREATE INDEX idx_store_products_product_price ON store_products(product_id, price);
