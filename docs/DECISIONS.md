
# Decisions

- Keep `books` table as Edition/Manifestation for backward compatibility; add `works` as intellectual work.
- Use Flyway as schema owner; Hibernate `ddl-auto=validate`.
- Use optimistic locking (`@Version`) on critical entities.
- Keep JWT stateless auth for now; add session management/refresh as follow-up.
- Keep CI on both H2 and MySQL to catch dialect drift.
