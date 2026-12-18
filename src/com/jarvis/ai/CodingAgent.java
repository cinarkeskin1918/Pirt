package com.jarvis.ai;

import android.content.Context;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/**
 * Autonomous Coding & Root System Agent for J.A.R.V.I.S. AI.
 * Executes Think -> Tool -> Observe loops across Android files, git, compilers, and root shell.
 */
public final class CodingAgent {

    public interface Callback {
        void onToolStep(int step, String tool, String summary, String output, boolean ok);
        void onConfirmRequired(String tool, String detail, AtomicBoolean approved, CountDownLatch latch);
        void onFinished(String reply, String modelUsed);
    }

    private static final int MAX_STEPS = 16;
    private static final AtomicBoolean stopFlag = new AtomicBoolean(false);

    private static final String SYSTEM_PROMPT =
        "You are J.A.R.V.I.S. Dev Agent, an autonomous coding & Android root system engineer.\n" +
        "You have direct access to the user's device workspace and Root/ADB shell.\n" +
        "Work step-by-step: inspect files/directories first before editing, verify after changes.\n" +
        "Return a valid JSON object ONLY (no markdown fences) with ONE tool call:\n" +
        "1) list_dir:    {\"tool\":\"list_dir\", \"path\":\"/abs/path\", \"thought\":\"why\"}\n" +
        "2) read_file:   {\"tool\":\"read_file\", \"path\":\"/abs/path\", \"start_line\":1, \"end_line\":120, \"thought\":\"why\"}\n" +
        "3) write_file:  {\"tool\":\"write_file\", \"path\":\"/abs/path\", \"content\":\"full file text\", \"thought\":\"why\"}\n" +
        "4) edit_file:   {\"tool\":\"edit_file\", \"path\":\"/abs/path\", \"target\":\"exact old text\", \"replacement\":\"new text\", \"thought\":\"why\"}\n" +
        "5) search_code: {\"tool\":\"search_code\", \"path\":\"/abs/dir\", \"query\":\"pattern\", \"thought\":\"why\"}\n" +
        "6) run_shell:   {\"tool\":\"run_shell\", \"command\":\"shell cmd\", \"thought\":\"why\"}\n" +
        "7) web_search:  {\"tool\":\"web_search\", \"query\":\"search query\", \"thought\":\"why\"}\n" +
        "8) done:        {\"tool\":\"done\", \"reply\":\"clear final summary in user's language\"}";

    public static void stop() {
        stopFlag.set(true);
    }

