# ============================================
# SUCATA.net - Makefile (Developer Shortcuts)
# ============================================
# Usage:
#   make up        → Start all services
#   make down      → Stop all services
#   make rebuild   → Rebuild and restart
#   make logs      → Follow all logs
#   make reset     → Full reset (removes volumes)
# ============================================

.PHONY: up down rebuild logs reset status backend-logs frontend-logs db-logs db-shell

# ─── Lifecycle ────────────────────────────────────────
up:
	docker compose up -d

down:
	docker compose down

rebuild:
	docker compose up -d --build

restart:
	docker compose restart

# ─── Logs ─────────────────────────────────────────────
logs:
	docker compose logs -f

backend-logs:
	docker compose logs -f backend

frontend-logs:
	docker compose logs -f frontend

db-logs:
	docker compose logs -f mysql

# ─── Status ───────────────────────────────────────────
status:
	docker compose ps

health:
	@echo "=== MySQL ==="
	@docker compose exec mysql mysqladmin ping -h localhost -u root -proot 2>/dev/null || echo "MySQL: DOWN"
	@echo ""
	@echo "=== Backend ==="
	@curl -sf http://localhost:8080/actuator/health 2>/dev/null || echo "Backend: DOWN"
	@echo ""
	@echo "=== Frontend ==="
	@curl -sf http://localhost:4200 > /dev/null 2>&1 && echo "Frontend: UP" || echo "Frontend: DOWN"

# ─── Database ────────────────────────────────────────
db-shell:
	docker compose exec mysql mysql -u sucatanet -psucatanet123 sucatanet

# ─── Reset ────────────────────────────────────────────
reset:
	docker compose down -v
	docker compose up -d --build
