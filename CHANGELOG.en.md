# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [8.26.5] - 2026-12-17

### Improvements

- **Admin quality screen.** Rate limit, API version and scheduled job rows are now cards with icons and readable subtitles, sections show their counts, API version status is in Indonesian with a stop action only while active, empty sections explain themselves, and the save button stays disabled until a code is typed.

## [8.26.4] - 2026-12-17

### Fixed

- **Withdrawing the balance no longer closes the app.** The earnings screen used the same list key for an earning and a withdrawal, so the first withdrawal crashed it. Keys are now unique per list.
- **The same crash was closed on other screens.** Catalog, chat list, marketplace, trust center, technician workbench, admin quality and admin platform could hit the identical duplicate-key crash once two records shared an id.

## [8.26.3] - 2026-12-17

### Improvements

- **Named conversations.** The technician chat list shows the consumer's name with an initials avatar, the last message, a compact timestamp, and the unread badge, instead of a numeric id.
- **Live job checklist.** The consumer order tracking screen refreshes the checklist while the technician is on the job (arrived, working, waiting confirmation, revisit, reported), so completed steps appear without reopening the order.

## [8.26.2] - 2026-12-16

### Fixed

- **Registration photos stay honest.** On the technician sign-up screen a failed upload used to keep the local preview, so it could look uploaded. The preview is now cleared on failure. Uploaded KTP and selfie photos can be replaced or removed, the box shows an explicit "Mengunggah..." state, and a photo uploaded earlier still shows as saved when the preview is gone.

## [8.26.1] - 2026-12-16

### Fixed

- **A photo no longer appears twice after upload.** The order form kept the local preview next to the uploaded copy, so the same image showed twice and one thumbnail could not be deleted. The local preview is removed once the upload succeeds or fails, photo lists are de-duplicated, and pending thumbnails show an upload spinner.

### Improvements

- **Admin reports.** Indonesian status labels, a count on each tab, pull-to-refresh, a confirmation before closing a report, photo zoom, and a busy state per card.
- **Admin services.** Search field, service count in the header, service icons, an empty search state, and a skill picker when creating a service.
- **Technician finish.** Order summary, a requirement checklist, a note character counter, tap-to-zoom proof photos, a haptic cash toggle, and a sticky submit button that says what is still missing.

## [8.26.0] - 2026-12-16

### New features

- **Multi-phone pairing.** The backend serves a `/pair` page whose QR sets the server address on another phone (`tukangkilat://server` link), the server dialogs can test a connection, Settings shares the address as a QR, and `start-lan-server.bat` starts a free Cloudflare tunnel when `cloudflared` is installed, so two phones share one database.
- **Manual map pin.** The order form opens a map picker where the pin can be tapped or dragged; the point is saved as a new address for that order.
- **Fuller catalog.** 18 services across electrical, plumbing and AC work, plus more time slots.

### Improvements

- **Bank payments show a Virtual Account** with a copy button; QRIS stays for digital wallets and cash has its own instructions.
- **Order form.** Custom in-app calendar, live server slots with remaining capacity, and icon section headers.
- **Settings.** Server status card, pairing QR, Trust Center link, and a searchable FAQ.
- **Admin verification.** Queue count, pull-to-refresh, skill chips, rating, approve confirmation, and a busy state.
- **Technician job.** Step progress bar and a haptic primary action.

## [8.25.19] - 2026-12-16

### Fixed

- **LAN server starts again.** `start-lan-server.bat` failed with "DB_PASSWORD is required" because the local H2 database was rejected when its password was empty. Local H2 now accepts empty credentials, while PostgreSQL still requires a real password.
- **Clearer server screen.** The script shows the real Wi-Fi address (no more 169.254 addresses or a truncated `http://1:8080`), the ready-to-use URL, demo accounts, and a plain-language failure checklist. An old incompatible database is moved to `data-lama-<timestamp>` automatically instead of blocking startup, and it is never deleted.

## [8.25.18] - 2026-12-16

### Improvements

- **Baseline admin chart.** Daily activity bars now grow from a dashed baseline instead of placeholder slot blocks, with a readable stub at zero.
- **Animated form chips and chat tails.** Service and severity chips cross-fade and tick on selection, chat bubbles gain sender-side tail corners, home shortcut rows scale on press, and the notifications filter keeps a static label.

## [8.25.17] - 2026-12-15

### Improvements

- **Sticky order CTA.** The order form keeps the estimated total, the contextual hint, and the continue button pinned in a bottom bar while the form scrolls.
- **Chart and timeline refinement.** Chart bars now have rounded tops and square bottoms on the baseline, the current order-status step pulses, and direct-chat messages animate like order chat.

## [8.25.16] - 2026-12-15

### Improvements

- **Chart and timeline refinement.** Shared chart bars are narrower with capped corners so they read as bars instead of capsules, admin activity slots are softer, the active timeline step pulses gently, and completed steps pop in.
- **Interaction polish.** Chat send buttons scale and tick on press, the home search bar lifts while focused, a wrong app-lock PIN shakes the dialog, and the technician online bar gains a defined border in both states.

## [8.25.15] - 2026-12-15

### Improvements

- **Charts read clearly at zero.** Admin daily-activity bars now grow in over visible track slots with a minimum stub, and the shared bar chart uses a solid track, baseline, and zero stub so empty periods no longer look blank.
- **Notifications and loading polish.** Notifications gain pull-to-refresh, animated item insertion, and cross-fading read/unread colors; loading screens show a gently pulsing brand badge (static under reduce-motion); choice chips and the technician online bar animate with haptic ticks on key toggles.

## [8.25.14] - 2026-12-15

### Improvements

- **Animated chart and signature.** The admin bar chart grows in with rounded staggered bars (maximum highlighted), and signature strokes are smoothed with round pen caps in both preview and the saved PNG.
- **Offer countdown and payment polish.** Technician offers show an animated TTL bar that turns red near expiry with a haptic accept, payment methods animate selection, orders support pull-to-refresh, and success, empty, and error icons pop in.
- **Tab underline fixed.** The previous release painted the whole tab row orange and hid its labels; tabs now show a clean 3dp underline under the selected tab.

## [8.25.13] - 2026-12-15

### Improvements

- **Screen transitions.** Switching bottom-bar tabs fades through, detail screens slide in with a shared-axis move and reverse on back (predictive back included), and the bottom bar slides in and out instead of popping.
- **Tactile shared components.** Buttons, cards, list rows, segmented filters, status chips, and tabs animate presses and state changes from one motion token set, with a light haptic tick on primary actions and rating stars. Login and home service cards enter staggered, and every animation collapses when the system reduces motion.

## [8.25.12] - 2026-12-15

### Improvements

- **Map markers and attribution.** Map pins are now colored (orange, green for home) instead of white platform icons, and OpenStreetMap attribution is shown on the map. A dark basemap trial was reverted after its tiles turned out to require an API key.

## [8.25.11] - 2026-12-15

### Improvements

- **Accessibility labels completed.** Password visibility toggles now announce show or hide correctly, switches say what they control, and the rating photo remove button is a labeled close icon with a larger target. Verified at font scale 1.3 with no clipping.

## [8.25.10] - 2026-12-15

### Improvements

- **Primary actions span the screen.** Main form and payment buttons (order continue, pay, demo confirm, technician finish, report reschedule, consumer payout confirm, view proof) now stretch full width instead of wrapping around their labels. A dark theme sweep of the main screens found no glitches.

