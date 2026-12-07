# Messaging v2: photos in messages and new chats pushed wherever you are

Follows `messaging-v1-plan.md` (kept unchanged). Two changes Marko asked for after trying v1:

1. "Push the new chat in case the user is active when the trip is booked."
2. "Include an option for uploads": the Media module already uploads, checks and resizes images; connect it to the chat.

## 1. New chats and messages reach you on any page

### What v1 did

The backend already pushed everything after commit: Booking's `BookingRequested`/`BookingConfirmed` open the
conversation (`ConversationStarted`) and post the first notice (`MessageSent`), and `MessagingRealtimeListener`
pushes `CONVERSATION_STARTED` and `MESSAGE_SENT` to both participants' open sessions.

The gap was on the frontend: the WebSocket was only opened by the inbox layout (`MessagingLayout`). A host looking at
the dashboard, or a renter on their trip page right after booking, had no connection, so nothing arrived until they
opened the inbox themselves.

### v2

- **One connection for the whole app while a renter or host is signed in.** `MessagingLive` (frontend, messaging
  feature) is mounted by the host portal layout and by the renter site's account menu (only for a renter login). It
  opens the STOMP connection, loads the inbox once so unread counts are known, and turns pushes into store updates,
  exactly like the inbox did before. The inbox no longer opens its own connection.
- **Shared, not reopened on every page.** The renter header is rendered per page, so the connection lives in a small
  module-level manager (`realtimeConnection`): reference-counted, closed only a few seconds after the last user
  unmounts. Moving between pages keeps the same connection, so presence does not flap.
- **Presence now means "has the app open"**, not "has the inbox open". That is what "active" means to the other side.
- **Unread badges:** the host sidebar's Messages item (shadcn `SidebarMenuBadge`) and the renter menu's Inbox item
  show the number of unread messages; the renter's menu button gets a dot.
- **Toasts (sonner):** "New conversation with Ana P." when a booking opens a chat, and "Ana P.: <text>" when the
  counterpart writes in a conversation that is not open on screen, each with an "Open" action. Booking notices in an
  existing conversation only move the badge (the booking itself already sends emails).
- Backend: no change needed for this part; the pushes were already there. A missed push is still repaired by the
  reload after a reconnect.

## 2. Photos in messages

### Scope

- Images only (JPEG, PNG, WebP), because Media handles images only. Other files (PDF, documents) are not built.
- Up to 10 photos per message. A message is text (1 to 2000 characters), photos, or both.
- Photos are Media `PUBLIC` images, like trip inspection photos: permanent, unguessable URLs, so the counterpart can
  see them without asking Media; the API only hands them to the two participants. Media strips all metadata
  (EXIF, GPS) when it re-encodes.

### Backend

- **Local copy of the participants' images** (same pattern as `inspections.renter_images` and
  `listing.host_images`): aggregate `ParticipantImage` (`messaging.participant_images`, id = image id, uploader role
  and account id, spec version, size, the four permanent URLs), filled from Media's `ImageProcessed` for `PUBLIC`
  images of renters and hosts by `MediaEventsListener` (`messagingMediaEventsListener`). Messaging now depends on
  `media :: events`.
- **`Message.photos`**: JSONB list of `MessagePhoto` (image id, spec version, width, height, URLs, rejected flag) and
  `awaitingPhotos` (some photo not processed yet).
- **Rules in the aggregates.** `Conversation.post(messageId, sender, text, photoIds, knownImages, now)`: text or at
  least one photo; at most 10 photos, no image twice; a known image must be the sender's own
  (`ParticipantImage.uploadedBy`), otherwise 422. An image Messaging has not heard about yet (the event is still on
  its way) is attached as "processing" and filled in when `ImageProcessed` arrives, but only if the sender uploaded
  it, so nobody can show someone else's image (same rule as `TripInspection`).
- **Filled in later:** `ParticipantImageServiceImpl.imageProcessed` saves the `ParticipantImage` and every awaiting
  `Message` of that uploader that shows it (`Message.photoProcessed`); `imageRejected` marks the photo rejected
  (`Message.photoRejected`). A documented exception to one aggregate per transaction, like Listing's and Inspections'
  image copies: it only copies Media's facts, is idempotent (an older or equal spec version changes nothing) and
  decides no business rule. Both register the internal event `MessagePhotosChanged`, pushed as `MESSAGE_UPDATED`.
- Reprocessed images (a new `VariantSpec`) update `ParticipantImage`, so new messages get the new URLs; messages
  already sent keep the URLs they were sent with (variants are immutable and stay valid).
- **Inbox line:** a message without text previews as "📷 Photo" / "📷 3 photos".
- **API:** `POST /api/v1/conversations/{id}/messages {text?, photoIds?}`; `MessageResponse.photos`
  (`imageId`, `status` PROCESSING / READY / REJECTED, `width`, `height`, four URLs). Push `MESSAGE_UPDATED`
  (`MessageResponse`) when a photo is filled in or rejected.
- **Migration** `V51__messaging_message_photos.sql` (messaging's block V50-V59): `messages.photos`,
  `messages.awaiting_photos`, `participant_images` and their `_aud` tables.

### Frontend

- **Composer:** a photo button (and paste or drop images onto the composer) uploads at once through the media
  feature's `useImageUpload` (`PUBLIC`, waits until Media has processed them), shows thumbnails with a spinner while
  uploading, a remove button on each and a short error for rejected files. Send is enabled when there is text or at
  least one ready photo and nothing is still uploading. The form stays React Hook Form + zod (`photoIds` in the
  schema, text optional when photos are attached).
- **Bubbles:** photos in a grid above the text (one large, or two columns), a skeleton while processing, "This photo
  couldn't be processed" when rejected; clicking opens the large variant in a shadcn `Dialog`.
- **Pending bubble** shows the local previews while the message is on its way.

## Revision: photos are worked out when read (race fix)

Found in review: the first version stored each photo's state (URLs, rejected) inside the message and filled it in
when `ImageProcessed` arrived. If Media's answer was handled in the same moment the message was being saved, the
listener could not see the uncommitted message, and the photo stayed on "processing" for good. Changed so that it is
race-free by design (migration `V52__messaging_photos_resolved_when_read.sql`; V51 stays as applied):

- **The message keeps only image ids** (`Message.photoIds`). `ParticipantImage` also keeps rejected images
  (`status` READY or REJECTED). How a photo shows is worked out on every read and push (`Message.photosAsShown` →
  `ShownPhoto`), so whichever arrives first, the next read is right.
- **Pushes:** a `ParticipantImage` change publishes `ParticipantImageChanged`; after commit `imageKnown` pushes
  `MESSAGE_UPDATED` for the uploader's messages still waiting (`awaitingPhotos` is only that hint). A message committed
  after that is pushed by its own `MessageSent`, which then already sees the image. Either way an open chat replaces
  the placeholder.
- **Frontend:** a photo never goes back from ready/rejected to processing (`keepKnownPhotos`), because the push about
  my own message can overtake the API's answer to sending it.
- Checked by sending a photo before its upload finished: `PROCESSING` in the answer, `READY` a second later.

## Not built

- Files other than images; private attachments; captions per photo; editing or removing sent photos (messages never
  change, as in v1); email or push notifications about new messages.
