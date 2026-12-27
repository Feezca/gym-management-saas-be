-- The JWT refresh token (with typ and jti claims) does not fit in VARCHAR(255)
ALTER TABLE refresh_tokens
    ALTER COLUMN token TYPE TEXT;
