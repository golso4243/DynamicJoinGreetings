# Manual verification checklist

Automated tests cover calendar math, selection, migration, and packaged resources. The checks below need a live Fabric server and were not run during implementation.

## Permissions and console

1. Start a 26.3 Fabric server with the built JAR.
2. Confirm a non-operator cannot run `/joingreetings`.
3. Confirm an operator at GAMEMASTERS level 2 can run the command tree.
4. From the server console, run `/joingreetings status`, `/joingreetings reload`, `/joingreetings theme list`, and `/joingreetings theme testdate 2026-12-25`.
5. Confirm `/joingreetings preview returning` and `/joingreetings theme preview christmas_day` fail from console because they require a player.

## Delivery and disconnect

1. Join with a new UUID and confirm a first-time greeting after the configured delay.
2. Rejoin and confirm a returning greeting.
3. Set `firstJoin.audience` to `PLAYER`, `BROADCAST`, and `BOTH` and confirm recipients.
4. Disconnect during a delayed greeting and confirm no message is delivered and no selection is consumed after disconnect.
5. Confirm simulation does not change player history.

## Operator smoke test

1. `/joingreetings theme testdate 2026-12-25` should report Christmas Day under AUTO.
2. `/joingreetings theme testdate 2026-10-31` should report Halloween under AUTO.
3. `/joingreetings theme set halloween 30m` should force Halloween, including when the saved mode is OFF.
4. `/joingreetings theme auto` should cancel the temporary override and restore calendar selection.
5. `/joingreetings theme disable halloween` should keep Halloween greetings from winning on October 31 after reload.
6. `/joingreetings theme enable halloween` restores the holiday.
