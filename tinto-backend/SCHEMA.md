# Database Schema

All IDs are `UUID` generated with `uuidv7()`. All timestamps are `TIMESTAMPTZ`.

---

## users

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `email` | TEXT NOT NULL | |
| `name` | TEXT | |
| `provider` | TEXT NOT NULL | `"google"` or `"apple"` |
| `provider_id` | TEXT NOT NULL | |
| `created_at` | TIMESTAMPTZ | default `now()` |

Unique constraint: `(provider, provider_id)`

---

## user_roles

| Column | Type | Notes |
|--------|------|-------|
| `user_id` | UUID FK → `users.id` | CASCADE delete |
| `role` | TEXT | `"CUSTOMER"` or `"BUSINESS"` |

PK: `(user_id, role)`

---

## vendors

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `owner_id` | UUID FK → `users.id` NOT NULL | |
| `name` | TEXT NOT NULL | |
| `instagram_url` | TEXT | |
| `email` | TEXT | |
| `phone_number` | TEXT | |
| `latitude` | DOUBLE PRECISION | |
| `longitude` | DOUBLE PRECISION | |
| `country` | TEXT | |
| `address` | TEXT | |
| `created_at` | TIMESTAMPTZ | default `now()` |

---

## loyalty_programs

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `vendor_id` | UUID FK → `vendors.id` NOT NULL | CASCADE delete |
| `goal_count` | INT NOT NULL | stamps needed to complete a card |
| `is_active` | BOOLEAN NOT NULL | default `true` |
| `created_at` | TIMESTAMPTZ | default `now()` |

A vendor can have multiple programs over time; the newest active one is the current program.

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
| `user_id` | UUID FK → `users.id` NOT NULL | |
| `cafe_id` | TEXT NOT NULL | vendor ID from the QR JWT |
| `qr_jti` | TEXT NOT NULL UNIQUE | prevents QR replay |
| `checked_in_at` | TIMESTAMPTZ | default `now()` |
| `expires_at` | TIMESTAMPTZ NOT NULL | mirrors the QR token expiry |

---

## vendor_reviews

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | |
| `vendor_id` | UUID FK → `vendors.id` NOT NULL | CASCADE delete |
| `customer_id` | UUID FK → `users.id` NOT NULL | CASCADE delete |
| `rating` | INT NOT NULL | 1–5 |
| `comment` | TEXT | optional |
| `created_at` | TIMESTAMPTZ | default `now()` |

Index: `(vendor_id, created_at DESC)`

---

## Relationships

```
users ──< user_roles
users ──< vendors            (owner_id)
users ──< check_ins          (user_id)
users ──< loyalty_cards      (customer_id)
users ──< vendor_reviews     (customer_id)

vendors ──< loyalty_programs (vendor_id)
vendors ──< loyalty_cards    (vendor_id)
vendors ──< vendor_reviews   (vendor_id)
vendors ──< check_ins        (cafe_id — text, not FK)

loyalty_programs ──< loyalty_cards (program_id)
```
