# DMS Auth Service

Authentication & Authorization microservice for the Delivery Management System.

## Tech Stack
- Java 17 + Spring Boot 3.2
- PostgreSQL 16 (primary store)
- Redis 7 (JWT blacklist + session cache)
- Apache Kafka (user events)
- JWT (jjwt 0.12.5)
- Flyway (DB migrations)

## Roles
| Role | Description |
|---|---|
| `SUPER_ADMIN` | Full system access |
| `ADMIN` | Manage stores, drivers, config |
| `DISPATCHER` | Assign drivers, monitor map |
| `STORE_MANAGER` | View store orders |
| `STORE_STAFF` | Confirm package ready |
| `DRIVER` | Driver app access |
| `FINANCE` | COD reports only |
| `VENDOR_ADMIN` | Manage their drivers only |

## Quick Start

### Run with Docker Compose
```bash
docker-compose up -d
```

Service starts at: http://localhost:8081/api/v1
Swagger UI: http://localhost:8081/api/v1/swagger-ui.html
Kafka UI: http://localhost:8090

### Default credentials (CHANGE IN PRODUCTION)
```
Email:    superadmin@dms.com
Password: Admin@1234
```

### Run locally (without Docker)
```bash
# Start dependencies only
docker-compose up postgres redis kafka -d

# Run the service
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

## API Endpoints

### Auth
| Method | Endpoint | Auth | Description |
|---|---|---|---|
| POST | `/auth/login` | Public | Login |
| POST | `/auth/refresh-token` | Public | Refresh access token |
| POST | `/auth/logout` | Bearer | Logout |
| POST | `/auth/forgot-password` | Public | Request reset email |
| POST | `/auth/reset-password` | Public | Reset with token |
| PATCH | `/auth/change-password` | Bearer | Change password |

### Users
| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/users` | ADMIN+ | Create user |
| GET | `/users` | ADMIN+ | List users |
| GET | `/users/me` | Any | Own profile |
| GET | `/users/{id}` | ADMIN+ | Get user |
| PUT | `/users/{id}` | ADMIN+ / Self | Update user |
| PATCH | `/users/{id}/status` | ADMIN+ | Activate/deactivate |
| PATCH | `/users/{id}/role` | SUPER_ADMIN | Change role |

## Security Design
- Access tokens: 15 min expiry (stored in memory client-side)
- Refresh tokens: 7 days expiry (stored in DB, rotated on use)
- Logout: access token blacklisted in Redis, refresh token revoked in DB
- Max 5 concurrent sessions per user
- Passwords: BCrypt strength 12
- Reset tokens: SHA-256 hashed, 30 min expiry

## Environment Variables
| Variable | Default | Description |
|---|---|---|
| `DB_HOST` | localhost | PostgreSQL host |
| `DB_PORT` | 5432 | PostgreSQL port |
| `DB_NAME` | dms_auth_db | Database name |
| `DB_USERNAME` | dms_user | DB username |
| `DB_PASSWORD` | dms_password | DB password |
| `REDIS_HOST` | localhost | Redis host |
| `REDIS_PORT` | 6379 | Redis port |
| `KAFKA_SERVERS` | localhost:9092 | Kafka bootstrap servers |
| `JWT_SECRET` | (required) | Must be 256+ bits |
| `JWT_ACCESS_EXPIRY` | 900000 | Access token expiry (ms) |
| `JWT_REFRESH_EXPIRY` | 604800000 | Refresh token expiry (ms) |

## Kafka Events Published
| Topic | Event | Trigger |
|---|---|---|
| `dms.auth.user.events` | `user_login` | User logs in |
| `dms.auth.user.events` | `user_created` | New user created |
| `dms.auth.user.events` | `password_reset_requested` | Reset email requested |
| `dms.auth.user.events` | `password_reset_completed` | Password reset done |
| `dms.auth.user.events` | `password_changed` | Password changed |
| `dms.auth.user.events` | `user_status_changed` | Activated/Deactivated |
| `dms.auth.user.events` | `user_role_changed` | Role updated |

## Running Tests
```bash
mvn test
```
