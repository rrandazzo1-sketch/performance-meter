// Launcher Windows di Performance Meter.
// Avvia il backend (Java, runtime incluso) e il frontend (Node, incluso) solo su 127.0.0.1, attende che siano pronti,
// apre il browser e chiude entrambi i processi quando si esce. Compilato con il csc di .NET Framework 4.x
// (presente in ogni Windows 10/11): vedi scripts\build-exe.ps1.

using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Threading;
using System.Windows.Forms;

namespace PerformanceMeter
{
    static class Program
    {
        [STAThread]
        static void Main()
        {
            bool created;
            using (var mutex = new Mutex(true, "PerformanceMeter.Launcher", out created))
            {
                if (!created)
                {
                    // già in esecuzione: riapre solo il browser
                    string urlFile = Path.Combine(Launcher.DataDir, "url.txt");
                    if (File.Exists(urlFile)) Process.Start(File.ReadAllText(urlFile).Trim());
                    return;
                }
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                Application.Run(new MainForm());
            }
        }
    }

    static class Launcher
    {
        public static readonly string Root = AppDomain.CurrentDomain.BaseDirectory;
        public static readonly string DataDir = Path.Combine(Root, "data");
        public static readonly string LogDir = Path.Combine(DataDir, "logs");

        public static int FreePort(int preferred)
        {
            try
            {
                var l = new TcpListener(IPAddress.Loopback, preferred);
                l.Start(); l.Stop();
                return preferred;
            }
            catch (SocketException)
            {
                var l = new TcpListener(IPAddress.Loopback, 0);
                l.Start();
                int p = ((IPEndPoint)l.LocalEndpoint).Port;
                l.Stop();
                return p;
            }
        }

        public static string RandomSecret()
        {
            var bytes = new byte[24];
            using (var rng = RandomNumberGenerator.Create()) rng.GetBytes(bytes);
            return Convert.ToBase64String(bytes).Replace('+', 'x').Replace('/', 'y').TrimEnd('=');
        }

        public static bool IsUp(string url)
        {
            try
            {
                var req = (HttpWebRequest)WebRequest.Create(url);
                req.Timeout = 2000;
                req.Proxy = null;
                using (var res = (HttpWebResponse)req.GetResponse()) return (int)res.StatusCode < 500;
            }
            catch (WebException e)
            {
                var r = e.Response as HttpWebResponse;
                return r != null && (int)r.StatusCode < 500;
            }
            catch { return false; }
        }
    }

    /// Job object: se il launcher termina (anche in modo anomalo) Windows chiude anche Java e Node.
    sealed class ChildJob : IDisposable
    {
        [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] static extern IntPtr CreateJobObject(IntPtr a, string name);
        [DllImport("kernel32.dll")] static extern bool SetInformationJobObject(IntPtr job, int cls, IntPtr info, uint len);
        [DllImport("kernel32.dll")] static extern bool AssignProcessToJobObject(IntPtr job, IntPtr process);
        [DllImport("kernel32.dll")] static extern bool CloseHandle(IntPtr h);

        [StructLayout(LayoutKind.Sequential)]
        struct BasicLimit { public long a, b; public uint LimitFlags; public UIntPtr c, d; public uint e; public UIntPtr f; public uint g, h; }
        [StructLayout(LayoutKind.Sequential)]
        struct IoCounters { public ulong a, b, c, d, e, f; }
        [StructLayout(LayoutKind.Sequential)]
        struct ExtendedLimit { public BasicLimit Basic; public IoCounters Io; public UIntPtr a, b, c, d; }

        readonly IntPtr handle;

        public ChildJob()
        {
            handle = CreateJobObject(IntPtr.Zero, null);
            var info = new ExtendedLimit();
            info.Basic.LimitFlags = 0x2000; // JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE
            int len = Marshal.SizeOf(typeof(ExtendedLimit));
            IntPtr ptr = Marshal.AllocHGlobal(len);
            try
            {
                Marshal.StructureToPtr(info, ptr, false);
                SetInformationJobObject(handle, 9, ptr, (uint)len); // JobObjectExtendedLimitInformation
            }
            finally { Marshal.FreeHGlobal(ptr); }
        }

        public void Add(Process p) { AssignProcessToJobObject(handle, p.Handle); }
        public void Dispose() { CloseHandle(handle); }
    }

    sealed class MainForm : Form
    {
        static readonly Color Ink = Color.FromArgb(29, 29, 31);
        static readonly Color Ink3 = Color.FromArgb(110, 110, 120);
        static readonly Color Accent = Color.FromArgb(91, 91, 214);

