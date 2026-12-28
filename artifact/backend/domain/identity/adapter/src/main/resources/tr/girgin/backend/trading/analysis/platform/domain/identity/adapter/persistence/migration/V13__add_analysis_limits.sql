-- Analysis limits per user: how many analyses a user may start per day, week and month. NULL means the
-- platform default.
ALTER TABLE "IDENTITY"."USERS"
    ADD COLUMN "ANALYSIS_LIMIT_DAY"   INTEGER,
    ADD COLUMN "ANALYSIS_LIMIT_WEEK"  INTEGER,
    ADD COLUMN "ANALYSIS_LIMIT_MONTH" INTEGER;
