/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.runtime;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.NbBundle;
import org.openide.util.RequestProcessor;

final class WslOpen {

    private static final Logger LOG = Logger.getLogger(WslOpen.class.getName());

    private WslOpen() {
    }

    static boolean isWsl() {
        return Runtime.LINUX && (System.getenv("WSL_DISTRO_NAME") != null
                || System.getenv("WSL_INTEROP") != null);
    }

    static void openFile(File file) {
        open(file.getAbsolutePath(), true);
    }

    static void openUrl(URL url) {
        if ("file".equalsIgnoreCase(url.getProtocol())) {
            open(filePath(url), true);
        } else {
            open(url.toExternalForm(), false);
        }
    }

    static String filePath(URL url) {
        String path;
        try {
            URI uri = new URI(url.toExternalForm().replace(" ", "%20"));
            path = uri.getPath();
        } catch (URISyntaxException ex) {
            // Older notes can contain unescaped file paths.
            path = url.getPath();
        }
        if (url.getHost() != null && !url.getHost().isEmpty()
                && !"localhost".equalsIgnoreCase(url.getHost())) {
            return "\\\\" + url.getHost() + path.replace('/', '\\');
        }
        if (path.matches("^/[A-Za-z]:/.*")) {
            return path.substring(1).replace('/', '\\');
        }
        return path;
    }

    private static void open(String target, boolean file) {
        RequestProcessor.getDefault().post(() -> {
            try {
                String windowsTarget = target;
                if (file && !target.startsWith("\\\\") && !target.matches("^[A-Za-z]:\\\\.*")) {
                    windowsTarget = run("wslpath", "-w", target).trim();
                    if (windowsTarget.isEmpty()) {
                        throw new IOException("wslpath returned an empty path");
                    }
                }
                run("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand",
                        encodedOpenCommand(windowsTarget));
            } catch (IOException ex) {
                LOG.log(Level.WARNING, "Could not open link in Windows: " + target, ex);
                DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(
                        NbBundle.getMessage(WslOpen.class, "Open.failed", target, ex.getMessage()),
                        NotifyDescriptor.ERROR_MESSAGE));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                LOG.log(Level.WARNING, "Opening link was interrupted: " + target, ex);
                DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(
                        NbBundle.getMessage(WslOpen.class, "Open.interrupted", target),
                        NotifyDescriptor.ERROR_MESSAGE));
            }
        });
    }

    static String encodedOpenCommand(String target) {
        String script = "$ProgressPreference = 'SilentlyContinue'; "
                + "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                + "try { Start-Process -FilePath '" + target.replace("'", "''")
                + "' -ErrorAction Stop } catch { [Console]::Error.WriteLine($_.Exception.Message); exit 1 }";
        return Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
    }

    static String run(String... command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IOException(command[0] + " failed (exit " + exitCode + ")"
                    + (output.isEmpty() ? "" : ": " + output));
        }
        return output;
    }
}