## [8.25.9] - 2026-12-15

### Fixed

- **Consumer signature confirmation works.** Saving a signature always failed because the storage column was far smaller than a real signature image. Signature data is stored as text now, with a migration for existing installs, and the exported signature image matches what was drawn. The in-app backend migration list is updated to match.

### Improvements

- **Finish flow polish.** The signature pad has a bordered canvas and one-line actions, the rating submit button spans the screen with labeled star buttons, and the receipt reorder action uses a refresh icon instead of the share icon.

## [8.25.8] - 2026-12-14

### Fixed

- **Technician online switch waits for permission.** Going online used to activate the technician before location permission was granted, leaving them online with no location and no incoming offers (plus a repeating permission snackbar). The technician now goes online only when permission is granted, and stays offline with an explanation when it is denied.

## [8.25.7] - 2026-12-14

### Fixed

- **Chat composer text visible again.** The order-chat composer used a background color as its text color, so typed text was effectively invisible in both themes. It now uses the primary text token on the card surface, and the direct-chat search field uses the shared field component.

## [8.25.6] - 2026-12-14

### Changed

- **Marketplace and quality are reachable.** The account menu gained Pasar and Kualitas platform rows, and the admin panel gained a Pusat kendali card, so those screens are no longer orphaned behind unused callbacks.
- **Empty states for list tabs.** Trust center, control center, marketplace and commerce list tabs now show a proper empty view with guidance instead of blank bodies.
- **Formatted amounts everywhere.** Admin, consumer and technician screens now show rupiah with thousand separators instead of raw numbers, quality rows read in seconds and plain status words, and the quality content uses the standard screen margin.
- **Shared admin order filters.** The admin orders filter chips now use the shared choice chips with standard spacing.

## [8.25.5] - 2026-12-13

### Fixed

- **Expired offers are clearly dead.** Offer cards whose acceptance window elapsed now show a "Kedaluwarsa" badge and disable the accept button, instead of a red 00:00 countdown with a still-tappable button.

### Changed

- **Full-width closing actions.** The searching, done and rating screens now use full-width primary and secondary buttons like the rest of the app.

## [8.25.4] - 2026-12-13

### Changed

- **Order form guidance.** A hint above the submit button now names the first missing requirement (description, visit time, or address) instead of leaving the button silently disabled.
- **Direct chat empty state.** Empty conversations now show a centered icon with a first-message prompt instead of a blank void.
- **Chart correctness.** Bar chart labels render in full (the accuracy label was truncated), zero values read as empty slots, screen readers hear each label with its value, and the register submit buttons now span the form width.

## [8.25.3] - 2026-12-13

### Fixed

- **Expired-session cold-start crash.** Relaunching the app after the access token expired crashed with an uncaught 401 instead of returning to the login screen. Screen refresh loads now run sequentially with proper cancellation handling, and a 401 clears the session cleanly.

### Changed

- **Empty-state and guard polish.** The subscriptions tab shows a proper empty view, notification bulk actions disable while the list is empty, and schedule blocking stays disabled until date and slot are filled.

## [8.25.2] - 2026-12-13

### Changed

- **Catalog and search fixes.** The catalog filter section now uses the standard screen margin with bordered service cards, prices are formatted with thousand separators, a zero rating reads "Belum ada rating", and technician search filters live while typing.
- **Consistent tabs everywhere.** Wallet, jobs, reports, workbench, commerce, marketplace, trust, ops, economy and the admin tab screens now use the shared underline tabs, root screens no longer show a misleading back arrow, and the segmented control's selected segment stays visible in dark mode.
- **Grouped technician menu.** Technician home shortcuts are icon rows in a titled group, the daily summary cards are equal height, and technician status chips read from the technician's perspective ("Kamu ditugaskan", "Kamu berangkat").
- **Safer destructive actions.** Logout on the consumer, technician and admin screens now asks for confirmation first, and withdraw and points redemption are disabled when the balance or points are insufficient.

## [8.25.1] - 2026-12-12

### Changed

- **Labels on every remaining form.** Admin promo and service dialogs, address coordinates, cancellation reason, promo code, rating comment and technician password fields now keep a persistent label above the field.
- **Bordered custom cards.** Hand-built admin and technician list cards now use the same hairline border as the shared cards.
- **Named search and description fields.** Order and report descriptions, finish notes, technician search and orders search expose their purpose to TalkBack and voice control without duplicating their visible headings.

## [8.25.0] - 2026-12-12

### Changed

- **Clean modern redesign.** The whole app now uses one visual system: flat cards with a hairline border instead of mixed shadows, uniform 12dp fields and buttons, 16dp cards, pill chips, a calmer type scale, and orange reserved for primary actions and active states.
- **Grouped settings and account menus.** Settings and both account screens are organized into titled groups of icon rows with subtitles (theme is now a segmented control, logout sits alone as a destructive action), and the duplicate About row that opened Settings is gone.
- **Labeled forms.** Login, register and technician registration fields keep a persistent label above the field (the placeholder is now an example), and account dialogs use the same labeled fields.
- **Standard statuses and tabs.** Every order card shows the shared status chip instead of colored raw status text, the orders list uses underline tabs, and all dialogs use the 24dp sheet radius.

### Fixed

- **Screen reader support for new controls.** Field labels stay associated with their inputs for TalkBack and voice control, the segmented theme control announces its selected tab with a 48dp touch target, and FAQ rows meet the same touch target.

## [8.24.0] - 2026-12-12

### Fixed

- **Plaintext database export removed.** The admin panel offered an unencrypted zip export/import of the whole local database next to the encrypted backup. Those two entries are gone: snapshots now leave the device only through the passphrase backup (AES-GCM), and only encrypted backups can be restored. The snapshot engine itself is now internal-only.

## [8.23.0] - 2026-12-11

### Fixed

- **Local JWT secret encrypted at rest.** The embedded backend signing secret was stored in plaintext preferences; it now uses the same Android KeyStore AES-GCM cipher as session tokens, migrating existing installs without invalidating sessions.
- **Dead subscription processor removed.** A second, unpaid renewal path with no callers (it created orders that blocked new ones) was deleted; the scheduler path that pays from the wallet remains the only one.

## [8.22.0] - 2026-12-11

### Fixed

- **Invisible text repaired everywhere.** Buttons, chips, cards and dialogs across consumer, technician and admin screens used background colors as text colors (contrast 1.0:1), so labels vanished in both themes. All screens now use semantic text tokens (on-surface, on-primary, on-cream, on-error) and pass a WCAG AA contrast unit test in light and dark.
- **Orange on light surfaces darkened.** Accent icons and text that used raw primary orange (2.7:1 on white) now use the darker accent tone, including the time wheel, stars, tabs and sliders.

## [8.21.0] - 2026-12-11

### Fixed

- **Wallet races cannot lose money.** Balance changes lock the wallet row, so concurrent credits and debits no longer overwrite each other.
- **Escrow pays out exactly once.** Release and refund now claim the payout status atomically and refuse to cross: a refunded order is never released, and a released escrow can no longer be refunded.
- **Failed subscription renewals no longer trap the consumer.** When a renewal cannot be paid from the wallet, the unpaid order is cancelled instead of blocking every new order.
- **Duplicate pending payments prevented.** Concurrent pay calls are serialized on the order row, so one order has at most one waiting payment.
- **Demo payment confirmation is atomic.** A rejected status transition now rolls back the payment row too, instead of leaving it marked paid.
- **Dispatcher cannot double-offer.** Offer creation locks the order row and re-checks, so two dispatch passes cannot offer one order to two technicians.
- **Username race returns 409.** Simultaneous registrations with the same username now end in a clean conflict, not a server error.

