# Vitals wire protocol v1

Transport: WebSocket `ws://<host>:8765/ws`, text frames, JSON. Server pushes a snapshot every 500 ms
while at least one client is connected.

Discovery: client broadcasts UDP `VITALS_DISCOVER` to port 8766. Server replies (unicast) with
`{"app":"vitals","name":"<pc name>","os":"Windows","port":8765,"v":1}`.

Latency: client sends text `ping:<n>`, server replies `pong:<n>`. Client measures RTT.

Snapshot (all numbers nullable, units: load/percent 0-100, clock GHz (cpu) / MHz (gpu), temp C,
power W, voltage V, bytes/s for throughput, GB for memory sizes):

```json
{
 "v":1,"t":1730000000000,"host":"DESKTOP","os":"Windows",
 "cpu":{"name":"","load":0,"clock":0,"temp":0,"power":0,"voltage":0,"cores":[{"load":0,"clock":0,"temp":0}]},
 "gpu":{"name":"","load":0,"temp":0,"clock":0,"memClock":0,"vramUsed":0,"vramTotal":0,"power":0,"fan":0},
 "mem":{"load":0,"usedGb":0,"totalGb":0,"swapUsedGb":0,"swapTotalGb":0},
 "net":{"down":0,"up":0},
 "disks":[{"name":"","usedPct":0,"readBps":0,"writeBps":0,"temp":0}],
 "battery":{"percent":0,"charging":false,"watts":0,"health":0},
 "sensors":[{"hw":"","type":"Temperature","name":"","value":0}],
 "procs":{"cpu":[{"name":"","cpu":0,"memMb":0}],"mem":[{"name":"","cpu":0,"memMb":0}]}
}
```
`battery` is null on desktops. `sensors`/`procs` are sent every tick (procs refreshed every 2 s).
No auth in v1: LAN only. Do not expose port 8765 to the internet.
