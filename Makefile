.PHONY: help up down down-clean logs ps ui smoke-test

COMPOSE := docker compose -f docker-compose.yml -f docker-compose.observability.yml

help:
	@echo "kafka-playground — available targets:"
	@echo "  make up           Build images and bring the stack up (detached, wait for healthy)"
	@echo "  make down         Stop and remove containers (preserves volumes)"
	@echo "  make down-clean   Stop, remove containers AND volumes (full reset)"
	@echo "  make logs         Tail logs from all services"
	@echo "  make logs-X       Tail logs from service X — e.g. 'make logs-kafka-1'"
	@echo "  make ps           Show container status"
	@echo "  make ui           Print URLs for Kafka UI, Schema Registry, Connect"

up:
	$(COMPOSE) up -d --build --wait

down:
	$(COMPOSE) down --remove-orphans

down-clean:
	$(COMPOSE) down -v --remove-orphans

logs:
	$(COMPOSE) logs -f --tail=200

logs-%:
	$(COMPOSE) logs -f --tail=200 $*

ps:
	$(COMPOSE) ps

ui:
	@echo "Kafka UI:        http://localhost:8080"
	@echo "Schema Registry: http://localhost:8081/subjects"
	@echo "Kafka Connect:   http://localhost:8083/connectors"
	@echo "Grafana:         http://localhost:3000   (admin/admin)"
	@echo "Prometheus:      http://localhost:9090"
	@echo "Tempo (HTTP):    http://localhost:3200"
	@echo "Loki:            http://localhost:3100"

smoke-test:
	bash scripts/smoke-test.sh
