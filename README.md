# Remote Redstone

A Minecraft **Fabric** mod (Minecraft **26.2**) that adds a block which acts as a
toggleable redstone power source — and you can flip it on/off from a **web dashboard**
running on your own machine.

When the block is ON it emits a strength-15 redstone signal on every side, exactly like a
vanilla redstone block. When OFF it emits nothing. You control it two ways:

- **In game** — right-click the block.
- **From the browser** — a big ON/OFF toggle at `http://localhost:8080`.

Both inputs flip the same shared state, so the dashboard and the block always agree.

---

## How it works

```
[ Web dashboard ] --POST /toggle--> [ Control server ] <--GET /state (poll ~1s)-- [ Minecraft mod ]
  big toggle button                   (web/server.js)                              powers redstone
        ^                              single source of truth                            |
        |                                                                                v
        +------------------------------ right-click also POSTs /toggle ------------------+
```

- The **control server** (a tiny zero-dependency Node app) holds one `on/off` value — the
  single source of truth.
- The **mod** never opens a port. A background thread polls `GET /state` once per second and
  caches the result; each placed block has a server-side **block-entity ticker** that flips
  its `powered` blockstate to match. This works in single-player and on dedicated servers,
  and survives world reloads (only loaded blocks tick).
- **Right-clicking** the block and **clicking the dashboard** both just `POST` to the control
  server. The change shows up on every Remote Redstone block within ~1 second (the poll
  interval).

> **One global channel:** in this version all Remote Redstone blocks share a single on/off
> state. Toggling one (or the dashboard) toggles them all. Per-block channels are a natural
> future addition (see below).

---

## Requirements

| Thing | Version | Notes |
|-------|---------|-------|
| Java  | 25      | Already installed. Gradle uses it directly. |
| Node.js | any recent (v18+) | For the control server. You have v24. |
| Minecraft | 26.2 | Java Edition. |
| Fabric Loader | 0.19.3+ | Install into the MC launcher. |
| Fabric API | 0.152.2+26.2 | Drop into your `mods` folder alongside this mod. |

---

## Building the mod

```powershell
cd "mod"
.\gradlew.bat build
```

The mod jar lands at `mod/build/libs/remoteredstone-1.0.0.jar`
(ignore the `-sources.jar`).

> **OneDrive note:** this project lives in a OneDrive folder, and Fabric Loom prints a warning
> that OneDrive "is known to cause issues and slower performance." It builds fine here, but if
> you hit odd file-locking errors, move the project somewhere outside OneDrive
> (e.g. `C:\dev\remote-redstone`).

### Installing it

1. Install **Fabric Loader** for Minecraft 26.2 via the Fabric installer.
2. Put **Fabric API** (`0.152.2+26.2`) in your `.minecraft/mods` folder.
3. Put `remoteredstone-1.0.0.jar` in the same `mods` folder.
4. Launch the Fabric 26.2 profile.

---

## Running the control server

```powershell
cd "web"
node server.js
```

You'll see:

```
 Remote Redstone control server
  Dashboard : http://localhost:8080/
  State API : http://localhost:8080/state
```

Open **http://localhost:8080** in any browser on the same machine (or another device on your
home network using your PC's LAN IP). The state is saved to `web/state.json` so it survives
restarts.

### API (if you want to build your own UI)

| Method | Route     | Purpose                          |
|--------|-----------|----------------------------------|
| GET    | `/state`  | `{ "on": bool, "updatedAt": ms }` — what the mod polls |
| POST   | `/toggle` | Flip the state, returns new state |
| POST   | `/on`     | Force ON                          |
| POST   | `/off`    | Force OFF                         |

Change the port with `PORT=9000 node server.js` (PowerShell: `$env:PORT=9000; node server.js`).

If you run the control server on a different host/port, point the mod at it with a JVM arg:
`-Dremoteredstone.url=http://192.168.1.50:8080`.

---

## Using it in game

1. Start the **control server** (above).
2. Get the block:
   - **Craft it** — ender pearl on top, a redstone block in the centre, redstone on the four sides:
     ```
     . E .
     R B R
     . R .
     ```
     (E = ender pearl, B = redstone block, R = redstone dust)
   - or `/give @s remoteredstone:remote_redstone_block`
   - or find it in the **Creative → Redstone** tab.
3. Place it, put a redstone lamp (or anything redstone) next to it.
4. Click **Toggle** on the dashboard — within ~1 second the block lights up and powers the
   lamp. Right-clicking the block does the same thing.

The block glows faintly (light level 7) while powered, so you can read its state at a glance.

---

## Project structure

```
Mod For Minecraft/
├── mod/                                   # the Fabric mod (Gradle project)
│   ├── build.gradle, gradle.properties    # MC 26.2 / Loom 1.17.11 / Fabric API 0.152.2+26.2 / Java 25
│   ├── src/main/java/com/remoteredstone/
│   │   ├── RemoteRedstone.java            # mod init + server lifecycle hooks
│   │   ├── ModBlocks.java                 # block / item / block-entity registration + creative tab
│   │   ├── RemoteRedstoneBlock.java       # the block: redstone output, right-click, ticker
│   │   ├── RemoteRedstoneBlockEntity.java # per-block ticker that follows the remote state
│   │   └── RemoteState.java               # HTTP poller + outbound toggle requests
│   ├── src/main/resources/
│   │   ├── fabric.mod.json
│   │   ├── assets/remoteredstone/...       # blockstate, models, item model, textures, lang
│   │   └── data/remoteredstone/...         # loot table + crafting recipe
│   └── tools/generate_textures.js         # regenerates the block textures (no image libs needed)
└── web/                                   # localhost control server + dashboard
    ├── server.js                          # zero-dependency Node HTTP server
    └── public/index.html                  # the toggle dashboard
```

---

## What's been verified

- ✅ `gradlew build` compiles cleanly against the real, un-obfuscated 26.2 API.
- ✅ A headless dedicated-server run loads the mod (`Loading 43 mods: remoteredstone 1.0.0`),
  parses the crafting recipe and loot table (which reference the block, proving registration),
  and the poller connects to the control server.
- ✅ The control server's API and dashboard were tested end-to-end (`/state`, `/on`, `/toggle`).

The only thing not automatable here is the in-client visuals (block model/texture rendering),
since that needs a GPU — do the final visual check by following "Using it in game" above.

---

## Ideas for later

- **Per-block channels:** give each block an ID so the dashboard can control them independently.
- **Real-time updates:** swap polling for WebSockets to remove the ~1s delay.
- **Internet control:** host the control server on a small cloud box so you can toggle from
  anywhere (we built the local version first on purpose).
- **Auth:** add a shared secret/token to the control endpoints.

---

## Versions / scheme note

Minecraft moved to calendar-based versioning in 2026 (`YY.release.patch`), so this targets
`26.2` ("Chaos Cubed", released 2026-06-16) rather than an old `1.x` number. Since `26.1` the
game ships **un-obfuscated**, which is why the mod uses real Mojang class names directly.

## License

MIT — see `mod/LICENSE`.