## [8.20.0] - 2026-12-10

### Changed

- **Consistent dates.** Payment and receipt show `dd MMM yyyy` instead of the raw ISO date.

### Fixed

- **Honest receipt title.** A receipt shown right after payment says "Pembayaran berhasil"; only a completed order says "Pesanan selesai".

## [8.19.0] - 2026-12-09

### Fixed

- **Deep links open their screen.** A tukangkilat:// link now routes through the navigation graph instead of stopping at the start screen.

## [8.18.0] - 2026-12-09

### Fixed

- **Severity reaches the server.** The damage level selected in the order form is no longer dropped.
- **Cancellations refund.** Cancelled orders, auto-cancellations and approved disputes return the money to the consumer wallet and reverse the escrow ledger.
- **Negotiated orders.** Orders from a proposal start unpaid (cash on completion) instead of pretending to be paid.
- **Admin report closure.** Closing a report releases the held money to the technician.
- **Offer estimate.** The estimated payout uses the order's real commission.
- **Pending payment guard.** A cancelled order no longer restores a pending payment.
- **Signature restore.** The confirmation screen remembers an existing signature.

## [8.17.0] - 2026-12-09

### Changed

- **Lower idle cost.** The live connection waits for its close signal instead of waking every 500 ms.
- **Animated lists.** Chat messages and order cards animate when items appear or disappear.
- **Pull to refresh.** The home screen can be refreshed with a pull gesture.

## [8.16.0] - 2026-12-09

### Changed

- **Background work stops.** Order tracking polls, technician location updates, and offer countdowns pause while the app is in the background.

## [8.15.0] - 2026-12-09

### Fixed

- **Notification tap.** Tapping an order reminder opens that order instead of the home screen.

## [8.14.0] - 2026-12-09

### Changed

- **Smoother lists.** Remaining lazy lists use stable keys so items are reused instead of rebuilt.
- **Faster cached screens.** Room cache tables have indexes for their ordering queries.
- **Smoother images.** Coil crossfades images by default.

## [8.13.0] - 2026-12-09

### Changed

- **Faster requests.** Decrypted session tokens are cached in memory, so every HTTP request and image load no longer performs a Keystore decryption.

## [8.12.0] - 2026-12-09

### Added

- **Pending payment restore.** Reopening the payment screen continues the transfer, QR and countdown.

### Changed

- **Background polling.** Chat, payment and searching polling pause while the app is in the background.

### Fixed

- **Idempotent payment.** Tapping pay twice returns the same payment, and an expired attempt is replaced.
- **Home active order.** Cached orders use the same priority as fresh ones.

## [8.11.0] - 2026-12-08

### Fixed

- **Chat timestamps.** Direct messages show the hour and minute instead of a fragment of the ISO string.
- **Own photo alignment.** A photo you send aligns to your side of the chat.
- **Typing indicator.** Incoming events are no longer blocked while the indicator is shown.
- **Home active order.** A running order is shown before an unpaid one.
- **Withdrawal time.** Withdrawal history shows a readable date and time.

## [8.10.0] - 2026-12-08

### Changed

- **Consistent captions.** No text is smaller than 11sp.
- **Unified screen padding.** One `TKSpacing.Screen` token replaces scattered 18dp values.
- **Comfortable buttons.** Small raw buttons now keep a 48dp touch target.

### Fixed

- **Long text.** Truncated labels end with an ellipsis instead of being cut.

## [8.9.0] - 2026-12-08

### Changed

- **Demo card removed.** The login screen no longer lists demo accounts.
- **Password visibility.** Register screens can show or hide the password.

### Fixed

- **Admin app lock.** Admin no longer gets a PIN prompt, a failed lock check offers retry or logout, and the PIN dialog has a logout escape.

## [8.8.0] - 2026-12-08

### Changed

- **Hot query indexes.** Sessions, orders, messages and payments get composite indexes for their most common filters.
- **Stable UI states.** The main screens are marked immutable so Compose skips unnecessary recomposition.

## [8.7.0] - 2026-12-08

### Changed

- **Lighter UI.** Screens stop collecting state while the app is in the background, and number formatting uses an explicit locale.
- **Faster builds.** Gradle configuration cache is enabled.
- **Cheaper order lists.** Service names are loaded once per list instead of one query per order.

### Fixed

- **Zero lint errors.** Permission checks, public deep-link DSL, backup rules, API guards and dead code are fixed.
- **Keyboard handling.** Form screens resize with the keyboard.
- **Order form.** Leftover slot loading is removed and a past time is rejected.

## [8.6.0] - 2026-12-08

### Added

- **Photo in order chat.** Order messages can carry a photo attachment.
- **Unpaid order card on home.** Pay or cancel an unpaid order right from the home screen.

### Changed

- **Scrollable time picker.** Hour and minute wheels replace the clock dial, with an Indonesian schedule summary.
- **Wallet-based technician balance.** Earnings and withdrawals use the wallet balance.

## [8.5.0] - 2026-12-08

### Added

- **Demo account guide.** The login screen lists every demo account with a one-tap fill and the demo app lock PIN.
- **Message removal.** A chat photo can be deleted by its sender and a whole conversation can be cleared.

### Changed

- **Trust center is back in the account menu**, with a shortcut to the demo PIN.

## [8.4.0] - 2026-12-07

### Added

- **Real payment flow.** A simulated transfer is confirmed in the app, then held until the job is validated.
- **Photo chat.** Direct messages can carry a photo attachment.
- **Job validation.** The consumer signs before the technician is paid.

### Changed

- **One unpaid order at a time.** A new order is blocked until the unpaid one is paid or cancelled.
- **Manual visit time.** Date uses the calendar picker and the hour and minute use a wheel picker.

### Fixed

- **Receipt costs.** Service and visit fees are now readable on the receipt.

## [8.3.10] - 2026-12-06

### Fixed

- **Diagnostics require admin.** System diagnostics are no longer public in any mode.
- **Upload rate limit.** Registration photo uploads are limited per device.

## [8.3.9] - 2026-12-05

### Fixed

- **WebSocket token safety.** The live connection sends its token in the Authorization header instead of the URL, and untrusted browser origins are rejected.

## [8.3.8] - 2026-12-05

### Fixed

- **Server trust.** Plain http is accepted only for local-network servers, and the auth token is sent only to the configured server host.

## [8.3.7] - 2026-12-05

### Fixed

- **Session-bound access tokens.** An access token stops working once every refresh token of the account is revoked.

## [8.3.6] - 2026-12-05

### Added

- **Protected screens.** Payment, receipt and trust center screens block screenshots and hide from the recent-apps thumbnail.

## [8.3.5] - 2026-12-05

### Fixed

- **Safer database import.** Restoring a backup no longer restores tokens, OTP, app lock, trusted devices or subadmin roles, and the local admin keeps its own credentials.

## [8.3.4] - 2026-12-05

### Fixed

