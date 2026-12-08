import base64
import binascii
import os
from pathlib import Path, PurePosixPath
from secrets import token_hex

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

from app.core.config import Settings

MAGIC = b"LUMA1"
NONCE_SIZE = 12


class StorageConfigurationError(RuntimeError):
    pass


class StorageCorruptionError(RuntimeError):
    pass


class EncryptedLocalStorage:
    def __init__(self, root: Path, key: bytes):
        if len(key) != 32:
            raise StorageConfigurationError("La clave de almacenamiento debe tener 32 bytes")
        self.root = root.resolve()
        self.cipher = AESGCM(key)

    @classmethod
    def from_settings(cls, settings: Settings) -> "EncryptedLocalStorage":
        if settings.storage_encryption_key is None:
            raise StorageConfigurationError("STORAGE_ENCRYPTION_KEY no está configurada")

        encoded_key = settings.storage_encryption_key.get_secret_value()
        padded_key = encoded_key + "=" * (-len(encoded_key) % 4)
        try:
            key = base64.b64decode(padded_key, altchars=b"-_", validate=True)
        except (binascii.Error, ValueError) as error:
            raise StorageConfigurationError("STORAGE_ENCRYPTION_KEY no es válida") from error
        return cls(settings.storage_path, key)

    def put(self, object_key: str, plaintext: bytes) -> None:
        destination = self._path_for(object_key)
        destination.parent.mkdir(parents=True, exist_ok=True)
        nonce = os.urandom(NONCE_SIZE)
        encrypted = MAGIC + nonce + self.cipher.encrypt(
            nonce,
            plaintext,
            object_key.encode("utf-8"),
        )
        temporary = destination.with_name(f"{destination.name}.{token_hex(8)}.tmp")
        try:
            with temporary.open("xb") as output:
                output.write(encrypted)
            os.replace(temporary, destination)
        finally:
            if temporary.exists():
                temporary.unlink()

    def get(self, object_key: str) -> bytes:
        path = self._path_for(object_key)
        try:
            stored = path.read_bytes()
        except FileNotFoundError:
            raise
        if len(stored) <= len(MAGIC) + NONCE_SIZE or stored[:len(MAGIC)] != MAGIC:
            raise StorageCorruptionError("El archivo cifrado no tiene un formato válido")

        nonce = stored[len(MAGIC):len(MAGIC) + NONCE_SIZE]
        ciphertext = stored[len(MAGIC) + NONCE_SIZE:]
        try:
            return self.cipher.decrypt(nonce, ciphertext, object_key.encode("utf-8"))
        except InvalidTag as error:
            raise StorageCorruptionError("No se pudo verificar el archivo cifrado") from error

    def delete(self, object_key: str) -> None:
        path = self._path_for(object_key)
        if path.exists():
            path.unlink()

    def _path_for(self, object_key: str) -> Path:
        relative = PurePosixPath(object_key)
        if relative.is_absolute() or not relative.parts or any(
            part in ("", ".", "..") for part in relative.parts
        ):
            raise ValueError("La clave del objeto no es válida")
        path = self.root.joinpath(*relative.parts).resolve()
        if not path.is_relative_to(self.root):
            raise ValueError("La clave del objeto no es válida")
        return path
