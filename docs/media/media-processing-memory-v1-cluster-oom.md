# Media processing memory v1: photos failing in the cluster (OOM)

Date: 2026-12-09. Reported by Marko on the local k3s cluster (http://localhost:8070): photos "bug out" and uploads
fail now and then.

## What happened

- The media pod had restarted 6 times; Kubernetes gave the reason `OOMKilled` (exit 137). Each kill came right after
  a few photos were uploaded (16:10 and 16:19 UTC).
- While Media was down (about 20 to 40 seconds per restart) the gateway answered `POST /api/v1/media/images` and the
  completion and status calls with 503 (connection refused, then its circuit breaker `media` open). The web app gave
  up on the whole upload and showed an error, although the images that had been completed were processed after the
  restart (their event publications were delivered again).
- Reproduced: five 12-megapixel photos uploaded at once pushed the container from 420 MB to over 860 MB in a few
  seconds and it was killed again.

## Why

1. **Processing had no memory limit of its own.** Each upload is processed by an event listener on Spring's task
   executor (8 threads), so up to 8 photos are decoded at the same time. A decoded photo takes about 8 bytes per pixel
   while it is resized (the decoded pixels plus an upright copy): about 100 MB for a 12 MP phone photo, 400 MB for the
   largest allowed (50 MP). WebP encoding (libwebp) needs native memory outside the heap on top of that.
2. **The JVMs used 75 % of the container's memory as heap.** A 900 Mi container left about 225 Mi for everything
   outside the heap (metaspace, code cache, threads, Kafka and Netty buffers, libwebp). The idle media service already
   used 720 Mi of its 900 Mi; a few photos went over the limit and the kernel killed the container. The other services
   sat at 60 to 90 % of their limits too (the gateway at 457 of 512 Mi).

Not the cause (checked): the Ingress has no body-size limit in the way (uploads go straight to S3Mock with a presigned
URL), stored images are served fine (200, `image/webp`), and the frontend asks for all tickets of a batch in one
request, so the gateway's upload rate limit (feature/redis-rate-limits: 5 announcements at once, then one every 2 s)
is not hit by normal use.

## Fix

- **Megapixel budget in Media** (`ImageIoImageProcessor`): before decoding, an image takes one permit per started
  megapixel from a fair semaphore of `app.media.processing-megapixels` (`MEDIA_PROCESSING_MEGAPIXELS`, default 50:
  four phone photos at once); the others wait their turn. An image larger than the budget is processed alone. The
  full-size pixels are released before the variants are encoded.
- **Heap share in the charts:** `carsharing-common` sets `-XX:MaxRAMPercentage` from `jvm.maxRamPercentage`, default
  60 (was a fixed 75). Media gets 768 Mi requested, 1536 Mi limit and 50 % heap; the gateway's limit is 768 Mi (Netty
  may take as much direct memory as the heap).
- **Web app** (`useImageUpload`): asking for tickets and completing an upload are retried a few times on 429, 502,
  503 and 504, and polling for the processed images keeps going through them, so a short outage delays the photos
  instead of losing them.

## Checked

After redeploying, the same test (and larger batches) is in the thread's report; see the commit history of
fix/media-memory.
