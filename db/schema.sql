-- 20241476-김도훈-(2026-12-05)
-- MovieTier 테이블 생성. 여러 번 실행해도 안전하다(IF NOT EXISTS).
-- 영화·장르·인물·OTT 회사의 기본키는 TMDB id를 그대로 쓴다.

SET NAMES utf8mb4;

-- 회원과 테스트 사용자
CREATE TABLE IF NOT EXISTS users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(20)  NOT NULL,
    password_hash CHAR(60)     NOT NULL,
    display_name  VARCHAR(20)  NOT NULL,
    role          ENUM('USER','ADMIN') NOT NULL DEFAULT 'USER',
    is_demo       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- TMDB에서 수집한 영화
CREATE TABLE IF NOT EXISTS movies (
    id                   INT          NOT NULL PRIMARY KEY COMMENT 'TMDB movie id',
    title                VARCHAR(255) NOT NULL COMMENT '한국어 제목(없으면 원제)',
    original_title       VARCHAR(255) NOT NULL,
    original_language    VARCHAR(8)   NOT NULL,
    release_date         DATE         NULL,
    release_year         SMALLINT     NULL,
    overview             TEXT         NULL,
    poster_path          VARCHAR(100) NULL,
    backdrop_path        VARCHAR(100) NULL,
    runtime              SMALLINT     NULL,
    popularity           DECIMAL(10,3) NOT NULL DEFAULT 0,
    vote_average         DECIMAL(4,2) NOT NULL DEFAULT 0,
    vote_count           INT          NOT NULL DEFAULT 0,
    imdb_id              VARCHAR(16)  NULL,
    source               ENUM('COLLECT','SEARCH') NOT NULL DEFAULT 'COLLECT',
    detail_fetched_at    DATETIME     NULL COMMENT '상세(감독·출연·OTT) 보강 시각',
    providers_fetched_at DATETIME     NULL COMMENT '국내 OTT 캐시 시각(7일 유효)',
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_movies_release_year (release_year),
    KEY idx_movies_release_date (release_date),
    KEY idx_movies_language (original_language),
    KEY idx_movies_popularity (popularity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- TMDB 장르(한국어 이름)
CREATE TABLE IF NOT EXISTS genres (
    id   INT         NOT NULL PRIMARY KEY COMMENT 'TMDB genre id',
    name VARCHAR(50) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS movie_genres (
    movie_id INT NOT NULL,
    genre_id INT NOT NULL,
    PRIMARY KEY (movie_id, genre_id),
    KEY idx_movie_genres_genre (genre_id, movie_id),
    CONSTRAINT fk_movie_genres_movie FOREIGN KEY (movie_id) REFERENCES movies (id) ON DELETE CASCADE,
    CONSTRAINT fk_movie_genres_genre FOREIGN KEY (genre_id) REFERENCES genres (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 감독·주요 출연
CREATE TABLE IF NOT EXISTS people (
    id           INT          NOT NULL PRIMARY KEY COMMENT 'TMDB person id',
    name         VARCHAR(255) NOT NULL,
    profile_path VARCHAR(100) NULL,
    KEY idx_people_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS movie_credits (
    movie_id   INT     NOT NULL,
    person_id  INT     NOT NULL,
    role       ENUM('DIRECTOR','CAST') NOT NULL,
    cast_order TINYINT NULL,
    PRIMARY KEY (movie_id, person_id, role),
    KEY idx_movie_credits_person (person_id),
    CONSTRAINT fk_movie_credits_movie FOREIGN KEY (movie_id) REFERENCES movies (id) ON DELETE CASCADE,
    CONSTRAINT fk_movie_credits_person FOREIGN KEY (person_id) REFERENCES people (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 사용자 티어: 사람마다 영화 하나에 티어 하나(기본키로 보장). 점수 S=5 … D=1
CREATE TABLE IF NOT EXISTS tiers (
    user_id    INT      NOT NULL,
    movie_id   INT      NOT NULL,
    score      TINYINT  NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, movie_id),
    KEY idx_tiers_movie (movie_id, score),
    CONSTRAINT chk_tiers_score CHECK (score BETWEEN 1 AND 5),
    CONSTRAINT fk_tiers_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_tiers_movie FOREIGN KEY (movie_id) REFERENCES movies (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 국내 OTT 회사
CREATE TABLE IF NOT EXISTS watch_providers (
    id        INT          NOT NULL PRIMARY KEY COMMENT 'TMDB provider id',
    name      VARCHAR(100) NOT NULL,
    logo_path VARCHAR(100) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 영화별 국내 정액제(flatrate) OTT 캐시
CREATE TABLE IF NOT EXISTS movie_watch_providers (
    movie_id         INT      NOT NULL,
    provider_id      INT      NOT NULL,
    display_priority SMALLINT NULL,
    PRIMARY KEY (movie_id, provider_id),
    KEY idx_mwp_provider (provider_id, movie_id),
    CONSTRAINT fk_mwp_movie FOREIGN KEY (movie_id) REFERENCES movies (id) ON DELETE CASCADE,
    CONSTRAINT fk_mwp_provider FOREIGN KEY (provider_id) REFERENCES watch_providers (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- MDBList 외부 평점 캐시
CREATE TABLE IF NOT EXISTS external_ratings (
    movie_id    INT      NOT NULL PRIMARY KEY,
    status      ENUM('OK','NOT_FOUND','ERROR') NOT NULL,
    imdb_rating DECIMAL(3,1) NULL,
    imdb_votes  INT      NULL,
    rt_critic   TINYINT UNSIGNED NULL,
    rt_audience TINYINT UNSIGNED NULL,
    fetched_at  DATETIME NOT NULL,
    CONSTRAINT fk_external_ratings_movie FOREIGN KEY (movie_id) REFERENCES movies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- TMDB 수집 기록
CREATE TABLE IF NOT EXISTS collect_logs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_type        VARCHAR(20)  NOT NULL COMMENT 'INITIAL_LIST, DETAIL, LATEST, WELL_KNOWN',
    status          ENUM('RUNNING','SUCCESS','PARTIAL','FAILED') NOT NULL,
    requested_count INT          NOT NULL DEFAULT 0,
    inserted_count  INT          NOT NULL DEFAULT 0,
    updated_count   INT          NOT NULL DEFAULT 0,
    failed_count    INT          NOT NULL DEFAULT 0,
    message         VARCHAR(1000) NULL,
    triggered_by    INT          NULL,
    started_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at     DATETIME     NULL,
    KEY idx_collect_logs_started (started_at),
    CONSTRAINT fk_collect_logs_user FOREIGN KEY (triggered_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
