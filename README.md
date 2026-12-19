# X Media VPN

An Android-first, WireGuard-based VPN focused on reliable X media access, low latency, and strong privacy.

## Security-first decisions

- WireGuard tunnel protocol; no custom cryptography.
- Self-hosted VPN endpoints under the operator's control.
- No traffic inspection, content injection, or activity logging by the Android client.
- Per-app routing is opt-in; X-only routing must be explicitly enabled by the user.
- Kill switch and DNS leak protection are required before production release.
- Never display Connected until the tunnel reports a confirmed active state.

## Planned Android features

- Server selection by measured latency and health, not country labels alone.
- Singapore, Japan, South Korea, Australia, Netherlands, Germany, UK, France, Ireland, Sweden, US (NY, LA), Canada and Brazil endpoint profiles (only after servers are deployed and verified).
- X-focused split tunneling.
- Automatic reconnect, tunnel status, and connection diagnostics.
- Importable WireGuard configuration for initial testing.

## Infrastructure required

This repository does not include VPN server credentials. Each location requires a provisioned VPS with a public IP, WireGuard configured, firewall rules, and a securely delivered client profile. Never commit private keys or live WireGuard config files.

## Build

Open this repository in Android Studio with Android SDK 35 installed, or run ./gradlew assembleDebug.

## Important limitations

A VPN can change the network exit region and route. It cannot override X account-level restrictions, private/deleted posts, age gates, or content restrictions enforced by X itself. Performance depends on the user's ISP, distance, server capacity, and peering; no VPN can guarantee unlimited speed.

## Status

Android client with a real WireGuard tunnel (official wireguard-android library). Import your own .conf per country, or add a free Cloudflare WARP profile on-device. Server profiles are stored locally; no private keys are in this repo.