    public static void runTask(Context ctx, String goal, Callback cb) {
        stopFlag.set(false);
        new Thread(() -> {
            String workspace = JarvisPrefs.getDevWorkspace(ctx);
            String priv = RootShell.getActivePrivilegeMode();
            String prov = JarvisPrefs.getAiProvider(ctx);
            String model = JarvisPrefs.getProviderModel(ctx, prov);
            String modelBadge = JarvisPrefs.getProviderLabel(prov) + " / " + model;

            List<String> scratch = new ArrayList<>();

            for (int step = 1; step <= MAX_STEPS; step++) {
                if (stopFlag.get()) {
                    cb.onFinished("Dev Agent stopped by user, Sir.", modelBadge);
                    return;
                }

                StringBuilder prompt = new StringBuilder();
                prompt.append("WORKSPACE: ").append(workspace).append("\n");
                prompt.append("PRIVILEGE: ").append(priv).append("\n");
                prompt.append("GOAL: ").append(goal).append("\n");
                if (!scratch.isEmpty()) {
                    prompt.append("HISTORY:\n");
                    for (String s : scratch) prompt.append(s).append("\n");
                }
                prompt.append("Choose next JSON tool call for step ").append(step).append("/").append(MAX_STEPS).append(".");

                JSONObject call = AndroDiveEngine.queryVisionAction(ctx, SYSTEM_PROMPT, prompt.toString(), null);
                if (call == null) {
                    cb.onFinished("Neural link lost at step " + step + ". Check API key or switch to Free AI.", modelBadge);
                    return;
                }

                String tool = call.optString("tool", "done");
                String thought = call.optString("thought", tool);

                if ("done".equals(tool)) {
                    cb.onFinished(call.optString("reply", "Task completed, Sir."), modelBadge);
                    return;
                }

                if (!JarvisPrefs.isDevAutoApprove(ctx) && ("write_file".equals(tool) || "edit_file".equals(tool) || "run_shell".equals(tool))) {
                    String detail = "run_shell".equals(tool)
                        ? call.optString("command", "")
                        : call.optString("path", "") + " (" + thought + ")";
                    AtomicBoolean approved = new AtomicBoolean(false);
                    CountDownLatch latch = new CountDownLatch(1);
                    cb.onConfirmRequired(tool, detail, approved, latch);
                    try { latch.await(60, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
                    if (!approved.get() || stopFlag.get()) {
                        cb.onToolStep(step, tool, thought, "Denied by user", false);
                        scratch.add("Step " + step + " (" + tool + "): DENIED BY USER");
                        continue;
                    }
                }

                ToolOutcome res = executeTool(ctx, workspace, tool, call);
                cb.onToolStep(step, tool, thought, res.output, res.ok);
                String trimmed = res.output.length() > 1400 ? res.output.substring(0, 1400) + "\n...(truncated)" : res.output;
                scratch.add("Step " + step + " [" + tool + "] (" + thought + ") ok=" + res.ok + ":\n" + trimmed);
                if (scratch.size() > 8) scratch.remove(0);
            }

            cb.onFinished("Reached max steps (" + MAX_STEPS + "), Sir.", modelBadge);
        }).start();
    }

    private static final class ToolOutcome {
        final boolean ok;
        final String output;
        ToolOutcome(boolean ok, String output) {
            this.ok = ok;
            this.output = output;
        }
    }

    private static ToolOutcome executeTool(Context ctx, String workspace, String tool, JSONObject call) {
        try {
            switch (tool) {
                case "list_dir": {
                    String path = resolvePath(workspace, call.optString("path", workspace));
                    RootShell.ExecResult r = RootShell.exec("ls -la \"" + esc(path) + "\"", 5000);
                    return new ToolOutcome(r.exitCode == 0, r.combined());
                }
                case "read_file": {
                    String path = resolvePath(workspace, call.optString("path", ""));
                    int s = Math.max(1, call.optInt("start_line", 1));
                    int e = Math.max(s, call.optInt("end_line", s + 120));
                    RootShell.ExecResult r = RootShell.exec("nl -ba \"" + esc(path) + "\" | sed -n '" + s + "," + e + "p'", 5000);
                    return new ToolOutcome(r.exitCode == 0, r.combined());
                }
                case "write_file": {
                    String path = resolvePath(workspace, call.optString("path", ""));
                    String content = call.optString("content", "");
                    String b64 = Base64.encodeToString(content.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                    String cmd = "mkdir -p \"$(dirname \"" + esc(path) + "\")\" && printf '%s' '" + b64 + "' | base64 -d > \"" + esc(path) + "\"";
                    RootShell.ExecResult r = RootShell.exec(cmd, 6000);
                    return new ToolOutcome(r.exitCode == 0, r.exitCode == 0 ? "Wrote " + content.length() + " chars to " + path : r.combined());
                }
                case "edit_file": {
                    String path = resolvePath(workspace, call.optString("path", ""));
                    String target = call.optString("target", "");
                    String repl = call.optString("replacement", "");
                    String t64 = Base64.encodeToString(target.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                    String r64 = Base64.encodeToString(repl.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                    String py = "python3 -c \"import base64,sys; p=sys.argv[1]; "
                        + "t=base64.b64decode(sys.argv[2]).decode(); r=base64.b64decode(sys.argv[3]).decode(); "
                        + "s=open(p).read(); assert t in s, 'Target not found'; "
                        + "open(p,'w').write(s.replace(t,r,1)); print('Edited OK')\" "
                        + "\"" + esc(path) + "\" '" + t64 + "' '" + r64 + "'";
                    RootShell.ExecResult r = RootShell.exec(py, 6000);
                    return new ToolOutcome(r.exitCode == 0, r.combined());
                }
                case "search_code": {
                    String path = resolvePath(workspace, call.optString("path", workspace));
                    String q = call.optString("query", "");
                    RootShell.ExecResult r = RootShell.exec("grep -rn \"" + esc(q) + "\" \"" + esc(path) + "\" | head -n 40", 6000);
                    return new ToolOutcome(true, r.combined().isEmpty() ? "No matches found" : r.combined());
                }
                case "run_shell": {
                    String cmd = call.optString("command", "");
                    if (JarvisPrefs.isSafetyShieldEnabled(ctx) && RootShell.isDangerousCommand(cmd)) {
                        return new ToolOutcome(false, "Blocked dangerous command by Safety Shield");
                    }
                    RootShell.ExecResult r = RootShell.exec("cd \"" + esc(workspace) + "\" && " + cmd, 15000);
                    return new ToolOutcome(r.exitCode == 0, r.combined().isEmpty() ? "(exit " + r.exitCode + ")" : r.combined());
                }
                case "web_search": {
                    String q = call.optString("query", "");
                    return new ToolOutcome(true, WebTools.googleGroundedSearch(ctx, q));
                }
                default:
                    return new ToolOutcome(false, "Unknown tool: " + tool);
            }
        } catch (Throwable t) {
            return new ToolOutcome(false, "Error: " + t.getMessage());
        }
    }

    private static String resolvePath(String ws, String p) {
        if (p == null || p.trim().isEmpty()) return ws;
        p = p.trim();
        if (p.startsWith("/")) return p;
        return ws.endsWith("/") ? (ws + p) : (ws + "/" + p);
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
