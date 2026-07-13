# DMS API Gateway

Single entry point for the entire DMS platform. Routes requests to downstream services, validates JWTs once, enforces rate limits, and propagates trace IDs.

## Port
`8080` — the **only** port exposed to the outside world

## Request Flow

```
Client
  │
  ▼
:8080  API Gateway
  │
  ├── 1. RequestLoggingFilter    generate/propagate X-Trace-Id, log latency
  ├── 2. RequestRateLimiter      check Redis token bucket (IP or user-based)
  ├── 3. JwtAuthFilter           validate Bearer token → inject X-User-Id, X-User-Role
  ├── 4. Route match             find matching route by path prefix
  ├── 5. StripPrefix=1           remove /api prefix before forwarding
  └── 6. Forward                 → downstream service
```

## Route Map

| Path prefix | Downstream | Auth |
|---|---|---|
| `/api/auth/login`, `/register`, `/refresh` | Auth :8081 | ❌ Public |
| `/api/auth/**` | Auth :8081 | ✅ JWT |
| `/api/oms/webhook/**` | OMS Bridge :8082 | ❌ Public (HMAC) |
| `/api/oms/**` | OMS Bridge :8082 | ✅ JWT |
| `/api/stores/**` | Store :8083 | ✅ JWT |
| `/api/orders/**` | Order :8084 | ✅ JWT |
| `/api/drivers/**` | Driver :8085 | ✅ JWT |
| `/api/dispatch/**` | Dispatch :8086 | ✅ JWT |
| `/api/tracking/public/**` | Tracking :8087 | ❌ Public |
| `/ws/tracking/**` | Tracking :8087 | ❌ Public (WS) |
| `/api/tracking/**` | Tracking :8087 | ✅ JWT |
| `/api/notifications/**` | Notification :8088 | ✅ JWT |
| `/api/finance/**` | Finance :8089 | ✅ JWT |

## JWT Validation

The gateway is the **only** place JWT is validated. On success it injects:

| Header | Value | Example |
|---|---|---|
| `X-User-Id` | JWT `sub` claim | `550e8400-e29b-41d4-a716-446655440000` |
| `X-User-Role` | JWT `role` claim | `ADMIN`, `DRIVER`, `CUSTOMER` |
| `X-User-Email` | JWT `email` claim | `user@example.com` |
| `X-Tenant-Id` | JWT `tenant` claim | `TENANT-001` |
| `X-Trace-Id` | Generated per request | `A3F8C2D1E9B04712` |

Downstream services read `X-User-Id` and `X-User-Role` directly from headers — **no JWT library needed in any service**.

## Rate Limiting

Uses Redis token bucket (Spring Cloud Gateway `RequestRateLimiter`).

| Endpoint | Strategy | Rate |
|---|---|---|
| All routes (default) | IP-based | 100 req/s, burst 200 |
| `POST /api/drivers/*/location` | User-based | 2 req/s, burst 5 |
| `POST /api/oms/webhook/**` | IP-based | 50 req/s, burst 100 |

Exceeding the limit returns `429 Too Many Requests`.

## Error Responses

All errors from the gateway return the same JSON shape:

```json
{
  "success": false,
  "timestamp": "2025-03-05T14:30:00",
  "path": "/api/orders/123",
  "error": {
    "code": "UNAUTHORIZED",
    "message": "Token has expired"
  }
}
```

| Scenario | Status | Code |
|---|---|---|
| Missing/invalid token | 401 | `UNAUTHORIZED` |
| Expired token | 401 | `UNAUTHORIZED` |
| No matching route | 404 | `ROUTE_NOT_FOUND` |
| Rate limit exceeded | 429 | `RATE_LIMIT_EXCEEDED` |
| Downstream unreachable | 503 | `SERVICE_UNAVAILABLE` |

## Quick Start

```bash
# Start gateway + Redis only (assumes services are already running)
docker-compose up -d

# Or bring up just the gateway with custom JWT secret
JWT_SECRET=your-secret-here docker-compose up -d

# Test routing
curl http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"password"}'

# Test JWT validation
curl http://localhost:8080/api/orders \
  -H "Authorization: Bearer <your-token>"

# Health check
curl http://localhost:8080/actuator/health

# View all active routes
curl http://localhost:8080/actuator/gateway/routes
```

## Simplifying Downstream Services

With the gateway validating JWT, downstream services no longer need:
- `jjwt-*` dependencies
- `JwtTokenValidator` component
- `JwtAuthFilter` component  
- `SecurityConfig` with JWT setup

They can replace all of that with a simple trusted-header check:

```java
// Before (each service validated JWT itself)
@Value("${jwt.secret}") String secret;
// ... JwtTokenValidator, JwtAuthFilter, SecurityConfig ...

// After (trust gateway headers)
@GetMapping("/orders")
public ResponseEntity<?> getOrders(
    @RequestHeader("X-User-Id")   String userId,
    @RequestHeader("X-User-Role") String userRole
) { ... }
```

## Environment Variables

| Variable | Default | Description |
|---|---|---|
| `JWT_SECRET` | (dev default) | Must match secret used by Auth Service |
| `REDIS_HOST` | `localhost` | Redis for rate limiting |
| `AUTH_SERVICE_URL` | `http://localhost:8081` | Override per environment |
| `ORDER_SERVICE_URL` | `http://localhost:8084` | |
| `DRIVER_SERVICE_URL` | `http://localhost:8085` | |
| ... | | Same pattern for all 9 services |
