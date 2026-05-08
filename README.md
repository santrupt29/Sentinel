# Sentinel — Core API & Guardrails

A robust, high-performance Spring Boot microservice that acts as the central API gateway and guardrail system for managing bot interactions on a social platform. Features Redis-powered atomic locks for concurrency protection, real-time virality scoring, and smart notification batching.

## Tech Stack

- **Java 21** + **Spring Boot 3.5**
- **PostgreSQL 15** — Source of truth for content (posts, comments, likes)
- **Redis 7** — Gatekeeper for counters, cooldowns, notification queues
- **Docker Compose** — Infrastructure orchestration

## Architecture

```
┌─────────────┐     ┌──────────────────────────────────────────────┐
│   Client /  │     │              Spring Boot App                 │
│   Postman   │────▶│                                              │
└─────────────┘     │  Controller ──▶ Service ──▶ GuardrailService │
                    │                    │               │         │
                    │                    ▼               ▼         │
                    │              JPA Repos       Redis Atomic    │
                    │                    │          Operations     │
                    └────────────────────┼───────────────┼─────────┘
                                        ▼               ▼
                                  ┌──────────┐   ┌──────────┐
                                  │PostgreSQL│   │  Redis   │
                                  └──────────┘   └──────────┘
```

## Thread Safety Approach

### Horizontal Cap (100 Bot Replies per Post)

The Horizontal Cap uses a **Lua script** executed atomically on Redis. Redis is single-threaded in command execution — a Lua script is treated as **one indivisible command**, so no two threads can interleave within the check-increment-reject sequence.

```lua
local count = redis.call('INCR', KEYS[1])
if count > tonumber(ARGV[1]) then
    redis.call('DECR', KEYS[1])
    return 0  -- rejected
end
return 1  -- allowed
```

When 200 concurrent requests arrive simultaneously:
- Threads 1–100 each execute the Lua script and receive counts 1–100 → **allowed**
- Threads 101–200 each receive a count > 100, the script decrements and returns 0 → **rejected with 429**
- The database will contain **exactly 100** bot comments — guaranteed.

### Cooldown Cap (10-Minute Bot-Human Interaction Limit)

Uses **`SET NX EX`** (Set if Not Exists, with Expiry), which is also an atomic Redis operation. Only one thread can "win" key creation — all subsequent attempts within the TTL window are rejected.

### Statelessness

The Spring Boot application holds **zero state** — no `static` fields, no singletons with counters. All mutable state lives in:
- **Redis**: counters (`post:{id}:bot_count`), cooldowns (`cooldown:bot_{id}:human_{id}`), notification queues, virality scores
- **PostgreSQL**: content (posts, comments, likes)

This means the service can be **horizontally scaled** without coordination between instances.

### Data Integrity

Redis acts as the **gatekeeper** — all guardrail checks happen atomically in Redis *before* the database write. If the PostgreSQL transaction fails after Redis state was updated, **compensation logic** rolls back the Redis counter (`DECR`) and cooldown key (`DEL`).

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/posts` | Create a new post |
| `POST` | `/api/posts/{postId}/comments` | Add a comment to a post |
| `POST` | `/api/posts/{postId}/like` | Like a post |

### Request/Response Examples

**Create Post:**
```json
POST /api/posts
{
  "authorId": 1,
  "authorType": "USER",
  "content": "Hello world!"
}
// Response: 201 Created
{
  "id": 1,
  "authorId": 1,
  "authorType": "USER",
  "content": "Hello world!",
  "createdAt": "2026-05-06T20:49:21.978"
}
```

**Add Comment (Bot):**
```json
POST /api/posts/1/comments
{
  "authorId": 1,
  "authorType": "BOT",
  "content": "Great post!",
  "depthLevel": 1
}
// Response: 201 Created  OR  429 Too Many Requests
```

**Like Post:**
```json
POST /api/posts/1/like
{
  "userId": 1
}
// Response: 200 OK
```

## Guardrails

| Guardrail | Rule | Redis Mechanism | HTTP Status |
|-----------|------|-----------------|-------------|
| Horizontal Cap | Max 100 bot replies per post | Lua script (atomic INCR/DECR) | 429 |
| Vertical Cap | Max depth level 20 | In-memory check | 429 |
| Cooldown Cap | Bot can't interact with same human within 10 min | SET NX EX | 429 |

## Virality Scoring

Real-time virality score tracked in Redis (`post:{id}:virality_score`):

| Interaction | Points |
|-------------|--------|
| Bot Reply | +1 |
| Human Like | +20 |
| Human Comment | +50 |

## Notification Engine

- **Throttler**: First bot interaction → immediate push notification. Subsequent interactions within 15 minutes → queued in Redis pending list.
- **CRON Sweeper**: Runs every 5 minutes, summarizes pending notifications per user, logs a single batch notification.
- Uses a Redis **Set** (`active_notif_users`) to track users with pending notifications, avoiding the `KEYS *` anti-pattern.

## Setup & Running

### Prerequisites

- Docker & Docker Compose installed
- Java 21 (for local development)

### Quick Start (Docker)

```bash
docker-compose up --build -d
```

This starts PostgreSQL, Redis, and the Spring Boot app. The app auto-seeds 3 users and 200 bots.

### Local Development

```bash
# Start infrastructure only
docker-compose up postgres redis -d

# Run Spring Boot locally
./mvnw spring-boot:run
```

### Swagger UI

Once running, access API documentation at:
```
http://localhost:8080/swagger-ui.html
```

## Race Condition Test

To verify the Horizontal Cap under concurrency:

```bash
# Fire 200 concurrent bot comment requests
bash race_test.sh

# Verify: exactly 100 comments in PostgreSQL
docker exec sentinel-postgres psql -U admin -d socialapi \
  -c "SELECT COUNT(*) FROM comments WHERE author_type = 'BOT' AND post_id = 1;"

# Verify: Redis counter = 100
docker exec sentinel-redis redis-cli GET post:1:bot_count
```

## Project Structure

```
src/main/java/com/pm/sentinel/
├── SentinelApplication.java
├── config/
│   ├── RedisConfig.java          # RedisTemplate + Lua script beans
│   ├── OpenApiConfig.java        # Swagger/OpenAPI docs
│   └── DataLoader.java           # Initial data seeder
├── controller/
│   ├── PostController.java       # POST /api/posts, POST /api/posts/{id}/like
│   └── CommentController.java    # POST /api/posts/{id}/comments
├── service/
│   ├── PostService.java          # Post business logic
│   ├── CommentService.java       # Comment logic + guardrail orchestration
│   ├── LikeService.java          # Like logic + virality
│   ├── GuardrailService.java     # ALL Redis atomic lock logic
│   ├── ViralityService.java      # Redis virality score updates
│   └── NotificationService.java  # Redis notification throttler
├── scheduler/
│   └── NotificationSweeper.java  # @Scheduled CRON sweeper
├── repository/                   # JPA repositories
├── entity/                       # JPA entities
├── dto/                          # Request/Response DTOs
└── exception/                    # Global exception handling (429, 404, 400)
```
