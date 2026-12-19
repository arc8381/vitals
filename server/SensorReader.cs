using System.Windows.Forms;
using System.Diagnostics;
using LibreHardwareMonitor.Hardware;
namespace Vitals.Server;

/// Reads all sensors through LibreHardwareMonitorLib (MPL-2.0) and maps them to a Snapshot.
public sealed class SensorReader : IDisposable
{
    private readonly Computer _pc = new()
    {
        IsCpuEnabled = true, IsGpuEnabled = true, IsMemoryEnabled = true,
        IsMotherboardEnabled = true, IsControllerEnabled = true, IsNetworkEnabled = true,
        IsStorageEnabled = true, IsBatteryEnabled = true,
    };
    private readonly Visitor _visitor = new();
    private readonly ProcSampler _procs = new();

    public SensorReader() => _pc.Open();

    private sealed class Visitor : IVisitor
    {
        public void VisitComputer(IComputer c) => c.Traverse(this);
        public void VisitHardware(IHardware h) { h.Update(); foreach (var s in h.SubHardware) s.Accept(this); }
        public void VisitSensor(ISensor s) { }
        public void VisitParameter(IParameter p) { }
    }

    private static IEnumerable<IHardware> Flatten(IEnumerable<IHardware> hw) =>
        hw.SelectMany(h => new[] { h }.Concat(Flatten(h.SubHardware)));

    private static float? V(IEnumerable<ISensor> s, SensorType t, params string[] names)
    {
        var list = s.Where(x => x.SensorType == t && x.Value.HasValue).ToList();
        foreach (var n in names)
        {
            var hit = list.FirstOrDefault(x => x.Name.Equals(n, StringComparison.OrdinalIgnoreCase));
            if (hit != null) return hit.Value;
        }
        return null;
    }

    private static float? Pick(IEnumerable<ISensor> s, SensorType t, Func<string, bool> match) =>
        s.Where(x => x.SensorType == t && x.Value.HasValue && match(x.Name)).Select(x => x.Value).FirstOrDefault();

    public Snapshot Read()
    {
        _pc.Accept(_visitor);
        var all = Flatten(_pc.Hardware).ToList();

        // CPU
        Cpu? cpu = null;
        var cpuHw = all.FirstOrDefault(h => h.HardwareType == HardwareType.Cpu);
        if (cpuHw != null)
        {
            var s = cpuHw.Sensors;
            var cores = new List<Core>();
            for (int i = 1; i <= 128; i++)
            {
                var load = V(s, SensorType.Load, $"CPU Core #{i}");
                if (load == null) break;
                cores.Add(new Core(load, V(s, SensorType.Clock, $"CPU Core #{i}", $"Core #{i}"),
                                   V(s, SensorType.Temperature, $"Core #{i}", $"CPU Core #{i}")));
            }
            var clocks = s.Where(x => x.SensorType == SensorType.Clock && x.Name.Contains("Core") && x.Value.HasValue).Select(x => x.Value!.Value).ToList();
            cpu = new Cpu(cpuHw.Name,
                V(s, SensorType.Load, "CPU Total"),
                clocks.Count > 0 ? clocks.Average() / 1000f : null,
                V(s, SensorType.Temperature, "CPU Package", "Core (Tctl/Tdie)", "Core Average", "CPU Die (average)", "Core Max")
                    ?? Pick(s, SensorType.Temperature, _ => true),
                V(s, SensorType.Power, "CPU Package", "Package"),
                V(s, SensorType.Voltage, "CPU Core", "Core (SVI2 TFN)", "Vcore") ?? Pick(s, SensorType.Voltage, n => n.Contains("Core")),
                cores);
        }

        // GPU (prefer discrete)
        Gpu? gpu = null;
        var gpuHw = all.FirstOrDefault(h => h.HardwareType is HardwareType.GpuNvidia or HardwareType.GpuAmd)
                    ?? all.FirstOrDefault(h => h.HardwareType == HardwareType.GpuIntel);
        if (gpuHw != null)
        {
            var s = gpuHw.Sensors;
            gpu = new Gpu(gpuHw.Name,
                V(s, SensorType.Load, "GPU Core"),
                V(s, SensorType.Temperature, "GPU Core", "GPU Hot Spot"),
                V(s, SensorType.Clock, "GPU Core"),
                V(s, SensorType.Clock, "GPU Memory"),
                ToGb(V(s, SensorType.SmallData, "GPU Memory Used") ?? V(s, SensorType.Data, "GPU Memory Used"), s, "GPU Memory Used"),
                ToGb(V(s, SensorType.SmallData, "GPU Memory Total") ?? V(s, SensorType.Data, "GPU Memory Total"), s, "GPU Memory Total"),
                V(s, SensorType.Power, "GPU Package", "GPU Power", "GPU Core"),
                V(s, SensorType.Fan, "GPU Fan", "GPU Fan 1"));
        }

        // Memory
        Mem? mem = null;
        var memHw = all.FirstOrDefault(h => h.HardwareType == HardwareType.Memory);
        if (memHw != null)
        {
            var s = memHw.Sensors;
            var used = V(s, SensorType.Data, "Memory Used");
            var avail = V(s, SensorType.Data, "Memory Available");
            var vUsed = V(s, SensorType.Data, "Virtual Memory Used");
            var vAvail = V(s, SensorType.Data, "Virtual Memory Available");
            var vTotal = vUsed + vAvail;
            var swapTotal = vTotal - (used + avail);
            var swapUsed = vUsed - used;
            mem = new Mem(V(s, SensorType.Load, "Memory"), used, used + avail,
                swapUsed is > 0f ? swapUsed : 0f, swapTotal is > 0f ? swapTotal : 0f);
        }

        // Network: busiest adapter
        Net? net = null;
        var nets = all.Where(h => h.HardwareType == HardwareType.Network)
            .Select(h => (d: V(h.Sensors, SensorType.Throughput, "Download Speed") ?? 0, u: V(h.Sensors, SensorType.Throughput, "Upload Speed") ?? 0))
            .OrderByDescending(x => x.d + x.u).ToList();
        if (nets.Count > 0) net = new Net(nets[0].d, nets[0].u);

        // Disks
        var disks = all.Where(h => h.HardwareType == HardwareType.Storage).Select(h => new Disk(
            h.Name,
            V(h.Sensors, SensorType.Load, "Used Space"),
            V(h.Sensors, SensorType.Throughput, "Read Rate"),
            V(h.Sensors, SensorType.Throughput, "Write Rate"),
            V(h.Sensors, SensorType.Temperature, "Temperature") ?? Pick(h.Sensors, SensorType.Temperature, _ => true))).ToList();

        // Battery
        Battery? bat = null;
        var batHw = all.FirstOrDefault(h => h.HardwareType == HardwareType.Battery);
        if (batHw != null)
        {
            var s = batHw.Sensors;
            var pct = V(s, SensorType.Level, "Charge Level") ?? 0;
            var deg = V(s, SensorType.Level, "Degradation Level");
            var rate = V(s, SensorType.Power, "Charge/Discharge Rate", "Discharge Rate", "Charge Rate");
            bool charging = SystemInformation.PowerStatus.PowerLineStatus == PowerLineStatus.Online;
            bat = new Battery((int)Math.Round(pct), charging, rate is null ? null : Math.Abs(rate.Value), deg is null ? null : 100f - deg);
        }

        // Full sensor tree
        var sensors = all.SelectMany(h => h.Sensors.Where(x => x.Value.HasValue)
            .Select(x => new Sensor(h.Name, x.SensorType.ToString(), x.Name, x.Value!.Value))).ToList();

        return new Snapshot(1, DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(), Environment.MachineName, "Windows",
            cpu, gpu, mem, net, disks, bat, sensors, _procs.Top());
    }

