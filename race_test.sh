#!/bin/bash
# Race condition test: 200 concurrent bot comments on post 1
# Each bot (ID 1-200) sends one comment simultaneously
# Expected result: exactly 100 comments in DB, Redis bot_count = 100

echo "=== RACE CONDITION TEST ==="
echo "Firing 200 concurrent requests..."

# Fire all 200 requests in parallel, each from a different bot
for i in $(seq 1 200); do
  curl -s -o /dev/null -w "%{http_code}" \
    -X POST http://localhost:8080/api/posts/1/comments \
    -H "Content-Type: application/json" \
    -d "{\"authorId\":$i,\"authorType\":\"BOT\",\"content\":\"Bot $i reply\",\"depthLevel\":1}" &
done

# Wait for all background curl processes to finish
wait

echo ""
echo "=== All 200 requests completed ==="
echo ""

# Check results
echo "=== DB Comment Count ==="
docker exec sentinel-postgres psql -U admin -d socialapi -c "SELECT COUNT(*) AS total_bot_comments FROM comments WHERE author_type = 'BOT' AND post_id = 1;"

echo "=== Redis Bot Count ==="
docker exec sentinel-redis redis-cli GET post:1:bot_count
