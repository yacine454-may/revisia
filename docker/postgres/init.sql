-- Exécuté automatiquement par l'image postgres au PREMIER démarrage (volume vide).
-- Principe "une base par service" : chaque microservice possède ses données,
-- aucun service ne lit la base d'un autre (il passe par son API).
-- ai-service n'a pas de base : il est sans état.

CREATE DATABASE userdb;
CREATE DATABASE coursedb;
CREATE DATABASE quizdb;
CREATE DATABASE attemptdb;

