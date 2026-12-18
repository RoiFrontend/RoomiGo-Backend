-- Indica si la persona conoce una contraseña propia. Las cuentas creadas con Google reciben una
-- contraseña aleatoria que nadie conoce, así que no se les puede exigir "la contraseña actual".
ALTER TABLE users ADD COLUMN password_set BOOLEAN NOT NULL DEFAULT TRUE;

-- Cuentas ya creadas con Google (foto de Google y contraseña nunca cambiada).
UPDATE users SET password_set = FALSE
 WHERE password_changed_at IS NULL
   AND profile_image LIKE 'https://%.googleusercontent.com/%';