- **Token revocation.** A suspended user or role change is rejected on the next authenticated request.

## [8.3.3] - 2026-12-04

### Changed

- **Dead API bindings removed.** The app no longer declares 45 Retrofit bindings that had no caller.

## [8.3.2] - 2026-12-04

### Added

- **Dependency alerts.** Dependabot checks Gradle and GitHub Actions weekly.

### Changed

- **Strict backend configuration.** `DB_PASSWORD` and `JWT_SECRET` are required; demo data is off by default.

## [8.3.1] - 2026-12-03

### Changed

- **Clearer text.** Small labels are no longer too small, and long text shows an ellipsis instead of being cut off.

### Fixed

- **Safer release signing.** Building a signed release now requires explicit signing values instead of silent fallbacks or an unsigned artifact.

## [8.3.0] - 2026-12-03

### Added

- Admin ledger CSV export is available from the market administration screen.

### Changed

- Final integration pass for the v8 plan: visuals, order flow and pricing are connected end to end.

## [8.2.0] - 2026-11-30

### Added

- Damage severity: light, medium and heavy with a transparent price multiplier.

### Changed

- The order form shows a cost breakdown before checkout.
- Heavy damage increases the service fee so the price matches the difficulty.

## [8.1.0] - 2026-11-30

### Added

- Cancel order directly from the payment screen.

### Changed

- After payment, the app opens the receipt with a reorder action instead of a long search screen.
- Loading has a clear label and a retry action after a timeout.
- Chosen visit time is confirmed in a persistent summary and hides the slot picker.

## [8.0.0] - 2026-11-30

### Changed

- Replaced the yellow accent with a warm orange across the entire design system.
- Raised text contrast and separated accent text from accent surfaces for readability.
- Increased body text sizes and added line height for comfortable reading.
- Corrected button content colors so labels stay legible on filled and outlined buttons.

## [7.3.0] - 2026-11-29

### Added

- Local diagnostics endpoint and display with counts for users, orders, wallet, ledger and chat.
- Migration V24 adds final quality indexes and is included in export/import.

### Changed

- Final consolidation of the v7 plan.

## [7.2.0] - 2026-11-29

### Changed

- Group buying records one membership per user and prevents duplicate joins.
- Untrusted devices require an OTP at login.
- Scheduled jobs execute their named maintenance work.
- Backup jobs can produce a portable text artifact.
- Migration V23 adds membership and device columns and is included in export/import.

## [7.1.0] - 2026-11-29

### Changed

- Withdrawals, cashback, installments, gifts and tips now produce ledger entries.
- Wallet reconciliation compares the stored balance with the sum of transactions.
- Order invoices are available as plain text from the app.
- Users can view their ledger history; admins can export the ledger to CSV with filters.
- Migration V22 adds ledger indexes and is included in export/import.

## [7.0.0] - 2026-11-29

### Changed

- **Chat encryption simulation**: direct messages are encrypted locally with a conversation-derived key and decrypted on read.
- **Pinned messages** can be set by either party and appear at the top of the conversation.
- **Chat search** filters messages in the conversation.
- **Technician templates** can be inserted directly into the chat draft.
- **Chat export** produces a plain text history.
- **Typing signal** is sent to the peer.
- **Quiet hours** suppress chat pushes during configured hours.
- Migration V21 adds chat wiring columns and indexes and is included in export/import.

## [6.3.0] - 2026-11-29

### Added

- Native Canvas bar charts for weekly order trends and technician reputation, without a chart library.
- Migration smoke test verifying all migrations apply and key tables exist.

### Changed

- Final hardening of the v6 plan: existing features are connected, enforced, and verified end to end.
- Migration V20 adds quality indexes and is included in export/import.

## [6.2.0] - 2026-11-29

### Changed

- **App lock** is enforced at startup with the configured PIN.
- **Rate limits** now gate the login endpoint through the admin-configured rule.
- **Retention policies** delete eligible old rows from the maintenance tick.
- **SOS alerts** notify administrators through the in-app notification center.
- **Sync operations** apply queued changes using the documented server-wins rule.
- **API versions** can be deactivated; `/v2/health` returns not found when v2 is inactive.
- Migration V19 adds control wiring indexes and is included in export/import.

## [6.1.0] - 2026-11-29

### Changed

- **Automatic top-up** runs from the maintenance tick with balanced ledger entries.
- **Tips** move money from the consumer wallet to the technician wallet and are recorded in the ledger.
- **Referrals** add a level 2 reward for the inviter's inviter.
- **Payout schedules** enforce a minimum withdrawal amount.
- **Technician earnings and withdrawals** use the commission rate snapshotted on each order.
- **Work permits** are issued on arrival and required before starting work.
- **Check-in** accepts a photo proof URL.
- **Checklists** generate a quality score when all steps are complete.
- Migration V18 adds wiring columns and indexes and is included in export/import.

## [6.0.0] - 2026-11-29

### Changed

- **Checkout uses the estimate**: bundle, voucher, membership tier and surge discounts now flow into the real order total.
- **Flash sales** apply at order creation and consume quota atomically.
- **Commission rules** are resolved per service and snapshotted on each order; technician earnings use that rate.
- **Membership priority** contributes to dispatch ranking.
- **Subscriptions** create orders and pay them from the wallet automatically, pausing when balance is insufficient.
- **Price alerts** publish notifications to the in-app center when the target price is reached.
- **Deep link promo codes** open the catalog with the code prefilled in the estimate.
- **Double-entry ledger** records revenue, commission, refunds and SLA compensation automatically.
- Migration V17 adds wiring columns and indexes and is included in export/import.

## [5.3.0] - 2026-11-28

### Added

- **Offline sync**: queued operations with server-wins conflict detection and a manual sync action.
- **Simulated chat keys**: local key generation with a fingerprint for demo encryption flows.
- **Widgets**: configurable home widgets per user.
- **Admin platform quality**: rate limit settings, API version management and scheduled job controls.
- Migration V16 backs the new tables and is included in export/import.
- Final consolidation of the v5 plan.

## [5.2.0] - 2026-11-28

### Added

- **Technician reputation**: quality, response, punctuality and satisfaction breakdown.
- **Certifications**: expiry tracking and a simulated exam to renew status.
- **Academy**: courses with progress and loyalty point rewards.
- **Gear shop**: equipment purchased with loyalty points.
- **Teams and helpers**: create a team and add approved helpers.
- **Availability heatmap** and **digital work permits** for field work.
- **Economy tools**: earnings forecast, tax simulation, payout schedule, quality scores and a customizable storefront.
- Migration V15 backs the new tables and is included in export/import.

## [5.1.0] - 2026-11-27

### Added

- **Dynamic marketplace**: custom bundles, flash sales, group buying and job bidding with consumer acceptance.
- **Gifting and rewards**: gift cards credited to the wallet, a loyalty point shop, and tips after completed work.
- **Wishlist and price alerts**: saved services, target prices and automatic alert triggering from the maintenance tick.
- **Price history**: recorded price points per service.
- **Admin commerce**: market summary, commission rules, ledger entries and flash sale creation.
- Migration V14 backs the new tables and is included in export/import.

## [5.0.0] - 2026-11-27

### Added

