-- =============================================================================
-- MultiService — V2 infrastructure tables (docs/db/schema-v1.md, Q5)
--
-- Library-owned tables, copied from each library's documented schema so that
-- Flyway (not auto-DDL) owns every table. They stay in the default schema,
-- where the libraries look for them.
--
-- Never edit after it has been applied to any shared environment.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- Spring Modulith event publication registry (transactional outbox).
-- Source: spring-modulith-events-jdbc 2.2.0, schemas/v2/schema-postgresql.sql
-- -----------------------------------------------------------------------------
CREATE TABLE event_publication
(
  id                     UUID NOT NULL,
  listener_id            TEXT NOT NULL,
  event_type             TEXT NOT NULL,
  serialized_event       TEXT NOT NULL,
  publication_date       TIMESTAMP WITH TIME ZONE NOT NULL,
  completion_date        TIMESTAMP WITH TIME ZONE,
  status                 TEXT,
  completion_attempts    INT,
  last_resubmission_date TIMESTAMP WITH TIME ZONE,
  PRIMARY KEY (id)
);
CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON event_publication (completion_date);

-- -----------------------------------------------------------------------------
-- ShedLock: ensures each @Scheduled job runs on only one replica.
-- Source: ShedLock README, JdbcTemplate provider, PostgreSQL.
-- -----------------------------------------------------------------------------
CREATE TABLE shedlock
(
  name       VARCHAR(64)  NOT NULL,
  lock_until TIMESTAMP    NOT NULL,
  locked_at  TIMESTAMP    NOT NULL,
  locked_by  VARCHAR(255) NOT NULL,
  PRIMARY KEY (name)
);
