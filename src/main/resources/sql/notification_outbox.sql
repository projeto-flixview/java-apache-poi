USE flixview;

CREATE TABLE IF NOT EXISTS notification_outbox (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    title_id INT NOT NULL,
    title VARCHAR(200) NOT NULL,
    title_type VARCHAR(20) NOT NULL,
    release_date DATE NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_until DATETIME NULL,
    last_error TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_notification_outbox_pending (status, next_attempt_at, id),
    KEY idx_notification_outbox_lease (status, locked_until, id)
) ENGINE=InnoDB;

DROP TRIGGER IF EXISTS trg_titulo_notification_outbox_ai;

CREATE TRIGGER trg_titulo_notification_outbox_ai
AFTER INSERT ON titulo
FOR EACH ROW
INSERT INTO notification_outbox (title_id, title, title_type, release_date)
VALUES (
    NEW.idTitulo,
    COALESCE(NEW.title, CONCAT('Título #', NEW.idTitulo)),
    CASE
        WHEN NEW.episodes IS NOT NULL OR NEW.seasons IS NOT NULL THEN 'Série'
        ELSE 'Filme'
    END,
    NEW.release_date
);
