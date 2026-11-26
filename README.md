# voucher-service

Internal campaign voucher redemption service.

Clients run promotional campaigns; each campaign has a fixed stock of vouchers.
End users redeem a voucher code via the storefront, which calls this service.

## Running

```
./gradlew bootRun
```

H2 in-memory DB, seeded from `src/main/resources/schema.sql` + `data.sql` on startup.

## Endpoints

| Method | Path | Notes |
|---|---|---|
| POST | `/vouchers/{code}/redeem?userId=...` | Redeem a voucher |
| POST | `/vouchers/{code}/void` | Mark a voucher void |
| GET | `/campaigns/{id}/stats` | Stock + redemption counts |
| GET | `/campaigns/by-client/{clientCode}/stats` | Same, per client |

### Redeem / void responses

Both endpoints return HTTP 200. Check `result` to see whether the request succeeded.

```json
{ "result": "OK", "voucherCode": "RAYA-0001", "remainingStock": 99, "message": null, "reason": null }
```

```json
{
  "result": "FAILED",
  "voucherCode": null,
  "remainingStock": null,
  "message": "Redemption limit reached: a user may redeem at most 2 voucher(s) in this campaign",
  "reason": "USER_LIMIT_REACHED"
}
```

On failure, branch on `reason`. `message` is for people to read and its wording may change.

| `reason` | When |
|---|---|
| `VOUCHER_NOT_FOUND` | No voucher with that code (redeem or void) |
| `VOUCHER_ALREADY_REDEEMED` | Voucher was already redeemed |
| `VOUCHER_VOID` | Voucher has been voided |
| `CAMPAIGN_INACTIVE` | Voucher's campaign is not active |
| `CAMPAIGN_OUT_OF_STOCK` | Campaign's `remaining_stock` is 0 |
| `USER_LIMIT_REACHED` | User has hit the campaign's per-user redemption limit |

The checks run in the order listed, and the response reports the first one that fails.

## Per-user redemption limit

Each campaign caps how many vouchers a single user may redeem in it
(`campaign.max_redemptions_per_user`, minimum 1).

- **Default is 2.** It's set as the column default in `schema.sql` and nowhere else.
  A campaign saved without a limit gets 2. Set a value explicitly for a different limit.
- **Every redemption counts, including vouchers that were later voided.** Voiding a
  voucher does not give the user their slot back (just as it doesn't return stock).
- **The limit is per campaign.** Reaching it in one campaign doesn't affect others.

### Concurrency

`redeem` runs in one transaction and starts by locking the campaign row
(`SELECT ... FOR UPDATE`). Redemptions within the same campaign therefore run one at
a time, so simultaneous requests can't get past the voucher-status, stock or
per-user limit checks. Different campaigns don't block each other.

The audit event is sent **after the transaction commits**
(`RedemptionAuditListener`), so the HTTP call never runs while the lock is held, and
a rolled-back redemption is never audited. An audit failure is logged and does not
fail the redemption.

### Migrating an existing database

The in-memory H2 database is rebuilt from `schema.sql` on startup. A persistent
database needs:

```sql
ALTER TABLE campaign ADD COLUMN max_redemptions_per_user INT NOT NULL DEFAULT 2;
ALTER TABLE campaign ADD CONSTRAINT chk_campaign_max_redemptions CHECK (max_redemptions_per_user >= 1);
CREATE INDEX idx_redemption_campaign_user ON redemption (campaign_id, user_id);
```

Existing campaigns get the default limit of 2.

## Sample data

Campaign 1 (`ACME`, "Raya Flash Deal") — vouchers `RAYA-0001` … `RAYA-0006`
Campaign 2 (`NOVA`, "Merdeka Giveaway") — vouchers `MRDK-0001`, `MRDK-0002`
Campaign 3 (`ACME`) — inactive, no stock

All three campaigns use the default limit of 2 redemptions per user.

`user-99` has two redemptions on campaign 1 (`RAYA-0004` redeemed, `RAYA-0005` later
voided). Both count, so `user-99` is already at the limit on campaign 1 and further
redeems there fail with `USER_LIMIT_REACHED`. `user-99` can still redeem on campaign 2.

## Tests

```
./gradlew test
```

Most test classes are `@Transactional` and roll back after each test, so they don't
change the shared seed data and can run in any order. `ConcurrentRedemptionTest` is the
exception: it needs real commits, so it creates its own campaign (id 950) and deletes
it afterwards.