        readonly Label status = new Label();
        readonly ProgressBar progress = new ProgressBar();
        readonly Button openBtn = new Button();
        readonly Button dataBtn = new Button();
        readonly Button quitBtn = new Button();
        readonly ChildJob job = new ChildJob();
        Process backend, frontend;
        StreamWriter backendLog, frontendLog;
        string appUrl;
        volatile bool stopping;

        public MainForm()
        {
            Text = "Performance Meter";
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            ClientSize = new Size(460, 210);
            BackColor = Color.FromArgb(248, 249, 251);
            Font = new Font("Segoe UI", 9.5f);

            var title = new Label { Text = "Performance Meter", Font = new Font("Segoe UI Semibold", 15f), ForeColor = Ink, AutoSize = true, Location = new Point(24, 20) };
            var subtitle = new Label { Text = "Digital Balanced Scorecard · misura, prevede e consiglia", ForeColor = Ink3, AutoSize = true, Location = new Point(26, 54) };
            status.SetBounds(26, 92, 410, 22); status.ForeColor = Ink; status.Text = "Avvio in corso…";
            progress.SetBounds(26, 118, 408, 6); progress.Style = ProgressBarStyle.Marquee; progress.MarqueeAnimationSpeed = 25;

            Style(openBtn, "Apri nel browser", 26, true); openBtn.Enabled = false;
            Style(dataBtn, "Cartella dati", 186, false);
            Style(quitBtn, "Esci", 334, false); quitBtn.Width = 100;
            openBtn.Click += delegate { if (appUrl != null) Process.Start(appUrl); };
            dataBtn.Click += delegate { Directory.CreateDirectory(Launcher.DataDir); Process.Start("explorer.exe", "\"" + Launcher.DataDir + "\""); };
            quitBtn.Click += delegate { Close(); };

            Controls.AddRange(new Control[] { title, subtitle, status, progress, openBtn, dataBtn, quitBtn });
            Shown += delegate { new Thread(Start) { IsBackground = true }.Start(); };
        }

        static void Style(Button b, string text, int x, bool primary)
        {
            b.Text = text;
            b.SetBounds(x, 150, primary ? 150 : 138, 34);
            b.FlatStyle = FlatStyle.Flat;
            b.Cursor = Cursors.Hand;
            b.FlatAppearance.BorderColor = primary ? Accent : Color.FromArgb(220, 220, 230);
            b.BackColor = primary ? Accent : Color.White;
            b.ForeColor = primary ? Color.White : Ink;
        }

        void SetStatus(string text, bool done, bool error)
        {
            if (stopping || IsDisposed) return;
            try
            {
                BeginInvoke((MethodInvoker)delegate
                {
                    status.Text = text;
                    status.ForeColor = error ? Color.FromArgb(180, 40, 40) : Ink;
                    if (done || error) { progress.Style = ProgressBarStyle.Continuous; progress.Value = error ? 0 : 100; }
                    if (done) openBtn.Enabled = true;
                });
            }
            catch (InvalidOperationException) { } // finestra già chiusa
        }

