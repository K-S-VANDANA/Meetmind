ALTER TABLE processing_jobs
  MODIFY COLUMN progress_percent INT NOT NULL DEFAULT 0;
