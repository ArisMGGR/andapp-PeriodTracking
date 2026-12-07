# Security Policy

## Reporting a vulnerability

Please **do not** open a public issue for a security problem.

Report it through GitHub's private vulnerability reporting: go to the
[Security tab](https://github.com/ArisMGGR/andapp-PeriodTracking/security/advisories/new)
and open a draft advisory. That keeps the report private until a fix is out.

This is a hobby project maintained by one person; expect a reply within a week.

A useful report says what an attacker can do, not just what looks wrong: the
affected version or commit, the steps to reproduce, and the impact you think it
has. Proof-of-concept code is welcome.

## Supported versions

Only the latest commit on `main` is supported.

## Out of scope

- Logged days are stored unencrypted in the app's private storage on the phone.
  Protection relies on Android's app sandbox and your phone's own screen lock.
- The fingerprint / PIN lock only hides the app's screens; it does not encrypt
  the data. Exported backup files are plain JSON that anyone holding the file can read.
- Findings that require an attacker to already have your unlocked phone, root access, or a copy of an exported backup file.
- See the Limitations section of the [README](../README.md).