        void Start()
        {
            try
            {
                string java = Path.Combine(Launcher.Root, @"runtime\java\bin\java.exe");
                string node = Path.Combine(Launcher.Root, @"runtime\node\node.exe");
                string jar = Path.Combine(Launcher.Root, @"app\backend.jar");
                string web = Path.Combine(Launcher.Root, @"app\frontend");
                foreach (var f in new[] { java, node, jar, Path.Combine(web, "server.js") })
                    if (!File.Exists(f)) throw new Exception("File mancante: " + f + "\nRicostruisci il pacchetto con scripts\\build-exe.ps1.");

                Directory.CreateDirectory(Launcher.LogDir);
                int apiPort = Launcher.FreePort(18080);
                int webPort = Launcher.FreePort(13000);
                if (webPort == apiPort) webPort = Launcher.FreePort(0);
                string adminPwd = Launcher.RandomSecret();
                string apiUrl = "http://127.0.0.1:" + apiPort;
                appUrl = "http://127.0.0.1:" + webPort;

                SetStatus("Avvio del motore di calcolo…", false, false);
                var b = new ProcessStartInfo(java, "-XX:MaxRAMPercentage=50 -Dfile.encoding=UTF-8 -jar \"" + jar + "\"");
                b.EnvironmentVariables["SERVER_PORT"] = apiPort.ToString();
                b.EnvironmentVariables["SERVER_ADDRESS"] = "127.0.0.1";
                b.EnvironmentVariables["SPRING_DATASOURCE_URL"] = "jdbc:h2:file:" + Path.Combine(Launcher.DataDir, "pm-db").Replace('\\', '/')
                    + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH";
                b.EnvironmentVariables["PM_MODELS_DIR"] = Path.Combine(Launcher.Root, @"app\models");
                b.EnvironmentVariables["PM_ADMIN_PASSWORD"] = adminPwd;
                b.EnvironmentVariables["PM_VIEWER_PASSWORD"] = Launcher.RandomSecret();
                b.EnvironmentVariables["PM_CORS_ORIGINS"] = appUrl;
                backend = Spawn(b, "backend.log", out backendLog);

                var f2 = new ProcessStartInfo(node, "server.js");
                f2.WorkingDirectory = web;
                f2.EnvironmentVariables["PORT"] = webPort.ToString();
                f2.EnvironmentVariables["HOSTNAME"] = "127.0.0.1";
                f2.EnvironmentVariables["NODE_ENV"] = "production";
                f2.EnvironmentVariables["NEXT_TELEMETRY_DISABLED"] = "1";
                f2.EnvironmentVariables["PM_API_URL"] = apiUrl;
                f2.EnvironmentVariables["PM_API_USER"] = "admin";
                f2.EnvironmentVariables["PM_API_PASSWORD"] = adminPwd;
                frontend = Spawn(f2, "frontend.log", out frontendLog);

                var deadline = DateTime.UtcNow.AddSeconds(180);
                bool apiUp = false, webUp = false;
                while (!stopping && DateTime.UtcNow < deadline && !(apiUp && webUp))
                {
                    if (backend.HasExited) throw new Exception("Il motore di calcolo si è chiuso durante l'avvio.");
                    if (frontend.HasExited) throw new Exception("L'interfaccia si è chiusa durante l'avvio.");
                    if (!apiUp && (apiUp = Launcher.IsUp(apiUrl + "/actuator/health"))) SetStatus("Avvio dell'interfaccia…", false, false);
                    if (!webUp) webUp = Launcher.IsUp(appUrl + "/");
                    if (!(apiUp && webUp)) Thread.Sleep(500);
                }
                if (stopping) return;
                if (!(apiUp && webUp)) throw new Exception("Avvio non completato entro 3 minuti.");

                File.WriteAllText(Path.Combine(Launcher.DataDir, "url.txt"), appUrl);
                SetStatus("Pronto su " + appUrl + " — chiudi questa finestra per fermare l'app.", true, false);
                Process.Start(appUrl);
                WatchChildren();
            }
            catch (Exception e)
            {
                SetStatus("Errore: " + e.Message.Split('\n')[0], false, true);
                if (!stopping && !IsDisposed)
                    BeginInvoke((MethodInvoker)delegate
                    {
                        MessageBox.Show(this, e.Message + "\n\nDettagli nei log: " + Launcher.LogDir, "Performance Meter",
                            MessageBoxButtons.OK, MessageBoxIcon.Error);
                    });
            }
        }

        void WatchChildren()
        {
            while (!stopping)
            {
                if (backend.HasExited || frontend.HasExited)
                {
                    SetStatus("Un servizio si è chiuso: riavvia l'app (log in " + Launcher.LogDir + ").", false, true);
                    return;
                }
                Thread.Sleep(1000);
            }
        }

        Process Spawn(ProcessStartInfo psi, string logName, out StreamWriter log)
        {
            psi.UseShellExecute = false;
            psi.CreateNoWindow = true;
            psi.RedirectStandardOutput = true;
            psi.RedirectStandardError = true;
            if (string.IsNullOrEmpty(psi.WorkingDirectory)) psi.WorkingDirectory = Launcher.DataDir;
            var w = new StreamWriter(Path.Combine(Launcher.LogDir, logName), false) { AutoFlush = true };
            log = w;
            var p = new Process { StartInfo = psi };
            DataReceivedEventHandler sink = delegate(object s, DataReceivedEventArgs a) { if (a.Data != null) lock (w) w.WriteLine(a.Data); };
            p.OutputDataReceived += sink;
            p.ErrorDataReceived += sink;
            p.Start();
            job.Add(p);
            p.BeginOutputReadLine();
            p.BeginErrorReadLine();
            return p;
        }

        protected override void OnFormClosing(FormClosingEventArgs e)
        {
            stopping = true;
            status.Text = "Arresto in corso…";
            Refresh();
            foreach (var p in new[] { frontend, backend })
            {
                try { if (p != null && !p.HasExited) { p.Kill(); p.WaitForExit(5000); } } catch { }
            }
            try { File.Delete(Path.Combine(Launcher.DataDir, "url.txt")); } catch { }
            foreach (var w in new[] { backendLog, frontendLog }) { try { if (w != null) lock (w) w.Dispose(); } catch { } }
            job.Dispose();
            base.OnFormClosing(e);
        }
    }
}