- **Trust center**: trusted devices, active sessions with remote revoke, login alerts, consent controls and user blocks.
- **App lock**: device PIN with attempt limiting and temporary lockout.
- **Two-factor simulation**: one-time code generated locally with expiry.
- **SOS alerts**: emergency signal from consumer or technician, with an admin resolution queue.
- **Safe visit code**: generated verification code for a scheduled order.
- **Privacy controls**: personal data snapshot, JSON export and removal of local privacy records.
- **Admin trust**: SOS queue, incident management with runbook, subadmin roles, retention policies and backup jobs.
- Migration V13 backs the new tables and is included in export/import.

## [4.3.0] - 2026-11-27

### Added

- **Deep links**: `tukangkilat://order/{id}`, `tukangkilat://chat/{peer}` and `tukangkilat://promo/{code}` open the matching screen directly.
- **Server info endpoint**: public status, mode, version and migration count shown in Settings.
- **Server-backed FAQ**: Settings can load the editable FAQ page from the backend.
- **Final consolidation**: all v4 catalog, commerce, technician, platform and quality waves are now released.

## [4.2.0] - 2026-11-27

### Added

- **Platform summary**: users, orders, revenue, open disputes, SLA breaches and flagged reviews in one view.
- **Feature flags**: per-role switches readable by the app through a public endpoint.
- **Content pages**: editable FAQ and information pages with a public read endpoint.
- **Scheduled broadcasts**: role-targeted announcements queued for a future time and published automatically.
- **Review moderation**: consumers can report a review; admins can hide it or reject the report.
- **SLA policies and breaches**: configurable targets, automatic breach detection and simulated wallet compensation.
- **Admin notes and weekly reports**: internal notes and generated weekly summaries.
- Migration V12 backs the new tables and is included in export/import.

## [4.1.0] - 2026-11-27

### Added

- **Technician documents**: upload KTP, certificates and other documents, with expiry dates and admin verification.
- **Service areas**: define covered areas or excluded zones; dispatch skips excluded locations.
- **Auto accept rules**: accept offers automatically above a price threshold, with a distance limit.
- **Route planner**: today's jobs sorted by distance from the technician's last location.
- **Check-in and check-out**: arrival is limited to 500 meters from the job address.
- **Materials and costs**: record parts used per job.
- **Badges and levels**: earn badges from completed jobs, rating and acceptance rate.
- **Chat templates, leave requests, work journal and equipment checklist** for daily operations.
- **Performance stats**: response time, completion time, cancellation rate and level progress.
- Migration V11 backs the new tables and is included in export/import.

## [4.0.0] - 2026-11-27

### Added

- **Service catalog**: searchable catalog with skill filters, price and rating filters, sorting, categories and service bundles.
- **Price estimator**: computes service fee, visit fee, peak-hour surge, bundle discount, promo, voucher and membership discount before ordering.
- **Wallet payments**: pay orders from wallet balance with cashback, daily limit and automatic top up.
- **Loyalty tiers**: Silver, Gold and Platinum with discounts, priority and free visit benefits.
- **Vouchers and referrals**: admin-issued vouchers, referral codes and reward points for both parties.
- **Installments**: simulated 3 and 6 month plans with monthly payment tracking.
- **Subscription controls**: pause, resume and skip the next billing date.
- **Review interactions**: helpful votes and technician replies on reviews.
- **Order extras**: digital signature pad, per-step work checklist with photo proof, and refund requests with admin resolution.
- **Preferences backend**: theme, language, font scale, reduced motion and quiet hours stored per user, plus an offline action queue.
- Migration V10 backs all new tables and is included in export/import.

## [3.1.0] - 2026-11-27

### Added

- **Order reminders**: one-hour-before notifications for scheduled visits, with Android 13 permission handling.
- **Review photos**: consumers can attach up to five photos to a rating; technicians see them with a full-screen preview in the workbench.
- **Auto-online schedule**: technicians set weekly online windows; the maintenance tick toggles their online state for days with a schedule.
- **Chat unread badges**: direct message lists show unread counts and opening a conversation marks it as read.
- **Chat moderation**: users can report a direct message; admins can hide the message or reject the report.
- **CSV export**: admins can share orders and wallet transactions as CSV files.
- **Encrypted backup**: admins can export and restore the database with AES-GCM and a passphrase (PBKDF2, 120000 iterations).
- **Batch portfolio upload**: technicians can add up to five portfolio photos at once.

### Changed

- Database export now includes V6 to V9 tables. Version 2 and version 3 archives can still be imported.
- Order detail shows an SLA countdown to the scheduled start time.

## [3.0.0] - 2026-11-27

### Added

- **Consumer wallet and loyalty**: simulated top up, balance history, loyalty points and point redemption.
- **Subscriptions**: recurring service plans with interval, start date, next run and cancellation. Due subscriptions create orders automatically from the maintenance tick.
- **Technician workbench**: availability blocks, photo portfolio, performance stats and payout account setup. Dispatch skips technicians on blocked dates.
- **Admin control center**: dispute resolution with simulated refund, audit log, announcements visible to all users, editable system configuration and technician leaderboard.
- Migrations V6, V7 and V8 back the new feature sets and are included in export/import.

### Changed

- Announcements appear in the notification center.
- New screens follow the existing design system and screen-entrance motion.

## [2.21.0] - 2026-11-26

### Added

- **Real QR payment**: bank transfer and e-wallet payments generate a scannable QR with an EMVCo-style QRIS payload and CRC checksum. Ten national banks and five e-wallets can be selected before paying.
- **Nearby technicians**: the technician directory now receives the consumer address as the reference point and shows distance. Each card has a direct chat button.
- **Direct negotiation**: consumers and technicians can chat without an order. Technicians can send a price proposal with their own description, service, date and time; consumers accept or reject it from the Chat tab. Acceptance creates an order with the negotiated price.
- **Photo previews**: technician registration shows the selected KTP and selfie images with a zoomable preview, and the order form shows local photo previews before upload.
- **Customer-chosen time**: the order form has a time picker in addition to preset slots.

### Changed

- New migration V5 adds `direct_messages` and `proposals`; the tables are included in database export and import.
- New negotiation screens use the standard screen-entrance motion, and the payment QR fades in smoothly.

## [2.20.0] - 2026-11-26

### Changed

- **Faster startup**: demo password hashes are precomputed instead of running five BCrypt cost-12 hashes inside the loading gate. The system uploader account is now created only when a public registration photo is uploaded.
- **Lighter requests**: the AndroidKeyStore key is cached, interceptors read only the access token, and the server address is cached for image requests. This removes repeated KeyStore reads and token decryption per request.
- **Native feel**: reduced-motion users no longer get continuous skeleton animation, time formatters are hoisted out of composition, geocoding runs off the main thread, and payment/account collectors no longer stack on reload.

### Fixed

- Orders can now be cancelled after a technician is found, and a technician can be released back to searching from the UI.
- Closing an issue report no longer strands the consumer order in `DILAPORKAN`.
- Demo technicians start with a location near the seeded address and dispatch accepts a slightly older fix, so offers work on a fresh install.
- Server validation messages are now shown instead of a generic error, logout always clears the local session, and cancel/submit actions update state immediately.
- The searching screen handles cancellation and failed loads instead of spinning forever, and technician job lists include `MENUNGGU_KONFIRMASI`.

## [2.19.0] - 2026-11-26

### Fixed

