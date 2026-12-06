# Media module, v1: presigned S3 uploads, WebP variants

Iteration 1 of the image upload module (`com.carsharing.media`). Written 2026-12-06 on branch `feature/media`.

## Why a separate module

Images are a **generic subdomain**, like Notifications: every context needs them (a car's photos in Listing, a
host's profile photo in Hosts, a driver's license photo in Renters), but none of them should own storage, resizing or
S3 credentials. So Media:

- knows nothing about cars, listings, renters or hosts. It stores *images*, uploaded by an account (kind + id);
- is referenced **by image id only**. Other modules keep a plain `UUID` (for example `Listing.photoIds`), never a URL,
  a file or a foreign key;
- depends only on `shared` (`@ApplicationModule(allowedDependencies = {"shared"})`, checked with
  `ApplicationModules.verify()`), so it can be extracted into its own service unchanged: its REST API and its two
  events are its whole contract.

## Upload flow (one file or many)

```
Browser                         API (Media)                          S3 (S3Mock locally)
  │ POST /api/v1/media/images     │                                      │
  │  {access, files:[{type,size}]}│ Image.requestUpload × n (checks)     │
  │ ◀── n tickets (presigned PUT) │ rows: AWAITING_UPLOAD                │
  │ PUT file 1..n (in parallel) ──┼─────────────────────────────────────▶│ uploads/<id>
  │ POST /images/{id}/completion  │ HEAD uploads/<id> → size ok?         │
  │ ◀── 202 {status: UPLOADED}    │ UPLOADED + ImageUploaded (outbox)    │
  │                               │ ── async listener ──                 │
  │                               │ read upload, sniff, check pixels,    │
  │                               │ rotate, strip metadata, resize,      │
  │                               │ write WebP master + 4 variants ─────▶│ images/<id>/...
  │                               │ READY + ImageReady (or REJECTED)     │
  │ GET /images?ids=a,b,c         │ presigned GET URLs (or CDN URLs)     │
```

Multiple files: `POST /api/v1/media/images` takes 1..20 files (the most photos a listing can have) and returns one
ticket per file, in the same order. All files are checked first, so either every file gets a ticket or the request
fails with one clear error. Each file then uploads and completes on its own (in parallel), so one slow or failed
file never blocks the others. Polling the batch `GET /images?ids=...` shows them all.

## Decisions and why

