# NULL//ACCESS — LAN Setup & Classroom Runbook

NULL//ACCESS is designed for one host laptop and 2–6 players on the same local network. No internet, account or cloud service is involved at runtime.

---

## 1. Topology

```
                 same Wi-Fi / switch / hotspot
   ┌───────────────┬───────────────┬───────────────┐
   │               │               │               │
[phone]         [laptop]        [tablet]        [phone]
   │               │               │               │
   └───────────────┴───────┬───────┴───────────────┘
                           │
                    ┌──────┴──────┐
                    │ HOST LAPTOP │  java -jar null-access.jar
                    │ 0.0.0.0:8080│  authoritative server
                    └─────────────┘
```

- The host runs the Java process. It also plays in a browser at `http://localhost:8080`.
- Everyone else opens `http://<host-lan-ip>:8080`.
- All game traffic stays on the LAN.

---

## 2. Requirements

| Item | Requirement |
| --- | --- |
| Host OS | Windows, macOS or Linux |
| Java | JDK 21 or newer (`java -version`) |
| Build tool | None extra — the Maven wrapper is committed |
| Network | One Wi-Fi SSID, wired switch, or phone hotspot; client isolation disabled |
| Browsers | Current Chrome, Edge, Firefox or Safari |
| Port | TCP 8080 free on the host (or set `PORT`) |

Check Java:

```powershell
java -version
```

If the command is missing, install a JDK 21+ (Temurin, Microsoft OpenJDK, Oracle JDK, or your package manager) and reopen the terminal.

---

## 3. Build once

From the project root:

```powershell
.\mvnw.cmd clean package
```

macOS / Linux:

```bash
./mvnw clean package
```

The artifact is `target/null-access.jar` (about 24 MB, self-contained).

To skip tests during a quick rebuild:

```powershell
.\mvnw.cmd -DskipTests package
```

---

## 4. Start the server

```powershell
java -jar target\null-access.jar
```

The startup banner prints:

```
============================================================
  NULL//ACCESS server started
  Local URL: http://localhost:8080
  LAN URL:   http://192.168.1.20:8080
  Mode:      LAN-only  |  Questions: 140  |  Modules: 33
  Firewall:  allow inbound TCP 8080 on the local network only
============================================================
```

Open the **Local URL** on the host. Share the **LAN URL** with players.

### Another port

```powershell
$env:PORT = 9090
java -jar target\null-access.jar
```

macOS / Linux:

```bash
PORT=9090 java -jar target/null-access.jar
```

### Find the LAN address yourself

Windows:

```powershell
ipconfig
```

Look for the IPv4 address of the active Wi-Fi/Ethernet adapter, e.g. `192.168.1.20`.

macOS / Linux:

```bash
ip addr        # Linux
ifconfig       # macOS
```

The server also exposes the detected addresses:

```powershell
Invoke-RestMethod http://localhost:8080/api/lan-info
```

Only private/link-local IPv4 interfaces are listed. If the machine has several (VPN, Docker, virtual adapters), choose the one on the same network as the players.

---

## 5. Firewall

The first run may trigger an OS prompt. Allow **private/LAN** access for Java, not public.

### Windows (PowerShell as Administrator)

```powershell
New-NetFirewallRule `
  -DisplayName "NULL//ACCESS 8080" `
  -Direction Inbound `
  -Protocol TCP `
  -LocalPort 8080 `
  -Action Allow `
  -Profile Private
```

To remove it later:

```powershell
Remove-NetFirewallRule -DisplayName "NULL//ACCESS 8080"
```

If the venue network is classified as Public, either mark it Private (Settings → Network & Internet → Wi-Fi → network properties) or add `-Profile Private,Public` for the event. Prefer Private.

### macOS

System Settings → Network → Firewall → Options → allow incoming connections for Java. Or, for a temporary test, disable the firewall briefly and re-enable it after.

### Linux (ufw)

```bash
sudo ufw allow 8080/tcp
```

Restrict the rule to the LAN subnet when possible:

```bash
sudo ufw allow from 192.168.1.0/24 to any port 8080 proto tcp
```

---

## 6. Invite players

1. Host creates a room and reads the four-character code (e.g. `DHYK`).
2. Players open the LAN URL and choose **JOIN**, or open the direct link:

   ```
   http://192.168.1.20:8080/?room=DHYK
   ```

3. Everyone marks **READY**; the host starts.

The lobby displays the invite URL. To make a QR code, paste that URL into any offline/online QR generator — the app itself does not need the code afterwards.

Room codes use `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (no `I`, `O`, `0`, `1`) so they survive being read aloud.

---

## 7. Classroom runbook

### Ten minutes before

- [ ] Laptop plugged in; sleep disabled.
- [ ] `java -version` succeeds.
- [ ] Server started; `/api/health` reports `status: ok`, 140 questions, 33 modules.
- [ ] Host page loads at `http://localhost:8080`.
- [ ] One phone joins over Wi-Fi and sees the lobby.
- [ ] Firewall prompt accepted on the Private profile.
- [ ] Projector/mirror tested if the host screen is shown.
- [ ] Room created and code written on the board.
- [ ] Spare charged phone or laptop available as a hot spare.

