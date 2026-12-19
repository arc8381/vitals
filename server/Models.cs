using System.Text.Json.Serialization;
namespace Vitals.Server;

public record Core(float? Load, float? Clock, float? Temp);
public record Cpu(string Name, float? Load, float? Clock, float? Temp, float? Power, float? Voltage, List<Core> Cores);
public record Gpu(string Name, float? Load, float? Temp, float? Clock, float? MemClock, float? VramUsed, float? VramTotal, float? Power, float? Fan);
public record Mem(float? Load, float? UsedGb, float? TotalGb, float? SwapUsedGb, float? SwapTotalGb);
public record Net(float? Down, float? Up);
public record Disk(string Name, float? UsedPct, float? ReadBps, float? WriteBps, float? Temp);
public record Battery(int Percent, bool Charging, float? Watts, float? Health);
public record Sensor(string Hw, string Type, string Name, float Value);
public record Proc(string Name, float Cpu, float MemMb);
public record Procs(List<Proc> Cpu, List<Proc> Mem);
public record Snapshot(
    int V, long T, string Host, string Os,
    Cpu? Cpu, Gpu? Gpu, Mem? Mem, Net? Net,
    List<Disk> Disks, Battery? Battery, List<Sensor> Sensors, Procs Procs);
