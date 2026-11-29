-- OPCIONAL (recomendado en producción): principio de mínimo privilegio.
--
-- La aplicación no necesita ser superusuario de PostgreSQL. Este script crea el rol
-- hotel_app, que solo puede leer y escribir datos en las tablas del sistema:
-- no puede borrar tablas, crear bases ni leer otras bases del servidor.
-- Si alguien lograra atacar la aplicación, el daño posible queda limitado.
--
-- Uso (como postgres, sobre la base sistema_reservas_hotel):
--   1. Cambie la contraseña de abajo por una propia.
--   2. Ejecute el script.
--   3. Inicie la aplicación con:  DB_USER=hotel_app  DB_PASSWORD=<su contraseña>

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hotel_app') THEN
        CREATE ROLE hotel_app LOGIN PASSWORD 'CAMBIE_ESTA_CONTRASENA';
    END IF;
END $$;

REVOKE ALL ON SCHEMA public FROM hotel_app;
GRANT USAGE ON SCHEMA public TO hotel_app;
GRANT SELECT, INSERT, UPDATE, DELETE
    ON usuarios, huespedes, habitaciones, servicios, reservas, consumos_servicio TO hotel_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO hotel_app;
-- La aplicación solo actualiza la contraseña de los usuarios del panel, nunca crea ni borra usuarios.
REVOKE INSERT, DELETE ON usuarios FROM hotel_app;