| Decision | Why |
|---|---|
| **Presigned PUT straight to S3**, not through the backend | The API never streams megabytes: no threads or memory tied up, no request size limits, uploads scale with S3. The ticket signs bucket, key, `Content-Type` and `Content-Length`, expires after 10 minutes, and the key is chosen by the server. Trade-off: one extra call (completion); in AWS this can later be replaced by S3 event notifications → SQS. |
| **Check twice: declared, then real** | At ticket time `Image.requestUpload` refuses wrong types (only JPEG, PNG, WebP) and files over 20 MB before a byte is sent. At completion the real size in S3 must match the declared size (S3 enforces it through the signature; S3Mock does not, so the aggregate checks it too). |
| **Content sniffing** | The format is found from the file's magic bytes (ImageIO readers), never from its name or `Content-Type`. A text file named `.jpg` is rejected ("The file is not an image"); a GIF or BMP is rejected as unsupported. |
| **Decompression-bomb guard** | Width × height is read from the header only, and images above 50 megapixels are rejected before their pixels are decoded. |
| **Strip EXIF/GPS** | Phone photos carry the GPS position of the owner's home, camera serials and timestamps. Only pixels are re-encoded, so no stored file (master or variant) has any metadata. The EXIF orientation is applied first, so photos stay upright. The raw upload (`uploads/`) still has its metadata: it is private, read only by processing, and removed by a bucket lifecycle rule after one day (no delete in code, see "No hard deletes"). |
| **Asynchronous processing via events** | Completion only records `UPLOADED` and registers `ImageUploaded`; an `@ApplicationModuleListener` processes after commit, so the request never waits for resizing. The event publication registry (outbox) keeps the event until processing succeeds: a storage failure is thrown and retried; a bad file is a permanent `REJECTED`. |
| **WebP output** | 25–35 % smaller than JPEG at the same quality, supports transparency (PNG logos stay transparent), supported by every current browser. Encoded with libwebp (`webp-imageio`, native libraries bundled for macOS arm64/x64, Linux, Windows). |
| **Variants** | `thumbnail` 320, `small` 640, `medium` 1280, `large` 1920 px (longest edge, aspect ratio kept, never enlarged), plus a cleaned `master` (≤ 3200 px, quality 0.9) used for reprocessing. Every READY image has all four variants, so the frontend can always ask for any name. Sizes are a versioned `VariantSpec`. |
| **Resize existing images** | Changing the sizes means a new `VariantSpec.CURRENT` version. Staff call `POST /api/v1/admin/media/reprocessing`; each ready image with an older version registers `ImageReprocessingRequested` and gets new variants from its master (not from the raw upload, which is gone). |
| **Deterministic keys** | `uploads/<id>`, `images/<id>/master.webp`, `images/<id>/v<spec>/<variant>.webp`. Derived from the image id, never from the user's file name, so processing twice writes the same objects (idempotent) and keys reveal nothing. The spec version in the key means a variant never changes under its key, so it is served with `Cache-Control: public, max-age=31536000, immutable`. |
| **Private bucket; presigned or CDN reads** | Nothing in the bucket is public. Reads get presigned GET URLs (1 hour). In production put CloudFront with Origin Access Control in front of the bucket and set `MEDIA_CDN_BASE_URL`: public images then get stable CDN URLs, private ones stay presigned. |
| **Public and private images** | The uploader chooses `PUBLIC` (car photos, avatars: anyone may view, also anonymous visitors) or `PRIVATE` (documents such as a driver's license: only the uploader and staff). The rule is `Image.isViewableBy`. |
| **Idempotency** | Completion of an already completed image returns it unchanged; `needsProcessing(spec)` skips work that is done; keys are deterministic; `ImageReady` is published once. Listeners may receive an event twice and nothing breaks. |
| **Storage and processing behind ports** | `IObjectStorage` (AWS SDK v2 adapter `S3ObjectStorage`) and `IImageProcessor` (`ImageIoImageProcessor`). Moving to another store or to libvips changes one class. |
| **Credentials** | Locally static keys for S3Mock. In AWS leave them empty: the SDK's default chain uses the IAM role, so no AWS key is ever in configuration. |

## Does Media need its own table? Yes: `media.images`

Without a table the API would have to ask S3 on every read and could not:

- know **who uploaded** an image, so it could not enforce "only the uploader completes it" or "a private image is
  seen only by its uploader and staff";
- track the **lifecycle** (`AWAITING_UPLOAD → UPLOADED → READY | REJECTED`), show the rejection reason, or make
  processing idempotent;
- list the **variants** with their sizes, or find images made with an older `VariantSpec` to reprocess;
- support split-readiness: the module owns its data in its own schema; nobody joins to it.

The table holds only metadata (status, uploader, access, declared and detected format, master size, keys, variants
as JSONB, spec version), never image bytes. It follows the project rules: `Image` is the aggregate and the JPA
entity at once, audited (`audit.images_aud`), soft-delete only.

## Ubiquitous language

| Term | Meaning |
|---|---|
| Image | One uploaded picture and everything made from it (aggregate, id `ImageId`). |
| Upload ticket | Permission to upload one file: a presigned URL with its signed headers and expiry. |
| Uploader | The account (kind RENTER/HOST/STAFF + id) that asked for the ticket. |
| Master | The cleaned, upright, metadata-free full-size copy (WebP) all variants are made from. |
| Variant | A resized copy: thumbnail, small, medium, large. |
| Variant specification | The versioned list of variant sizes (`VariantSpec`). |
| Access | PUBLIC (anyone) or PRIVATE (uploader and staff). |

## Contract for other modules

- Events (`media.events`, allowed dependency `"media :: events"`):
  - `ImageReady(eventId, occurredAt, imageId, uploaderKind, uploaderId, access)`: once, when the image can be shown.
  - `ImageRejected(eventId, occurredAt, imageId, uploaderKind, uploaderId, reason)`.
- Internal events (`media.domain.event`, not part of the contract): `ImageUploaded`, `ImageReprocessingRequested`.
- How a consumer checks that an id exists and belongs to the caller, without calling Media: listen to `ImageReady`
  and keep a local copy (for example `listing.host_photos(image_id, host_id)`); the consumer's aggregate checks the
  attached ids against it (for example `Listing.publish` requires every photo to be a ready image of its host).
- Consumers store only ids and resolve URLs at read time (`GET /api/v1/media/images?ids=...`). Never copy URLs:
  presigned URLs expire, and CDN URLs come later.

## API

| Method and path | Role | What it does |
|---|---|---|
| `POST /api/v1/media/images` | any login | Announce 1..20 files `{access, files:[{contentType, sizeBytes}]}` → 201, one upload ticket per file |
| `POST /api/v1/media/images/{id}/completion` | uploader | The file is uploaded → 202, processing starts in the background |
| `GET /api/v1/media/images/{id}` | public (private: uploader, staff) | Status, size, variants with URLs |
| `GET /api/v1/media/images?ids=a,b,c` | public (private: uploader, staff) | Up to 100 images in the requested order; unknown and private ones left out |
| `POST /api/v1/admin/media/reprocessing` | STAFF | Queue new variants for images made with an older variant spec (one batch of 500 per call) |

## Local S3: S3Mock

`adobe/s3mock:5.2.3` in docker-compose, port 9090, bucket `carsharing-media` created on start, files kept in the
volume `s3mock-data`. Chosen because it is one container with no setup, answers browser CORS preflights, and is the
tool already used in an earlier project. MinIO, the usual choice, was archived and no longer publishes maintained
community images. Limits to remember: S3Mock does not check presigned signatures or expiry, and does not run
lifecycle rules; real S3 does both.

## Production checklist (AWS)

1. Private bucket, Block Public Access on, default encryption (SSE-S3).
2. CORS on the bucket: `PUT` from the frontend origin, allowed header `content-type`.
3. Lifecycle rules: expire `uploads/` after 1 day; abort incomplete multipart uploads after 1 day.
4. IAM role for the API: `s3:PutObject`, `s3:GetObject` on `arn:aws:s3:::<bucket>/*` (presigned URLs use the
   role's permissions).
5. CloudFront with Origin Access Control on `images/*`, then `MEDIA_CDN_BASE_URL`.
6. Settings: `MEDIA_BUCKET`, `MEDIA_S3_REGION`, `MEDIA_S3_PATH_STYLE=false`, empty `MEDIA_S3_ENDPOINT`,
   `MEDIA_S3_PUBLIC_ENDPOINT` and keys.

## Not done yet (next iterations)

- Listing and Hosts switching from photo URLs to image ids (being built in the host listing wizard thread).
- Expiring tickets that were never completed (`AWAITING_UPLOAD` older than a day) and unused ready images.
- S3 event notifications instead of the completion call; virus scanning; HEIC input (iPhones usually send JPEG
  through the browser's file picker).
- Processing holds a database transaction while it resizes (a few seconds for a 12 MP photo); move the S3 work out of
  the transaction if it becomes a bottleneck.
- `java -jar` prints a JDK warning about native access for libwebp; start with
  `--enable-native-access=ALL-UNNAMED` to silence it.

## Verified locally (smoke test, 2026-12-06)

PostgreSQL + Keycloak + S3Mock + the API:

- one request with 4 files (JPEG with EXIF orientation and GPS, transparent PNG, WebP, a text file named `.jpg`)
  → 4 tickets → 4 PUTs → 4 completions → 3 READY with all variants, 1 REJECTED "The file is not an image";
- a batch containing a GIF, and a 30 MB file, refused before upload (422, no tickets);
- variants are WebP without EXIF (camera name and GPS gone), the portrait photo is upright (2400×3200 master),
  the PNG keeps transparency, variants carry the immutable `Cache-Control`;
- a renter cannot complete a host's upload (403); a private image is 403 for anonymous and other accounts, 200 for its
  uploader and staff, and left out of anonymous batch reads;
- completing before uploading is 422; completing twice is idempotent; a file larger than declared is rejected;
- reprocessing: host 403, staff 202 with 3 images queued, all regenerated; full Envers history in `audit.images_aud`;
- Spring Modulith `ApplicationModules.verify()` passes; Media depends only on `shared`.
