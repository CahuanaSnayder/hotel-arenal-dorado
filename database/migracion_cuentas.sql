-- Actualiza una base existente para las cuentas seguras (no borra datos).
-- Agrega: correo del personal, verificación en dos pasos (TOTP) y tokens para restablecer la contraseña.
-- Se puede ejecutar más de una vez. La aplicación web lo ejecuta sola al iniciar.

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS email VARCHAR(120);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS totp_secreto VARCHAR(64);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS totp_activo BOOLEAN NOT NULL DEFAULT FALSE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_usuarios_email ON usuarios (LOWER(email));

-- Rol "Encargado de servicios" (SERVICIOS): registra y retira consumos.
ALTER TABLE usuarios DROP CONSTRAINT IF EXISTS chk_usuarios_rol;
ALTER TABLE usuarios ADD CONSTRAINT chk_usuarios_rol
    CHECK (rol IN ('ADMIN', 'GERENCIA', 'RECEPCION', 'SERVICIOS', 'CONSULTA'));

-- Cambio obligatorio de contraseña: las cuentas que siguen con la contraseña de ejemplo
-- (la publicada en la documentación) deben cambiarla en su próximo ingreso.
-- Al cambiarla el hash ya no coincide, así que repetir esta sentencia no vuelve a marcarlas.
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS debe_cambiar_contrasena BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE usuarios SET debe_cambiar_contrasena = TRUE
WHERE NOT debe_cambiar_contrasena AND contrasena IN (
    'pbkdf2_sha256$120000$8Z81K8kIGi3FYSwouqWLeQ==$YSxk9rcB9P+uI+rDS5o/k5QVyGdceDP6f7gvr2JAqh0=',
    'pbkdf2_sha256$120000$Z8JSn04zjvrA3GVuAT3p+Q==$rAPjnpa0/bFRgkXOlrwtBsPIsLMXpMNPfjWAoDCHWDA=',
    'pbkdf2_sha256$120000$WS4/s7D2Y1Pck++yikpzNQ==$KUxIY6BTmDbVEgSDgA3e9x3IaX5SLgh0mIQBn2KbkOk=',
    'pbkdf2_sha256$120000$Nl3cuprh3yFmsCv0BITRIw==$TpGbiLXElMwZJNy8NCmI42HEUiPbtdK6RcnPQT6CYCk=');

CREATE TABLE IF NOT EXISTS tokens_restablecimiento (
    id_token SERIAL PRIMARY KEY,
    id_usuario INTEGER NOT NULL REFERENCES usuarios(id_usuario) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expira TIMESTAMP NOT NULL,
    usado BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_huespedes_email ON huespedes (LOWER(email));
