using System.Net;
using System.Net.Sockets;
using System.Net.WebSockets;
using System.Text;
using System.Text.Json;
namespace Vitals.Server;

/// Reads sensors every 500 ms while clients are connected and broadcasts JSON snapshots.
public sealed class Hub : IDisposable
{
    public const int WsPort = 8765, DiscoveryPort = 8766, IntervalMs = 500;
    private static readonly JsonSerializerOptions Json = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        DefaultIgnoreCondition = System.Text.Json.Serialization.JsonIgnoreCondition.Never,
        Converters = { new FiniteNullableFloat(), new FiniteFloat() },
    };

    private readonly SensorReader _reader = new();
    private readonly List<Client> _clients = new();
    private readonly object _lock = new();
    private readonly CancellationTokenSource _cts = new();

    private sealed class Client
    {
        public WebSocket Ws = null!;
        public SemaphoreSlim Gate = new(1, 1);
    }

    public int ClientCount { get { lock (_lock) return _clients.Count; } }

    public void Start()
    {
        _ = Task.Run(Loop);
        _ = Task.Run(Discovery);
    }

    public async Task HandleAsync(WebSocket ws, CancellationToken ct)
    {
        var c = new Client { Ws = ws };
        lock (_lock) _clients.Add(c);
        var buf = new byte[256];
        try
        {
            while (ws.State == WebSocketState.Open && !ct.IsCancellationRequested)
            {
                var r = await ws.ReceiveAsync(buf, ct);
                if (r.MessageType == WebSocketMessageType.Close) break;
                if (r.MessageType != WebSocketMessageType.Text) continue;
                var msg = Encoding.UTF8.GetString(buf, 0, r.Count);
                if (msg.StartsWith("ping:"))
                    await SendAsync(c, Encoding.UTF8.GetBytes("pong:" + msg[5..]));
            }
        }
        catch { /* client dropped */ }
        finally
        {
            lock (_lock) _clients.Remove(c);
            try { ws.Dispose(); } catch { }
        }
    }

    private static async Task SendAsync(Client c, byte[] data)
    {
        if (c.Ws.State != WebSocketState.Open) return;
        await c.Gate.WaitAsync();
        try { await c.Ws.SendAsync(data, WebSocketMessageType.Text, true, CancellationToken.None); }
        finally { c.Gate.Release(); }
    }

    private async Task Loop()
    {
        while (!_cts.IsCancellationRequested)
        {
            var started = Environment.TickCount64;
            if (ClientCount > 0)
            {
                try
                {
                    var data = JsonSerializer.SerializeToUtf8Bytes(_reader.Read(), Json);
                    Client[] snap; lock (_lock) snap = _clients.ToArray();
                    await Task.WhenAll(snap.Select(async c => { try { await SendAsync(c, data); } catch { } }));
                }
                catch { /* sensor hiccup, try next tick */ }
            }
            var wait = IntervalMs - (int)(Environment.TickCount64 - started);
            await Task.Delay(Math.Max(wait, 50));
        }
    }

    private async Task Discovery()
    {
        try
        {
            using var udp = new UdpClient(new IPEndPoint(IPAddress.Any, DiscoveryPort)) { EnableBroadcast = true };
            var reply = Encoding.UTF8.GetBytes(JsonSerializer.Serialize(new
            {
                app = "vitals", name = Environment.MachineName, os = "Windows", port = WsPort, v = 1
            }));
            while (!_cts.IsCancellationRequested)
            {
                var r = await udp.ReceiveAsync(_cts.Token);
                if (Encoding.UTF8.GetString(r.Buffer).Trim() == "VITALS_DISCOVER")
                    await udp.SendAsync(reply, reply.Length, r.RemoteEndPoint);
            }
        }
        catch { /* port busy or shutting down */ }
    }

    public void Dispose() { _cts.Cancel(); _reader.Dispose(); }
}
