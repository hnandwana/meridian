-- request per hour column for plans added
ALTER table plan add column requests_per_hour integer not null default 0;