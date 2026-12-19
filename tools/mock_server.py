#!/usr/bin/env python3
"""Fake Vitals server for developing the Android app without a Windows PC.
   python mock_server.py [--port 8765]"""
import asyncio, json, math, random, socket, time, argparse
import websockets

def snapshot(t0):
    t = time.time() - t0
    w = lambda base, amp, per: max(0, min(100, base + amp * math.sin(t / per) + random.uniform(-3, 3)))
    cores = [{"load": round(w(30, 25, 3 + i), 1), "clock": round(4.2 + random.uniform(-.3, .3), 2) * 1000,
              "temp": round(55 + random.uniform(-4, 8), 1)} for i in range(16)]
    return {
        "v": 1, "t": int(time.time() * 1000), "host": "MOCK-PC", "os": "Windows",
        "cpu": {"name": "Mock CPU 16C", "load": round(w(35, 30, 5), 1), "clock": round(4.3 + random.uniform(-.2, .2), 2),
                "temp": round(w(60, 12, 7), 1), "power": round(w(70, 40, 6), 1), "voltage": 1.21, "cores": cores},
        "gpu": {"name": "Mock GPU", "load": round(w(55, 40, 4), 1), "temp": round(w(62, 15, 9), 1), "clock": 1850,
                "memClock": 10500, "vramUsed": round(6.2 + math.sin(t) * .3, 2), "vramTotal": 12.0,
                "power": round(w(150, 90, 5), 1), "fan": 1400},
        "mem": {"load": round(w(55, 5, 20), 1), "usedGb": 17.6, "totalGb": 32.0, "swapUsedGb": 1.2, "swapTotalGb": 8.0},
        "net": {"down": max(0, 2e6 + 1.5e6 * math.sin(t / 2) + random.uniform(0, 3e5)), "up": max(0, 3e5 + 2e5 * math.sin(t / 3))},
        "disks": [{"name": "Mock NVMe 1TB", "usedPct": 62.0, "readBps": random.uniform(0, 5e6),
                   "writeBps": random.uniform(0, 2e6), "temp": 41.0}],
        "battery": None,
        "sensors": [{"hw": "Mock CPU 16C", "type": "Temperature", "name": "CPU Package", "value": 60.1},
                    {"hw": "Mock Board", "type": "Fan", "name": "Fan #1", "value": 980.0},
                    {"hw": "Mock Board", "type": "Voltage", "name": "+12V", "value": 12.1}],
        "procs": {"cpu": [{"name": "game", "cpu": 22.4, "memMb": 3100.0}], "mem": [{"name": "chrome", "cpu": 3.1, "memMb": 4200.0}]},
    }

async def handler(ws):
    t0 = time.time()
    async def pusher():
        while True:
            await ws.send(json.dumps(snapshot(t0)))
            await asyncio.sleep(0.5)
    task = asyncio.create_task(pusher())
    try:
        async for msg in ws:
            if isinstance(msg, str) and msg.startswith("ping:"):
                await ws.send("pong:" + msg[5:])
    finally:
        task.cancel()

class Discovery(asyncio.DatagramProtocol):
    def __init__(self, port): self.port = port
    def connection_made(self, tr): self.tr = tr
    def datagram_received(self, data, addr):
        if data.strip() == b"VITALS_DISCOVER":
            self.tr.sendto(json.dumps({"app": "vitals", "name": "MOCK-PC", "os": "Windows", "port": self.port, "v": 1}).encode(), addr)

async def main(port):
    loop = asyncio.get_running_loop()
    await loop.create_datagram_endpoint(lambda: Discovery(port), local_addr=("0.0.0.0", 8766), reuse_port=True, allow_broadcast=True)
    async with websockets.serve(handler, "0.0.0.0", port):
        print(f"mock vitals on ws://0.0.0.0:{port}/ws"); await asyncio.Future()

if __name__ == "__main__":
    ap = argparse.ArgumentParser(); ap.add_argument("--port", type=int, default=8765)
    asyncio.run(main(ap.parse_args().port))
