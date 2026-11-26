-- Esquema relacional de FeastHook (MySQL 8, InnoDB, utf8mb4)
-- Corresponde al apartado 6.10.6 del Documento de Análisis y Diseño.

SET NAMES utf8mb4;

CREATE TABLE usuario (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    alias           VARCHAR(50)  NOT NULL,
    email           VARCHAR(150) NOT NULL,
    password_hash   VARCHAR(100) NOT NULL,
    rol             ENUM('USUARIO', 'PROMOTOR', 'ADMIN') NOT NULL DEFAULT 'USUARIO',
    reputacion      DECIMAL(3,2) NOT NULL DEFAULT 1.00,
    estado_cuenta   ENUM('ACTIVA', 'SUSPENDIDA', 'EN_REVISION') NOT NULL DEFAULT 'ACTIVA',
    motivo_suspension VARCHAR(255) NULL,
    es_simulado     BOOLEAN      NOT NULL DEFAULT FALSE,
    perfil_simulado ENUM('HONESTO', 'TROLL', 'COORDINADO') NULL,
    fecha_alta      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_usuario_alias UNIQUE (alias),
    CONSTRAINT uq_usuario_email UNIQUE (email),
    CONSTRAINT chk_usuario_reputacion CHECK (reputacion BETWEEN 0.10 AND 2.00)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE local (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    nombre      VARCHAR(120) NOT NULL,
    tipo        ENUM('DISCOTECA', 'PUB', 'BAR_COPAS') NOT NULL,
    latitud     DECIMAL(9,6) NOT NULL,
    longitud    DECIMAL(9,6) NOT NULL,
    direccion   VARCHAR(255) NOT NULL,
    aforo_legal INT          NOT NULL,
    activo      BOOLEAN      NOT NULL DEFAULT TRUE,
    promotor_id BIGINT       NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_local_promotor FOREIGN KEY (promotor_id) REFERENCES usuario(id) ON DELETE SET NULL,
    CONSTRAINT chk_local_valido CHECK (
        latitud BETWEEN -90 AND 90
        AND longitud BETWEEN -180 AND 180
        AND aforo_legal > 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE horario (
    id            BIGINT  NOT NULL AUTO_INCREMENT,
    local_id      BIGINT  NOT NULL,
    dia_semana    TINYINT NOT NULL,
    hora_apertura TIME    NOT NULL,
    hora_cierre   TIME    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_horario_local FOREIGN KEY (local_id) REFERENCES local(id) ON DELETE CASCADE,
    CONSTRAINT uq_horario_local_dia UNIQUE (local_id, dia_semana),
    CONSTRAINT chk_horario_dia CHECK (dia_semana BETWEEN 1 AND 7)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE tramo_precio (
    id                      BIGINT       NOT NULL AUTO_INCREMENT,
    local_id                BIGINT       NOT NULL,
    dia_semana              TINYINT      NOT NULL,
    hora_inicio             TIME         NOT NULL,
    hora_fin                TIME         NOT NULL,
    precio_entrada          DECIMAL(6,2) NOT NULL,
    consumiciones_incluidas INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_tramo_local FOREIGN KEY (local_id) REFERENCES local(id) ON DELETE CASCADE,
    CONSTRAINT chk_tramo_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT chk_tramo_precio CHECK (precio_entrada >= 0 AND consumiciones_incluidas >= 0)
    -- El no solapamiento y cobertura del horario se validan en TramoPrecioService (RN-05.2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE evento_noche (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    local_id        BIGINT       NOT NULL,
    noche_operativa DATE         NOT NULL,
    titulo          VARCHAR(150) NOT NULL,
    descripcion     TEXT         NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_evento_local FOREIGN KEY (local_id) REFERENCES local(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE simulacion (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    admin_id              BIGINT       NOT NULL,
    semilla               BIGINT       NOT NULL,
    parametros            JSON         NOT NULL,
    inicio                DATETIME     NOT NULL,
    fin                   DATETIME     NULL,
    estado                ENUM('EN_CURSO', 'COMPLETADA', 'INCOMPLETA') NOT NULL DEFAULT 'EN_CURSO',
    error_medio_aforo     DECIMAL(5,3) NULL,
    pct_franjas_correctas DECIMAL(5,2) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_simulacion_admin FOREIGN KEY (admin_id) REFERENCES usuario(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reporte (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    usuario_id      BIGINT       NOT NULL,
    local_id        BIGINT       NOT NULL,
    instante        DATETIME     NOT NULL,
    noche_operativa DATE         NOT NULL,
    nivel_aforo     TINYINT      NULL,
    cola_min        INT          NULL,
    precio_entrada  DECIMAL(6,2) NULL,
    precio_copa     DECIMAL(6,2) NULL,
    distancia_m     DOUBLE       NOT NULL,
    estado          ENUM('VALIDO', 'SOSPECHOSO', 'CONSENSUADO', 'DESCARTADO') NOT NULL,
    simulacion_id   BIGINT       NULL,
    es_malicioso    BOOLEAN      NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_reporte_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id),
    CONSTRAINT fk_reporte_local FOREIGN KEY (local_id) REFERENCES local(id),
    CONSTRAINT fk_reporte_simulacion FOREIGN KEY (simulacion_id) REFERENCES simulacion(id) ON DELETE CASCADE,
    CONSTRAINT chk_reporte_aforo CHECK (nivel_aforo IS NULL OR nivel_aforo BETWEEN 1 AND 5),
    CONSTRAINT chk_reporte_al_menos_uno CHECK (COALESCE(nivel_aforo, cola_min, precio_entrada, precio_copa) IS NOT NULL),
    INDEX idx_reporte_local_instante (local_id, instante),
    INDEX idx_reporte_usuario_instante (usuario_id, instante)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE voto (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    reporte_id BIGINT       NOT NULL,
    usuario_id BIGINT       NOT NULL,
    instante   DATETIME     NOT NULL,
    confirma   BOOLEAN      NOT NULL,
    peso       DECIMAL(3,2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_voto_reporte FOREIGN KEY (reporte_id) REFERENCES reporte(id) ON DELETE CASCADE,
    CONSTRAINT fk_voto_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id),
    CONSTRAINT uq_voto_reporte_usuario UNIQUE (reporte_id, usuario_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE cambio_reputacion (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    usuario_id       BIGINT       NOT NULL,
    reporte_id       BIGINT       NOT NULL,
    delta            DECIMAL(4,2) NOT NULL,
    valor_resultante DECIMAL(3,2) NOT NULL,
    motivo           VARCHAR(100) NOT NULL,
    instante         DATETIME     NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_cambio_rep_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id),
    CONSTRAINT fk_cambio_rep_reporte FOREIGN KEY (reporte_id) REFERENCES reporte(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE estado_franja (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    local_id         BIGINT       NOT NULL,
    franja_inicio    DATETIME     NOT NULL,
    nivel_aforo      TINYINT      NULL,
    cola_min         INT          NULL,
    precio_entrada   DECIMAL(6,2) NULL,
    precio_copa      DECIMAL(6,2) NULL,
    fiabilidad       DECIMAL(4,3) NOT NULL,
    peso_total       DECIMAL(8,3) NOT NULL,
    n_reportes       INT          NOT NULL,
    simulacion_id    BIGINT       NULL,
    -- En MySQL los NULL no colisionan en UNIQUE; esta columna permite unicidad también en datos reales (0)
    simulacion_clave BIGINT       GENERATED ALWAYS AS (IFNULL(simulacion_id, 0)) STORED,
    PRIMARY KEY (id),
    CONSTRAINT fk_estado_franja_local FOREIGN KEY (local_id) REFERENCES local(id) ON DELETE CASCADE,
    CONSTRAINT fk_estado_franja_sim FOREIGN KEY (simulacion_id) REFERENCES simulacion(id) ON DELETE CASCADE,
    CONSTRAINT uq_estado_franja UNIQUE (local_id, franja_inicio, simulacion_clave)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE favorito (
    usuario_id BIGINT   NOT NULL,
    local_id   BIGINT   NOT NULL,
    fecha      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (usuario_id, local_id),
    CONSTRAINT fk_favorito_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE CASCADE,
    CONSTRAINT fk_favorito_local FOREIGN KEY (local_id) REFERENCES local(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE alerta (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    local_id        BIGINT       NOT NULL,
    tipo            ENUM('DISCREPANCIA_PRECIO', 'LOCAL_VACIO') NOT NULL,
    inicio          DATETIME     NOT NULL,
    fin             DATETIME     NULL,
    valor_detectado VARCHAR(120) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_alerta_local FOREIGN KEY (local_id) REFERENCES local(id) ON DELETE CASCADE,
    INDEX idx_alerta_local_tipo_fin (local_id, tipo, fin)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE notificacion (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    alerta_id  BIGINT   NOT NULL,
    usuario_id BIGINT   NOT NULL,
    leida      BOOLEAN  NOT NULL DEFAULT FALSE,
    fecha      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_notif_alerta FOREIGN KEY (alerta_id) REFERENCES alerta(id) ON DELETE CASCADE,
    CONSTRAINT fk_notif_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE CASCADE,
    CONSTRAINT uq_notif_alerta_usuario UNIQUE (alerta_id, usuario_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
