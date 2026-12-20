# Code Signing Policy

Free code signing provided by [SignPath.io](https://signpath.io/), certificate by [SignPath Foundation](https://signpath.org/).

## Code Signing Roles

| Role | Member |
| :--- | :--- |
| **Committers / Authors** | Dhionatã Carlos Vieira (`@Dhionata`) |
| **Reviewers** | Dhionatã Carlos Vieira (`@Dhionata`) |
| **Approvers** | Dhionatã Carlos Vieira (`@Dhionata`) |

All repository and signing accounts require Multi-Factor Authentication (MFA).

## Build & Signing Pipeline

- All signed binaries (`CorteVideo2Gb.exe` and `CorteVideo2Gb-*-windows-x64-installer.msi`) are built exclusively from this public repository using GitHub Actions (`.github/workflows/reusable-release.yml`). Only first-party binaries built by this project are submitted for signing.
- Release artifacts are additionally protected by **BLAKE3** digests, native GitHub **SHA-256** checksums, and **GitHub Artifact Attestations (SLSA / Sigstore)**.

## Privacy Policy

This program processes local media files and **does not collect or transmit any user data or telemetry** to external servers. Network requests are only performed when explicitly requested by the user (e.g., installing FFmpeg/MediaInfo or downloading user-provided stream URLs).
