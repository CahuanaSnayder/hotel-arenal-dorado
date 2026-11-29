-- Actualiza una base creada con una versión anterior del script, sin borrar datos.
-- Agrega: roles de usuario, índices de rendimiento.
-- Se puede ejecutar más de una vez.

-- ---------- Roles ----------
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS rol VARCHAR(20) NOT NULL DEFAULT 'CONSULTA';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_usuarios_rol') THEN
        ALTER TABLE usuarios ADD CONSTRAINT chk_usuarios_rol
            CHECK (rol IN ('ADMIN', 'GERENCIA', 'RECEPCION', 'CONSULTA'));
    END IF;
END $$;

UPDATE usuarios SET rol = 'ADMIN'     WHERE usuario = 'admin';
UPDATE usuarios SET rol = 'RECEPCION' WHERE usuario = 'recepcion';
UPDATE usuarios SET rol = 'GERENCIA'  WHERE usuario = 'gerencia';
UPDATE usuarios SET rol = 'CONSULTA'  WHERE usuario = 'docente';

-- ---------- Índices ----------
CREATE INDEX IF NOT EXISTS idx_reservas_habitacion_fechas
    ON reservas (id_habitacion, fecha_ingreso, fecha_salida)
    WHERE estado IN ('PENDIENTE', 'CONFIRMADA', 'EN_CURSO');
CREATE INDEX IF NOT EXISTS idx_reservas_huesped ON reservas (id_huesped);
CREATE INDEX IF NOT EXISTS idx_consumos_reserva ON consumos_servicio (id_reserva);
