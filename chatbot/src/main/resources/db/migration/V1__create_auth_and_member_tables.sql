CREATE TABLE sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(50) NOT NULL,
    avatar_url VARCHAR(500),
    user_role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    token_version INT NOT NULL DEFAULT 0,
    last_login_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_sys_user_username UNIQUE (username)
);

CREATE INDEX idx_sys_user_status ON sys_user (status);
CREATE INDEX idx_sys_user_role ON sys_user (user_role);

CREATE TABLE member_profile (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT,
    member_no VARCHAR(64) NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    gender VARCHAR(20) NOT NULL,
    phone VARCHAR(32),
    birth_date DATE,
    constitution_type VARCHAR(40) NOT NULL,
    focus_areas VARCHAR(500),
    remark VARCHAR(500),
    status VARCHAR(20) NOT NULL,
    created_by BIGINT,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_profile_member_no UNIQUE (member_no),
    CONSTRAINT uk_member_profile_user_id UNIQUE (user_id),
    CONSTRAINT fk_member_profile_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
);

CREATE INDEX idx_member_profile_status ON member_profile (status);
CREATE INDEX idx_member_profile_constitution ON member_profile (constitution_type);
CREATE INDEX idx_member_profile_updated_at ON member_profile (updated_at);
