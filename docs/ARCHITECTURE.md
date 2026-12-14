# Architecture

## Current structure
Spring Boot modular-by-package (controller/service/repository/entity/dto/security/config).

## Target modules
- catalog
- circulation
- members
- holds/reservations
- fines/payments
- notifications
- reports
- admin/settings
- licensing
- audit

## Rules
- Controllers call services, not repositories directly (except small admin/read cases).
- Domain rules live in services/domain layer.
- Entities are not exposed directly on public APIs (DTOs).
- Flyway owns schema.