### During

- Keep the host laptop awake and on power.
- Do not close the host browser tab; the server keeps running, but the host loses their own view.
- If a player drops, they have 60 seconds to reopen the same browser and return. The seat is held.
- If a player is disconnected on their turn, the host can **SKIP** (when the room allows it) so the match does not stall.
- Use **FIELD MANUAL** for the in-game rules and keyboard shortcuts.
- Mute non-playing devices; the game uses generated audio cues, not media playback.

### After

- Host can **REMATCH** for another round with the same room.
- **CLOSE ROOM** releases it and invalidates every token.
- Stop the server with `Ctrl+C`.
- Rebuild only if the code or question bank changed.

---

## 8. Capacity and performance

- Up to **6 players per room**, up to **200 concurrent rooms** in one process by default.
- One classroom normally needs one room; a second room is fine for a parallel group.
- State is a small JSON snapshot broadcast on each change; the game is not bandwidth-heavy.
- The server keeps rooms in memory. A restart clears every room and token.
- Idle rooms are swept after 45 minutes.
- Timers are server-side; clients only render the remaining time.

No performance benchmark is claimed for very large events. For more than a few dozen simultaneous rooms, run a load test on the actual host first.

---

## 9. Troubleshooting

| Symptom | Likely cause | Fix |
| --- | --- | --- |
| `java` not found | No JDK on `PATH` | Install JDK 21+, reopen terminal, check `java -version` |
| `Port 8080 was already in use` | Another process owns the port | Stop it or run with `PORT=9090`; find it with `Get-NetTCPConnection -LocalPort 8080` (Windows) or `lsof -i :8080` |
| Host page loads, phones cannot | Firewall or wrong IP | Allow TCP 8080 on Private; confirm the IP is on the players' subnet |
| Phones see a captive portal or timeout | Guest Wi-Fi / AP isolation | Use a normal SSID or a phone hotspot; disable client isolation |
| Players on VPN cannot reach the host | VPN routes LAN traffic away | Disconnect the VPN on the host and players |
| `NOT_FOUND` when joining | Room closed, server restarted, or typo | Create a new room; re-read the code |
| `SESSION_IN_USE` | Same identity already has a live socket | Close the other tab/device, wait, retry |
| `SESSION_EXPIRED` | More than 60 s since the drop | Rejoin the lobby with a new session |
| `MATCH_RUNNING` | Tried to join/leave mid-match | Wait for the match to finish or the host to close the room |
| `NAME_TAKEN` | Case-insensitive duplicate | Pick another name |
| `ROOM_FULL` | Six seats used | Use another room |
| `NO_QUESTIONS` | Filters match nothing | Widen year/semester/module/difficulty |
| Stale page after an update | Browser module cache | Use `127.0.0.1` instead of `localhost`, hard reload, or close the tab and reopen |
| Button does nothing after a drop | Socket is reconnecting | Wait for the connection chip to return to `LIVE`; the resume banner appears after repeated failures |
| Server starts but bank error | Invalid question JSON | Read the startup log; run `.\mvnw.cmd test`; fix the bank |

### Verify the server quickly

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Expected includes `status = ok`, `questions = 140`, `modules = 33`, `protocolVersion = 1`.

### Check the port

Windows:

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen
```

macOS / Linux:

```bash
lsof -i :8080
```

---

## 10. Development mode

To edit HTML/CSS/JS without repackaging:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

The `dev` profile serves files from `src/main/resources/static/` and disables caching. Refresh the browser after an edit. Java and question-bank changes still need a restart.

If the packaged jar is already running, the same effect can be achieved with CLI overrides:

```powershell
java -jar target\null-access.jar `
  --spring.web.resources.static-locations=file:src/main/resources/static/,classpath:/static/ `
  --spring.web.resources.cache.cachecontrol.no-store=true `
  --spring.web.resources.cache.cachecontrol.no-cache=true `
  --spring.web.resources.cache.cachecontrol.max-age=0 `
  --spring.web.resources.cache.cachecontrol.cache-public=false
```

---

## 11. Security notes for a LAN event

- This is a **trusted-LAN** application. It uses plain HTTP/WS, not TLS.
- Do **not** port-forward 8080 from the internet and do not expose it on a public Wi-Fi network.
- Anyone who can reach the host can attempt to create or join rooms; rate limits reduce abuse but are not a substitute for network isolation.
- Session tokens grant control of a player's seat. They live in `localStorage`; clear site data to abandon a session.
- The host token can close the room. Keep the host laptop with the organiser.
- Restarting the server clears all rooms and tokens — announce it before doing so mid-event.

For the full contract, see [PROTOCOL.md](PROTOCOL.md).
