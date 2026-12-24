-- Spring Batch 6 renomme la séquence des instances de job
-- (org/springframework/batch/core/migration/6.0/migration-postgresql.sql).
ALTER SEQUENCE BATCH_JOB_SEQ RENAME TO BATCH_JOB_INSTANCE_SEQ;
