# Database Schema

All IDs are `UUID` generated with `uuidv7()`. All timestamps are `TIMESTAMPTZ`. The schema is built by Flyway migrations `V1`–`V4`.

---

## users

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `email` | TEXT NOT NULL | |
| `name` | TEXT | display name (added in V2) |
| `provider` | TEXT NOT NULL | `"GOOGLE"` or `"APPLE"` |
| `provider_id` | TEXT NOT NULL | |
| `created_at` | TIMESTAMPTZ | default `now()` |

Unique constraint: `(provider, provider_id)`

---

## user_roles

Records only **elevated** roles. Every user is implicitly a customer; absence of a row means a plain customer.

| Column | Type | Notes |
|--------|------|-------|
| `user_id` | UUID FK → `users.id` | CASCADE delete |
| `role` | TEXT | `CHECK (role IN ('BUSINESS'))` |

PK: `(user_id, role)`

---

## vendors

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `name` | TEXT NOT NULL | |
| `instagram_url` | TEXT | |
| `email` | TEXT | |
| `phone_number` | TEXT | |
| `latitude` | DOUBLE PRECISION NOT NULL | |
| `longitude` | DOUBLE PRECISION NOT NULL | |
| `country` | TEXT NOT NULL | |
| `address` | TEXT NOT NULL | |
| `static_qr_enabled` | BOOLEAN NOT NULL | default `false` (added in V3) |
| `created_at` | TIMESTAMPTZ | default `now()` |

Ownership lives in `vendor_owners` (V4 replaced the original `owner_id` column).

---

## vendor_owners

Join table linking vendors to their owner(s). Supports multiple owners per vendor.

| Column | Type | Notes |
|--------|------|-------|
| `vendor_id` | UUID FK → `vendors.id` | CASCADE delete |
| `user_id` | UUID FK → `users.id` | CASCADE delete |

PK: `(vendor_id, user_id)`

---

## vendor_static_qr

One row per vendor that has static QR enabled. Holds the `jti` embedded in the vendor's static QR token; rotating it (regenerate) invalidates any printed code.

| Column | Type | Notes |
|--------|------|-------|
| `vendor_id` | UUID PK FK → `vendors.id` | CASCADE delete |
| `jti` | TEXT NOT NULL | |
| `created_at` | TIMESTAMPTZ | default `now()` |

---

## loyalty_programs

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `vendor_id` | UUID FK → `vendors.id` NOT NULL | CASCADE delete |
| `goal_count` | INT NOT NULL | stamps needed to complete a card |
| `is_active` | BOOLEAN NOT NULL | default `true` |
| `static_qr_cooldown_hours` | INT NOT NULL | default `0` — min hours between static-QR check-ins (added in V3) |
| `created_at` | TIMESTAMPTZ | default `now()` |

A vendor can have multiple programs over time; the newest is the current program.

---

## loyalty_cards

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `customer_id` | UUID FK → `users.id` NOT NULL | CASCADE delete |
| `vendor_id` | UUID FK → `vendors.id` NOT NULL | CASCADE delete |
| `program_id` | UUID FK → `loyalty_programs.id` NOT NULL | CASCADE delete |
| `stamp_count` | INT NOT NULL | default `0` |
| `status` | TEXT NOT NULL | `'active'` \| `'redeemable'` \| `'redeemed'`; default `'active'` |
| `created_at` | TIMESTAMPTZ | default `now()` |

Index: `(customer_id, vendor_id, status)`

---

## check_ins

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `user_id` | UUID FK → `users.id` NOT NULL | CASCADE delete |
| `cafe_id` | TEXT NOT NULL | vendor ID from the QR JWT |
| `qr_jti` | TEXT NOT NULL UNIQUE | prevents dynamic-QR replay |
| `checked_in_at` | TIMESTAMPTZ | default `now()` |
| `expires_at` | TIMESTAMPTZ NOT NULL | mirrors the QR token expiry (now-time for static tokens) |

---

## vendor_reviews

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `vendor_id` | UUID FK → `vendors.id` NOT NULL | CASCADE delete |
| `customer_id` | UUID FK → `users.id` NOT NULL | CASCADE delete |
| `reviewer_name` | TEXT NOT NULL | snapshot of the author's name; default `'Anonymous'` (added in V2) |
| `rating` | INT NOT NULL | 1–5 |
| `comment` | TEXT | optional |
| `hidden_at` | TIMESTAMPTZ | set when reported; filters the review from read paths |
| `created_at` | TIMESTAMPTZ | default `now()` |

Index: `(vendor_id, created_at DESC)`

---

## vendor_photos

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `vendor_id` | UUID FK → `vendors.id` NOT NULL | CASCADE delete |
| `storage_key` | TEXT NOT NULL | opaque storage object path used to fetch bytes |
| `url` | TEXT NOT NULL | original storage URL; never returned to clients (responses use the backend `/content` URL) |
| `content_type` | TEXT NOT NULL | default `'image/jpeg'` |
| `file_size` | BIGINT NOT NULL | default `0` |
| `hidden_at` | TIMESTAMPTZ | set when reported; filters the photo from read paths |
| `created_at` | TIMESTAMPTZ | default `now()` |

Index: `(vendor_id, created_at)`

---

## content_reports

User reports of objectionable reviews/photos (App Store Guideline 1.2). A single report hides the content immediately, pending manual moderation.

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `reporter_user_id` | UUID FK → `users.id` NOT NULL | CASCADE delete |
| `content_type` | TEXT NOT NULL | `CHECK (content_type IN ('review', 'photo'))` |
| `content_id` | UUID NOT NULL | review or photo ID (not an FK) |
| `reason` | TEXT NOT NULL | |
| `details` | TEXT | optional |
| `created_at` | TIMESTAMPTZ | default `now()` |

Unique: `(reporter_user_id, content_type, content_id)` — dedupes per user.
Index: `(content_type, content_id)`

---

## Relationships

```
users ──< user_roles
users ──< vendor_owners      (user_id)
users ──< check_ins          (user_id)
users ──< loyalty_cards      (customer_id)
users ──< vendor_reviews     (customer_id)
users ──< content_reports    (reporter_user_id)

vendors ──< vendor_owners    (vendor_id)
vendors ──1 vendor_static_qr (vendor_id)
vendors ──< loyalty_programs (vendor_id)
vendors ──< loyalty_cards    (vendor_id)
vendors ──< vendor_reviews   (vendor_id)
vendors ──< vendor_photos    (vendor_id)
vendors ──< check_ins        (cafe_id — text, not FK)

loyalty_programs ──< loyalty_cards (program_id)
```
