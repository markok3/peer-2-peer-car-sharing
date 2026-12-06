# Media module, v2: permanent public URLs, `ImageProcessed`

Iteration 2 of the image module (`com.carsharing.media`), 2026-12-06, branch `feature/media`. v1
(`media-module-v1-presigned-s3-webp.md`) stays as it was; this file only describes what changed and why.

## What changed from v1

| | v1 | v2 |
|---|---|---|
| Public image URLs | Presigned (expire after 1 hour); CDN only if configured | **Permanent**: `<public-base-url>/public/<id>/v<spec>/<variant>.webp`, cacheable forever |
| Private image URLs | Presigned | Presigned (unchanged), only after `Image.isViewableBy` |
| Keys | `images/<id>/master.webp`, `images/<id>/v<spec>/<variant>.webp` | `masters/<id>.webp`, `public/<id>/v<spec>/<variant>.webp`, `private/<id>/v<spec>/<variant>.webp` (uploads unchanged: `uploads/<id>`) |
| Event for other modules | `ImageReady` (ids only, once) | **`ImageProcessed`** (ids + variant URLs and sizes, after every processing). `ImageReady` removed |
| Who stores URLs | Nobody (resolve at read time) | Owner modules store the public URLs in their own entities (a listing's car photos, a host's avatar) |
| Config | `app.media.cdn-base-url` (optional) | `app.media.public-base-url` (required; `MEDIA_PUBLIC_BASE_URL`) |

## Why

Car photos are shown on every search result, listing page and booking, to visitors who are not logged in. They
should:

- load straight from a CDN close to the visitor, without a call to our API first;
- be cacheable forever by browsers and the CDN (a presigned URL changes on every request, so it defeats caching);
- be storable by Listing and Hosts in their own tables, so a listing page needs no call to Media at all
  (split-readiness: no synchronous cross-module call to serve a request).

Documents (a driver's license photo) must never be reachable by URL alone, so private images keep presigned URLs
that last an hour and are handed out only after the access check.

## How a production system works

```
                      ┌────────────── upload (presigned PUT) ───────────────┐
Browser ── API ──▶ Media: tickets, completion, access checks                 ▼
   │                │                                          S3 bucket (private, Block Public Access)
   │                │ ImageProcessed (outbox)                     uploads/   raw files, deleted after 1 day (lifecycle)
   │                ▼                                             masters/   cleaned originals, never public
   │           Listing / Hosts store                              private/   documents, presigned GET only
   │           imageId + public URLs                              public/    variants of public images
   │                                                                  ▲
   └──── <img src="https://images.example.com/public/<id>/v1/medium.webp">
                       CloudFront (Origin Access Control, only public/*), cached at the edge for a year
```

1. **One private S3 bucket**, Block Public Access on, default encryption. Nothing in it is public by itself.
2. **CloudFront** in front of the bucket with Origin Access Control. Its behavior (and the bucket policy) allows only
   `public/*`, so masters, raw uploads and private variants cannot be fetched through the CDN even when someone
   guesses an id. A custom domain (for example `images.<your-domain>`) is `MEDIA_PUBLIC_BASE_URL`.
3. **Public URLs never change** for a given image and variant specification. Objects are written with
   `Cache-Control: public, max-age=31536000, immutable`. When the variant sizes change (`VariantSpec.CURRENT`
   version 2), reprocessing writes new keys (`v2/`) and publishes `ImageProcessed` again; owner modules replace the
   URLs they hold. Old `v1/` objects stay (no deletes), so pages cached with old URLs keep working.
4. **Private images**: the API checks who asks (uploader or staff) and returns presigned GET URLs valid for an hour,
   written with `Cache-Control: private`. They are never stored by anyone.
5. **Uploads** stay presigned PUTs straight into `uploads/`; the API never handles the bytes.
6. **IAM role** for the API: `s3:PutObject`, `s3:GetObject` on the bucket; no access keys in configuration.
7. **Lifecycle rules**: expire `uploads/` after 1 day, abort incomplete multipart uploads after 1 day.
8. **CORS** on the bucket for the frontend origin (`PUT`, header `content-type`).
9. **Frontend**: allow the CDN domain in `next.config` (`images.remotePatterns`) and render the variant that fits
   (`thumbnail` in grids, `medium` on detail pages, `large` full screen).

Locally the same URLs work against S3Mock: `MEDIA_PUBLIC_BASE_URL` defaults to
`http://localhost:9090/carsharing-media`, so a public variant is
`http://localhost:9090/carsharing-media/public/<id>/v1/medium.webp`, loadable without signing. (S3Mock does not
enforce access at all, so locally even `private/` objects would load by URL; real S3 refuses them.)

## The event other modules use

```java
package com.carsharing.media.events;

record ImageProcessed(UUID eventId, Instant occurredAt, UUID imageId,
                      String uploaderKind,   // RENTER | HOST | STAFF
                      UUID uploaderId,       // Keycloak sub of the uploader
                      String access,         // PUBLIC | PRIVATE
                      int specVersion, int width, int height,
                      List<Variant> variants) implements DomainEvent {
    record Variant(String name,   // thumbnail | small | medium | large (always all four)
                   String url,    // absolute permanent URL for PUBLIC, null for PRIVATE
                   int width, int height) { }
}
```

- Published the first time an image is processed and again after every reprocessing: upsert by `imageId`, and ignore
  an event whose `specVersion` is lower than the one already stored (redelivery or out of order).
- To make sure a caller attaches only their own images, keep `(imageId, uploaderId)` from the event and check it in
  the owning aggregate (for example `Listing.publish` requires every photo to be a processed image of its host).
- `ImageRejected(eventId, occurredAt, imageId, uploaderKind, uploaderId, reason)` is unchanged.
- Allowed dependency for a consumer: `"media :: events"`.

The URLs come from a domain interface, `PublicImageUrls` (implemented by `ConfiguredPublicImageUrls`: public base
URL + key, and only for keys under `public/`), passed to `Image.markProcessed`, so the aggregate still registers the
event itself.

## Verified locally (2026-12-06)

Fresh PostgreSQL + Keycloak + S3Mock:

- 4-file batch → 3 READY with permanent `public/` URLs that load without any signature, 1 REJECTED;
- a renter's private image is stored under `private/`, its URLs are presigned, it is 403 for anonymous and other
  accounts and 200 for its uploader and staff;
- 7 `ImageProcessed` events delivered (3 public, 1 private with `url = null`, 3 again after reprocessing), all event
  publications completed;
- variants still WebP without EXIF/GPS, upright, PNG transparency kept;
- `ApplicationModules.verify()` passes; the `events` named interface is `ImageProcessed`, `ImageProcessed.Variant`,
  `ImageRejected`.
