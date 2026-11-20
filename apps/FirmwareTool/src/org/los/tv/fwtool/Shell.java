package org.los.tv.fwtool;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/** Runs commands through Magisk su (user request: no daemons, plain su). */
final class Shell {
    private Shell() {}

    static final class Result {
        final int code;
        final String out;
        final String err;
        boolean ok() { return code == 0; }
        Result(int code, String out, String err) {
            this.code = code; this.out = out == null ? "" : out; this.err = err == null ? "" : err;
        }
    }

    static Result su(String script) {
        try {
            Process p = new ProcessBuilder("su", "0").start();
            try (Writer w = new OutputStreamWriter(p.getOutputStream(), StandardCharsets.UTF_8)) {
                w.write(script);
                w.write("\nexit\n");
                w.flush();
            }
            StringBuilder out = new StringBuilder();
            StringBuilder err = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) err.append(line).append('\n');
            }
            return new Result(p.waitFor(), out.toString(), err.toString());
        } catch (Exception e) {
            return new Result(255, "", e.toString());
        }
    }

    static Result sh(String cmd) {
        try {
            Process p = new ProcessBuilder("/system/bin/sh", "-c", cmd).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            return new Result(p.waitFor(), out.toString(), "");
        } catch (Exception e) {
            return new Result(255, "", e.toString());
        }
    }
}
