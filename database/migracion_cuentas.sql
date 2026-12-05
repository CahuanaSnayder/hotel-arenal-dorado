-- Actualiza una base existente para las cuentas seguras (no borra datos).
-- Agrega: correo del personal, verificación en dos pasos (TOTP) y tokens para restablecer la contraseña.
-- Se puede ejecutar más de una vez. La aplicación web lo ejecuta sola al iniciar.

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS email VARCHAR(120);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS totp_secreto VARCHAR(64);
ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS totp_activo BOOLEAN NOT NULL DEFAULT FALSE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_usuarios_email ON usuarios (LOWER(email));

CREATE TABLE IF NOT EXISTS tokens_restablecimiento (
    id_token SERIAL PRIMARY KEY,
    id_usuario INTEGER NOT NULL REFERENCES usuarios(id_usuario) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expira TIMESTAMP NOT NULL,
    usado BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_huespedes_email ON huespedes (LOWER(email));
