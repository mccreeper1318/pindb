package org.pindb.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Same-user Windows installer handoff; no installer is run until PinDB has exited. */
final class WindowsUpdateHandoff {
    private static final String SCRIPT = """
            $ErrorActionPreference = 'Stop'
            $dir = $env:PINDB_UPDATE_HANDOFF
            $ready = Join-Path $dir 'ready'
            $commit = Join-Path $dir 'commit'
            try {
                $parent = Get-Process -Id ([int]$env:PINDB_UPDATE_PARENT) -ErrorAction Stop
                # Open the process handle before reporting readiness to Java.
                $null = $parent.Handle
                [System.IO.File]::WriteAllText($ready, 'ready')
                if (-not $parent.WaitForExit(120000)) {
                    throw 'PinDB did not exit within two minutes. Close all PinDB windows and retry the update.'
                }
                if (-not [System.IO.File]::Exists($commit)) {
                    throw 'PinDB did not authorize the installer handoff. The installer was not started.'
                }
                $file = $env:PINDB_UPDATE_INSTALLER
                $hash = (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash
                if ($hash -ne $env:PINDB_UPDATE_SHA256) {
                    throw 'The downloaded installer changed after verification. Download it again.'
                }
                Write-Output ('Starting verified installer: ' + $file)
                $installer = Start-Process -FilePath $file -PassThru -Wait -ErrorAction Stop
                Write-Output ('Installer exit code: ' + $installer.ExitCode)
                if ($installer.ExitCode -notin @(0, 1641, 3010)) {
                    throw ('Windows installer failed or was cancelled (exit code ' + $installer.ExitCode + ').')
                }
                Write-Output 'Installer process completed. Reopen PinDB to verify its version.'
            } catch {
                $message = $_.Exception.Message
                Write-Output ('Windows update handoff failed: ' + $message)
                try {
                    Add-Type -AssemblyName System.Windows.Forms
                    $null = [System.Windows.Forms.MessageBox]::Show(
                        $message + [Environment]::NewLine + [Environment]::NewLine +
                        'Diagnostic log: ' + (Join-Path $dir 'handoff.log'),
                        'PinDB Update', 'OK', 'Warning')
                } catch { Write-Output $_.Exception.Message }
                exit 1
            } finally {
                Remove-Item -LiteralPath $ready, $commit -Force -ErrorAction SilentlyContinue
            }
            """;

    private WindowsUpdateHandoff() { }

    static List<String> command(String powershell) {
        // Encode only fixed code. Paths, PID and checksum are passed as environment values.
        String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        return List.of(powershell, "-NoLogo", "-NoProfile", "-NonInteractive",
                "-WindowStyle", "Hidden", "-EncodedCommand", encoded);
    }

    static String script() {
        return SCRIPT;
    }

    static Pending prepare(Path installerFile, String digest, Path stateDirectory)
            throws IOException, InterruptedException {
        Path installer = installerFile.toAbsolutePath().normalize();
        if (!Files.isRegularFile(installer, LinkOption.NOFOLLOW_LINKS)
                || !installer.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".exe")) {
            throw new IOException("The downloaded Windows installer is unavailable.");
        }
        if (digest == null || !digest.matches("[0-9a-fA-F]{64}")) {
            throw new IOException("The verified installer checksum is invalid.");
        }
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot == null || systemRoot.isBlank()) {
            throw new IOException("Windows SystemRoot is unavailable.");
        }
        Path powershell = Path.of(systemRoot, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
        if (!Files.isRegularFile(powershell)) {
            throw new IOException("Windows PowerShell is unavailable at " + powershell);
        }
        Path directory = Files.createTempDirectory(stateDirectory, "windows-update-").toAbsolutePath();
        Path log = directory.resolve("handoff.log");
        ProcessBuilder builder = new ProcessBuilder(command(powershell.toString()))
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile());
        builder.environment().put("PINDB_UPDATE_HANDOFF", directory.toString());
        builder.environment().put("PINDB_UPDATE_PARENT", Long.toString(ProcessHandle.current().pid()));
        builder.environment().put("PINDB_UPDATE_INSTALLER", installer.toString());
        builder.environment().put("PINDB_UPDATE_SHA256", digest);
        Process process = builder.start();
        Pending pending = new Pending(process, directory);
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
            while (!Files.isRegularFile(directory.resolve("ready"))) {
                if (!process.isAlive() || System.nanoTime() >= deadline) {
                    throw new IOException("Windows installer handoff could not initialize. Log: " + log);
                }
                Thread.sleep(50);
            }
            if (!process.isAlive()) {
                throw new IOException("Windows installer handoff exited before authorization. Log: " + log);
            }
            return pending;
        } catch (IOException | InterruptedException | RuntimeException exception) {
            pending.cancel();
            throw exception;
        }
    }

    record Pending(Process process, Path directory) {
        void authorize() throws IOException {
            if (!process.isAlive()) {
                throw new IOException("Windows installer handoff stopped before shutdown. Log: "
                        + directory.resolve("handoff.log"));
            }
            Files.createFile(directory.resolve("commit"));
        }

        void cancel() {
            // Without the commit marker the helper cannot start the installer.
            process.destroyForcibly();
        }
    }
}