- **Tab navigation**: switching tabs from any screen now always emits a navigation event. The previous `popUpTo(target)` option made the call a no-op once that tab was already in the back stack, which left the user stuck and forced a back press.
- **Text fields**: an empty label no longer hides the placeholder. Username and Password hints are visible before typing, with an explicit placeholder color.
- **Account screen**: the profile header is compact, rows are grouped under Akun and Teknisi sections, and spacing follows the spacing tokens.
- **Login button**: it now spans the form width and uses the shared loading state instead of a separate spinner.
- **Startup smoothness**: the continuous loading animation was removed while the embedded backend boots, reducing frame drops on slower devices.

## [2.18.0] - 2026-11-26

### Fixed

- **Startup crash**: Room rejected a migration whose start version was also registered in `fallbackToDestructiveMigrationFrom`. Version 3 now uses the explicit `3 -> 4 -> 5` path and only older caches are rebuilt.
- **Embedded backend startup**: legacy schema detection no longer asks H2 for index metadata with a null table name. It queries the `payments` table, with a regression test.
- **Light theme brand mark**: the white brand icon was invisible on the light home screen. It is now tinted with the primary color.

## [2.17.0] - 2026-11-26

### Added

- **Server connection check and help**: Settings now has a one-tap `/health` probe and an expandable FAQ covering ordering, missing technicians and LAN setup.
- **Notification filter**: the notification center can show all items or only unread ones.
- Public registration photo upload so technician sign-up can complete before an account exists.

### Fixed

- Dead controls are wired: notification rows open their order, the chat bell opens notifications, the about row opens Settings, "Cari teknisi pengganti" and "Lihat pendapatan" now navigate, and "Tentang" is no longer inert.
- Reschedule is disabled when the order failed to load, and the call button is hidden when no phone number exists.
- Technician location now uses fresh fused updates while online instead of a possibly stale last fix, so dispatch can actually find them.
- Photos now load with the bearer token and the configured server address through a shared Coil loader. Admin verification URLs are normalized so the `/photos/` prefix is not doubled.
- Refresh is single-flight; concurrent 401s share one call and transient server errors no longer force logout.
- Room cache rebuilds safely when upgrading from very old versions.
- Searching and order status cancel old pollers and WebSocket collectors; the searching screen navigates only once.
- Payment retry voids the previous pending payment, the countdown uses the real expiry timestamp, and admin snackbars and the orders search query survive refresh.
- The map only rebuilds markers when their values change, the offer countdown is local to each card, and photo reads and geocoding moved off the main thread.

## [2.16.0] - 2026-11-26

### Added

- **Theme switcher and Settings**: choose System, Light or Dark appearance from a new Settings screen. The same screen manages the server address and explains local mode.
- **Server-side admin analytics**: `GET /admin/analytics` aggregates all orders instead of the newest 50, with an integration test. The admin summary uses it and falls back to the old client calculation on older servers.
- **Automatic no-technician resolution**: after the search window ends, the order is cancelled by the system and a paid order is refunded.

### Fixed

- Password fields again apply the masking transformation and keyboard options, so the show/hide toggle works.
- The role-based bottom navigation is now actually wired, with a reachable Chat tab and chat list screen.
- Text on light containers uses on-container roles so it stays readable in both themes.
- Snackbar messages on the searching and status screens are displayed and then cleared, so repeated messages re-trigger.
- Five screens no longer fetch twice on first composition. Chat cancels its previous collector and poll before starting new ones, and scrolls only when the last message changes.
- Identity resets during database import now run after the data commit, and the import screen stays mounted so the restart and session clear actually execute.
- Legacy databases adopt only the migrations they really contain.
- A second pending payment is rejected, the expiry sweep skips conflicting rows, ratings no longer reset the seeded job count, and ETA is based on the last known technician location.
- Embedded readiness no longer blocks the UI when a remote LAN server is configured.

## [2.15.0] - 2026-11-26

### Changed

- **Design system overhaul**: light and dark Material 3 color schemes from the Figma foundation, Plus Jakarta Sans typography, spacing and radius tokens, and a theme extension for success and warning colors.
- Reusable components with light and dark previews: buttons, fields, status chips, service/technician/order cards, price summary, rating stars, timeline, chat bubble, notification item, state views, job offer card, snackbar, dialogs, sheet, filter chip, skeleton, availability switch, FAB, top app bar and role-based navigation bar.
- All screens now resolve legacy UI names through the new tokens, use the role-based navigation bar, and use Indonesian "kamu" wording.
- Action icons have content descriptions and payment status changes are announced to accessibility services.

## [2.14.0] - 2026-11-26

### Added

- **LAN server for demos**: `start-lan-server.bat` starts the backend on a laptop with a local H2 database and prints the laptop LAN IP. Several phones on the same WiFi can share that server. See `docs/DEPLOY_LAN.md`.
- H2 is now a runtime dependency of the backend so the laptop server can use a local database file.

### Changed

- The Android network security config allows plain HTTP to private LAN addresses, which is required for the laptop demo server.

## [2.13.0] - 2026-11-26

### Added

- **Online backend option**: the app can connect to one shared Ktor server so orders placed on one device appear on another. Includes a root `Dockerfile`, backend distribution packaging and `docs/DEPLOY_ONLINE.md`.

### Fixed

- **Startup regression**: H2 in PostgreSQL mode exposes a system table named `users`. Schema detection now checks only the `public` schema, so a fresh install installs migrations correctly. Installs that were left with version markers but no schema repair themselves on the next launch. Detection lives in a JVM helper with a regression test.
- **WebSocket address**: the WebSocket client now uses the server address configured on the login screen, including `wss` for HTTPS, and reconnects when that address changes.

## [2.12.0] - 2026-11-26

### Added

- **Technician directory**: consumers can browse verified technicians, search by name or skill, filter by skill, see rating and job count, and save or remove favorites. New `GET /consumer/technicians` endpoint with an integration test.
- **Address editor**: the Akun screen can now add and edit saved addresses, including a **Gunakan lokasi saya** GPS action with geocoding and manual coordinate fallback.
- **Persisted notifications**: the notification center now survives process death. A Room migration adds a `cached_notifications` table without clearing favorites or cached orders.

### Fixed

- **Database transfer**: export and import now include `refresh_tokens`, reject unsafe photo names and column names, bound archive sizes, remove stale photos, and keep the schema consistent.
- **Embedded backend**: migrations are tracked in a version table, applied with a version marker, idempotent statements and a comment-aware SQL splitter; existing installs are adopted without re-running old migrations. Startup failures now show a retry screen.
- **Backend correctness**: order codes advance on collision, duplicate offers and repeated no-technician notices are prevented, withdrawals lock the technician row, refresh-token rotation locks the token row, stale locations are cleared on going offline, and the rate limiter evicts old buckets.
- **Client fixes**: silent refresh uses the configured server address, payment retry navigates after success, withdrawal feedback is no longer overwritten, technician home shows today's earnings, and slots are no longer fetched twice.
- **Crash handling**: uncaught exceptions are logged and delegated to the platform handler instead of being silently swallowed.

## [2.11.0] - 2026-11-26

### Added

- **Reorder**: the receipt screen now has a **Pesan lagi layanan ini** button that opens the order form with the same service preselected. Works from the rating flow and from the completed-orders history.

## [2.10.0] - 2026-11-26

### Added

