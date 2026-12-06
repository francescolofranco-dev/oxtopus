import { getFirestore } from "firebase-admin/firestore";
import { getStorage } from "firebase-admin/storage";
import { onRequest } from "firebase-functions/v2/https";

const SHARE_TOKEN_REGEX = /^[A-Za-z0-9_-]{10,128}$/;
const ALLOWED_IMAGE_MIME_REGEX = /^image\/(jpeg|webp|png)$/;

export interface TripCoverRequest {
  method?: string;
  query?: Record<string, unknown>;
}

export interface TripCoverResponse {
  status: (code: number) => TripCoverResponse;
  set: (header: string, value: string) => TripCoverResponse;
  send: (body?: unknown) => void;
}

export interface TripCoverPhotoDeps {
  getTripCoverPath: (shareToken: string) => Promise<string | null>;
  downloadCoverImage: (
    storagePath: string
  ) => Promise<{ contentType: string; bytes: Buffer } | null>;
}

function getDefaultDeps(): TripCoverPhotoDeps {
  return {
    async getTripCoverPath(shareToken: string): Promise<string | null> {
      const snap = await getFirestore().collection("trips").doc(shareToken).get();
      if (!snap.exists) {
        return null;
      }
      const data = snap.data() as { coverPhotoStoragePath?: unknown } | undefined;
      return typeof data?.coverPhotoStoragePath === "string"
        ? data.coverPhotoStoragePath.trim()
        : null;
    },
    async downloadCoverImage(
      storagePath: string
    ): Promise<{ contentType: string; bytes: Buffer } | null> {
      const bucket = getStorage().bucket();
      const file = bucket.file(storagePath);
      const [exists] = await file.exists();
      if (!exists) {
        return null;
      }
      const [metadata] = await file.getMetadata();
      const rawContentType =
        typeof metadata.contentType === "string" ? metadata.contentType.trim().toLowerCase() : "";
      const contentType = ALLOWED_IMAGE_MIME_REGEX.test(rawContentType)
        ? rawContentType
        : "image/jpeg";
      const [bytes] = await file.download();
      return { contentType, bytes };
    },
  };
}

export async function handleTripCoverPhotoRequest(
  req: TripCoverRequest,
  res: TripCoverResponse,
  deps: TripCoverPhotoDeps = getDefaultDeps()
): Promise<void> {
  const method = (req.method ?? "GET").toUpperCase();
  if (method !== "GET" && method !== "HEAD") {
    res.set("Allow", "GET, HEAD");
    res.status(405).send("Method Not Allowed");
    return;
  }

  const rawToken = req.query?.t;
  const shareToken = typeof rawToken === "string" ? rawToken.trim() : "";
  if (!SHARE_TOKEN_REGEX.test(shareToken)) {
    res.status(400).send("Invalid trip token");
    return;
  }

  const coverPath = await deps.getTripCoverPath(shareToken);
  const expectedPrefix = `trips/${shareToken}/cover/`;
  if (!coverPath || !coverPath.startsWith(expectedPrefix) || coverPath.includes("..")) {
    res.set("Cache-Control", "public, max-age=60");
    res.status(404).send("Not Found");
    return;
  }

  const image = await deps.downloadCoverImage(coverPath);
  if (!image) {
    res.set("Cache-Control", "public, max-age=60");
    res.status(404).send("Not Found");
    return;
  }

  res.set("Content-Type", image.contentType);
  res.set("Cache-Control", "public, max-age=300");
  res.set("X-Content-Type-Options", "nosniff");
  if (method === "HEAD") {
    res.status(200).send();
    return;
  }
  res.status(200).send(image.bytes);
}

export const tripCoverPhoto = onRequest(
  { cors: true, invoker: "public" },
  async (req, res) => {
    await handleTripCoverPhotoRequest(req, res);
  }
);
