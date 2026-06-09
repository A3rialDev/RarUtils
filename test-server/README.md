# RarUtils Test Server (Paper 1.21.11)

Local Paper **1.21.11** server for testing RarUtils (shop, RTP, coinflip, guide, etc.).

## Requirements

- Java 21+
- `curl` and `python` (for Paper download)
- Internet on first setup

## Quick start

```bash
cd test-server
./setup.sh    # download Paper 1.21.11 + build plugin (first time)
./start.sh    # start server
```

From project root:

```bash
test-server/setup.sh
test-server/start.sh
```

## Connect

- **Address:** `localhost:25565`
- **Online mode:** off (offline/cracked friendly for local testing)
- **Gamemode:** creative, peaceful
- After joining, run `/op YourName` from the server console if you need admin.

## Test commands

| Command | Feature |
|---------|---------|
| `/shop` | Economy shop |
| `/guide` | Server guide GUI |
| `/coinflip` | Coinflip list/create |
| `/rtp` | Random teleport |
| `/homes` | Homes GUI |
| `/money` | Economy balance |

## Files

| Path | Purpose |
|------|---------|
| `paper/` | Server runtime (world, configs, logs) — gitignored |
| `paper/plugins/RarUtils.jar` | Plugin copy, refreshed on each `./start.sh` |
| `setup.sh` | One-time download + build |
| `start.sh` | Launch server |

## Rebuild plugin only

```bash
cd ..
./gradlew shadowJar
cp build/libs/RarUtils.jar test-server/paper/plugins/
```

Or just run `./start.sh` — it copies the latest jar automatically.

## Pin a specific Paper build

```bash
PAPER_BUILD=69 ./setup.sh
```
