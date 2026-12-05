-- Scamly now keeps active demo scans in process memory only.
-- Clear records saved by the previous 24-hour database-backed flow.
DELETE FROM "Scan";