- **Favorite technicians**: from a completed order's receipt, consumers can tap **Simpan teknisi favorit**. The favorites list is available in the Akun tab and individual entries can be removed. Data is stored locally in Room, with no new endpoint.
- Cache database upgraded to version 3 with a `favorite_technicians` table.

## [2.9.0] - 2026-11-26

### Added

- **Create services**: the admin panel can now add a new service (name, starting price, visit fee) with a **Layanan baru** button, in addition to editing existing ones. Adds `POST /admin/services` and an integration test.
- **Camera for problem reports**: the Lapor masalah screen now also has an **Ambil foto** button, completing K-14 alongside the order form and finish screen.

## [2.8.0] - 2026-11-25

### Added

- **Admin analytics**: the summary now shows a bar chart of orders over the last 7 days and the three most common order statuses. The data is computed from the existing admin order list, with no new endpoint or chart dependency.

## [2.7.0] - 2026-11-25

### Changed

- **Offline-first Beranda (PRD non-functional)**: services and addresses are now stored in the Room cache alongside orders. Beranda renders cached data immediately, then refreshes from the backend. If the backend cannot be reached, the last data stays visible.
- Cache database upgraded to version 2 with `cached_services` and `cached_addresses`. `fallbackToDestructiveMigration` clears only the cache on upgrade; embedded backend data is unaffected.

## [2.6.0] - 2026-11-25

### Added

- **Order search**: the Pesanan tab now has a search field for order code or service name. It filters both Aktif and Riwayat tabs.

### Changed

- **Accessibility**: `TKTextButton` now has a minimum 48 dp touch target, per the PRD non-functional criteria.

## [2.5.0] - 2026-11-25

### Added

- **Camera capture (K-05, T-08)**: the order form and technician finish screen now have an **Ambil foto** button using the device camera through `ACTION_IMAGE_CAPTURE` and `FileProvider`. The photo is uploaded through the same backend flow as gallery photos, with no extra camera permission.

## [2.4.0] - 2026-11-25

### Added

- **Technician withdrawals (T-11)**: **Tarik saldo** now creates a real withdrawal record on the backend instead of only a local snackbar. The balance decreases and withdrawal history appears on the Pendapatan screen. Minimum withdrawal is Rp1 and it cannot exceed the balance.
- Migration `V4__withdrawals.sql` adds the `withdrawals` table with technician and time indexes. The table is included in database export and import.

## [2.3.0] - 2026-11-25

### Added

- **Notification center**: order status changes, job offers, expired offers and chat messages are now recorded as in-app notifications. Open **Notifikasi** from the consumer account, technician account or admin panel. Includes **Tandai dibaca** and **Hapus semua**.
- This satisfies the PRD K-18 and T-14 fallback: without FCM, WebSocket events still produce notifications users can see.

## [2.2.0] - 2026-11-24

### Changed

- **Design and motion**: buttons and cards now give tactile spring press feedback. Login, Beranda, Pesanan and admin panel have a subtle entrance (fade plus 18 px slide, 300 ms). The brand mark pulses gently on the "Menyiapkan aplikasi..." screen.
- All animation uses built-in Compose primitives with no new dependency, and stops automatically when the user enables Android's "remove animations" setting.
- Only alpha and transform properties animate, so no layout pass is triggered and the app stays light.

## [2.1.0] - 2026-11-24

### Added

- **PDF receipt (K-20)**: **Bagikan struk PDF** on the receipt screen creates a PDF with Android's built-in `PdfDocument` and shares it through `FileProvider`. No new dependency.
- **Periodic location (T-03, T-07)**: technicians report their location every 15 seconds while online and every 5 seconds while `DALAM_PERJALANAN`, as required by the PRD tracking flow.

## [2.0.3] - 2026-11-24

### Changed

- **Native**: Android 12+ now uses the system splash screen with the brand mark on Biru malam. No extra dependency.
- **Smoother**: H2 is tuned with an 8 MB cache and 500 ms write delay. Backend initialization time is logged in debug builds for monitoring.
- `themes.xml` is split by Android version so splash attributes are used only on API 31+.

## [2.0.2] - 2026-11-24

### Bug fixes

- **Install compatibility**: the APK is now signed with v1, v2 and v3 schemes together. Some OEM installers reject v2-only APKs with "package appears invalid".
- If an older build is still installed, especially a debug APK, uninstall it first because debug and release signatures differ.

### Changed

- **Native**: enabled predictive back callback on Android 13+.
- Backend error logging is written to logcat only in debug builds.

## [2.0.1] - 2026-11-23

### Changed

- **Performance and size**: releases now use R8 and resource shrinking. APK size drops from about 23 MB to 7.6 MB.
- **Lighter**: unused permissions removed (camera, notifications, foreground service, background location). H2 trace file disabled so no trace file is created on the device.
- **Smoother**: the server address is cached in memory, so no DataStore read happens on every API request. The "Menyiapkan aplikasi..." screen now shows the brand mark.
- **Stability**: the Android timestamp parser accepts H2's space separator and offset without colon. Stale 401 responses no longer crash the app. R8 rules keep JWT and bcrypt working after minification.

## [2.0.0] - 2026-11-23

### Added

- **Embedded backend**: Ktor, Exposed and H2 in PostgreSQL mode now run inside the app process. Docker, PostgreSQL and a separate server are no longer needed to use the app.
- **Database export and import**: the admin panel has **Ekspor database** and **Impor database**. A zip archive holds all table rows in `database.json` plus related photos. Import validates the snapshot, replaces all data inside a rollbackable transaction and clears the session so the user signs in again.

### Changed

- Default API address is now `http://127.0.0.1:8080`. Cleartext is allowed only for localhost, the emulator and `.lan`.
- Backend initialization runs in the background behind a "Menyiapkan aplikasi..." gate to avoid ANRs.
- An Android-specific timestamp column type uses `getString`, because `ResultSet.getObject(index, Class)` is unavailable in Android's `java.sql`.
- The `backend` module still runs as a JVM server for development and tests.

## [1.3.0] - 2026-11-21

### Added

- **Server address**: an **Atur alamat server** link on the login screen lets one APK work on both emulator and a physical phone. The address is stored on the device and applied to every request by an OkHttp interceptor. Leave the field empty to restore `http://10.0.2.2:8080`.

### Fixed

- **Error messages**: raw technical text (for example "failed to connect to /10.0.2.2 ... after 15000ms") no longer appears in the UI. Every screen now uses a short, clear Indonesian message.
- **Login screen**: username and password fields no longer turn red on a network failure. Red borders only appear for wrong credentials or a locked account.
- **Network**: cleartext is allowed for the configured local backend address, as required for the demo.

## [1.2.6] - 2026-11-21

### Improvements

- **Performance**: consumer Beranda now loads services, addresses and orders in parallel; the order form loads services and addresses in parallel; technician home loads profile, orders, earnings and offers in parallel. Dashboard load time is now bound by the slowest request instead of the sum of requests.

## [1.2.5] - 2026-11-20

### Changed

- **Design screen 02 (Beranda)**: the location row now shows the address label followed by the full address, for example "Rumah · Jl. Tebet Barat Dalam...", per the draft.
- **Integration tests**: two new tests cover a failed payment retried with another method, plus address CRUD and rescheduling before a technician is assigned. Backend test count is now 20.

## [1.2.4] - 2026-11-20

### Changed

