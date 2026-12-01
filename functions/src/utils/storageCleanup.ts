import * as logger from "firebase-functions/logger";
import { getStorage } from "firebase-admin/storage";

function isNotFoundError(err: unknown): boolean {
  if (!err || typeof err !== "object") return false;
  const code = (err as { code?: unknown }).code;
  return code === 404 || code === "404" || code === "storage/object-not-found";
}

export async function deleteStorageFileQuietly(path: string | null | undefined): Promise<void> {
  const trimmed = path?.trim();
  if (!trimmed) return;
  try {
    await getStorage().bucket().file(trimmed).delete({ ignoreNotFound: true });
  } catch (err) {
    if (!isNotFoundError(err)) {
      logger.warn(`Failed to delete storage file "${trimmed}"`, err);
    }
  }
}

export async function deleteStoragePrefixQuietly(prefix: string): Promise<void> {
  const trimmed = prefix.trim();
  if (!trimmed) return;
  try {
    await getStorage().bucket().deleteFiles({ prefix: trimmed, force: true });
  } catch (err) {
    if (!isNotFoundError(err)) {
      logger.warn(`Failed to delete storage prefix "${trimmed}"`, err);
    }
  }
}
