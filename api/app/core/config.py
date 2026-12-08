from functools import lru_cache
from pathlib import Path

from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict

# .env vive en la raíz del repositorio (junto a docker-compose.yml).
REPO_ROOT = Path(__file__).resolve().parents[3]


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=REPO_ROOT / ".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    database_url: str | None = None
    oidc_issuer_url: str | None = None
    oidc_jwks_url: str | None = None
    oidc_audience: str | None = None
    storage_encryption_key: SecretStr | None = None
    storage_path: Path = REPO_ROOT / "storage" / "api"


@lru_cache
def get_settings() -> Settings:
    return Settings()