- **Backend**: migration `V3__dispatch_indexes.sql` adds composite indexes for maintenance queries (`payments(status, expires_at)`, `orders(status, updated_at)`), job offers (`job_offers(order_id, status, expires_at)`), and the search for verified online technicians. Verified on PostgreSQL and H2.
- **Design screen 10 (Payment failed)**: red card icon on a pale red rounded square, per the draft.
- **Audit**: report a problem through revisit (re-offer to the same technician) and order cancellation are now covered by 8 end-to-end checks.

## [1.2.3] - 2026-11-20

### Changed

- **Design screen 08 (Rating)**: the star count label is now Oranye kilat, quick tags use an orange border with orange text, and the receipt card uses pale green with the check inside the card, per the draft.
- **Design screen 12 (Report a problem)**: the selected reason now has an orange border; photo upload is now a full-width dashed box with "Maksimal 3 foto · JPG atau PNG", per the draft.
- **Docs**: `docs/DESIGN_AUDIT.md` uses Biru malam `#1B274D` and records the 08, 12 and time slot chip adjustments.

## [1.2.2] - 2026-11-20

### Fixed

- **Backend**: automatic maintenance (payment expiry and auto-complete after 24 hours) now runs inside a database transaction. Previously both functions threw `IllegalStateException: No transaction in context` on every tick, so expired payments and stale confirmations were never processed. The backend log is clean.
- **App**: Beranda, Pesanan, technician home and job list, and the admin summary now reload data when the app returns to the foreground. Fresh status appears without restarting the app.
- **Order form**: available time slot chips now use Biru malam text on a white card with a border, per the design. Previously white text on a white card made the times unreadable.
- **Tests**: new integration test for both maintenance functions. `.gitignore` now ignores the `backend/uploads/` folder created by photo uploads.

## [1.2.1] - 2026-11-19

### Changed

- Launcher icon, adaptive icon (foreground and monochrome) and the in-app brand mark are re-rendered from a high-resolution master with sharper edges.
- Payment screen: the selected payment method card now has an Oranye kilat border with an orange icon, per the design.
- README: brand logo added to the header; screenshots (Beranda, Pesanan, Akun) refreshed to the new look; the `assets/` folder is listed in the project structure.

## [1.2.0] - 2026-11-19

### Added

- **Visual identity**: the app icon now uses the exact brand mark (Atap Kilat): square and round launcher icons, adaptive icon with a monochrome layer for Android 13+ themed icons.
- **Default language**: documentation and project metadata are in Bahasa Indonesia (`README.md`, `CHANGELOG.md` are the primary documents; English versions live in `README.en.md` and `CHANGELOG.en.md`); the repository description is in Bahasa Indonesia.

### Changed

- **UI**: the login screen (Bolt icon + two-tone "Tukang"/"Kilat" wordmark, VerifiedUser icon + tagline per the design), the home screen (two-tone wordmark, service cards without chevron).
- **Palette**: Biru malam `#1B274D`, Biru kabut `#B9CAD6` per the brand sheet (previous values were not exact matches).

## [1.1.0] - 2026-11-19

### Added

- **Technician**: "Ulasan saya" section on the account screen listing reviews (stars, tags, comment and date) received from consumers.
- **Technician**: "Jadwal berikutnya" section on the home screen listing upcoming scheduled jobs.
- **Technician**: reviews endpoint `GET /technician/reviews` with integration test.
- **Admin**: promo code management (`GET/PUT /admin/promo-codes`) with list, create, activate and deactivate; discount shown live in consumer payment flow.
- **Consumer**: "Bagikan struk" share button on the receipt screen.
- Backend tests: promo lifecycle (create, disable, reject at payment), RBAC for promo admin routes, technician reviews after rating.

## [1.0.0] - 2026-11-19

### Added

- **Consumer app**: 12 screens (login, home, order form, payment, searching, order status, work done, confirmation, rating, problem report, orders tab, account) wired to the real backend.
- **Technician app**: home with online/offline toggle, real-time job offers with 60-second countdown, ordered job actions (depart, arrive, start, finish with photo proof), earnings with 15% platform commission, account management.
- **Admin panel**: summary, technician verification (KTP and selfie), problem reports with revisit scheduling, orders filter, payment simulation, service management.
- **Backend**: Ktor with JWT auth (15-minute access tokens with 14-day refresh rotation), RBAC on every route, bcrypt password hashing with brute-force lockout (5 attempts = 5-minute lock), order state machine with actor-aware transitions, dispatcher that assigns the nearest online technician with the right skill within radius, promo codes, WebSocket events with polling fallback, and Flyway migrations.
- **Demo data**: seeded services (Perbaikan Listrik, Pipa Bocor, Servis AC), slots (09.00, 10.00-11.00, 13.00), promo `HEMAT25`, demo accounts for admin, consumer, and two technicians.
- **Verification**: backend integration tests covering auth, RBAC, full order lifecycle, payment simulator, cancellation rules, and access isolation; shared module state machine tests; Android debug build in CI; gitleaks secret scan.

[8.24.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.24.0
[8.23.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.23.0
[8.22.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.22.0
[8.21.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.21.0
[8.20.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.20.0
[8.19.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.19.0
[8.18.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.18.0
[8.17.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.17.0
[8.16.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.16.0
[8.15.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.15.0
[8.14.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.14.0
[8.13.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.13.0
[8.12.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.12.0
[8.11.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.11.0
[8.10.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.10.0
[8.9.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.9.0
[8.8.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.8.0
[8.7.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.7.0
[8.6.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.6.0
[8.5.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.5.0
[8.4.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.4.0
[8.3.10]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.10
[8.3.9]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.9
[8.3.8]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.8
[8.3.7]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.7
[8.3.6]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.6
[8.3.5]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.5
[8.3.4]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.4
[8.3.3]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.3
[8.3.2]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.2
[8.3.1]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.1
[8.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.3.0
[8.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.2.0
[8.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.1.0
[8.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v8.0.0
[7.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.3.0
[7.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.2.0
[7.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.1.0
[7.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v7.0.0
[6.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.3.0
[6.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.2.0
[6.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.1.0
[6.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v6.0.0
[5.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.3.0
[5.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.2.0
[5.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.1.0
[5.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v5.0.0
[4.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.3.0
[4.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.2.0
[4.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.1.0
[4.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v4.0.0
[3.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v3.1.0
[3.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v3.0.0
[2.21.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.21.0
[2.20.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.20.0
[2.19.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.19.0
[2.18.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.18.0
[2.17.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.17.0
[2.16.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.16.0
[2.15.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.15.0
[2.14.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.14.0
[2.13.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.13.0
[2.12.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.12.0
[2.11.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.11.0
[2.10.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.10.0
[2.9.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.9.0
[2.8.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.8.0
[2.7.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.7.0
[2.6.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.6.0
[2.5.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.5.0
[2.4.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.4.0
[2.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.3.0
[2.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.2.0
[2.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.1.0
[2.0.3]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.3
[2.0.2]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.2
[2.0.1]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.1
[2.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v2.0.0
[1.3.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.3.0
[1.2.6]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.6
[1.2.5]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.5
[1.2.4]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.4
[1.2.3]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.3
[1.2.2]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.2
[1.2.1]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.1
[1.2.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.2.0
[1.1.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.1.0
[1.0.0]: https://github.com/nekonaru/tukangkilat/releases/tag/v1.0.0
