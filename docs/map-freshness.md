# Is the map current?

Automation Map is a snapshot of how apps, rules and devices are configured, taken at its last full scan. It does
not record what happened at runtime.

## How fresh is it

- `GET /apps/api/<instance>/edges` (2.4.72 and later) carries `lastScanCompletedAt` (ISO 8601, UTC) and
  `scanRunning`. The one-device form, `/edges?device=<hub id>`, carries the same two fields.
- The AI-friendly export carries `scan.lastScanCompletedAt` and `scan.status` (`complete`,
  `complete-with-gaps` or `failed`).
- `lastScanCompletedAt` moves only when a full scan saves its map. It is absent until the first full scan
  after upgrading to 2.4.72.
- An answer is current only if no app, rule or device has changed since that time. With daily scanning on,
  the map is at most a day old.

## Rules for readers

- Read `/edges` and `/scan-status` only. Never call `/scan` or `/rescan` to freshen an answer: a scan reads
  every app on the hub. Fetch after the daily scan instead, and skip the fetch while `scanRunning` is true.
- Treat the instance access token as a credential. It also reaches the endpoints that scan and that write
  rooms.

## Did the rule actually run?

The map cannot answer this. It shows that a rule *uses* a device, not that it fired.

- HAI rules: HAI's `hai_list_rules` (last run, state) and `hai_get_rule` (recent runs).
- Rule Machine and other apps: the hub's event history for that app (`hub_list_device_events` with `appId`)
  or its Logs page.