    // SmallData sensors are MB, Data sensors are GB. Normalise to GB.
    private static float? ToGb(float? v, IEnumerable<ISensor> s, string name)
    {
        if (v == null) return null;
        var sensor = s.FirstOrDefault(x => x.Name == name && x.Value.HasValue);
        return sensor?.SensorType == SensorType.SmallData ? v / 1024f : v;
    }

    public void Dispose() => _pc.Close();
}

/// Top processes by CPU and RAM, refreshed at most every 2 s.
public sealed class ProcSampler
{
    private readonly Dictionary<int, TimeSpan> _last = new();
    private DateTime _lastAt = DateTime.UtcNow;
    private Procs _cached = new(new(), new());

    public Procs Top()
    {
        var now = DateTime.UtcNow;
        if ((now - _lastAt).TotalMilliseconds < 2000 && _cached.Cpu.Count > 0) return _cached;
        var dt = (now - _lastAt).TotalSeconds; _lastAt = now;
        var cur = new Dictionary<int, TimeSpan>();
        var list = new List<Proc>();
        foreach (var p in Process.GetProcesses())
        {
            try
            {
                var t = p.TotalProcessorTime; cur[p.Id] = t;
                double pct = _last.TryGetValue(p.Id, out var prev) && dt > 0
                    ? (t - prev).TotalSeconds / dt / Environment.ProcessorCount * 100 : 0;
                list.Add(new Proc(p.ProcessName, (float)Math.Round(pct, 1), p.WorkingSet64 / 1048576f));
            }
            catch { /* access denied / exited */ }
            finally { p.Dispose(); }
        }
        _last.Clear(); foreach (var kv in cur) _last[kv.Key] = kv.Value;
        // merge same-name processes (chrome etc.)
        var merged = list.GroupBy(x => x.Name).Select(g => new Proc(g.Key, g.Sum(x => x.Cpu), g.Sum(x => x.MemMb))).ToList();
        _cached = new Procs(
            merged.OrderByDescending(x => x.Cpu).Take(5).ToList(),
            merged.OrderByDescending(x => x.MemMb).Take(5).ToList());
        return _cached;
    }
}
