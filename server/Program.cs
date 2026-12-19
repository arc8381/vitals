using System.Drawing;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Windows.Forms;
using Microsoft.Win32;
using Vitals.Server;

static class Program
{
    [STAThread]
    static void Main(string[] args)
    {
        using var mutex = new Mutex(true, "Vitals.Server.SingleInstance", out var first);
        if (!first) return; // single instance
        ApplicationConfiguration.Initialize();

        var hub = new Hub();
        var builder = WebApplication.CreateBuilder(args);
        builder.WebHost.UseUrls($"http://0.0.0.0:{Hub.WsPort}");
        builder.Logging.ClearProviders();
        var app = builder.Build();
        app.UseWebSockets(new WebSocketOptions { KeepAliveInterval = TimeSpan.FromSeconds(15) });
        app.MapGet("/", () => "Vitals server running");
        app.Map("/ws", async ctx =>
        {
            if (!ctx.WebSockets.IsWebSocketRequest) { ctx.Response.StatusCode = 400; return; }
            using var ws = await ctx.WebSockets.AcceptWebSocketAsync();
            await hub.HandleAsync(ws, ctx.RequestAborted);
        });
        hub.Start();
        _ = app.RunAsync();

        Application.Run(new TrayContext(app, hub));
    }
}

sealed class TrayContext : ApplicationContext
{
    private readonly NotifyIcon _icon;
    private const string RunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";

    public TrayContext(WebApplication app, Hub hub)
    {
        var menu = new ContextMenuStrip();
        var info = new ToolStripMenuItem(Describe()) { Enabled = false };
        var clients = new ToolStripMenuItem("Clients: 0") { Enabled = false };
        var autostart = new ToolStripMenuItem("Start with Windows") { Checked = IsAutostart(), CheckOnClick = true };
        autostart.CheckedChanged += (_, _) => SetAutostart(autostart.Checked);
        var exit = new ToolStripMenuItem("Exit");
        exit.Click += async (_, _) => { _icon!.Visible = false; hub.Dispose(); await app.StopAsync(); ExitThread(); };
        menu.Items.AddRange(new ToolStripItem[] { info, clients, new ToolStripSeparator(), autostart, exit });
        menu.Opening += (_, _) => { info.Text = Describe(); clients.Text = $"Clients: {hub.ClientCount}"; };

        _icon = new NotifyIcon { Icon = MakeIcon(), Text = "Vitals server", ContextMenuStrip = menu, Visible = true };
    }

    private static string Describe()
    {
        var ip = NetworkInterface.GetAllNetworkInterfaces()
            .Where(n => n.OperationalStatus == OperationalStatus.Up && n.NetworkInterfaceType != NetworkInterfaceType.Loopback)
            .SelectMany(n => n.GetIPProperties().UnicastAddresses)
            .Where(a => a.Address.AddressFamily == AddressFamily.InterNetwork)
            .Select(a => a.Address.ToString()).FirstOrDefault() ?? "no network";
        return $"{ip}:{Hub.WsPort}";
    }

    private static bool IsAutostart() => Registry.CurrentUser.OpenSubKey(RunKey)?.GetValue("VitalsServer") != null;
    private static void SetAutostart(bool on)
    {
        using var k = Registry.CurrentUser.OpenSubKey(RunKey, true)!;
        if (on) k.SetValue("VitalsServer", $"\"{Environment.ProcessPath}\""); else k.DeleteValue("VitalsServer", false);
    }

    private static Icon MakeIcon()
    {
        using var bmp = new Bitmap(32, 32);
        using (var g = Graphics.FromImage(bmp))
        {
            g.SmoothingMode = System.Drawing.Drawing2D.SmoothingMode.AntiAlias;
            g.Clear(Color.Transparent);
            using var bg = new SolidBrush(Color.FromArgb(24, 28, 36));
            g.FillEllipse(bg, 1, 1, 30, 30);
            using var pen = new Pen(Color.FromArgb(80, 220, 170), 3f);
            g.DrawLines(pen, new[] { new Point(4, 17), new Point(11, 17), new Point(14, 8), new Point(18, 25), new Point(21, 17), new Point(28, 17) });
        }
        return Icon.FromHandle(bmp.GetHicon());
    }
}
