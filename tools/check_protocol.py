#!/usr/bin/env python3
"""Connects to a Vitals server, verifies discovery, ping/pong and snapshot shape."""
import asyncio, json, socket, sys, websockets

REQ = {"v","t","host","os","cpu","gpu","mem","net","disks","battery","sensors","procs"}
async def main(host="127.0.0.1", port=8765):
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.settimeout(2)
    s.sendto(b"VITALS_DISCOVER", (host, 8766)); d = json.loads(s.recvfrom(512)[0]); assert d["app"] == "vitals" and d["port"] == port, d
    print("discovery ok", d)
    async with websockets.connect(f"ws://{host}:{port}/ws") as ws:
        await ws.send("ping:42")
        got_pong = got_snap = False
        for _ in range(10):
            m = await asyncio.wait_for(ws.recv(), 3)
            if m == "pong:42": got_pong = True; continue
            j = json.loads(m); missing = REQ - j.keys(); assert not missing, missing
            assert len(j["cpu"]["cores"]) > 0 and "load" in j["gpu"]; got_snap = True
            if got_pong: break
        assert got_pong and got_snap
    print("snapshot + pong ok")
asyncio.run(main(*(sys.argv[1:2] or ["127.0.0.1"])))
