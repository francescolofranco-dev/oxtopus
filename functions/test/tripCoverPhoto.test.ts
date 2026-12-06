import { describe, expect, it, vi } from "vitest";
import {
  handleTripCoverPhotoRequest,
  TripCoverPhotoDeps,
  TripCoverResponse,
} from "../src/http/tripCoverPhoto";

function createMockResponse() {
  const headers: Record<string, string> = {};
  let statusCode = 200;
  let sentBody: unknown = undefined;

  const res: TripCoverResponse = {
    status(code: number) {
      statusCode = code;
      return res;
    },
    set(header: string, value: string) {
      headers[header.toLowerCase()] = value;
      return res;
    },
    send(body?: unknown) {
      sentBody = body;
    },
  };

  return {
    res,
    get statusCode() {
      return statusCode;
    },
    get headers() {
      return headers;
    },
    get body() {
      return sentBody;
    },
  };
}

describe("handleTripCoverPhotoRequest", () => {
  const baseDeps: TripCoverPhotoDeps = {
    getTripCoverPath: vi.fn().mockResolvedValue(null),
    downloadCoverImage: vi.fn().mockResolvedValue(null),
  };

  it("returns 405 for non-GET/HEAD requests", async () => {
    const mock = createMockResponse();
    await handleTripCoverPhotoRequest({ method: "POST", query: { t: "abc123456789" } }, mock.res, baseDeps);

    expect(mock.statusCode).toBe(405);
    expect(mock.headers.allow).toBe("GET, HEAD");
  });

  it("returns 400 when t query parameter is missing or invalid", async () => {
    const missing = createMockResponse();
    await handleTripCoverPhotoRequest({ method: "GET", query: {} }, missing.res, baseDeps);
    expect(missing.statusCode).toBe(400);

    const shortToken = createMockResponse();
    await handleTripCoverPhotoRequest({ method: "GET", query: { t: "short" } }, shortToken.res, baseDeps);
    expect(shortToken.statusCode).toBe(400);

    const invalidChars = createMockResponse();
    await handleTripCoverPhotoRequest(
      { method: "GET", query: { t: "../etc/passwd" } },
      invalidChars.res,
      baseDeps
    );
    expect(invalidChars.statusCode).toBe(400);
  });

  it("returns 404 when trip or coverPhotoStoragePath is missing", async () => {
    const deps: TripCoverPhotoDeps = {
      getTripCoverPath: vi.fn().mockResolvedValue(null),
      downloadCoverImage: vi.fn(),
    };
    const mock = createMockResponse();
    await handleTripCoverPhotoRequest(
      { method: "GET", query: { t: "tripShareTok123" } },
      mock.res,
      deps
    );

    expect(mock.statusCode).toBe(404);
    expect(mock.headers["cache-control"]).toBe("public, max-age=60");
    expect(deps.downloadCoverImage).not.toHaveBeenCalled();
  });

  it("returns 404 for invalid or traversal coverPhotoStoragePath", async () => {
    const deps: TripCoverPhotoDeps = {
      getTripCoverPath: vi.fn().mockResolvedValue("trips/tripShareTok123/cover/../secret.jpg"),
      downloadCoverImage: vi.fn(),
    };
    const mock = createMockResponse();
    await handleTripCoverPhotoRequest(
      { method: "GET", query: { t: "tripShareTok123" } },
      mock.res,
      deps
    );

    expect(mock.statusCode).toBe(404);
    expect(deps.downloadCoverImage).not.toHaveBeenCalled();
  });

  it("returns 200 with image bytes and headers for a valid cover photo", async () => {
    const imageBytes = Buffer.from([0x89, 0x50, 0x4e, 0x47]);
    const deps: TripCoverPhotoDeps = {
      getTripCoverPath: vi.fn().mockResolvedValue("trips/tripShareTok123/cover/c1.png"),
      downloadCoverImage: vi.fn().mockResolvedValue({
        contentType: "image/png",
        bytes: imageBytes,
      }),
    };
    const mock = createMockResponse();
    await handleTripCoverPhotoRequest(
      { method: "GET", query: { t: "tripShareTok123" } },
      mock.res,
      deps
    );

    expect(mock.statusCode).toBe(200);
    expect(mock.headers["content-type"]).toBe("image/png");
    expect(mock.headers["cache-control"]).toBe("public, max-age=300");
    expect(mock.headers["x-content-type-options"]).toBe("nosniff");
    expect(mock.body).toEqual(imageBytes);
  });

  it("returns 200 with empty body for HEAD requests", async () => {
    const imageBytes = Buffer.from([0xff, 0xd8, 0xff]);
    const deps: TripCoverPhotoDeps = {
      getTripCoverPath: vi.fn().mockResolvedValue("trips/tripShareTok123/cover/c1.jpg"),
      downloadCoverImage: vi.fn().mockResolvedValue({
        contentType: "image/jpeg",
        bytes: imageBytes,
      }),
    };
    const mock = createMockResponse();
    await handleTripCoverPhotoRequest(
      { method: "HEAD", query: { t: "tripShareTok123" } },
      mock.res,
      deps
    );

    expect(mock.statusCode).toBe(200);
    expect(mock.headers["content-type"]).toBe("image/jpeg");
    expect(mock.body).toBeUndefined();
  });
});
