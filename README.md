# 🛒 Low Cost Grocery Finder

A full-stack **Pan-India Grocery Price Comparison & Smart Shopping Platform** built with **Java 17**, **Spring Boot 3**, **Spring Security (JWT)**, **Hibernate/JPA**, **MySQL**, **Flyway**, and **Bootstrap 5**.

Search grocery products across Indian states, cities, and 6-digit PIN codes, compare live prices across major quick-commerce platforms, track historical price observations, manage shopping lists, and optimize single-store vs. multi-store shopping trips.

---

## ✨ Key Features

- **Pan-India Location Support**: Covers all **36 Indian states and Union Territories** and **180+ seeded cities**, plus dynamic 6-digit Indian PIN code validation and geolocation resolution with database caching.
- **Live Multi-Platform Price Comparison**: Integrates with **QuickCommerceAPI** across **Blinkit**, **Zepto**, **Swiggy Instamart**, **BigBasket**, **DMart Ready**, **JioMart**, and **Flipkart Minutes**, with strict matching by brand, product name, variant, and exact package size.
- **Price & Availability History**: Records dated live price observations, delivery ETAs, stock status, and direct product links, with TTL caching, exponential backoff (`Retry-After`), and rate-limit protection.
- **Authentication & Role-Based Access Control**: JWT-based stateless authentication with BCrypt password encryption, `ROLE_USER` and `ROLE_ADMIN` permissions, and saved user location preferences.
- **Shopping List & Route Optimization**: Persistent user shopping lists with quantity management, estimated cost summaries, single-store vs. multi-store trade-off analysis, and an interactive SVG coordinate map.
- **Ratings & Reviews**: 1–5 star product and store reviews with duplicate-review prevention and owner/admin moderation.
- **Admin Management Console**: Dashboard statistics plus full CRUD for products, categories, stores, store prices, Pan-India cities, user accounts, review moderation, and live API telemetry / PIN coverage logs.

---

## 🛠️ Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 17, Spring Boot 3.2.5, Spring Web (`RestClient`), Spring Security, JJWT 0.12.5 |
| **Database & Migrations** | MySQL 8+, Spring Data JPA, Hibernate ORM, Flyway (`V1`–`V8`) |
| **Frontend** | HTML5, CSS3, Bootstrap 5.3, Bootstrap Icons, Vanilla JavaScript (Fetch API), SVG Map |
| **Testing** | JUnit 5, Mockito, Spring MockMvc, `MockRestServiceServer`, H2 (MySQL mode) |
| **Build** | Maven |

---

## 🏗️ Project Architecture

```text
src/main/java/com/senura/smart_grocery_finder/
├── config/          # CORS configuration & database initialization
├── controller/      # REST controllers (Auth, Products, Locations, Stores, ShoppingList, Recommendations, Reviews, Admin)
├── dto/             # Request & response DTOs with Jakarta Bean Validation
├── entity/          # JPA entities (User, Role, Category, Item, Shop, StoreProduct, PriceHistory, ShoppingList, Review, IndianState, IndianCity, LocationCache, SupportedPlatform, ApiSyncLog)
├── exception/       # GlobalExceptionHandler & custom exceptions
├── repository/      # Spring Data JPA repositories
├── security/        # JwtService, JwtAuthenticationFilter, CustomUserDetailsService, SecurityConfig
└── service/         # QuickCommerceService, ProductMatcher, PanIndiaLocationService, ProductService, StoreService, RecommendationService, ShoppingListService, ReviewService, AdminService
```

---

## 🗄️ Database Schema & Migrations

Flyway manages schema evolution cleanly from `V1` through `V8`:

- `V1__create_shops_table.sql` – Base stores table
- `V2__create_items_table.sql` – Base products table
- `V3__create_shop_items_table.sql` – Store-product mapping
- `V4__upgrade_core_schema.sql` – `roles`, `users`, `user_roles`, `categories`, `store_products`, and extended product/store metadata
- `V5__create_shopping_lists_and_reviews.sql` – `shopping_lists`, `shopping_list_items`, and `reviews`
- `V6__seed_roles_and_categories.sql` – Default roles and 8 grocery categories
- `V7__create_price_history_table.sql` – `price_history` for dated price observations
- `V8__pan_india_upgrade.sql` – `indian_states`, `indian_cities`, `location_caches`, `supported_platforms`, `api_sync_logs`, and user/history location columns

---

## 🚦 REST API Overview

