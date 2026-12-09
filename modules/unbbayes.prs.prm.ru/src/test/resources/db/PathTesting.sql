-- Schema of the PathTesting MySQL database used by PathFinderTest.
-- The original database was not in the repository; this one is rebuilt from
-- the test's comments and assertions. ddlutils lists tables by name, so
-- getTable(0..6) are A, B, C, H, I, J and PERSON, and the column order matters.
-- Load it with: mysql -uroot -p < PathTesting.sql

CREATE DATABASE IF NOT EXISTS PathTesting;
USE PathTesting;

-- Cascade A -> B -> C (many-to-one only).
CREATE TABLE C (
  id int NOT NULL,
  End varchar(10) DEFAULT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE B (
  id int NOT NULL,
  CFK int DEFAULT NULL,
  PRIMARY KEY (id),
  FOREIGN KEY (CFK) REFERENCES C (id)
) ENGINE=InnoDB;

CREATE TABLE A (
  Init varchar(10) DEFAULT NULL,
  BFK int DEFAULT NULL,
  FOREIGN KEY (BFK) REFERENCES B (id)
) ENGINE=InnoDB;

-- One-to-many: H -> I <- J.
CREATE TABLE I (
  id int NOT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE H (
  Init varchar(10) DEFAULT NULL,
  IFK int DEFAULT NULL,
  FOREIGN KEY (IFK) REFERENCES I (id)
) ENGINE=InnoDB;

CREATE TABLE J (
  IFK int DEFAULT NULL,
  End varchar(10) DEFAULT NULL,
  FOREIGN KEY (IFK) REFERENCES I (id)
) ENGINE=InnoDB;

-- A table with two references to itself.
CREATE TABLE PERSON (
  id varchar(30) NOT NULL,
  Name varchar(30) DEFAULT NULL,
  Mother varchar(30) DEFAULT NULL,
  Father varchar(30) DEFAULT NULL,
  BloodType varchar(2) DEFAULT NULL,
  PRIMARY KEY (id),
  FOREIGN KEY (Mother) REFERENCES PERSON (id),
  FOREIGN KEY (Father) REFERENCES PERSON (id)
) ENGINE=InnoDB;
