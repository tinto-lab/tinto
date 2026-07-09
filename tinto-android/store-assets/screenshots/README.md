# Google Play — Store listing screenshots

Promotional screenshots for the Tinto Android app, mirroring the iOS App Store
promo set (`tinto-ios/AppStoreScreenshots/`) but rendered with **Android chrome**:
Material 3 bottom navigation, Material back arrow / centered inline titles, the
Android status bar, Android share glyph, coffee-mug loyalty stamps, and the
"Open in Maps" location row. Same taglines, same five-color Claude palette.

These are recreated composites (HTML → headless Chrome), not live device
captures — the app UI is reproduced faithfully from the Android source and the
iOS reference. Regenerate with `generator/render.sh`.

## What to upload where (Play Console → Store listing → Graphics)

| Folder        | Dimensions   | Aspect | Play slot                         |
|---------------|--------------|--------|-----------------------------------|
| `phone/`      | 1080 × 1920  | 9:16   | Phone screenshots                 |
| `tablet-7/`   | 1920 × 1080  | 16:9   | 7-inch tablet screenshots         |
| `tablet-10/`  | 2560 × 1440  | 16:9   | 10-inch tablet screenshots        |

Each folder holds the 8 key-feature screens (customer journey + the business
QR that closes the loop). File numbers keep their ids from the full iOS promo
set, so gaps (`05–07`, `10`) are intentional. Phones use the portrait
tagline-on-top layout; tablets use a landscape text-left / phone-right layout
(both allowed for large screens).

Recommended upload order for the phone slot: `01, 03, 02, 04, 09, 11, 12, 08`
(discovery + loyalty first, business QR last).

## Screens & alt text (paste into the Play Console alt-text field)

| # | File               | Alt text                                                        |
|---|--------------------|----------------------------------------------------------------|
| 1 | 01-explore         | Explore screen listing nearby coffee shops with a search bar.  |
| 2 | 02-cafe-detail     | Cafe detail screen with rating, actions, and contact info.     |
| 3 | 03-loyalty-card    | Loyalty card screen with coffee stamps and a slide-to-redeem reward. |
| 4 | 04-reviews         | Reviews screen showing average rating and customer reviews.    |
| 5 | 08-owner-qr-code   | Business check-in QR code screen for customers to scan.         |
| 6 | 09-checkin-scan    | Scan screen with a QR scanning frame to check in at a cafe.     |
| 7 | 11-checkin-success | Check-in success screen with a confirmation checkmark and confetti. |
| 8 | 12-checkin-stamp   | Loyalty card earning a new stamp with a celebratory confetti burst. |

The dropped screens (05 my-cafes, 06 add-cafe, 07 owner-loyalty,
10 checkin-confirm) still exist as definitions in `generator/gen.js` — add
their ids back to the `KEEP` set there to re-render them.

## Compliance notes

- Format: 24-bit PNG, no alpha. Dimensions within 1080–3840 px and each max
  dimension ≤ 2× the min. ✓
- No ranking/price/CTA language; taglines describe features only. ✓
- Status bar is clean (full battery / wifi / signal, no notifications). ✓
- Tradeoff flagged for review: Play discourages device frames and extra text on
  **large-screen** shots (can be cropped on Play homepages). We kept the framed,
  tagline style to match the iOS reference; text is centered with wide margins to
  minimize crop risk. If a reviewer objects, render frameless tablet variants.

## Regenerating

```bash
cd generator
./render.sh      # needs Node + Google Chrome; writes into ../phone, ../tablet-7, ../tablet-10
```

Edit taglines, cafe data, or screen layouts in `generator/gen.js`.
