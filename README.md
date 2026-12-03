# Campus Service Queue Monitoring Using Client–Server TCP Sockets

**Course:** CPCS 371 — Computer Networks 1  
**Semester:** Fall 2026–2027  
**Group:** 5

## 1. Project Overview

This Java console application simulates campus service counters. A central TCP server assigns each connected client a unique counter ID, maintains current queue lengths and update history, answers queries, broadcasts congestion alerts, and records server activity. Each client represents one counter and sends automatic queue updates while allowing interactive queries.

## 2. Requirements

- JDK 21 (tested using Java 21.0.8 on Windows with VS Code and PowerShell).
- A terminal for the server and a separate terminal for each client.
- TCP connectivity to the server (default port 5000).
- No external Java libraries are required.

Verify that `java -version` and `javac -version` both report Java 21. If PowerShell selects an older runtime, use:

```powershell
$env:Path = "$(Split-Path (Get-Command javac).Source);$env:Path"
java -version
javac -version
```

## 3. Project Structure

| File | Responsibility |
|---|---|
| `src/QueueServer.java` | Accepts connections, assigns counter IDs, manages shared state and broadcasts alerts. |
| `src/QueueClient.java` | Connects to the server, schedules updates, handles console commands and displays responses. |
| `src/HandleClient.java` | Processes and validates client commands. |
| `src/CounterData.java` | Stores current counter data and alert state. |
| `src/QueueUpdate.java` | Represents a historical queue update. |
| `src/ServerLogger.java` | Writes timestamped server activity. |
| `bin/` | Generated compiled classes. |
| `server_log.txt` | Timestamped server log, generated during execution. |

## 4. Compilation

Open a terminal in the project root (the folder containing `src`). In Windows PowerShell:

```powershell
New-Item -ItemType Directory -Force bin | Out-Null
javac -d bin (Get-ChildItem src/*.java).FullName
```

On macOS/Linux:

```sh
mkdir -p bin
javac -d bin src/*.java
```

## 5. Running the Server and Clients

Start the server first:

```sh
java -cp bin QueueServer 5000
```

Open three separate terminals in the project root and run the following command in each:

```sh
java -cp bin QueueClient localhost 5000
```

The server assigns IDs such as C1, C2 and C3. Each client displays its welcome message and command menu. The host and port are configurable; both sides must use the same port.

For a remote-machine test, start the server on one computer. Determine its LAN IPv4 address (for example, use `ipconfig` on Windows). On another computer connected to the same reachable network, run `java -cp bin QueueClient SERVER_IP 5000`, replacing `SERVER_IP` with the actual server address. Allow inbound TCP traffic on the selected port through the server's firewall if required. Do not use `localhost` on the remote client.

## 6. Commands and Menu

| Menu option | Protocol command | Description |
|---|---|---|
| Automatic | `UPDATE <queueLength>` | Reports the client's own queue length (0–30). |
| 1 | `STATUS` | Lists connected counters and current values or PENDING. |
| 2 | `TOTAL` | Sums the latest values of reporting connected counters. |
| 3 | `SHORTEST` | Returns the smallest queue; ties use the smallest numeric counter ID. |
| 4 | `RECENT <n>` | Displays up to n most recent updates in server processing order; n must be positive. |
| 5 | `EXIT` | Local menu action to disconnect after at least 20 accepted updates. |

Commands can also be entered directly, for example `STATUS` or `RECENT 5`. For menu option 4, enter the requested count when prompted. UPDATE is generated automatically by the client. EXIT is a local action, not a server protocol command.

Messages are newline-terminated. The server uses `WELCOME`, `OK`, `ERROR`, and `ALERT` messages. Responses and alerts appear asynchronously; console output may overlap visually with user input.

## 7. Automatic Updates and Alerts

The updated client uses fixed-rate scheduling with a three-second initial delay and a three-second period. Random queue values range from 0 to 30 inclusive. Updates continue while queries are processed. Normal menu exit is enabled after 20 accepted updates.

A counter's first valid update above 20, or a transition from 20 or fewer to above 20, triggers a broadcast alert to all connected clients. Further values above 20 do not repeat the alert until a valid value of 20 or fewer resets its state.

## 8. Reproducing the Tests

For independent runs, stop existing processes and optionally rename the previous `server_log.txt` before restarting the server. The logger appends to an existing file.

The optional third client argument supplies a comma-separated sequence of queue values. The sequence repeats until the client exits. Example:

```sh
java -cp bin QueueClient localhost 5000 20,21,25,20,22
```

Use a fresh server for each independent scenario when clean history and counter IDs are needed. Allow clients to complete at least 20 accepted updates before normal exit. Check command results against the server log because automatic updates can occur between queries.

| Scenario | Procedure and expected result |
|---|---|
| Normal operation / random simulation | Start three clients without a fixed sequence. Wait for each to acknowledge 20 updates, then execute STATUS, TOTAL, SHORTEST and RECENT 5. Verify UPDATE acknowledgments, timing and alerts. |
| Current state and history | Start one client with `12,9`. After its second update and before its third, query TOTAL and RECENT 2. Expect total 9 and history containing both 12 and 9. |
| SHORTEST and ties | Start clients in order with fixed values `12` and `5`; expect C2 5. In a fresh run use `5` and `5`; expect C1 5. Wait until both have reported. |
| Alert boundary | Start a client with `20,21,25,20,22` and observe alerts at 21 and 22 during the first cycle. Connect other clients before the relevant updates to verify broadcast reception. Use fixed values at or below 20 for those clients. |
| Invalid and empty input | Enter `UNKNOWN`, `RECENT 0`, `RECENT abc`, `STATUS extra`, or an empty line. Expect ERROR and continued operation. To check PENDING and empty history, query before the first automatic update on a fresh server. After updates, request `RECENT 100` and verify all available records are returned if fewer than 100 exist. Invalid UPDATE values require a separate raw TCP test client because QueueClient reserves UPDATE for its automatic updater. |
| Disconnect | With three reporting clients, exit one normally after 20 updates. Query STATUS, TOTAL and SHORTEST from another client and verify the departed counter is excluded. Its prior updates remain in session history. |
| Remote run | Use the server LAN address from a different machine as described in Section 5. Verify connection, updates, queries and alerts. |

### Final normal-operation test (26 November 2026)

| Measurement | C1 | C2 | C3 |
|---|---:|---:|---:|
| Accepted updates | 35 | 34 | 33 |
| Time from connection to 20th update | 60 s | 60 s | 60 s |
| Recorded update interval | 3 s | 3 s | 3 s |

The final local run recorded 102 accepted updates, 99 consecutive per-client intervals of three seconds at timestamp resolution, 18 alert broadcasts and no error responses. All five application commands were exercised successfully. These results refer only to the normal-operation/random-simulation run; the other test procedures above must be verified independently.

## 9. Server Logging and Shutdown

`server_log.txt` records startup, connections, disconnections, received commands, accepted updates, rejected input, responses and alert broadcasts with timestamps.

To finish, select option 5 in each client after completing the minimum updates, then stop the server with Ctrl+C. Retain a sample log and screenshots for the report.

## 10. Submission

The final archive should be named `Group5_Queue_Fall2026.zip` and contain the complete Java source files, any configuration/test-input files, a sample server log, this README and the PDF report named `Group5_QueueReport_Fall2026.pdf`.

