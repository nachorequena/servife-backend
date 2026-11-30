-- V13__verificacion_de_correo.sql · D49. email_verificado_en NULL = pendiente de verificar. El DEFAULT deja
-- verificadas las cuentas que ya existen. Los códigos de registro y de recuperación se distinguen por propósito.
ALTER TABLE clientes ADD COLUMN email_verificado_en TIMESTAMPTZ DEFAULT now();
ALTER TABLE prestadores ADD COLUMN email_verificado_en TIMESTAMPTZ DEFAULT now();
ALTER TABLE codigos_recuperacion ADD COLUMN proposito VARCHAR(20) NOT NULL DEFAULT 'RECUPERAR'
    CHECK (proposito IN ('RECUPERAR', 'VERIFICAR'));
