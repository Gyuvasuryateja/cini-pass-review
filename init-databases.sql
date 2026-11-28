-- init-databases.sql
-- Auto-creates all required PostgreSQL databases for CinePass microservices.
-- Mounted to /docker-entrypoint-initdb.d/ so it runs on first container start.

CREATE DATABASE cinepass_user;
CREATE DATABASE cinepass_movie;
CREATE DATABASE cinepass_show;
CREATE DATABASE cinepass_booking;
CREATE DATABASE cinepass_payment;
