# Security

## Reporting a vulnerability

Please report security problems privately through
[GitHub's private vulnerability reporting](https://github.com/Zohaib8090/lock-clock/security/advisories/new)
rather than in a public issue. Include the version, what you found and how to reproduce it. I will
reply as soon as I can.

## What the app can do

Lock Clock is local-only apart from an optional update check (one anonymous request to
`api.github.com`). It never uploads data. The optional `WRITE_SECURE_SETTINGS` permission is
granted only by you, over `adb`, and is used only for Extra Dim.