| Module | Endpoints | Access |
|---|---|---|
| **Auth & Profile** | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`, `PUT /api/auth/profile` | Public / Authenticated |
| **Locations** | `GET /api/locations/states`, `GET /api/locations/cities`, `GET /api/locations/resolve` | Public |
| **Products & Live Compare** | `GET /api/products`, `GET /api/products/{id}`, `GET /api/products/{id}/compare`, `GET /api/products/{id}/live-compare`, `GET /api/products/live-status`, `GET /api/products/highlights/lowest-prices` | Public |
| **Categories & Stores** | `GET /api/categories`, `GET /api/stores`, `GET /api/stores/localities`, `GET /api/stores/{id}` | Public |
| **Shopping List** | `GET /api/shopping-lists`, `POST /api/shopping-lists/items`, `PUT /api/shopping-lists/items/{itemId}`, `DELETE /api/shopping-lists/items/{itemId}`, `DELETE /api/shopping-lists` | Authenticated |
| **Recommendations** | `POST /api/recommendations/optimize`, `POST /recommend`, `POST /recommend/advanced` | Public |
| **Reviews** | `GET /api/reviews/product/{id}`, `GET /api/reviews/store/{id}`, `GET /api/reviews/my`, `POST /api/reviews`, `PUT /api/reviews/{id}`, `DELETE /api/reviews/{id}` | GET Public / Mutate Auth |
| **Admin** | `GET /api/admin/stats`, `GET /api/admin/telemetry`, `PATCH /api/admin/platforms/{id}/toggle`, CRUD `/api/admin/products`, `/api/admin/stores`, `/api/admin/prices`, `/api/admin/categories`, `/api/admin/cities`, `/api/admin/users`, `/api/admin/reviews` | `ROLE_ADMIN` |

---

## ⚙️ Setup & Configuration

### 1. Prerequisites
- **Java 17+**
- **Maven 3.9+**
- **MySQL 8+**

### 2. Local Secrets (`application-local.properties`)
The `local` profile is enabled by default for local development (`spring.profiles.default: local`).  
Add your QuickCommerceAPI key in `src/main/resources/application-local.properties` (git-ignored):

```properties
quickcommerce.api.key=YOUR_ACTUAL_API_KEY
```

### 3. Environment Variables
You can also configure database and API settings via environment variables (which take precedence over local property files):

| Variable | Description | Example |
|---|---|---|
| `SPRING_DATASOURCE_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/grocery_db?createDatabaseIfNotExist=true` |
| `SPRING_DATASOURCE_USERNAME` | MySQL username | `root` |
| `SPRING_DATASOURCE_PASSWORD` | MySQL password | `your_mysql_password` |
| `QUICKCOMMERCE_API_KEY` | QuickCommerceAPI key (overrides `application-local.properties`) | `your_api_key` |
| `JWT_SECRET` | Base64-encoded HMAC secret (256-bit+) | *(set a strong secret in production)* |
| `APP_SEED_ENABLED` | Seed initial catalog, locations, and demo accounts on startup | `true` |

---

## ▶️ Running the Application

```powershell
$env:SPRING_DATASOURCE_URL="jdbc:mysql://localhost:3306/grocery_db?createDatabaseIfNotExist=true"
$env:SPRING_DATASOURCE_USERNAME="root"
$env:SPRING_DATASOURCE_PASSWORD="YOUR_MYSQL_PASSWORD"
mvn spring-boot:run
```

Open **`http://localhost:8080`** in your browser.

---

## 🔐 Development Accounts

> **Security Note:** Change or disable these accounts before deploying to production.

| Role | Email | Password |
|---|---|---|
| **ADMIN** | `admin@lowcostgrocery.in` | `Admin@123` |
| **USER** | `priya@example.com` | `Customer@123` |
| **USER** | `arjun@example.com` | `Customer@123` |

---

## 🧪 Running Tests

All automated tests run offline using an H2 in-memory database in MySQL compatibility mode:

```powershell
mvn test
```

Test coverage (`28` tests across `6` test suites):
- `SmartGroceryFinderApplicationTests` – Spring application context startup
- `FlywayMigrationTest` – `V1`–`V8` Flyway migrations and Hibernate schema validation
- `AuthAndSecurityIntegrationTest` – Registration, BCrypt hashing, duplicate email prevention, JWT login, and `ROLE_USER` / `ROLE_ADMIN` authorization
- `GroceryPlatformIntegrationTest` – Product search, price comparison, shopping list CRUD, recommendation optimizer, reviews, and admin CRUD
- `QuickCommerceIntegrationTest` – 36 states/UTs & city search, PIN validation, strict pack-size/variant matching, HTTP `429` `Retry-After` backoff, credit exhaustion handling, caching, and admin telemetry
- `ShopServiceTest` – Single-store and multi-store route optimization unit tests
