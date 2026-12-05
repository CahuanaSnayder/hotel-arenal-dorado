-- Usuarios del personal del Hotel Arenal Dorado.
-- Se puede ejecutar sobre una base ya creada (no borra datos).
-- Requiere la columna rol: ejecutar antes database/migracion_seguridad.sql si la base es anterior.
-- Las contraseñas están guardadas como hash PBKDF2-HMAC-SHA256 (util.PasswordUtil).
-- Las contraseñas iniciales no se publican; cada usuario debe cambiarla en su primer ingreso.

INSERT INTO usuarios (usuario, contrasena, rol) VALUES
('recepcion', 'pbkdf2_sha256$120000$Z8JSn04zjvrA3GVuAT3p+Q==$rAPjnpa0/bFRgkXOlrwtBsPIsLMXpMNPfjWAoDCHWDA=', 'RECEPCION'),
('gerencia', 'pbkdf2_sha256$120000$WS4/s7D2Y1Pck++yikpzNQ==$KUxIY6BTmDbVEgSDgA3e9x3IaX5SLgh0mIQBn2KbkOk=', 'GERENCIA'),
('docente', 'pbkdf2_sha256$120000$Nl3cuprh3yFmsCv0BITRIw==$TpGbiLXElMwZJNy8NCmI42HEUiPbtdK6RcnPQT6CYCk=', 'CONSULTA')
ON CONFLICT (usuario) DO NOTHING;
