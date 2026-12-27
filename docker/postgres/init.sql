-- une base par microservice, plus celle de Keycloak. Peut etre relance : seules les bases absentes sont creees
SELECT format('CREATE DATABASE %I', name)
FROM unnest(ARRAY['customer_db', 'account_db', 'credit_db', 'notification_db', 'audit_db', 'keycloak_db']) AS name
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = name)
\gexec
